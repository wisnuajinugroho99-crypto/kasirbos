package com.example.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.BuildConfig
import com.example.data.local.KasirDatabase
import com.example.data.local.SessionPreferences
import com.example.data.remote.KasirRepository
import com.example.data.remote.PrivateApiClient
import com.example.util.Formatters
import com.example.util.NetworkConnectivityMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed class SyncStatus {
    data object Idle : SyncStatus()
    data object Syncing : SyncStatus()
    data class Synced(val message: String, val timestampLabel: String) : SyncStatus()
    data class OfflinePending(val pendingCount: Int, val failureCount: Int = 0) : SyncStatus()
    data class Error(val message: String, val failureCount: Int = 0) : SyncStatus()
}

/**
 * Coordinates lifecycle-aware synchronization between Room local DB and
 * the private hosting REST API server (mahika.mitraweb.it).
 */
object SyncCoordinator {

    private const val FOREGROUND_DEBOUNCE_MS = 30_000L
    private const val AUTO_RETRY_INTERVAL_MS = 8_000L
    private const val WORK_UNIQUE_NAME = "kasir_ku_cloud_sync"
    private const val PERIODIC_WORK_NAME = "kasir_ku_cloud_periodic_sync"
    private const val KEEPALIVE_WORK_NAME = "kasir_ku_server_keepalive_24h"
    const val NETWORK_WARNING_INTERVAL_MS = 5L * 60L * 1000L
    const val NETWORK_CHECK_INFO_MESSAGE = "Pastikan jaringan internet ada"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncLock = Mutex()
    private var autoRetryJob: Job? = null

    @Volatile
    private var lastForegroundSyncMs: Long = 0L

    @Volatile
    private var hasQueuedFollowUpSync: Boolean = false

    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private val _syncAlertEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val syncAlertEvents: SharedFlow<String> = _syncAlertEvents.asSharedFlow()

    private val _accountPurgedEvents = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val accountPurgedEvents: SharedFlow<String> = _accountPurgedEvents.asSharedFlow()

    private val _unavailableOptionalTables = MutableStateFlow<Set<String>>(emptySet())
    val unavailableOptionalTables: StateFlow<Set<String>> = _unavailableOptionalTables.asStateFlow()

    fun clearUnavailableOptionalTablesCache() {
        _unavailableOptionalTables.value = emptySet()
    }

    internal fun updateUnavailableOptionalTables(tables: Set<String>) {
        _unavailableOptionalTables.value = tables
    }

    fun shouldShowNetworkWarning(
        lastNotifiedMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean = lastNotifiedMs <= 0L || (nowMs - lastNotifiedMs) >= NETWORK_WARNING_INTERVAL_MS

    fun cancelAllCloudWork(context: Context) {
        val appContext = context.applicationContext
        hasQueuedFollowUpSync = false
        autoRetryJob?.cancel()
        autoRetryJob = null
        runCatching {
            val wm = WorkManager.getInstance(appContext)
            wm.cancelUniqueWork(WORK_UNIQUE_NAME)
            wm.cancelUniqueWork(PERIODIC_WORK_NAME)
            wm.cancelUniqueWork(KEEPALIVE_WORK_NAME)
            wm.cancelAllWorkByTag(WORK_UNIQUE_NAME)
            wm.cancelAllWorkByTag(PERIODIC_WORK_NAME)
            wm.cancelAllWorkByTag(KEEPALIVE_WORK_NAME)
        }
        _syncStatus.value = SyncStatus.Idle
    }

    fun onAppForeground(context: Context, force: Boolean = false) {
        val appContext = context.applicationContext
        scope.launch {
            val session = SessionPreferences(appContext).sessionFlow.first()
            if (!session.isCloudDatabase) {
                cancelAllCloudWork(appContext)
                return@launch
            }
            ensurePeriodicBackgroundSync(appContext)
            ensureDailyKeepAlivePing(appContext)
            val now = System.currentTimeMillis()
            if (!force && (now - lastForegroundSyncMs) < FOREGROUND_DEBOUNCE_MS) {
                return@launch
            }
            if (syncLock.isLocked) {
                hasQueuedFollowUpSync = true
                return@launch
            }
            lastForegroundSyncMs = now
            runSyncInternal(appContext)
        }
    }

    fun onNetworkReconnected(context: Context) {
        val appContext = context.applicationContext
        clearUnavailableOptionalTablesCache()
        scope.launch {
            val session = SessionPreferences(appContext).sessionFlow.first()
            if (!session.isCloudDatabase) {
                cancelAllCloudWork(appContext)
                return@launch
            }
            if (syncLock.isLocked) {
                hasQueuedFollowUpSync = true
                return@launch
            }
            runSyncInternal(appContext)
        }
    }

    fun triggerBackgroundSync(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            val session = SessionPreferences(appContext).sessionFlow.first()
            if (!session.isCloudDatabase) {
                cancelAllCloudWork(appContext)
                return@launch
            }
            val isOnline = NetworkConnectivityMonitor.isNetworkAvailable(appContext)
            if (!isOnline) {
                scheduleBackgroundSyncWorker(appContext, replace = false)
                return@launch
            }
            if (syncLock.isLocked) {
                hasQueuedFollowUpSync = true
                return@launch
            }
            runSyncInternal(appContext)
        }
    }

