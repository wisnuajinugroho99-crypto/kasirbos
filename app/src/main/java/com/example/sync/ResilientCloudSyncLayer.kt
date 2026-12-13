package com.example.sync

import com.example.data.local.SessionPreferences
import com.example.data.remote.CoinServerClient
import com.example.domain.model.CoinCacheCodec
import com.example.domain.model.CoinClientStatus
import com.example.domain.model.CoinErrorType
import com.example.domain.model.CoinPackage
import com.example.domain.model.CoinServerException
import com.example.domain.model.PendingCoinTransactionEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class ResilientLayerState(
    val pendingOfflineCoinEvents: Int = 0,
    val lastRecoveryMessage: String = "",
    val lastRecoveryTimestampMs: Long = 0L,
    val isOfflineFallbackActive: Boolean = false
)

data class CoinPackagesSyncResult(
    val packages: List<CoinPackage>,
    val lastSyncMs: Long,
    val refreshedFromServer: Boolean,
    val errorMessage: String? = null
)

/**
 * Special Resilient Sync Layer:
 * 1) Keeps POS checkout uninterrupted during Server Hosting / Coin Server outages
 *    by queuing failed network operations safely in persistent storage.
 * 2) Automatically flushes queued operations idempotently once connection returns.
 * 3) Handles once-daily (24h) auto price synchronization for coin packages from Supabase.
 */
object ResilientCloudSyncLayer {

    private val coinQueueMutex = Mutex()
    private val _state = MutableStateFlow(ResilientLayerState())
    val state: StateFlow<ResilientLayerState> = _state.asStateFlow()

    fun isTransientOutage(errorType: CoinErrorType): Boolean {
        return errorType == CoinErrorType.OFFLINE_OR_TIMEOUT || errorType == CoinErrorType.SERVER_ERROR
    }

    fun isPackageSyncStale(
        lastSyncMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        intervalMs: Long = CoinCacheCodec.PACKAGE_SYNC_INTERVAL_MS
    ): Boolean {
        return lastSyncMs <= 0L || (nowMs - lastSyncMs) >= intervalMs
    }

    suspend fun loadCachedPackages(sessionPrefs: SessionPreferences): Pair<List<CoinPackage>, Long> {
        val (lastSyncMs, rawJson) = sessionPrefs.getCoinPackagesCache()
        val decoded = CoinCacheCodec.decodePackages(rawJson)
        return decoded to lastSyncMs
    }

    suspend fun syncCoinPackagesIfStale(
        sessionPrefs: SessionPreferences,
        coinClient: CoinServerClient,
        force: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): CoinPackagesSyncResult {
        val (lastSyncMs, rawJson) = sessionPrefs.getCoinPackagesCache()
        val cached = CoinCacheCodec.decodePackages(rawJson)
        if (!force && cached.isNotEmpty() && !isPackageSyncStale(lastSyncMs, nowMs)) {
            return CoinPackagesSyncResult(
                packages = cached,
                lastSyncMs = lastSyncMs,
                refreshedFromServer = false
            )
        }

        val remoteResult = coinClient.getPackages()
        return remoteResult.fold(
            onSuccess = { remote ->
                if (remote.isNotEmpty()) {
                    val encoded = CoinCacheCodec.encodePackages(remote)
                    sessionPrefs.saveCoinPackagesCache(nowMs, encoded)
                } else {
                    sessionPrefs.saveCoinPackagesCache(nowMs, "")
                }
                CoinPackagesSyncResult(
                    packages = remote,
                    lastSyncMs = nowMs,
                    refreshedFromServer = true,
                    errorMessage = null
                )
            },
            onFailure = { err ->
                CoinPackagesSyncResult(
                    packages = cached,
                    lastSyncMs = lastSyncMs,
                    refreshedFromServer = false,
                    errorMessage = err.message?.takeIf { it.isNotBlank() }
                        ?: "Gagal memuat daftar paket koin dari Supabase."
                )
            }
        )
    }

