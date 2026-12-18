package com.example.presentation

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.StoryProjectRepository
import com.example.domain.ProjectStatus
import com.example.domain.StoryProject
import com.example.utils.ProjectMediaStorage
import com.example.utils.SecuritySanitizer
import com.example.video.StoryVideoRenderer
import com.example.video.VideoRenderResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

data class VideoExportUiState(
    val includeSubtitles: Boolean = true,
    val isRendering: Boolean = false,
    val progressFraction: Float = 0f,
    val statusMessageMy: String = "",
    val renderedFilePath: String? = null,
    val renderedDurationMs: Long = 0L,
    val renderedSizeBytes: Long = 0L,
    val errorMessageMy: String? = null,
    val infoMessageMy: String? = null
)

class VideoExportViewModel(
    private val projectId: Long,
    private val appContext: Context,
    private val projectRepository: StoryProjectRepository,
    private val videoRenderer: StoryVideoRenderer
) : ViewModel() {

    val project: StateFlow<StoryProject?> = projectRepository.observeProjectById(projectId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    private val _uiState = MutableStateFlow(VideoExportUiState())
    val uiState: StateFlow<VideoExportUiState> = _uiState.asStateFlow()

    private var renderJob: Job? = null

    init {
        refreshExistingVideo()
    }

    fun refreshExistingVideo() {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = ProjectMediaStorage.findExistingExportVideo(appContext, projectId)
            if (existing != null) {
                val measuredDuration = ProjectMediaStorage.measureVideoDurationMs(existing)
                _uiState.update {
                    it.copy(
                        renderedFilePath = existing.absolutePath,
                        renderedDurationMs = measuredDuration,
                        renderedSizeBytes = existing.length()
                    )
                }
            }
        }
    }

    fun setIncludeSubtitles(enabled: Boolean) {
        if (_uiState.value.isRendering) return
        _uiState.update { it.copy(includeSubtitles = enabled) }
    }

    fun startVideoRender() {
        val currentProject = project.value ?: return
        if (_uiState.value.isRendering) return

        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRendering = true,
                    progressFraction = 0.03f,
                    statusMessageMy = "ဗီဒီယို Render စတင်နေပါသည်...",
                    errorMessageMy = null,
                    infoMessageMy = null
                )
            }

            try {
                when (
                    val result = videoRenderer.renderProjectVideo(
                        project = currentProject,
                        includeSubtitles = _uiState.value.includeSubtitles,
                        onProgress = { progress ->
                            _uiState.update {
                                it.copy(
                                    progressFraction = progress.fraction,
                                    statusMessageMy = progress.messageMy
                                )
                            }
                        }
                    )
                ) {
                    is VideoRenderResult.Success -> {
                        projectRepository.updateProjectStatusById(projectId, ProjectStatus.READY_FOR_VIDEO)
                        _uiState.update {
                            it.copy(
                                isRendering = false,
                                progressFraction = 1f,
                                statusMessageMy = "MP4 ဗီဒီယို ထုတ်လုပ်ပြီးစီးပါပြီ။",
                                renderedFilePath = result.outputFile.absolutePath,
                                renderedDurationMs = result.durationMs,
                                renderedSizeBytes = result.fileSizeBytes,
                                infoMessageMy = "9:16 MP4 ဗီဒီယို (${ProjectMediaStorage.formatFileSize(result.fileSizeBytes)}) ကို အောင်မြင်စွာ ထုတ်လုပ်ပြီးပါပြီ။"
                            )
                        }
                    }

                    is VideoRenderResult.Failure -> {
                        _uiState.update {
                            it.copy(
                                isRendering = false,
                                progressFraction = 0f,
                                statusMessageMy = "",
                                errorMessageMy = result.messageMy
                            )
                        }
                    }
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        isRendering = false,
                        progressFraction = 0f,
                        statusMessageMy = "",
                        infoMessageMy = "ဗီဒီယို ထုတ်လုပ်မှုကို ရပ်တန့်လိုက်ပါသည်။"
                    )
                }
            } catch (e: Exception) {
                val safeMsg = SecuritySanitizer.sanitizeErrorMessage(e.localizedMessage)
                    .ifBlank { "Unknown" }
                _uiState.update {
                    it.copy(
                        isRendering = false,
                        progressFraction = 0f,
                        statusMessageMy = "",
                        errorMessageMy = "ဗီဒီယို Render မအောင်မြင်ပါ ($safeMsg)။"
                    )
                }
            }
        }
    }

    fun cancelVideoRender() {
        renderJob?.cancel()
        renderJob = null
    }

    fun exportVideoToUri(destinationUri: Uri) {
        val path = _uiState.value.renderedFilePath ?: return
        val sourceFile = File(path)
        if (!sourceFile.exists() || sourceFile.length() <= 0L) {
            _uiState.update {
                it.copy(errorMessageMy = "သိမ်းဆည်းရန် ဗီဒီယိုဖိုင် မတွေ့ရှိပါ။ ထပ်မံ Render ထုတ်ပေးပါ။")
            }
            return
        }

        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val outputStream = appContext.contentResolver.openOutputStream(destinationUri)
                        ?: throw IllegalStateException("ဖိုင်သိမ်းဆည်းခွင့် မရရှိပါ။")
                    outputStream.use { out ->
                        FileInputStream(sourceFile).use { input ->
                            input.copyTo(out)
                        }
                        out.flush()
                    }
                }
                _uiState.update {
                    it.copy(
                        errorMessageMy = null,
                        infoMessageMy = "MP4 ဗီဒီယိုကို သင့်ဖုန်း Storage ထဲသို့ အောင်မြင်စွာ သိမ်းဆည်းပြီးပါပြီ။"
                    )
                }
            } catch (e: Exception) {
                val safeMsg = SecuritySanitizer.sanitizeErrorMessage(e.localizedMessage)
                    .ifBlank { "Unknown" }
                _uiState.update {
                    it.copy(errorMessageMy = "ဗီဒီယို သိမ်းဆည်းရာတွင် အမှားဖြစ်ပွားပါသည် ($safeMsg)။")
                }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessageMy = null, infoMessageMy = null) }
    }

    class Factory(
        private val projectId: Long,
        private val appContext: Context,
        private val projectRepository: StoryProjectRepository,
        private val videoRenderer: StoryVideoRenderer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VideoExportViewModel(
                projectId = projectId,
                appContext = appContext,
                projectRepository = projectRepository,
                videoRenderer = videoRenderer
            ) as T
        }
    }
}
