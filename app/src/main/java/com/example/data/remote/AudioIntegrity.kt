package com.example.data.remote

import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

/** Immutable byte-level identity captured when a contributor submits a recording. */
data class AudioIntegrity(val sha256: String, val sizeBytes: Long) {
    companion object {
        fun fromFile(file: File): AudioIntegrity {
            require(file.isFile && file.length() > 0L) { "Audio file is missing or empty." }
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            return AudioIntegrity(
                sha256 = digest.digest().joinToString("") { "%02x".format(it) },
                sizeBytes = file.length()
            )
        }
    }
}
