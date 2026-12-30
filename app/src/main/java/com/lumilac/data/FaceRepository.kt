package com.lumilac.data

import kotlinx.coroutines.flow.Flow

class FaceRepository(
    private val faceDao: FaceDao,
    private val scanLogDao: ScanLogDao
) {
    val allProfiles: Flow<List<FaceProfileEntity>> = faceDao.getAllProfiles()
    val recentLogs: Flow<List<ScanLogEntity>> = scanLogDao.getRecentLogs()
    val totalScansCount: Flow<Int> = scanLogDao.getTotalScansCount()
    val pendingLogsCount: Flow<Int> = scanLogDao.observePendingLogsCount()

    suspend fun getAllProfilesOneShot(): List<FaceProfileEntity> {
        return faceDao.getAllProfilesOneShot()
    }

    suspend fun countProfiles(): Int {
        return faceDao.countProfiles()
    }

    suspend fun getProfileById(id: Long): FaceProfileEntity? {
        return faceDao.getProfileById(id)
    }

    suspend fun getProfileByEmployeeId(employeeId: String): FaceProfileEntity? {
        return faceDao.getProfileByEmployeeId(employeeId)
    }

    suspend fun registerProfile(profile: FaceProfileEntity): Long {
        return faceDao.insertProfile(profile)
    }

    suspend fun updateProfile(profile: FaceProfileEntity) {
        faceDao.updateProfile(profile)
    }

    suspend fun deleteProfile(profile: FaceProfileEntity) {
        faceDao.deleteProfile(profile)
    }

    suspend fun deleteByEmployeeId(employeeId: String) {
        faceDao.deleteByEmployeeId(employeeId)
    }

    suspend fun recordRecognitionEvent(profileId: Long?, name: String?, confidence: Float, log: ScanLogEntity): Long {
        if (profileId != null) {
            faceDao.incrementRecognizedCount(profileId)
        }
        return scanLogDao.insertLog(log)
    }

    suspend fun getPendingLogs(): List<ScanLogEntity> {
        return scanLogDao.getPendingLogs()
    }

    suspend fun updateSyncStatus(id: Long, isSynced: Boolean, syncedAt: Long? = null) {
        scanLogDao.updateSyncStatus(id, isSynced, syncedAt)
    }

    suspend fun markSyncedByClientUuid(clientUuid: String, syncedAt: Long, lateMinutes: Int) {
        scanLogDao.markSyncedByClientUuid(clientUuid, syncedAt, lateMinutes)
    }

    suspend fun clearAuditLogs() {
        scanLogDao.clearLogs()
    }

    suspend fun deleteAllProfiles() {
        faceDao.deleteAllProfiles()
    }

    suspend fun deleteDemoSeedProfiles() {
        faceDao.deleteDemoSeedProfiles()
    }
}
