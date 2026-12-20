package com.example.data.remote

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.nio.file.Files

class AudioIntegrityTest {
    @Test
    fun computesStableSha256AndByteSize() {
        val file = Files.createTempFile("kda-audio-integrity", ".m4a").toFile()
        try {
            file.writeBytes("abc".toByteArray(Charsets.UTF_8))
            val result = AudioIntegrity.fromFile(file)
            assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", result.sha256)
            assertEquals(3L, result.sizeBytes)
        } finally {
            file.delete()
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsEmptyAudioFile() {
        val file = File.createTempFile("kda-empty-audio", ".m4a")
        try {
            AudioIntegrity.fromFile(file)
        } finally {
            file.delete()
        }
    }
}
