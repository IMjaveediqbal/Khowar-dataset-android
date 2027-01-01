package com.example.account

import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class ManagedPasswordFlowTest {
    private class FakeGateway : ManagedPasswordGateway {
        val calls = mutableListOf<String>()
        var failOn: String? = null
        private fun record(call: String) { calls += call; if (call == failOn) throw IOException(call) }
        override fun currentEmail() = "staff@example.test"
        override suspend fun updatePassword(newPassword: String) = record("update")
        override suspend fun signInAgain(email: String, password: String) = record("signInAgain")
        override suspend fun completeChange() = record("complete")
        override suspend fun refreshToken() = record("refresh")
    }

    private val gateway = FakeGateway()
    private val flow = ManagedPasswordFlow(gateway)

    @Test fun signsInAgainBeforeAskingTheServerToFinish() = runBlocking {
        flow.change("a-new-password")
        assertEquals(listOf("update", "signInAgain", "complete", "refresh"), gateway.calls)
    }

    @Test fun failureAfterTheUpdateSaysTheNewPasswordIsActiveAndCanBeRetried() = runBlocking {
        listOf("signInAgain", "complete").forEach { step ->
            gateway.calls.clear()
            gateway.failOn = step
            try {
                flow.change("a-new-password")
                fail("Expected PasswordSetupIncompleteException")
            } catch (_: PasswordSetupIncompleteException) {
            }
            gateway.failOn = null
            gateway.calls.clear()
            flow.change("a-new-password")
            assertEquals(listOf("update", "signInAgain", "complete", "refresh"), gateway.calls)
        }
    }

    @Test fun failedUpdateKeepsItsOriginalError() = runBlocking {
        gateway.failOn = "update"
        try {
            flow.change("a-new-password")
            fail("Expected IOException")
        } catch (_: IOException) {
        }
        assertEquals(listOf("update"), gateway.calls)
    }

    @Test fun failedTokenRefreshDoesNotUndoACompletedChange() = runBlocking {
        gateway.failOn = "refresh"
        flow.change("a-new-password")
    }
}

