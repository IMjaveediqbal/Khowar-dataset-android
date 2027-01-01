package com.example.ui.viewmodel

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.Strings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Signing out stops the microphone so a take cannot carry over into another account. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SignOutRecordingTest {
    private val viewModel = KhowarViewModel(ApplicationProvider.getApplicationContext<Application>())
    private val cancelledNotice = Strings.get("recording_cancelled_session", AppLanguage.ENGLISH)

    private fun startTake(): File =
        File(viewModel.audioRecorder.startRecording()!!).apply { writeBytes(ByteArray(64)) }

    @Test
    fun signingOutDuringATakeStopsTheMicrophoneAndSaysSo() {
        val take = startTake()

        viewModel.signOut()

        assertFalse(viewModel.audioRecorder.isRecording.value)
        assertFalse(take.exists())
        assertEquals(cancelledNotice, viewModel.statusMessage.value)
    }

    @Test
    fun signingOutAfterATakeFinishedKeepsIt() {
        val take = startTake()
        viewModel.audioRecorder.stopRecording()

        viewModel.signOut()

        assertTrue(take.exists())
        assertNotEquals(cancelledNotice, viewModel.statusMessage.value)
    }
}
