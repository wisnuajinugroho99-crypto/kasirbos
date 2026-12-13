package com.example.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class ServerKeepAliveWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val res = SyncCoordinator.pingServerNow(applicationContext)
        return if (res.isSuccess) Result.success() else Result.retry()
    }
}
