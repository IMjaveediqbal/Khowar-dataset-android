package com.example.data.remote

internal data class SyncFailureClassification(
    val permanent: Boolean,
    val code: String
)

internal object SyncFailurePolicy {
    const val MAX_ATTEMPTS = 8

    fun classify(error: Exception): SyncFailureClassification {
        if (error is IllegalArgumentException || error is IllegalStateException) return SyncFailureClassification(true, "INVALID_LOCAL_DATA")
        if (error is SecurityException) return SyncFailureClassification(true, "PERMISSION_DENIED")
        if (error is com.google.firebase.storage.StorageException &&
            error.errorCode == com.google.firebase.storage.StorageException.ERROR_NOT_AUTHORIZED
        ) return SyncFailureClassification(true, "STORAGE_PERMISSION_DENIED")

        if (error is com.google.firebase.functions.FirebaseFunctionsException) {
            val permanent = error.code in setOf(
                com.google.firebase.functions.FirebaseFunctionsException.Code.INVALID_ARGUMENT,
                com.google.firebase.functions.FirebaseFunctionsException.Code.PERMISSION_DENIED,
                com.google.firebase.functions.FirebaseFunctionsException.Code.UNAUTHENTICATED,
                com.google.firebase.functions.FirebaseFunctionsException.Code.FAILED_PRECONDITION,
                com.google.firebase.functions.FirebaseFunctionsException.Code.NOT_FOUND,
                com.google.firebase.functions.FirebaseFunctionsException.Code.ALREADY_EXISTS
            )
            return SyncFailureClassification(permanent, error.code.name)
        }

        return SyncFailureClassification(false, error::class.java.simpleName.ifBlank { "TRANSIENT_ERROR" })
    }

    fun shouldRetry(classification: SyncFailureClassification, attemptNumber: Int): Boolean =
        !classification.permanent && attemptNumber < MAX_ATTEMPTS
}
