package com.lumilac.data.sync

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.lumilac.data.AppDatabase
import com.lumilac.data.FaceProfileEntity
import com.lumilac.data.FaceRepository
import com.lumilac.data.api.PortableAttendanceEventDto
import com.lumilac.data.api.PortableAttendanceSyncRequest
import com.lumilac.data.api.RetrofitClient
import com.lumilac.ml.FaceMatchingEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Background WorkManager worker handling offline-first kiosk synchronization:
 * 1. Pushes queued offline attendance events (with idempotent `client_uuid`) to POST /api/v1/attendance/sync.
 * 2. Pulls incremental employee & face embedding deltas via GET /api/v1/employees/sync?updatedAfter=...
 */
class KioskSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val settingsPrefs = applicationContext.getSharedPreferences("app_settings_prefs", Context.MODE_PRIVATE)
        val authPrefs = applicationContext.getSharedPreferences("erp_session_prefs", Context.MODE_PRIVATE)

        val savedUrl = settingsPrefs.getString("backend_url", RetrofitClient.DEFAULT_BASE_URL)
            ?.takeIf { it.isNotBlank() } ?: RetrofitClient.DEFAULT_BASE_URL
        val deviceCode = settingsPrefs.getString("kiosk_device_id", "KIOSK-ENTRANCE-01")
            ?: "KIOSK-ENTRANCE-01"
        val deviceApiKey = authPrefs.getString("device_api_key", null)?.takeIf { it.isNotBlank() }
            ?: return Result.success()

        RetrofitClient.updateBaseUrl(savedUrl)
        RetrofitClient.setDeviceApiKey(deviceApiKey)

        val db = AppDatabase.getDatabase(applicationContext)
        val repository = FaceRepository(db.faceDao(), db.scanLogDao())

        return try {
            // 1. Batch upload pending offline attendance events using client_uuid idempotency
            val pending = repository.getPendingLogs()
            if (pending.isNotEmpty()) {
                val events = pending.map { log ->
                    val empCode = log.employeeId.ifBlank { "EMP-${log.id}" }
                    PortableAttendanceEventDto(
                        clientUuid = log.clientUuid,
                        employeeCode = empCode,
                        type = if (log.actionType.equals("CHECK_OUT", ignoreCase = true)) "CHECK_OUT" else "CHECK_IN",
                        capturedAt = toIsoUtcTimestamp(log.timestamp),
                        deviceCode = log.deviceCode.ifBlank { deviceCode },
                        thumbnailPath = log.imageSnapshotPath,
                        confidence = (log.confidence.toDouble() / 100.0).coerceIn(0.0, 1.0),
                        livenessVerified = true
                    )
                }

                val syncResp = RetrofitClient.api.syncAttendanceBatch(PortableAttendanceSyncRequest(events = events))
                if (syncResp.isSuccessful) {
                    val nowMillis = System.currentTimeMillis()
                    syncResp.body()?.results?.forEach { item ->
                        if (item.status == "SYNCED" || item.status == "DUPLICATE_IGNORED") {
                            repository.markSyncedByClientUuid(
                                clientUuid = item.clientUuid,
                                syncedAt = nowMillis,
                                lateMinutes = item.lateMinutes
                            )
                        }
                    }
                } else if (syncResp.code() >= 500) {
                    return Result.retry()
                }
            }

            // 2. Delta-sync active/updated employees and precomputed embeddings
            val cursor = settingsPrefs.getString("last_sync_updated_after", null)
            val empResp = RetrofitClient.api.syncEmployees(updatedAfter = cursor)
            if (empResp.isSuccessful) {
                val payload = empResp.body()
                if (payload != null) {
                    for (emp in payload.employees) {
                        if (!emp.active) {
                            repository.deleteByEmployeeId(emp.employeeCode)
                            continue
                        }
                        val existing = repository.getProfileByEmployeeId(emp.employeeCode)
                        val vectorJson = if (emp.faceEmbedding.isNotEmpty()) {
                            FaceMatchingEngine.vectorToJson(emp.faceEmbedding.toFloatArray())
                        } else {
                            existing?.featureVectorJson.orEmpty()
                        }

                        val updatedProfile = if (existing != null) {
                            existing.copy(
                                name = emp.fullName,
                                employeeId = emp.employeeCode,
                                department = emp.departmentName,
                                category = emp.positionTitle,
                                featureVectorJson = vectorJson,
                                serverEmployeeId = emp.id,
                                branchId = emp.branchId,
                                active = emp.active,
                                updatedAtIso = emp.updatedAt
                            )
                        } else {
                            FaceProfileEntity(
                                name = emp.fullName,
                                employeeId = emp.employeeCode,
                                department = emp.departmentName,
                                category = emp.positionTitle,
                                featureVectorJson = vectorJson,
                                serverEmployeeId = emp.id,
                                branchId = emp.branchId,
                                active = emp.active,
                                updatedAtIso = emp.updatedAt
                            )
                        }

                        if (existing != null) {
                            repository.updateProfile(updatedProfile)
                        } else {
                            repository.registerProfile(updatedProfile)
                        }
                    }

                    if (payload.serverTime.isNotBlank()) {
                        settingsPrefs.edit().putString("last_sync_updated_after", payload.serverTime).apply()
                    }
                }
            } else if (empResp.code() >= 500) {
                return Result.retry()
            }

            Result.success()
        } catch (e: Exception) {
            Log.w(TAG, "Kiosk background sync deferred: ${e.message}")
            Result.retry()
        }
    }

    private fun toIsoUtcTimestamp(epochMillis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(epochMillis))
    }

    companion object {
        private const val TAG = "KioskSyncWorker"
        private const val ONE_TIME_WORK_NAME = "kiosk_immediate_sync"
        private const val PERIODIC_WORK_NAME = "kiosk_periodic_sync"

        fun enqueueImmediateSync(context: Context) {
            runCatching {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val request = OneTimeWorkRequestBuilder<KioskSyncWorker>()
                    .setConstraints(constraints)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                    .build()
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniqueWork(ONE_TIME_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
            }
        }

        fun schedulePeriodicSync(context: Context) {
            runCatching {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val request = PeriodicWorkRequestBuilder<KioskSyncWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(constraints)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                    .build()
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniquePeriodicWork(PERIODIC_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
            }
        }
    }
}
