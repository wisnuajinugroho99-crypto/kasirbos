package com.example

import android.app.Application
import android.content.Context
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.Configuration
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.example.sync.CloudSyncWorker
import com.example.sync.ServerKeepAliveWorker
import com.example.sync.SyncCoordinator
import com.example.sync.SyncNotificationHelper

class KasirApplication : Application(), Configuration.Provider {

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(KasirWorkerFactory())
            .build()

    override fun onCreate() {
        super.onCreate()
        SyncNotificationHelper.ensureChannel(applicationContext)
        SyncCoordinator.ensurePeriodicBackgroundSync(applicationContext)
        SyncCoordinator.ensureDailyKeepAlivePing(applicationContext)

        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    SyncCoordinator.onAppForeground(applicationContext)
                }

                override fun onStop(owner: LifecycleOwner) {
                    SyncCoordinator.onAppBackground(applicationContext)
                }
            }
        )
    }
}

class KasirWorkerFactory : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters
    ): ListenableWorker? {
        return when (workerClassName) {
            CloudSyncWorker::class.java.name -> CloudSyncWorker(appContext, workerParameters)
            ServerKeepAliveWorker::class.java.name -> ServerKeepAliveWorker(appContext, workerParameters)
            else -> if (workerClassName.startsWith("com.example.sync.")) {
                LegacyWorkerRetirementWorker(appContext, workerParameters)
            } else {
                null
            }
        }
    }

    internal class LegacyWorkerRetirementWorker(
        appContext: Context,
        workerParams: WorkerParameters
    ) : CoroutineWorker(appContext, workerParams) {
        override suspend fun doWork(): Result {
            runCatching {
                WorkManager.getInstance(applicationContext).cancelWorkById(id)
            }
            return Result.success()
        }
    }
}
