package com.aistorystudio.app.data.repository

import android.net.Uri
import com.aistorystudio.app.core.database.dao.RenderJobDao
import com.aistorystudio.app.core.database.dao.SceneAudioDao
import com.aistorystudio.app.core.database.dao.SceneDao
import com.aistorystudio.app.core.database.dao.SceneImageDao
import com.aistorystudio.app.core.database.dao.SubtitleSegmentDao
import com.aistorystudio.app.core.database.dao.VideoTimelineDao
import com.aistorystudio.app.core.database.entity.RenderJobEntity
import com.aistorystudio.app.data.local.toDomain
import com.aistorystudio.app.data.local.toEntity
import com.aistorystudio.app.domain.model.MotionPreset
import com.aistorystudio.app.domain.model.RenderJobRecord
import com.aistorystudio.app.domain.model.RenderJobStatus
import com.aistorystudio.app.domain.model.RenderPresetConfig
import com.aistorystudio.app.domain.model.SubtitleSegment
import com.aistorystudio.app.domain.model.TimelineSceneItem
import com.aistorystudio.app.domain.model.TransitionPreset
import com.aistorystudio.app.domain.repository.VideoStudioRepository
import com.aistorystudio.app.domain.video.ExportManager
import com.aistorystudio.app.domain.video.SubtitleEngine
import com.aistorystudio.app.domain.video.TimelineEngine
import com.aistorystudio.app.worker.StudioWorkScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class VideoStudioRepositoryImpl(
    private val sceneDao: SceneDao,
    private val sceneImageDao: SceneImageDao,
    private val sceneAudioDao: SceneAudioDao,
    private val timelineDao: VideoTimelineDao,
    private val subtitleDao: SubtitleSegmentDao,
    private val renderJobDao: RenderJobDao,
    private val workScheduler: StudioWorkScheduler,
    private val exportManager: ExportManager,
    private val timelineEngine: TimelineEngine = TimelineEngine(),
    private val subtitleEngine: SubtitleEngine = SubtitleEngine()
) : VideoStudioRepository {

    override fun observeTimeline(projectId: Long): Flow<List<TimelineSceneItem>> {
        return combine(
            timelineDao.observeByProject(projectId),
            sceneDao.observeByProject(projectId),
            sceneImageDao.observeByProject(projectId),
            sceneAudioDao.observeByProject(projectId)
        ) { timelineEntities, scenes, images, audios ->
            val sceneMap = scenes.associateBy { it.id }
            val bestImgByScene = images.groupBy { it.sceneId }.mapValues { (_, list) ->
                list.firstOrNull { it.isApproved && it.isPrimary }
                    ?: list.firstOrNull { it.isPrimary }
                    ?: list.firstOrNull()
            }
            val bestAudioByScene = audios.groupBy { it.sceneId }.mapValues { (_, list) ->
                list.firstOrNull { it.isApproved && it.isPrimary }
                    ?: list.firstOrNull { it.isPrimary }
                    ?: list.firstOrNull()
            }
            timelineEntities.map { entity ->
                val sc = sceneMap[entity.sceneId]
                val img = bestImgByScene[entity.sceneId]
                val aud = bestAudioByScene[entity.sceneId]
                entity.toDomain(
                    sceneTitle = sc?.title.orEmpty(),
                    imagePath = img?.localPath,
                    audioPath = aud?.localAudioPath,
                    actualAudioDurationMs = aud?.actualDurationMs ?: sc?.actualAudioDurationMs ?: 0L
                )
            }
        }
    }

    override fun observeSubtitles(projectId: Long): Flow<List<SubtitleSegment>> =
        subtitleDao.observeByProject(projectId).map { list -> list.map { it.toDomain() } }

    override fun observeRenderPreset(projectId: Long): Flow<RenderPresetConfig> =
        renderJobDao.observePreset(projectId).map { entity ->
            entity?.toDomain() ?: RenderPresetConfig(projectId = projectId)
        }

    override fun observeRenderJobs(projectId: Long): Flow<List<RenderJobRecord>> =
        renderJobDao.observeByProject(projectId).map { list -> list.map { it.toDomain() } }

    override suspend fun syncAndRecalculateTimeline(projectId: Long): List<TimelineSceneItem> {
        val scenes = sceneDao.getByProject(projectId).map { it.toDomain() }
        val images = sceneImageDao.observeByProject(projectId).first().map { it.toDomain() }
        val audios = sceneAudioDao.observeByProject(projectId).first().map { it.toDomain() }
        val existing = timelineDao.getByProject(projectId).map { it.toDomain() }

        val built = timelineEngine.buildTimeline(
            projectId = projectId,
            scenes = scenes,
            sceneImages = images,
            sceneAudios = audios,
            existingTimeline = existing
        )
        timelineDao.replaceProjectTimeline(projectId, built.map { it.toEntity() })
        return observeTimeline(projectId).first()
    }

    override suspend fun updateTimelineItem(item: TimelineSceneItem) {
        timelineDao.update(item.toEntity())
    }

    override suspend fun applyTransitionToAll(projectId: Long, transition: TransitionPreset) {
        val current = timelineDao.getByProject(projectId)
        if (current.isEmpty()) return
        val updated = current.mapIndexed { idx, entity ->
            entity.copy(
                transitionIn = if (idx == 0 && transition == TransitionPreset.CROSSFADE) TransitionPreset.FADE_IN.name else transition.name,
                transitionOut = transition.name,
                transitionDurationMs = transition.defaultOverlapMs
            )
        }
        timelineDao.replaceProjectTimeline(projectId, updated)
    }

    override suspend fun applyMotionToAll(projectId: Long, motion: MotionPreset) {
        val current = timelineDao.getByProject(projectId)
        if (current.isEmpty()) return
        val updated = current.map { entity ->
            entity.copy(motionType = motion.name)
        }
        timelineDao.replaceProjectTimeline(projectId, updated)
    }

    override suspend fun generateAutoSubtitles(projectId: Long): List<SubtitleSegment> {
        val scenes = sceneDao.getByProject(projectId).map { it.toDomain() }
        val timeline = observeTimeline(projectId).first().ifEmpty {
            syncAndRecalculateTimeline(projectId)
        }
        val preset = renderJobDao.getPreset(projectId)?.toDomain() ?: RenderPresetConfig(projectId = projectId)
        val generated = subtitleEngine.generateSubtitlesForTimeline(
            projectId = projectId,
            scenes = scenes,
            timeline = timeline,
            defaultStyle = preset.subtitleStyle
        )
        subtitleDao.replaceForProject(projectId, generated.map { it.toEntity() })
        return subtitleDao.getByProject(projectId).map { it.toDomain() }
    }

    override suspend fun updateSubtitleSegment(segment: SubtitleSegment) {
        subtitleDao.update(segment.toEntity())
    }

    override suspend fun saveRenderPreset(config: RenderPresetConfig) {
        renderJobDao.upsertPreset(config.toEntity())
    }

    override suspend fun enqueueRenderJob(projectId: Long): Result<Long> {
        val active = renderJobDao.findActiveRenderJob(projectId)
        if (active != null) {
            return Result.failure(IllegalStateException("Video Render လုပ်ငန်းစဉ် လက်ရှိလုပ်ဆောင်နေဆဲ ဖြစ်ပါသည်။"))
        }
        val timeline = observeTimeline(projectId).first().ifEmpty {
            syncAndRecalculateTimeline(projectId)
        }
        if (timeline.isEmpty()) {
            return Result.failure(IllegalStateException("Timeline တွင် ဇာတ်ဝင်ခန်း မရှိသေးသောကြောင့် Render မထုတ်နိုင်ပါ။"))
        }
        val preset = renderJobDao.getPreset(projectId)?.toDomain() ?: RenderPresetConfig(projectId = projectId)
        val jobId = renderJobDao.insert(
            RenderJobEntity(
                projectId = projectId,
                status = RenderJobStatus.WAITING.name,
                resolution = "${preset.exportResolution.width}x${preset.exportResolution.height}",
                frameRate = preset.frameRate,
                durationMs = timeline.maxOf { it.endMs },
                progress = null
            )
        )
        val reqId = workScheduler.enqueueVideoRenderJob(jobId)
        renderJobDao.updateWorkRequestId(jobId, reqId)
        return Result.success(jobId)
    }

    override suspend fun cancelRenderJob(jobId: Long) {
        renderJobDao.getById(jobId)?.let { job ->
            workScheduler.cancelWorkById(job.workRequestId)
            renderJobDao.markCancelled(jobId, System.currentTimeMillis())
        }
    }

    override suspend fun exportMp4ToUserUri(sourcePath: String, destinationUri: Uri): Result<Unit> =
        exportManager.copyToUserUri(sourcePath, destinationUri)

    override suspend fun recoverInterruptedRenderJobs() {
        renderJobDao.resetInterruptedRenderJobsToWaiting()
    }
}