    suspend fun enqueueOfflineCoinEvent(
        sessionPrefs: SessionPreferences,
        phone08: String,
        refCode: String,
        actionType: String = "TRANSAKSI"
    ): Int = coinQueueMutex.withLock {
        val existing = CoinCacheCodec.decodePendingEvents(sessionPrefs.getPendingCoinEventsJson())
        if (existing.any { it.refCode == refCode }) {
            _state.value = _state.value.copy(
                pendingOfflineCoinEvents = existing.size,
                isOfflineFallbackActive = true,
                lastRecoveryMessage = "Transaksi disimpan lokal. Akan disinkronkan otomatis saat online."
            )
            return@withLock existing.size
        }
        val updated = existing + PendingCoinTransactionEvent(
            refCode = refCode,
            phone08 = phone08,
            actionType = actionType,
            createdAtMs = System.currentTimeMillis()
        )
        sessionPrefs.savePendingCoinEventsJson(CoinCacheCodec.encodePendingEvents(updated))
        _state.value = _state.value.copy(
            pendingOfflineCoinEvents = updated.size,
            isOfflineFallbackActive = true,
            lastRecoveryMessage = "Transaksi disimpan lokal (${updated.size} antrean). Sinkron otomatis saat koneksi pulih."
        )
        updated.size
    }

    suspend fun flushPendingCoinEvents(
        sessionPrefs: SessionPreferences,
        coinClient: CoinServerClient
    ): Pair<Int, CoinClientStatus?> = coinQueueMutex.withLock {
        val events = CoinCacheCodec.decodePendingEvents(sessionPrefs.getPendingCoinEventsJson())
        if (events.isEmpty()) {
            _state.value = _state.value.copy(
                pendingOfflineCoinEvents = 0,
                isOfflineFallbackActive = false
            )
            return@withLock 0 to null
        }

        val remaining = mutableListOf<PendingCoinTransactionEvent>()
        var syncedCount = 0
        var latestClient: CoinClientStatus? = null
        var deviceLockedHit = false

        for (idx in events.indices) {
            val ev = events[idx]
            val result = when (ev.actionType.trim().uppercase()) {
                "EKSPOR", "EXPORT" -> coinClient.consumeExport(ev.phone08, ev.refCode)
                com.example.domain.model.CoinRuleHelper.ACTION_ADD_KARYAWAN -> coinClient.consumeAddEmployee(ev.phone08, ev.refCode)
                com.example.domain.model.CoinRuleHelper.ACTION_REGISTER_CLOUD -> coinClient.consumeRegisterCloud(ev.phone08, ev.refCode)
                else -> coinClient.consumeTransaction(ev.phone08, ev.refCode)
            }
            if (result.isSuccess) {
                syncedCount++
                result.getOrNull()?.client?.let { latestClient = it }
            } else {
                val coinErr = result.exceptionOrNull() as? CoinServerException
                if (coinErr?.errorType == CoinErrorType.DEVICE_LOCKED) {
                    deviceLockedHit = true
                    remaining.addAll(events.subList(idx, events.size))
                    break
                } else if (coinErr == null || isTransientOutage(coinErr.errorType)) {
                    remaining.addAll(events.subList(idx, events.size))
                    break
                } else {
                    sessionPrefs.appendOfflineCoinFailure(
                        com.example.domain.model.OfflineCoinFailureRecord(
                            id = "FAIL-${ev.refCode}-${System.currentTimeMillis()}",
                            refCode = ev.refCode,
                            actionType = ev.actionType,
                            phone08 = ev.phone08,
                            errorMessage = coinErr.message.ifBlank { "Event koin offline ditolak oleh server." },
                            failedAtMs = System.currentTimeMillis()
                        )
                    )
                    continue
                }
            }
        }

        val encodedRemaining = if (remaining.isEmpty()) "" else CoinCacheCodec.encodePendingEvents(remaining)
        sessionPrefs.savePendingCoinEventsJson(encodedRemaining)
        val nowMs = System.currentTimeMillis()
        _state.value = _state.value.copy(
            pendingOfflineCoinEvents = remaining.size,
            isOfflineFallbackActive = remaining.isNotEmpty(),
            lastRecoveryTimestampMs = if (syncedCount > 0) nowMs else _state.value.lastRecoveryTimestampMs,
            lastRecoveryMessage = when {
                deviceLockedHit ->
                    com.example.domain.model.CoinRuleHelper.DEVICE_LOCKED_MESSAGE
                syncedCount > 0 && remaining.isEmpty() ->
                    "Pulih & sinkron: $syncedCount antrean transaksi selesai dikirim ke cloud."
                remaining.isNotEmpty() ->
                    "${remaining.size} antrean transaksi lokal menunggu koneksi stabil."
                else -> _state.value.lastRecoveryMessage
            }
        )
        syncedCount to latestClient
    }
}

