package com.aistorystudio.app.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.UUID

class StudioWorkScheduler(private val context: Context) {

    private val workManager: WorkManager
        get() = WorkManager.getInstance(context)

    fun enqueueImageJob(jobId: Long, requiresNetwork: Boolean): String {
        val uniqueName = "studio_image_job_$jobId"
        val constraints = Constraints.Builder().apply {
            if (requiresNetwork) setRequiredNetworkType(NetworkType.CONNECTED)
        }.build()
        val req = OneTimeWorkRequestBuilder<ImageGenerationWorker>()
            .setConstraints(constraints)
            .setInputData(
                Data.Builder().putLong(KEY_JOB_ID, jobId).build()
            )
            .addTag(TAG_IMAGE_JOBS)
            .build()
        workManager.enqueueUniqueWork(uniqueName, ExistingWorkPolicy.KEEP, req)
        return req.id.toString()
    }

    fun enqueueTtsJob(jobId: Long): String {
        val uniqueName = "studio_tts_job_$jobId"
        val req = OneTimeWorkRequestBuilder<TtsGenerationWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setInputData(
                Data.Builder().putLong(KEY_JOB_ID, jobId).build()
            )
            .addTag(TAG_TTS_JOBS)
            .build()
        workManager.enqueueUniqueWork(uniqueName, ExistingWorkPolicy.KEEP, req)
        return req.id.toString()
    }

    fun enqueueVideoRenderJob(jobId: Long): String {
        val uniqueName = "studio_render_job_$jobId"
        val req = OneTimeWorkRequestBuilder<VideoRenderWorker>()
            .setInputData(
                Data.Builder().putLong(KEY_JOB_ID, jobId).build()
            )
            .addTag(TAG_RENDER_JOBS)
            .build()
        workManager.enqueueUniqueWork(uniqueName, ExistingWorkPolicy.KEEP, req)
        return req.id.toString()
    }

    fun cancelWorkById(workRequestId: String) {
        if (workRequestId.isBlank()) return
        runCatching {
            workManager.cancelWorkById(UUID.fromString(workRequestId))
        }
    }

    companion object {
        const val KEY_JOB_ID = "studio_job_id"
        const val TAG_IMAGE_JOBS = "studio_image_jobs"
        const val TAG_TTS_JOBS = "studio_tts_jobs"
        const val TAG_RENDER_JOBS = "studio_render_jobs"
    }
}
