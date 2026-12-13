package com.example.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.local.SessionPreferences
import kotlinx.coroutines.flow.first
import java.io.IOException

class CloudSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val session = SessionPreferences(applicationContext).sessionFlow.first()
        if (!session.isCloudDatabase) {
            return Result.success()
        }
        val syncResult = SyncCoordinator.runSyncInternal(applicationContext)
        return if (syncResult.isSuccess) {
            Result.success()
        } else {
            val err = syncResult.exceptionOrNull()
            if (err is IOException) Result.retry() else Result.failure()
        }
    }
}
