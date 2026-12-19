package com.example.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountSessionGuardTest {
    @Test
    fun acceptsTheSameAuthenticatedAccount() {
        assertTrue(AccountSessionGuard.isCurrent("user-a", "user-a"))
    }

    @Test
    fun rejectsAResultFromThePreviousAccount() {
        assertFalse(AccountSessionGuard.isCurrent("user-a", "user-b"))
    }

    @Test
    fun rejectsResultsAfterSignOut() {
        assertFalse(AccountSessionGuard.isCurrent("user-a", null))
    }

    @Test
    fun signedOutCleanupOnlyMatchesASignedOutSession() {
        assertTrue(AccountSessionGuard.isCurrentOrSignedOut(null, null))
        assertFalse(AccountSessionGuard.isCurrentOrSignedOut(null, "user-b"))
    }
}
