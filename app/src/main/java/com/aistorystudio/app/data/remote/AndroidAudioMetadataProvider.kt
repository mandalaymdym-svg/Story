package com.aistorystudio.app.data.remote

import com.aistorystudio.app.core.common.StudioAudioStorage
import com.aistorystudio.app.domain.provider.AudioProvider
import java.io.File

class AndroidAudioMetadataProvider : AudioProvider {
    override val providerName: String = "Android Media Metadata Analyzer"

    override suspend fun measureDurationMs(audioFile: File): Long {
        return runCatching {
            StudioAudioStorage.analyzeAudioFile(audioFile).durationMs
        }.getOrDefault(0L)
    }
}
