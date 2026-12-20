package com.example.data.repository

import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await

/**
 * Client gateway for reading trusted authorization state and requesting permitted dataset transitions.
 * Role assignment is managed by the separate KDA Admin Website, never by the Android app.
 */
class RbacRemoteService(
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance()
) {
    suspend fun getMyRbac(): Result<Pair<String, String>> = runCatching {
        val result = functions.getHttpsCallable("getMyRbac").call().await()
        val data = result.data as? Map<*, *>
            ?: error("Invalid RBAC response.")
        val uid = data["uid"]?.toString().orEmpty()
        val role = data["role"]?.toString()?.uppercase().orEmpty()
        require(uid.isNotBlank() && role.isNotBlank()) { "Invalid RBAC identity." }
        uid to role
    }

    suspend fun transitionDataStage(
        collection: String,
        recordId: String,
        targetStage: String,
        comments: String = "",
        confidenceScore: Int = 0
    ): Result<Unit> = runCatching {
        require(collection.isNotBlank()) { "Dataset collection is required." }
        require(recordId.isNotBlank()) { "Record ID is required." }
        functions.getHttpsCallable("transitionDataStage").call(
            mapOf(
                "collection" to collection.lowercase(),
                "recordId" to recordId,
                "targetStage" to targetStage.uppercase(),
                "comments" to comments,
                "confidenceScore" to confidenceScore
            )
        ).await()
        Unit
    }
}