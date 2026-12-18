package com.aistorystudio.app

import android.app.Application
import androidx.work.Configuration
import com.aistorystudio.app.di.allStudioModules
import com.aistorystudio.app.domain.repository.AudioStudioRepository
import com.aistorystudio.app.domain.repository.ImageStudioRepository
import com.aistorystudio.app.domain.repository.VideoStudioRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.factory.KoinWorkerFactory
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin

class AIStoryStudioApp : Application(), Configuration.Provider {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.INFO)
            .setWorkerFactory(KoinWorkerFactory())
            .build()

    override fun onCreate() {
        super.onCreate()
        if (GlobalContext.getOrNull() == null) {
            startKoin {
                androidContext(this@AIStoryStudioApp)
                modules(allStudioModules)
            }
        }

        // Recover any background jobs interrupted by process death or device restart
        appScope.launch {
            runCatching { get<ImageStudioRepository>().recoverInterruptedJobsOnStartup() }
            runCatching { get<AudioStudioRepository>().recoverInterruptedAudioJobs() }
            runCatching { get<VideoStudioRepository>().recoverInterruptedRenderJobs() }
        }
    }
}
