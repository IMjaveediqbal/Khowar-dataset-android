package com.example.data

/**
 * Guards asynchronous work that belongs to one Firebase account session.
 * A result started by one account must never be applied to a later session.
 */
internal object AccountSessionGuard {
    fun isCurrent(expectedUid: String?, activeUid: String?): Boolean =
        expectedUid != null && expectedUid == activeUid

    fun isCurrentOrSignedOut(expectedUid: String?, activeUid: String?): Boolean =
        expectedUid == activeUid
}
