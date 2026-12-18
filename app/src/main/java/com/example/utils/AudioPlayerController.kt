package com.example.utils

import android.media.MediaPlayer
import android.media.PlaybackParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class AudioPlaybackState(
    val activeSceneId: Long? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val errorMessage: String? = null
)

class AudioPlayerController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var currentFilePath: String? = null
    private var progressJob: Job? = null

    private val _playbackState = MutableStateFlow(AudioPlaybackState())
    val playbackState: StateFlow<AudioPlaybackState> = _playbackState.asStateFlow()

    fun play(sceneId: Long, filePath: String, playbackSpeed: Float = 1.0f) {
        val file = File(filePath)
        if (!file.exists() || file.length() <= 0L) {
            _playbackState.update {
                it.copy(
                    activeSceneId = sceneId,
                    isPlaying = false,
                    errorMessage = "အသံဖိုင် မတွေ့ရှိပါ။ ကျေးဇူးပြု၍ အသစ်ပြန်ထုတ်ပေးပါ။"
                )
            }
            return
        }

        val current = _playbackState.value
        if (current.activeSceneId == sceneId && currentFilePath == filePath && mediaPlayer != null) {
            resume(playbackSpeed)
            return
        }

        stopInternal()

        try {
            val player = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                applySpeed(this, playbackSpeed)
                setOnCompletionListener {
                    progressJob?.cancel()
                    _playbackState.update {
                        it.copy(
                            isPlaying = false,
                            positionMs = it.durationMs
                        )
                    }
                }
                setOnErrorListener { _, _, _ ->
                    stopInternal()
                    _playbackState.update {
                        it.copy(errorMessage = "အသံဖိုင် ဖွင့်ရာတွင် အမှားဖြစ်ပွားပါသည်။")
                    }
                    true
                }
                start()
            }

            mediaPlayer = player
            currentFilePath = filePath
            _playbackState.value = AudioPlaybackState(
                activeSceneId = sceneId,
                isPlaying = true,
                positionMs = 0L,
                durationMs = player.duration.toLong().coerceAtLeast(0L),
                playbackSpeed = playbackSpeed,
                errorMessage = null
            )
            startProgressTicker()
        } catch (e: Exception) {
            stopInternal()
            _playbackState.update {
                it.copy(
                    activeSceneId = sceneId,
                    isPlaying = false,
                    errorMessage = "အသံဖိုင် ဖွင့်၍မရပါ (${e.localizedMessage ?: "Unknown"})။"
                )
            }
        }
    }

    fun pause() {
        val player = mediaPlayer ?: return
        if (player.isPlaying) {
            player.pause()
            progressJob?.cancel()
            _playbackState.update {
                it.copy(
                    isPlaying = false,
                    positionMs = player.currentPosition.toLong().coerceAtLeast(0L)
                )
            }
        }
    }

    fun resume(playbackSpeed: Float = _playbackState.value.playbackSpeed) {
        val player = mediaPlayer ?: return
        try {
            applySpeed(player, playbackSpeed)
            if (!player.isPlaying) {
                player.start()
            }
            _playbackState.update {
                it.copy(
                    isPlaying = true,
                    playbackSpeed = playbackSpeed,
                    errorMessage = null
                )
            }
            startProgressTicker()
        } catch (e: Exception) {
            _playbackState.update {
                it.copy(errorMessage = "အသံပြန်ဖွင့်ရာတွင် အမှားဖြစ်ပွားပါသည်။")
            }
        }
    }

    fun replay(sceneId: Long, filePath: String, playbackSpeed: Float = _playbackState.value.playbackSpeed) {
        val current = _playbackState.value
        val player = mediaPlayer
        if (current.activeSceneId == sceneId && currentFilePath == filePath && player != null) {
            try {
                player.seekTo(0)
                applySpeed(player, playbackSpeed)
                player.start()
                _playbackState.update {
                    it.copy(
                        isPlaying = true,
                        positionMs = 0L,
                        playbackSpeed = playbackSpeed,
                        errorMessage = null
                    )
                }
                startProgressTicker()
                return
            } catch (_: Exception) {
                // Fall back to fresh play
            }
        }
        stopInternal()
        play(sceneId = sceneId, filePath = filePath, playbackSpeed = playbackSpeed)
    }

    fun updateSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.75f, 1.5f)
        _playbackState.update { it.copy(playbackSpeed = clamped) }
        val player = mediaPlayer ?: return
        if (_playbackState.value.isPlaying) {
            applySpeed(player, clamped)
        }
    }

    fun clearError() {
        _playbackState.update { it.copy(errorMessage = null) }
    }

    fun stop() {
        stopInternal()
        _playbackState.value = AudioPlaybackState(playbackSpeed = _playbackState.value.playbackSpeed)
    }

    fun release() {
        stopInternal()
        scope.cancel()
    }

    private fun applySpeed(player: MediaPlayer, speed: Float) {
        val clamped = speed.coerceIn(0.75f, 1.5f)
        runCatching {
            val params = PlaybackParams().setSpeed(clamped)
            player.playbackParams = params
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val player = mediaPlayer
                if (player != null && player.isPlaying) {
                    _playbackState.update {
                        it.copy(
                            positionMs = player.currentPosition.toLong().coerceAtLeast(0L),
                            durationMs = player.duration.toLong().coerceAtLeast(it.durationMs)
                        )
                    }
                }
                delay(120)
            }
        }
    }

    private fun stopInternal() {
        progressJob?.cancel()
        progressJob = null
        mediaPlayer?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
            }
            runCatching { player.reset() }
            runCatching { player.release() }
        }
        mediaPlayer = null
        currentFilePath = null
    }
}
