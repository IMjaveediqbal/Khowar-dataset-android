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
            return SyncFailureClassification(isPermanent(error.code.name), error.code.name)
        }

        return SyncFailureClassification(false, error::class.java.simpleName.ifBlank { "TRANSIENT_ERROR" })
    }

    // UNAUTHENTICATED is deliberately retryable. The worker only uploads while a user is
    // signed in, so the callable reports it for an expired ID token or a failed App Check
    // attestation (enforceAppCheck rejects with "unauthenticated"). Both clear on a later
    // attempt; treating them as permanent would park the whole queue after one hiccup.
    fun isPermanent(functionsCode: String): Boolean = functionsCode in PERMANENT_FUNCTIONS_CODES

    // FirebaseFunctionsException.Code names rather than the enum constants: loading that enum
    // needs Android classes, so referencing it here would break this object in JVM unit tests.
    // SyncFailurePolicyCodesTest checks each name against the real enum.
    internal val PERMANENT_FUNCTIONS_CODES = setOf(
        "INVALID_ARGUMENT",
        "PERMISSION_DENIED",
        "FAILED_PRECONDITION",
        "NOT_FOUND",
        "ALREADY_EXISTS"
    )

    fun shouldRetry(classification: SyncFailureClassification, attemptNumber: Int): Boolean =
        !classification.permanent && attemptNumber < MAX_ATTEMPTS
}
