package com.aistorystudio.app.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

data class AudioPlaybackState(
    val activePath: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessageMy: String? = null
)

/**
 * Lifecycle-safe reusable audio player with AudioFocus handling,
 * play/pause/resume/replay/seek, and accurate progress polling.
 */
class StudioAudioPlayer(context: Context) {

    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var focusRequest: AudioFocusRequest? = null

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pause()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> mediaPlayer?.setVolume(0.25f, 0.25f)
            AudioManager.AUDIOFOCUS_GAIN -> mediaPlayer?.setVolume(1.0f, 1.0f)
        }
    }

    fun playOrToggle(path: String, volume: Float = 1.0f) {
        val current = _state.value
        if (current.activePath == path && mediaPlayer != null) {
            if (current.isPlaying) pause() else resume()
            return
        }
        play(path, volume)
    }

    fun play(path: String, volume: Float = 1.0f) {
        val file = File(path)
        if (!file.exists() || file.length() <= 0L) {
            _state.value = AudioPlaybackState(
                activePath = path,
                errorMessageMy = "အသံဖိုင် မတွေ့ရှိပါ သို့မဟုတ် ပျက်စီးနေပါသည်။"
            )
            return
        }
        releasePlayerOnly()
        requestFocus()

        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setVolume(volume.coerceIn(0f, 1.5f), volume.coerceIn(0f, 1.5f))
                prepare()
                setOnCompletionListener {
                    stopProgressPolling()
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        positionMs = _state.value.durationMs
                    )
                }
                setOnErrorListener { _, _, _ ->
                    stopProgressPolling()
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        errorMessageMy = "အသံဖိုင် ဖွင့်၍မရပါ။"
                    )
                    true
                }
                start()
            }
            mediaPlayer = mp
            _state.value = AudioPlaybackState(
                activePath = path,
                isPlaying = true,
                positionMs = 0L,
                durationMs = mp.duration.toLong().coerceAtLeast(0L),
                errorMessageMy = null
            )
            startProgressPolling()
        }.onFailure { err ->
            _state.value = AudioPlaybackState(
                activePath = path,
                errorMessageMy = "အသံဖွင့်ရာတွင် အမှားဖြစ်ပွားပါသည် — ${err.localizedMessage ?: "Unknown"}"
            )
        }
    }

    fun pause() {
        runCatching {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
                stopProgressPolling()
                _state.value = _state.value.copy(
                    isPlaying = false,
                    positionMs = mediaPlayer?.currentPosition?.toLong() ?: _state.value.positionMs
                )
            }
        }
    }

    fun resume() {
        runCatching {
            mediaPlayer?.let { mp ->
                requestFocus()
                mp.start()
                _state.value = _state.value.copy(isPlaying = true, errorMessageMy = null)
                startProgressPolling()
            }
        }
    }

    fun replay() {
        val path = _state.value.activePath ?: return
        play(path)
    }

    fun seekTo(positionMs: Long) {
        runCatching {
            mediaPlayer?.let { mp ->
                val clamped = positionMs.coerceIn(0L, mp.duration.toLong().coerceAtLeast(0L))
                mp.seekTo(clamped.toInt())
                _state.value = _state.value.copy(positionMs = clamped)
            }
        }
    }

    fun stop() {
        releasePlayerOnly()
        abandonFocus()
        _state.value = AudioPlaybackState()
    }

    fun release() {
        stop()
    }

    private fun startProgressPolling() {
        stopProgressPolling()
        progressJob = scope.launch {
            while (true) {
                val mp = mediaPlayer ?: break
                if (!mp.isPlaying) break
                _state.value = _state.value.copy(
                    positionMs = mp.currentPosition.toLong().coerceAtLeast(0L),
                    durationMs = mp.duration.toLong().coerceAtLeast(0L)
                )
                delay(120L)
            }
        }
    }

    private fun stopProgressPolling() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun releasePlayerOnly() {
        stopProgressPolling()
        runCatching {
            mediaPlayer?.stop()
        }
        runCatching {
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    private fun requestFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setOnAudioFocusChangeListener(focusChangeListener)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .build().also { focusRequest = it }
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(focusChangeListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        }
    }

    private fun abandonFocus() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { am.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(focusChangeListener)
        }
    }
}