    fun onAppBackground(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            val session = SessionPreferences(appContext).sessionFlow.first()
            if (!session.isCloudDatabase) {
                cancelAllCloudWork(appContext)
                return@launch
            }
            scheduleBackgroundSyncWorker(appContext)
            ensurePeriodicBackgroundSync(appContext)
            if (syncLock.isLocked) {
                hasQueuedFollowUpSync = true
            } else {
                runSyncInternal(appContext)
            }
        }
    }

    fun scheduleBackgroundSyncWorker(context: Context, replace: Boolean = true) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<CloudSyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.LINEAR, 15_000L, TimeUnit.MILLISECONDS)
            .addTag(WORK_UNIQUE_NAME)
            .build()

        runCatching {
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                WORK_UNIQUE_NAME,
                if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                request
            )
        }
    }

    fun ensurePeriodicBackgroundSync(context: Context) {
        val appContext = context.applicationContext
        cancelLegacySyncWork(appContext)

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val periodicRequest = PeriodicWorkRequestBuilder<CloudSyncWorker>(
            15,
            TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.LINEAR, 30_000L, TimeUnit.MILLISECONDS)
            .addTag(PERIODIC_WORK_NAME)
            .build()

        runCatching {
            WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                periodicRequest
            )
        }
    }

    fun ensureDailyKeepAlivePing(context: Context) {
        val appContext = context.applicationContext
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val keepAliveRequest = PeriodicWorkRequestBuilder<ServerKeepAliveWorker>(
            24,
            TimeUnit.HOURS
        )
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
            .addTag(KEEPALIVE_WORK_NAME)
            .build()

        runCatching {
            WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
                KEEPALIVE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                keepAliveRequest
            )
        }
    }

    suspend fun pingServerNow(context: Context): Result<String> {
        val appContext = context.applicationContext
        val sessionPrefs = SessionPreferences(appContext)
        val session = sessionPrefs.sessionFlow.first()
        val nowMs = System.currentTimeMillis()
        val url = PrivateApiClient.normalizeBaseUrl(
            sessionPrefs.getApiBaseUrl()
                .ifBlank { session.apiBaseUrl }
        )
        val clientKey = PrivateApiClient.sanitizeClientKey(sessionPrefs.getApiClientKey())
            .ifBlank { PrivateApiClient.sanitizeClientKey(BuildConfig.API_CLIENT_KEY) }
        if (!url.startsWith("https://")) {
            val errMsg = "URL server hosting belum valid."
            sessionPrefs.recordKeepAlivePing(nowMs, false, errMsg)
            return Result.failure(IllegalStateException(errMsg))
        }
        if (!NetworkConnectivityMonitor.isNetworkAvailable(appContext)) {
            val errMsg = "Tidak ada koneksi internet untuk melakukan ping."
            sessionPrefs.recordKeepAlivePing(nowMs, false, errMsg)
            return Result.failure(IOException(errMsg))
        }
        return runCatching {
            val latencyMs = PrivateApiClient.pingServer(url, clientKey)
            val msg = "Ping server aktif (${Formatters.currentTime()}, ${latencyMs}ms)"
            sessionPrefs.recordKeepAlivePing(nowMs, true, msg)
            ensureDailyKeepAlivePing(appContext)
            msg
        }.onFailure { err ->
            val readable = PrivateApiClient.extractReadableError(err)
            sessionPrefs.recordKeepAlivePing(nowMs, false, "Ping gagal: ${readable.take(120)}")
        }
    }

    private fun cancelLegacySyncWork(appContext: Context) {
        runCatching {
            val wm = WorkManager.getInstance(appContext)
            listOf(
                "kasir_ku_sheets_sync",
                "kasir_ku_sheets_periodic_sync",
                "sheets_sync",
                "sheets_periodic_sync"
            ).forEach { legacyName ->
                wm.cancelUniqueWork(legacyName)
                wm.cancelAllWorkByTag(legacyName)
            }
            wm.cancelAllWorkByTag("com.example.sync.SheetsSyncWorker")
            wm.pruneWork()
        }
    }

    private fun startContinuousRetryLoop(appContext: Context) {
        if (autoRetryJob?.isActive == true) return
        autoRetryJob = scope.launch {
            while (isActive) {
                delay(AUTO_RETRY_INTERVAL_MS)
                val sessionPrefs = SessionPreferences(appContext)
                val session = sessionPrefs.sessionFlow.first()
                if (!session.isCloudDatabase) {
                    break
                }
                if (!NetworkConnectivityMonitor.isNetworkAvailable(appContext)) {
                    continue
                }
                val result = runSyncInternal(appContext)
                if (result.isSuccess) {
                    val dao = KasirDatabase.getInstance(appContext).kasirDao()
                    val repo = KasirRepository(
                        context = appContext,
                        dao = dao,
                        sessionPrefs = sessionPrefs
                    )
                    if (!repo.hasRetryablePendingLocalChanges(_unavailableOptionalTables.value)) {
                        break
                    }
                }
            }
        }
    }

    internal suspend fun recordSyncSuccess(
        appContext: Context,
        sessionPrefs: SessionPreferences,
        syncedChanges: Int
    ) {
        sessionPrefs.resetConsecutiveSyncFailures()
        SyncNotificationHelper.dismissNetworkWarningNotification(appContext)
        val timeLabel = Formatters.currentTime()
        val label = if (syncedChanges > 0) {
            "Tersinkron ($syncedChanges perubahan)"
        } else {
            "Tersinkron $timeLabel"
        }
        _syncStatus.value = SyncStatus.Synced(label, timeLabel)
    }

    internal suspend fun recordSyncFailure(
        appContext: Context,
        sessionPrefs: SessionPreferences,
        pendingCount: Int,
        err: Throwable,
        nowMs: Long = System.currentTimeMillis()
    ): Int {
        val failureCount = sessionPrefs.incrementConsecutiveSyncFailures()
        val lastNotifiedMs = sessionPrefs.getLastSyncWarningNotifiedMs()
        if (shouldShowNetworkWarning(lastNotifiedMs, nowMs)) {
            sessionPrefs.setLastSyncWarningNotifiedMs(nowMs)
        }
        SyncNotificationHelper.dismissNetworkWarningNotification(appContext)
        val isNetworkFailure = err is IOException || err.cause is IOException
        _syncStatus.value = if (isNetworkFailure && pendingCount > 0) {
            SyncStatus.OfflinePending(pendingCount, failureCount)
        } else {
            val readable = PrivateApiClient.extractReadableError(err)
            val displayMessage = if (isNetworkFailure) NETWORK_CHECK_INFO_MESSAGE else readable
            SyncStatus.Error(displayMessage, failureCount)
        }
        return failureCount
    }

    suspend fun runSyncInternal(context: Context, forceFullReconcile: Boolean = false): Result<Int> {
        return syncLock.withLock {
            val appContext = context.applicationContext
            val sessionPrefs = SessionPreferences(appContext)
            val session = sessionPrefs.sessionFlow.first()

            if (!session.isCloudDatabase) {
                cancelAllCloudWork(appContext)
                return@withLock Result.success(0)
            }

            val dao = KasirDatabase.getInstance(appContext).kasirDao()
            val repo = KasirRepository(
                context = appContext,
                dao = dao,
                sessionPrefs = sessionPrefs
            )

            var totalSyncedChanges = 0
            var lastResult: Result<Int> = Result.success(0)
            do {
                hasQueuedFollowUpSync = false
                if (_syncStatus.value != SyncStatus.Syncing) {
                    _syncStatus.value = SyncStatus.Syncing
                }
                val res = repo.syncBidirectionalDetailed(forceFullReconcile = forceFullReconcile)
                lastResult = res.map { it.syncedChanges }
                res.onSuccess { bridgeRes ->
                    totalSyncedChanges += bridgeRes.syncedChanges
                    _unavailableOptionalTables.value = bridgeRes.missingOptionalTables
                }.onFailure { err ->
                    hasQueuedFollowUpSync = false
                    if (PrivateApiClient.isAccountPurgedError(err)) {
                        _accountPurgedEvents.tryEmit(PrivateApiClient.extractReadableError(err))
                        cancelAllCloudWork(appContext)
                        return@onFailure
                    }
                    val pending = repo.pendingSyncCountFlow.first()
                    recordSyncFailure(appContext, sessionPrefs, pending, err)
                    scheduleBackgroundSyncWorker(appContext, replace = false)
                    startContinuousRetryLoop(appContext)
                }
            } while (hasQueuedFollowUpSync && lastResult.isSuccess)

            if (lastResult.isSuccess) {
                val (flushedCoins, _) = runCatching {
                    ResilientCloudSyncLayer.flushPendingCoinEvents(
                        sessionPrefs = sessionPrefs,
                        coinClient = com.example.data.remote.CoinServerClient(
                            deviceIdProvider = { sessionPrefs.getOrCreateCoinDeviceId() },
                            configProvider = { com.example.domain.model.CoinServerConfig() }
                        )
                    )
                }.getOrDefault(0 to null)
                recordSyncSuccess(appContext, sessionPrefs, totalSyncedChanges + flushedCoins)
                if (repo.hasRetryablePendingLocalChanges(_unavailableOptionalTables.value)) {
                    scheduleBackgroundSyncWorker(appContext, replace = false)
                    startContinuousRetryLoop(appContext)
                } else {
                    autoRetryJob?.cancel()
                    runCatching { WorkManager.getInstance(appContext).cancelUniqueWork(WORK_UNIQUE_NAME) }
                }
                Result.success(totalSyncedChanges + flushedCoins)
            } else {
                lastResult
            }
        }
    }
}
