package com.example.audio

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState

/**
 * Stops and discards an unfinished take when the recording screen is really left.
 *
 * A configuration change (rotation, system dark mode, font size, split-screen resize) also
 * removes the screen, but only while the Activity is recreated. The recorder lives in the
 * ViewModel, which survives that, so the take must keep going instead of being deleted.
 */
@Composable
fun DiscardUnfinishedRecordingOnLeave(isRecording: () -> Boolean, discard: () -> Unit) {
    val activity = LocalActivity.current
    val currentIsRecording by rememberUpdatedState(isRecording)
    val currentDiscard by rememberUpdatedState(discard)
    DisposableEffect(Unit) {
        onDispose {
            if (activity?.isChangingConfigurations != true && currentIsRecording()) currentDiscard()
        }
    }
}
