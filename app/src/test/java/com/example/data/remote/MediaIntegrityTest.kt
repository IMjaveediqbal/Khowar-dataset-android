package com.example.data.remote

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaIntegrityTest {
    private val hash = "a".repeat(64)

    @Test
    fun computesKnownSha256ForFileContents() {
        val file = File.createTempFile("kda-media", ".bin")
        try {
            file.writeText("abc")
            assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", MediaIntegrity.sha256(file))
        } finally {
            file.delete()
        }
    }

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
