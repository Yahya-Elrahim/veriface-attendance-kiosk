package com.lumilac.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanLogDao {
    @Query("SELECT * FROM scan_logs ORDER BY timestamp DESC LIMIT 100")
    fun getRecentLogs(): Flow<List<ScanLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ScanLogEntity): Long

    @Query("DELETE FROM scan_logs")
    suspend fun clearLogs()

    @Query("SELECT COUNT(*) FROM scan_logs")
    fun getTotalScansCount(): Flow<Int>

    @Query("SELECT * FROM scan_logs WHERE isSynced = 0 AND (actionType = 'CHECK_IN' OR actionType = 'CHECK_OUT') ORDER BY timestamp ASC")
    suspend fun getPendingLogs(): List<ScanLogEntity>

    @Query("SELECT COUNT(*) FROM scan_logs WHERE isSynced = 0 AND (actionType = 'CHECK_IN' OR actionType = 'CHECK_OUT')")
    fun observePendingLogsCount(): Flow<Int>

    @Query("UPDATE scan_logs SET isSynced = :isSynced, syncedAt = :syncedAt WHERE id = :id")
    suspend fun updateSyncStatus(id: Long, isSynced: Boolean, syncedAt: Long? = null)

    @Query("UPDATE scan_logs SET isSynced = 1, syncedAt = :syncedAt, lateMinutes = :lateMinutes WHERE clientUuid = :clientUuid")
    suspend fun markSyncedByClientUuid(clientUuid: String, syncedAt: Long, lateMinutes: Int)
}