/**
 * Kode Spesial Stabilisasi Sinkronisasi Jaringan Lemah:
 * - Mengukur latensi aktual tiap respons server hosting dan secara adaptif mengecilkan ukuran batch (120 -> 35 baris)
 *   agar payload tetap ringan dan tidak timeout saat sinyal internet lemah/lambat.
 * - Menerapkan retry otomatis dengan jittered exponential backoff hanya untuk error jaringan/server sementara.
 */
object WeakNetworkSyncStabilizer {
    const val DEFAULT_BATCH_SIZE = 120
    const val WEAK_NETWORK_BATCH_SIZE = 35
    const val HIGH_LATENCY_THRESHOLD_MS = 3_000L
    const val MAX_RETRY_ATTEMPTS = 3

    @Volatile
    var lastObservedLatencyMs: Long = 0L
        private set

    @Volatile
    var weakNetworkDetected: Boolean = false
        private set

    fun recordLatency(latencyMs: Long, succeeded: Boolean) {
        lastObservedLatencyMs = latencyMs.coerceAtLeast(0L)
        weakNetworkDetected = !succeeded || lastObservedLatencyMs >= HIGH_LATENCY_THRESHOLD_MS
    }

    fun resetHealth() {
        lastObservedLatencyMs = 0L
        weakNetworkDetected = false
    }

    fun recommendedBatchSize(): Int =
        if (weakNetworkDetected) WEAK_NETWORK_BATCH_SIZE else DEFAULT_BATCH_SIZE

    fun shouldRetryTransientException(err: Throwable): Boolean {
        if (err is com.example.data.remote.PrivateApiException) {
            return err.statusCode in setOf(408, 429, 502, 503, 504)
        }
        return err is java.net.SocketTimeoutException ||
            err is java.net.ConnectException ||
            err is java.net.UnknownHostException ||
            err is java.net.SocketException ||
            err is java.io.InterruptedIOException ||
            err is java.io.IOException ||
            err.cause is java.io.IOException
    }

    fun computeBackoffDelayMs(
        attemptIndex: Int,
        jitterMs: Long = kotlin.random.Random.nextLong(120L, 450L)
    ): Long {
        val base = when (attemptIndex.coerceAtLeast(0)) {
            0 -> 1_200L
            1 -> 2_500L
            else -> 5_000L
        }
        return base + jitterMs.coerceAtLeast(0L)
    }

    suspend fun <T> executeWithWeakNetworkRetry(
        maxAttempts: Int = MAX_RETRY_ATTEMPTS,
        block: suspend (attemptIndex: Int) -> T
    ): T {
        val safeAttempts = maxAttempts.coerceAtLeast(1)
        var lastError: Throwable? = null
        for (attempt in 0 until safeAttempts) {
            val startMs = System.currentTimeMillis()
            try {
                val result = block(attempt)
                recordLatency(System.currentTimeMillis() - startMs, succeeded = true)
                return result
            } catch (err: Throwable) {
                recordLatency(System.currentTimeMillis() - startMs, succeeded = false)
                lastError = err
                val canRetry = attempt < (safeAttempts - 1) && shouldRetryTransientException(err)
                if (!canRetry) {
                    throw err
                }
                kotlinx.coroutines.delay(computeBackoffDelayMs(attempt))
            }
        }
        throw (lastError ?: java.io.IOException("Koneksi tidak stabil saat sinkronisasi."))
    }
}
