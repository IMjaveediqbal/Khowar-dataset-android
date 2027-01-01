package com.example.account

import java.io.IOException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SignUpFlowTest {
    private class MemoryStore : PendingSignUpStore {
        var value: PendingSignUp? = null
        override fun load() = value
        override fun save(pending: PendingSignUp) { value = pending }
        override fun clear() { value = null }
    }

    private class FakeGateway : SignUpGateway {
        var account: AccountSnapshot? = null
        var profileName: String? = null
        var saveFailure: Exception? = null
        var createFailure: Exception? = null
        var emailFailure: Exception? = null
        val calls = mutableListOf<String>()

        override fun currentAccount() = account
        override suspend fun createAccount(email: String, password: String) = signIn("create", email)
        override suspend fun linkAnonymousAccount(email: String, password: String) = signIn("link", email)
        override suspend fun reauthenticate(email: String, password: String) { calls += "reauthenticate" }
        override suspend fun profileExists(uid: String): Boolean { yield(); return profileName != null }
        override suspend fun saveProfile(uid: String, displayName: String) {
            calls += "save:$displayName"
            yield()
            saveFailure?.let { throw it }
            profileName = displayName
        }
        override suspend fun sendVerificationEmail(uid: String) { calls += "verify"; emailFailure?.let { throw it } }
        private fun signIn(call: String, email: String) {
            calls += call
            createFailure?.let { throw it }
            account = AccountSnapshot("uid-1", email, isAnonymous = false)
        }
    }

    private val gateway = FakeGateway()
    private val store = MemoryStore()
    private val flow = SignUpFlow(gateway, store)
    private val email = "person@example.test"

    private suspend fun signUpWithLostConnection() {
        gateway.saveFailure = IOException("offline")
        try {
            flow.signUp(email, "password1", "Test Person")
            fail("Expected ProfileSetupException")
        } catch (_: ProfileSetupException) {
        }
        gateway.saveFailure = null
        gateway.calls.clear()
    }

    @Test fun guestSignUpLinksTheAccountSavesTheProfileAndSendsTheEmail() = runBlocking {
        gateway.account = AccountSnapshot("uid-guest", null, isAnonymous = true)
        flow.signUp(" $email ", "password1", " Test Person ")
        assertEquals(listOf("link", "save:Test Person", "verify"), gateway.calls)
        assertNull(store.value)
    }

    @Test fun signUpWithoutAGuestSessionCreatesAnAccount() = runBlocking {
        flow.signUp(email, "password1", "Test Person")
        assertEquals(listOf("create", "save:Test Person", "verify"), gateway.calls)
    }

    @Test fun retryingAnInterruptedSignUpResumesInsteadOfCreatingAgain() = runBlocking {
        gateway.account = AccountSnapshot("uid-guest", null, isAnonymous = true)
        signUpWithLostConnection()
        flow.signUp(email, "password1", "Corrected Name")
        assertEquals(listOf("reauthenticate", "save:Corrected Name", "verify"), gateway.calls)
        assertNull(store.value)
    }

    @Test fun laterSignInCompletesTheProfileWithTheOriginalName() = runBlocking {
        signUpWithLostConnection()
        val afterRestart = SignUpFlow(gateway, store)
        assertTrue(afterRestart.finishProfile(email.uppercase(), null))
        assertEquals(listOf("save:Test Person", "verify"), gateway.calls)
    }

    @Test fun overlappingSignInLoadsCreateTheProfileOnce() = runBlocking {
        signUpWithLostConnection()
        val results = List(2) { async { flow.finishProfile(email, null) } }.awaitAll()
        assertEquals(1, results.count { it })
        assertEquals("Test Person", gateway.profileName)
        assertEquals(listOf("save:Test Person", "verify"), gateway.calls)
    }

    @Test fun existingProfileIsNeverOverwritten() = runBlocking {
        gateway.account = AccountSnapshot("uid-1", email, isAnonymous = false)
        gateway.profileName = "Existing"
        store.value = PendingSignUp(email, "Other")
        assertFalse(flow.finishProfile(email, null))
        assertEquals(listOf("verify"), gateway.calls)
        assertNull(store.value)
    }

    @Test fun pendingNameIsNotUsedForAnotherAccount() = runBlocking {
        gateway.account = AccountSnapshot("uid-other", "other@example.test", isAnonymous = false)
        store.value = PendingSignUp(email, "Test Person")
        assertTrue(flow.finishProfile("other@example.test", "Other Person"))
        assertEquals("Other Person", gateway.profileName)
        assertEquals("Test Person", store.value?.displayName)
    }

    @Test fun accountCreationErrorsKeepTheirOriginalType() = runBlocking {
        gateway.createFailure = IOException("taken")
        try {
            flow.signUp(email, "password1", "Test Person")
            fail("Expected IOException")
        } catch (_: IOException) {
        }
        assertEquals(listOf("create"), gateway.calls)
    }

    @Test fun failedVerificationEmailKeepsPendingStateForRetry() = runBlocking {
        gateway.emailFailure = IOException("mail")
        try { flow.signUp(email, "password1", "Test Person"); fail("Expected ProfileSetupException") }
        catch (_: ProfileSetupException) { }
        assertEquals("Test Person", gateway.profileName)
        assertEquals(email, store.value?.email)
        gateway.emailFailure = null
        flow.finishProfile(email, null)
        assertNull(store.value)
    }
}

