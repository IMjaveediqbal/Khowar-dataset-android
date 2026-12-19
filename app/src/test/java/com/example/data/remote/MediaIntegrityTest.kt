package com.example.data.remote

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaIntegrityTest {
    private val hash = "a".repeat(64)

    @Test
    fun acceptsOnlyMatchingSizeAndSha256() {
        assertTrue(MediaIntegrity.matches(128, hash, 128, hash))
        assertFalse(MediaIntegrity.matches(128, hash, 127, hash))
        assertFalse(MediaIntegrity.matches(128, hash, 128, "b".repeat(64)))
        assertFalse(MediaIntegrity.matches(0, hash, 0, hash))
        assertFalse(MediaIntegrity.matches(128, "invalid", 128, "invalid"))
        assertFalse(MediaIntegrity.matches(128, hash, 128, null))
    }
}
