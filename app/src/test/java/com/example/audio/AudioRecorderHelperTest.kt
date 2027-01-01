package com.example.audio

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.Duration

/** Cancelling only ever discards the take in progress, never a finished (possibly submitted) one. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AudioRecorderHelperTest {
    private val recorder = AudioRecorderHelper(ApplicationProvider.getApplicationContext<Application>())

    private fun startTake(): File {
        val path = recorder.startRecording()!!
        // Robolectric's MediaRecorder writes nothing, so stand in for the encoded audio.
        return File(path).apply { writeBytes(ByteArray(64)) }
    }

    @Test
    fun cancellingAfterATakeFinishedKeepsItsFile() {
        val take = startTake()
        recorder.stopRecording()

        // This is what onCleared() and sign-out call; the take may already be queued for upload.
        assertFalse(recorder.cancelRecording())
        assertTrue(take.exists())
    }

    @Test
    fun cancellingDuringATakeDeletesThePartialFile() {
        val take = startTake()

        assertTrue(recorder.cancelRecording())
        assertFalse(take.exists())
        assertFalse(recorder.isRecording.value)
    }

    @Test
    fun cancellingASecondTakeLeavesTheFirstFinishedTakeAlone() {
        val first = startTake()
        recorder.stopRecording()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2)) // file names carry the start time
        val second = startTake()
        assertNotEquals(first, second)

        recorder.cancelRecording()

        assertTrue(first.exists())
        assertFalse(second.exists())
    }
}
