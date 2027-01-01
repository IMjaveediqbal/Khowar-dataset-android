package com.example.data.remote

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import androidx.work.*
import com.example.data.local.AppDatabase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.StorageException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

class DatasetSyncWorker(context: Context, params: WorkerParameters): CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = lock.withLock { sync() }
    private suspend fun sync(): Result {
        if (FirebaseApp.getApps(applicationContext).isEmpty()) return Result.success()
        val auth = FirebaseAuth.getInstance()
        val uid = auth.currentUser?.uid ?: return Result.success()
        val db = AppDatabase.getDatabase(applicationContext, CoroutineScope(SupervisorJob() + Dispatchers.IO))
        val functions = FirebaseFunctions.getInstance()
        var retryNeeded = false
        try {
            db.cloudDao().finalizeExhausted(uid)
            for (operation in db.cloudDao().pending(uid)) {
                if (auth.currentUser?.uid != uid) return Result.success()
                try {
                    val attempt = operation.attemptCount + 1
                    val attemptedAt = System.currentTimeMillis()
                    db.cloudDao().put(operation.copy(state = "UPLOADING", error = "", errorCode = "", attemptCount = attempt, lastAttemptAt = attemptedAt, updatedAt = attemptedAt))
                    val data = JSONObject(operation.payload)
                    val input = data.keys().asSequence().associateWith { key -> data.get(key).takeUnless { it == JSONObject.NULL } }.toMutableMap()
                    input.putIfAbsent("dialectId", "Other")
                    input.putIfAbsent("regionId", "Other")
                    // Idempotent backend lookup prevents re-upload after an acknowledged metadata write.
                    val mediaKey = when(operation.collection) { "speech" -> "audioFilePath"; "images" -> "localUri"; else -> null }
                    if (mediaKey != null) {
                        val source = input.remove(mediaKey)?.toString().orEmpty()
                        val file = File(source)
                        require(file.isFile && file.length() > 0) { "Media file missing; select or record it again." }
                        val sizeBytes = file.length()
                        val sha256 = MediaIntegrity.sha256(file)
                        val path = "${operation.collection}/$uid/${operation.recordId}/$sha256"
                        input["mediaPath"] = path
                        val ref = FirebaseStorage.getInstance().reference.child(path)
                        val mime = if (operation.collection == "speech") "audio/mp4" else android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension) ?: error("Unknown image type")
                        val remoteMetadata = try {
                            ref.metadata.await()
                        } catch (e: StorageException) {
                            if (StorageLookupPolicy.isMissingObject(e.errorCode)) null else throw e
                        }
                        if (auth.currentUser?.uid != uid) return Result.success()
                        val remoteMatches = remoteMetadata != null && MediaIntegrity.matches(
                            sizeBytes, sha256, remoteMetadata.sizeBytes, remoteMetadata.getCustomMetadata("sha256")
                        ) && remoteMetadata.contentType == mime
                        if (remoteMetadata == null) {
                            // Content-addressed paths are create-only. Concurrent retries cannot
                            // replace the first uploaded bytes; the server verifies the actual object.
                            if (auth.currentUser?.uid != uid) return Result.success()
                            val uploadMetadata = StorageMetadata.Builder()
                                .setContentType(mime)
                                .setCustomMetadata("sha256", sha256)
                                .build()
                            ref.putFile(Uri.fromFile(file), uploadMetadata).await()
                            if (auth.currentUser?.uid != uid) return Result.success()
                        } else {
                            require(remoteMatches) {
                                "An immutable media object already exists at this fingerprint path but does not match. Local media has been kept for recovery."
                            }
                        }
                        val verifiedMetadata = ref.metadata.await()
                        require(
                            MediaIntegrity.matches(sizeBytes, sha256, verifiedMetadata.sizeBytes, verifiedMetadata.getCustomMetadata("sha256")) &&
                                verifiedMetadata.contentType == mime
                        ) { "Uploaded media failed integrity verification. Local media has been kept for recovery." }
                        input["mediaIntegrity"] = mapOf("sizeBytes" to sizeBytes, "sha256" to sha256)
                    }
                    if (auth.currentUser?.uid != uid) return Result.success()
                    val mediaIntegrity = input.remove("mediaIntegrity")
                    functions.getHttpsCallable("submitDataset").call(mapOf("expectedUid" to uid, "collection" to operation.collection, "recordId" to operation.recordId, "record" to input, "mediaIntegrity" to mediaIntegrity, "consent" to true, "consentVersion" to "1.0")).await()
                    if (auth.currentUser?.uid != uid) return Result.success()
                    db.cloudDao().put(operation.copy(state = "SYNCED", error = "", errorCode = "", attemptCount = attempt, lastAttemptAt = attemptedAt, updatedAt = System.currentTimeMillis()))
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) {
                    // Another account signed in mid-upload: leave this operation untouched for its owner.
                    if (auth.currentUser?.uid != uid) return Result.success()
                    val classification = SyncFailurePolicy.classify(e)
                    val attempt = operation.attemptCount + 1
                    val shouldRetry = SyncFailurePolicy.shouldRetry(classification, attempt)
                    val needsUserAction = !shouldRetry
                    val code = if (!classification.permanent && !shouldRetry) "RETRY_EXHAUSTED" else classification.code
                    val now = System.currentTimeMillis()
                    db.cloudDao().put(operation.copy(state = if (needsUserAction) "NEEDS_USER_ACTION" else "FAILED", error = e.message ?: "Upload failed", errorCode = code, attemptCount = attempt, lastAttemptAt = now, updatedAt = now))
                    if (shouldRetry) retryNeeded = true
                }
            }
            for (collection in DatasetCodec.collections) {
                var cursor: String? = null
                do {
                    if (auth.currentUser?.uid != uid) return Result.success()
                    val response = functions.getHttpsCallable("listDataset").call(mapOf("collection" to collection, "cursor" to cursor)).await().data as Map<*, *>
                    for (value in response["records"] as? List<*> ?: emptyList<Any>()) {
                        @Suppress("UNCHECKED_CAST") val record = value as Map<String, Any?>
                        val pending = db.cloudDao().get("$collection/${record["id"]}")
                        if (auth.currentUser?.uid != uid) return Result.success()
                        if (pending == null || pending.state == "SYNCED" || pending.state == "WITHDRAWN") DatasetCodec.save(db, collection, record)
                    }
                    cursor = response["cursor"] as? String
                } while (cursor != null)
            }
            if (auth.currentUser?.uid == uid) syncGovernance(db, functions, uid)
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { return Result.retry() }
        return if (retryNeeded) Result.retry() else Result.success()
    }
    private suspend fun syncGovernance(db: AppDatabase, functions: FirebaseFunctions, uid: String) {
        if (FirebaseAuth.getInstance().currentUser?.uid != uid) return
        val rbac = functions.getHttpsCallable("getMyRbac").call().await().data as Map<*, *>
        if (FirebaseAuth.getInstance().currentUser?.uid != uid) return
        // Provisioned accounts hold no governance access until the temporary password is replaced.
        if (rbac["mustChangePassword"] == true) return
        val role = rbac["role"].toString()
        val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
        if (FirebaseAuth.getInstance().currentUser?.uid != uid) return
        if(role in listOf("EXPERT","DATA_STEWARD","AUDITOR","ADMIN","SUPER_ADMIN")) syncRecentAuditLogs(db, firestore, uid)
        if(role in listOf("MODERATOR","ADMIN","SUPER_ADMIN")) syncPendingReports(db, firestore, uid)
        val names = mutableListOf<String>()
        if(role in listOf("ADMIN","SUPER_ADMIN")) names.add("users")
        if(role in listOf("EXPERT","DATA_STEWARD","RESEARCHER","ADMIN","SUPER_ADMIN")) names.add("dataset_versions")
        if(role in listOf("VALIDATOR","EXPERT","DATA_STEWARD","AUDITOR","ADMIN","SUPER_ADMIN")) names.add("validation_reviews")
        for(name in names) {
            if (FirebaseAuth.getInstance().currentUser?.uid != uid) return
            var cursor: com.google.firebase.firestore.DocumentSnapshot? = null
            do {
                var query = firestore.collection(name).orderBy(com.google.firebase.firestore.FieldPath.documentId()).limit(100)
                if(cursor != null) query = query.startAfter(cursor)
                val page = query.get().await()
                if(FirebaseAuth.getInstance().currentUser?.uid != uid) return
                for(doc in page.documents) {
                    if (FirebaseAuth.getInstance().currentUser?.uid != uid) return
                    val data=doc.data.orEmpty()
                    fun str(key:String)=data[key]?.toString().orEmpty()
                    fun number(key:String)=(data[key] as? Number)?.toLong() ?: 0L
                    when(name) {
                        "users" -> db.userDao().insert(com.example.data.model.User(id=doc.id,email=str("email"),displayName=str("displayName"),username=str("username"),region=str("region"),role=runCatching { com.example.data.model.UserRole.valueOf(str("role")) }.getOrDefault(com.example.data.model.UserRole.CONTRIBUTOR),createdAt=number("createdAt").takeIf { it > 0 } ?: number("updatedAt")))
                        "dataset_versions" -> db.metadataDao().insertDatasetVersion(com.example.data.model.DatasetVersion(id=doc.id,versionNumber=str("versionNumber"),releaseName=str("releaseName"),description=str("description"),recordCount=number("recordCount").toInt(),speechHours=0.0,status=str("status"),createdBy=str("createdBy"),createdAt=number("createdAt")))
                        "validation_reviews" -> db.validationDao().insertReview(com.example.data.model.ValidationReview(id=doc.id,recordType=str("collection"),recordId=str("recordId"),validatorId=str("validatorId"),validatorName=str("validatorId"),decision=str("decision"),comments=str("comments"),confidenceScore=number("confidenceScore").toInt(),createdAt=number("createdAt")))
                    }
                }
                cursor = if(page.size()==100) page.documents.last() else null
            } while(cursor != null)
        }
    }
    /** The ledger shows the newest entries, so only those are fetched instead of the whole history. */
    private suspend fun syncRecentAuditLogs(db: AppDatabase, firestore: com.google.firebase.firestore.FirebaseFirestore, uid: String) {
        val page = firestore.collection("auditLogs")
            .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(AUDIT_LOG_WINDOW).get().await()
        if(FirebaseAuth.getInstance().currentUser?.uid != uid) return
        for(doc in page.documents) {
            if (FirebaseAuth.getInstance().currentUser?.uid != uid) return
            db.metadataDao().insertAuditLog(AuditLogMapper.fromFirestore(doc.id, doc.data.orEmpty()))
        }
    }
    /** Mirrors the server's open reports; reports resolved elsewhere drop out of the local queue. */
    private suspend fun syncPendingReports(db: AppDatabase, firestore: com.google.firebase.firestore.FirebaseFirestore, uid: String) {
        val reports = mutableListOf<com.example.data.model.ModerationReport>()
        var cursor: com.google.firebase.firestore.DocumentSnapshot? = null
        do {
            var query = firestore.collection("moderationReports").whereEqualTo("status", "PENDING")
                .orderBy(com.google.firebase.firestore.FieldPath.documentId()).limit(100)
            if(cursor != null) query = query.startAfter(cursor)
            val page = query.get().await()
            if(FirebaseAuth.getInstance().currentUser?.uid != uid) return
            for(doc in page.documents) {
                if (FirebaseAuth.getInstance().currentUser?.uid != uid) return
                val data = doc.data.orEmpty()
                fun str(key: String) = data[key]?.toString().orEmpty()
                reports += com.example.data.model.ModerationReport(id=doc.id,reporterId=str("reporterId"),reporterName=str("reporterId"),recordType=str("collection"),recordId=str("recordId"),category=str("category"),description=str("reason"),status="PENDING",createdAt=(data["createdAt"] as? Number)?.toLong() ?: 0L)
            }
            cursor = if(page.size()==100) page.documents.last() else null
        } while(cursor != null)
        db.withTransaction {
            if (FirebaseAuth.getInstance().currentUser?.uid != uid) return@withTransaction
            db.metadataDao().deletePendingModerationReports()
            if (FirebaseAuth.getInstance().currentUser?.uid != uid) return@withTransaction
            db.metadataDao().insertModerationReports(reports)
        }
    }
    companion object {
        private const val AUDIT_LOG_WINDOW = 100L
        val lock = Mutex()
        private val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("dataset-periodic-sync", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<DatasetSyncWorker>(15, TimeUnit.MINUTES).setConstraints(constraints).build())
            syncNow(context)
        }
        fun syncNow(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork("dataset-sync", ExistingWorkPolicy.APPEND_OR_REPLACE,
                OneTimeWorkRequestBuilder<DatasetSyncWorker>().setConstraints(constraints).setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS).build())
        }
    }
}
