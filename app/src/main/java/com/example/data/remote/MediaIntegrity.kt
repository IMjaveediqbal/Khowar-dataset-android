package com.example.data.remote

import java.io.File
import java.security.MessageDigest

/** Computes a stable SHA-256 fingerprint for a local media file. */
internal object MediaIntegrity {
    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    fun matches(expectedSize: Long, expectedSha256: String, actualSize: Long, actualSha256: String?): Boolean =
        expectedSize > 0 && expectedSize == actualSize &&
            expectedSha256.matches(Regex("^[a-f0-9]{64}$")) &&
            expectedSha256 == actualSha256
}
