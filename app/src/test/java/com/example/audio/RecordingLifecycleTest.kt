package com.example.audio

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RecordingLifecycleTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var recording = true
    private var discards = 0

    @Test
    fun rotationKeepsTheTakeInProgress() {
        compose.setContent { DiscardUnfinishedRecordingOnLeave({ recording }, { discards++ }) }
        compose.waitForIdle()

        compose.activityRule.scenario.recreate()

        assertEquals("A configuration change must not delete the recording", 0, discards)
    }

    @Test
    fun leavingTheScreenDiscardsAnUnfinishedTake() {
        var onScreen by mutableStateOf(true)
        compose.setContent { if (onScreen) DiscardUnfinishedRecordingOnLeave({ recording }, { discards++ }) }

        onScreen = false
        compose.waitForIdle()

        assertEquals(1, discards)
    }

    @Test
    fun leavingAfterTheTakeFinishedDeletesNothing() {
        recording = false
        var onScreen by mutableStateOf(true)
        compose.setContent { if (onScreen) DiscardUnfinishedRecordingOnLeave({ recording }, { discards++ }) }

        onScreen = false
        compose.waitForIdle()

        assertEquals(0, discards)
    }
}
