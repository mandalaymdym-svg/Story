package com.aistorystudio.app.feature.videoeditor

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aistorystudio.app.domain.model.ColorEffectPreset
import com.aistorystudio.app.domain.model.ExportResolution
import com.aistorystudio.app.domain.model.MotionPreset
import com.aistorystudio.app.domain.model.RenderJobRecord
import com.aistorystudio.app.domain.model.RenderPresetConfig
import com.aistorystudio.app.domain.model.SubtitleSegment
import com.aistorystudio.app.domain.model.TimelineSceneItem
import com.aistorystudio.app.domain.model.TransitionPreset
import com.aistorystudio.app.domain.repository.VideoStudioRepository
import com.aistorystudio.app.domain.video.ExportManager
import com.aistorystudio.app.domain.video.FFmpegCommandBuilder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class VideoEditorUiState(
    val projectId: Long = -1L,
    val timeline: List<TimelineSceneItem> = emptyList(),
    val subtitles: List<SubtitleSegment> = emptyList(),
    val renderPreset: RenderPresetConfig = RenderPresetConfig(projectId = -1L),
    val renderJobs: List<RenderJobRecord> = emptyList(),
    val ffmpegCommandPreview: String = "",
    val isDeviceFfmpegAvailable: Boolean = false,
    val messageMy: String? = null,
    val errorMy: String? = null
) {
    val totalDurationMs: Long
        get() = timeline.maxOfOrNull { it.endMs } ?: 0L
}

class VideoEditorViewModel(
    private val videoStudioRepository: VideoStudioRepository,
    private val exportManager: ExportManager,
    private val ffmpegCommandBuilder: FFmpegCommandBuilder
) : ViewModel() {

    private val activeProjectId = MutableStateFlow(-1L)
    private val messageFlow = MutableStateFlow<String?>(null)
    private val errorFlow = MutableStateFlow<String?>(null)
    private val ffmpegAvailable = ffmpegCommandBuilder.isDeviceFfmpegBinaryAvailable()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<VideoEditorUiState> = activeProjectId
        .flatMapLatest { pid ->
            if (pid <= 0L) flowOf(VideoEditorUiState())
            else combine(
                videoStudioRepository.observeTimeline(pid),
                videoStudioRepository.observeSubtitles(pid),
                videoStudioRepository.observeRenderPreset(pid),
                videoStudioRepository.observeRenderJobs(pid),
                combine(messageFlow, errorFlow) { m, e -> m to e }
            ) { timeline, subs, preset, jobs, (msg, err) ->
                val cmdPreview = if (timeline.isNotEmpty()) {
                    ffmpegCommandBuilder.buildPreviewCommand(timeline, preset, "story_export.mp4")
                } else ""
                VideoEditorUiState(
                    projectId = pid,
                    timeline = timeline,
                    subtitles = subs,
                    renderPreset = preset,
                    renderJobs = jobs,
                    ffmpegCommandPreview = cmdPreview,
                    isDeviceFfmpegAvailable = ffmpegAvailable,
                    messageMy = msg,
                    errorMy = err
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VideoEditorUiState())

    fun loadProject(projectId: Long) {
        activeProjectId.value = projectId
        viewModelScope.launch {
            videoStudioRepository.syncAndRecalculateTimeline(projectId)
        }
    }

    fun syncTimeline() {
        val pid = activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            videoStudioRepository.syncAndRecalculateTimeline(pid)
            messageFlow.value = "Timeline ကို နောက်ဆုံးအတည်ပြုထားသော ပုံ/အသံများဖြင့် ပြန်ချိန်ပြီးပါပြီ။"
        }
    }

    fun updateTimelineItem(item: TimelineSceneItem) {
        viewModelScope.launch { videoStudioRepository.updateTimelineItem(item) }
    }

    fun applyMotionToAll(preset: MotionPreset) {
        val pid = activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            videoStudioRepository.applyMotionToAll(pid, preset)
            messageFlow.value = "အခန်းအားလုံးသို့ ${preset.displayNameMy} သတ်မှတ်ပြီးပါပြီ။"
        }
    }

    fun applyTransitionToAll(preset: TransitionPreset) {
        val pid = activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            videoStudioRepository.applyTransitionToAll(pid, preset)
            messageFlow.value = "အခန်းအားလုံးသို့ ${preset.displayNameMy} သတ်မှတ်ပြီးပါပြီ။"
        }
    }

    fun generateSubtitles() {
        val pid = activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            val list = videoStudioRepository.generateAutoSubtitles(pid)
            messageFlow.value = "မြန်မာ Unicode Subtitle အပိုင်း ${list.size} ခု ထုတ်ပေးပြီးပါပြီ။"
        }
    }

    fun updateSubtitleText(segment: SubtitleSegment, newText: String) {
        viewModelScope.launch {
            videoStudioRepository.updateSubtitleSegment(segment.copy(text = newText))
        }
    }

    fun selectColorPreset(colorPreset: ColorEffectPreset) {
        val current = uiState.value.renderPreset
        savePreset(
            current.copy(
                colorPreset = colorPreset,
                brightnessOffset = colorPreset.brightness,
                contrastFactor = colorPreset.contrast,
                saturationFactor = colorPreset.saturation,
                warmthOffset = colorPreset.warmth,
                vignetteStrength = colorPreset.vignette
            )
        )
    }

    fun selectResolution(resolution: ExportResolution) {
        savePreset(uiState.value.renderPreset.copy(exportResolution = resolution))
    }

    fun savePreset(config: RenderPresetConfig) {
        viewModelScope.launch { videoStudioRepository.saveRenderPreset(config) }
    }

    fun startRender() {
        val pid = activeProjectId.value
        if (pid <= 0L) return
        viewModelScope.launch {
            errorFlow.value = null
            videoStudioRepository.enqueueRenderJob(pid)
                .onSuccess { messageFlow.value = "MP4 Rendering Job စတင်နေပါပြီ။" }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun cancelRender(jobId: Long) {
        viewModelScope.launch { videoStudioRepository.cancelRenderJob(jobId) }
    }

    fun saveExportToUri(sourcePath: String, destinationUri: Uri) {
        viewModelScope.launch {
            videoStudioRepository.exportMp4ToUserUri(sourcePath, destinationUri)
                .onSuccess { messageFlow.value = "MP4 ဗီဒီယိုကို ရွေးချယ်ထားသည့် နေရာသို့ သိမ်းဆည်းပြီးပါပြီ။" }
                .onFailure { errorFlow.value = it.message }
        }
    }

    fun buildShareIntent(sourcePath: String, title: String): Intent? =
        exportManager.createShareIntent(sourcePath, title)

    fun dismissMessages() {
        messageFlow.value = null
        errorFlow.value = null
    }
}
