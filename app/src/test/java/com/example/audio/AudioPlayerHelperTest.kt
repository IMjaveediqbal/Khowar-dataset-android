package com.example.audio

import android.media.MediaPlayer
import android.os.Looper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.ShadowMediaPlayer.State
import org.robolectric.shadows.util.DataSource
import java.io.File
import java.time.Duration

/** Playback callbacks from a superseded request never affect the current one, and resources are freed once. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AudioPlayerHelperTest {
    @get:Rule val temp = TemporaryFolder()

    private val players = mutableListOf<MediaPlayer>()
    private var pendingDownload: ((Boolean) -> Unit)? = null
    private lateinit var downloads: File
    private lateinit var helper: AudioPlayerHelper

    @Before fun setUp() {
        downloads = temp.newFolder("downloads")
        helper = AudioPlayerHelper(
            newPlayer = { MediaPlayer().also(players::add) },
            fetchCloud = { _, destination, onResult ->
                destination.writeBytes(ByteArray(16))
                register(destination, preparationDelayMs = 0)
                pendingDownload = onResult
            },
            tempDir = downloads,
        )
    }

    private fun register(file: File, preparationDelayMs: Int) =
        ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(file.absolutePath), ShadowMediaPlayer.MediaInfo(1_000, preparationDelayMs))

    private fun recording(name: String, preparationDelayMs: Int = 0): String =
        temp.newFile(name).apply { writeBytes(ByteArray(16)); register(this, preparationDelayMs) }.absolutePath

    private fun idle(ms: Long = 0) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    private fun state(player: MediaPlayer) = shadowOf(player).state

    @Test
    fun completionReleasesThePlayerAndCallsBackOnce() {
        var completions = 0
        helper.playAudio(recording("a.m4a")) { completions++ }
        idle()
        assertTrue(helper.isPlaying.value)

        shadowOf(players.single()).invokeCompletionListener()

        assertEquals(1, completions)
        assertEquals(State.END, state(players.single()))
        assertFalse(helper.isPlaying.value)
    }

    @Test
    fun stoppingBeforePreparationFinishesNeverStartsPlayback() {
        helper.playAudio(recording("a.m4a", preparationDelayMs = 100))
        helper.stopAudio()
        idle(500)

        assertEquals(State.END, state(players.single()))
        assertFalse(helper.isPlaying.value)
        helper.stopAudio() // idempotent
    }

    @Test
    fun replacingATrackBeforeItIsPreparedPlaysOnlyTheNewOne() {
        helper.playAudio(recording("a.m4a", preparationDelayMs = 100))
        helper.playAudio(recording("b.m4a"))
        idle(500)

        val (a, b) = players
        assertEquals(State.END, state(a))
        assertEquals(State.STARTED, state(b))
        assertTrue(helper.isPlaying.value)
    }

    @Test
    fun aLateErrorFromTheOldTrackDoesNotStopTheNewOne() {
        var completionsOfB = 0
        helper.playAudio(recording("a.m4a", preparationDelayMs = -1))
        helper.playAudio(recording("b.m4a")) { completionsOfB++ }
        idle()
        val (a, b) = players

        shadowOf(a).invokeErrorListener(MediaPlayer.MEDIA_ERROR_UNKNOWN, 0)

        assertEquals(State.STARTED, state(b))
        assertTrue(helper.isPlaying.value)
        assertEquals(0, completionsOfB)
    }

    @Test
    fun pausingWhilePreparingDoesNothingInsteadOfCrashing() {
        helper.playAudio(recording("a.m4a", preparationDelayMs = -1))
        helper.pauseAudio()
        helper.resumeAudio()
        assertFalse(helper.isPlaying.value)
    }

    @Test
    fun aDownloadFinishingAfterStopCreatesNoPlayerAndLeavesNoFile() {
        helper.playAudio("cloud:speech/u/r/digest")
        helper.stopAudio()

        pendingDownload!!(true)
        idle()

        assertTrue(players.isEmpty())
        assertFalse(helper.isPlaying.value)
        assertEquals(emptyList<String>(), downloads.list()!!.toList())
    }

    @Test
    fun aDownloadedTrackDeletesItsTempFileWhenStopped() {
        helper.playAudio("cloud:speech/u/r/digest")
        pendingDownload!!(true)
        idle()
        assertTrue(helper.isPlaying.value)
        assertEquals(1, downloads.list()!!.size)

        helper.stopAudio()

        assertEquals(emptyList<String>(), downloads.list()!!.toList())
    }

    @Test
    fun aFailedDownloadLeavesNoFile() {
        helper.playAudio("cloud:speech/u/r/digest")
        pendingDownload!!(false)

        assertTrue(players.isEmpty())
        assertEquals(emptyList<String>(), downloads.list()!!.toList())
    }
}
