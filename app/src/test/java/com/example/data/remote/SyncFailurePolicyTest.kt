package com.example.data.remote

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class SyncFailurePolicyTest {
    @Test
    fun invalidLocalDataIsPermanent() {
        val result = SyncFailurePolicy.classify(IllegalArgumentException("Missing media file"))
        assertTrue(result.permanent)
        assertFalse(SyncFailurePolicy.shouldRetry(result, 1))
    }

    @Test
    fun unsupportedLocalStateIsPermanent() {
        val result = SyncFailurePolicy.classify(IllegalStateException("Unknown image type"))
        assertTrue(result.permanent)
        assertFalse(SyncFailurePolicy.shouldRetry(result, 1))
    }

    @Test
    fun permissionFailureIsPermanent() {
        val result = SyncFailurePolicy.classify(SecurityException("Not authorized"))
        assertTrue(result.permanent)
        assertFalse(SyncFailurePolicy.shouldRetry(result, 1))
    }

    @Test
    fun ioFailureRetriesUntilAttemptLimit() {
        val result = SyncFailurePolicy.classify(IOException("Connection timed out"))
        assertFalse(result.permanent)
        assertTrue(SyncFailurePolicy.shouldRetry(result, 1))
        assertFalse(SyncFailurePolicy.shouldRetry(result, SyncFailurePolicy.MAX_ATTEMPTS))
    }
}
