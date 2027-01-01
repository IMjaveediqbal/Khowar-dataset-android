package com.example.audio

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import com.google.firebase.storage.FirebaseStorage
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.UUID
import java.io.IOException

class AudioRecorderHelper(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var currentFilePath: String? = null
    private var startTimeMillis: Long = 0L

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _recordingDurationSeconds = MutableStateFlow(0.0)
    val recordingDurationSeconds: StateFlow<Double> = _recordingDurationSeconds.asStateFlow()

    fun startRecording(): String? {
        stopRecording()
        val audioDir = File(context.filesDir, "speech_corpus").apply { mkdirs() }
        // The random part keeps names unique even for takes started in the same millisecond or
        // after the clock moves back, so a new take can never overwrite an earlier recording.
        val outputFile = File(audioDir, "khowar_audio_${System.currentTimeMillis()}_${UUID.randomUUID()}.m4a")
        currentFilePath = outputFile.absolutePath

        recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }.apply {
            try {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioChannels(1)
                setAudioEncodingBitRate(128000)
                setOutputFile(outputFile.absolutePath)
                prepare()
                start()
                startTimeMillis = SystemClock.elapsedRealtime()
                _isRecording.value = true
            } catch (e: Exception) {
                Log.e("AudioRecorderHelper", "Failed to start recording: ${e.message}")
                release()
                recorder = null
                _isRecording.value = false
                outputFile.delete()
                currentFilePath = null
                return null
            }
        }
        return currentFilePath
    }

    fun stopRecording(): Double {
        if (!_isRecording.value) return 0.0
        val duration = (SystemClock.elapsedRealtime() - startTimeMillis) / 1000.0
        var completed = false
        try { recorder?.stop(); completed = true }
        catch (e: Exception) { currentFilePath?.let { File(it).delete() } }
        finally {
            runCatching { recorder?.release() }
            recorder = null
            _isRecording.value = false
            _recordingDurationSeconds.value = if (completed) duration else 0.0
            // A finished take now belongs to the form (and, once submitted, to the upload
            // queue). Forget it here so cancelRecording() can never delete it.
            currentFilePath = null
        }
        return if (completed) duration else 0.0
    }

    /** Seconds since the current take started, or 0 when not recording. */
    fun elapsedSeconds(): Double =
        if (_isRecording.value) (SystemClock.elapsedRealtime() - startTimeMillis) / 1000.0 else 0.0

    /**
     * Abandons the take in progress and deletes its partial file. A finished take is
     * never touched. Returns true if a take was in progress.
     */
    fun cancelRecording(): Boolean {
        if (!_isRecording.value && recorder == null) return false
        try {
            recorder?.stop()
        } catch (e: Exception) {
            // ignore
        } finally {
            runCatching { recorder?.release() }
            recorder = null
            _isRecording.value = false
            currentFilePath?.let {
                val f = File(it)
                if (f.exists()) f.delete()
            }
            currentFilePath = null
        }
        return true
    }
}

/**
 * Downloads a Storage object to [destination] and reports whether it succeeded.
 * Replaceable so tests can control when a download finishes.
 */
typealias CloudAudioFetcher = (storagePath: String, destination: File, onResult: (Boolean) -> Unit) -> Unit

private val firebaseAudioFetcher: CloudAudioFetcher = { storagePath, destination, onResult ->
    FirebaseStorage.getInstance().reference.child(storagePath).getFile(destination)
        .addOnSuccessListener { onResult(true) }
        .addOnFailureListener { Log.e("AudioPlayerHelper", "Unable to download authorized recording", it); onResult(false) }
}

/**
 * Plays one recording at a time. Every play request gets a generation number; callbacks
 * from a superseded request (a late download, a player prepared after stop, a stale
 * completion or error) are ignored, so they cannot start audio or change the shared
 * state of a newer playback. The active player and any downloaded temp file are
 * released exactly once: on stop, completion, error or replacement.
 *
 * All methods and callbacks run on the main thread.
 */
class AudioPlayerHelper(
    private val newPlayer: () -> MediaPlayer = ::MediaPlayer,
    private val fetchCloud: CloudAudioFetcher = firebaseAudioFetcher,
    private val tempDir: File? = null,
) {
    private var mediaPlayer: MediaPlayer? = null
    private var prepared = false
    private var tempFile: File? = null
    private var generation = 0L

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPosition = MutableStateFlow(0)
    val currentPosition: StateFlow<Int> = _currentPosition.asStateFlow()

    private val _duration = MutableStateFlow(0)
    val duration: StateFlow<Int> = _duration.asStateFlow()

    fun playAudio(filePath: String, onCompletion: () -> Unit = {}) {
        stopAudio()
        val request = generation
        if (filePath.startsWith("cloud:")) {
            val destination = File.createTempFile("khowar-playback-", ".m4a", tempDir)
            fetchCloud(filePath.removePrefix("cloud:"), destination) { ok ->
                if (ok && request == generation) start(destination.absolutePath, destination, request, onCompletion)
                else destination.delete()
            }
            return
        }
        if (!File(filePath).exists()) {
            Log.e("AudioPlayerHelper", "Audio file not found: $filePath")
            return
        }
        start(filePath, null, request, onCompletion)
    }

    private fun start(path: String, temp: File?, request: Long, onCompletion: () -> Unit) {
        val player = newPlayer()
        mediaPlayer = player
        tempFile = temp
        fun isActive() = request == generation && mediaPlayer === player
        try {
            player.setDataSource(path)
            player.setOnPreparedListener {
                if (isActive()) {
                    prepared = true
                    _duration.value = player.duration
                    player.start()
                    _isPlaying.value = true
                }
            }
            player.setOnCompletionListener {
                if (isActive()) {
                    stopAudio()
                    onCompletion()
                }
            }
            player.setOnErrorListener { _, what, extra ->
                Log.e("AudioPlayerHelper", "Playback error $what/$extra")
                if (isActive()) stopAudio() else runCatching { player.release() }
                true
            }
            player.prepareAsync()
        } catch (e: Exception) {
            Log.e("AudioPlayerHelper", "Playback error: ${e.message}")
            if (isActive()) stopAudio()
        }
    }

    fun pauseAudio() {
        val player = mediaPlayer ?: return
        if (prepared && player.isPlaying) {
            player.pause()
            _isPlaying.value = false
        }
    }

    fun resumeAudio() {
        val player = mediaPlayer ?: return
        if (prepared && !player.isPlaying) {
            player.start()
            _isPlaying.value = true
        }
    }

    /** Stops playback, cancels a pending download and releases everything. Safe to call repeatedly. */
    fun stopAudio() {
        generation++
        val player = mediaPlayer
        val temp = tempFile
        mediaPlayer = null
        tempFile = null
        prepared = false
        // release() stops playback in any state, including while prepareAsync() is pending.
        runCatching { player?.release() }
        temp?.delete()
        _isPlaying.value = false
        _currentPosition.value = 0
    }
}
