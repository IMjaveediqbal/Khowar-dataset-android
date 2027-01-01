package com.example.data.repository

import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await

/** The signed-in account's server-side role and setup state. */
data class MyRbac(val uid: String, val role: String, val mustChangePassword: Boolean)

/**
 * Client gateway for privileged RBAC operations.
 * Authorization is performed by Firebase Functions, never by this class.
 */
class RbacRemoteService(
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance()
) {
    suspend fun getMyRbac(): Result<MyRbac> = runCatching {
        val result = functions.getHttpsCallable("getMyRbac").call().await()
        val data = result.data as? Map<*, *> ?: error("Invalid RBAC response.")
        val uid = data["uid"]?.toString().orEmpty()
        val role = data["role"]?.toString()?.uppercase().orEmpty()
        require(uid.isNotBlank() && role.isNotBlank()) { "Invalid RBAC identity." }
        MyRbac(uid, role, data["mustChangePassword"] == true)
    }

    suspend fun completeManagedPasswordChange(firebaseApiKey: String): Result<Unit> = runCatching {
        functions.getHttpsCallable("completeManagedPasswordChange").call(mapOf("firebaseApiKey" to firebaseApiKey)).await()
        Unit
    }

    suspend fun transitionDataStage(collection: String, recordId: String, targetStage: String, comments: String = "", confidenceScore: Int = 0): Result<Unit> = runCatching {
        require(collection.isNotBlank()) { "Dataset collection is required." }
        require(recordId.isNotBlank()) { "Record ID is required." }
        functions.getHttpsCallable("transitionDataStage").call(mapOf("collection" to collection.lowercase(), "recordId" to recordId, "targetStage" to targetStage.uppercase(), "comments" to comments, "confidenceScore" to confidenceScore)).await()
        Unit
    }
}
