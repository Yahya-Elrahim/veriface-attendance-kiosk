package com.lumilac.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FaceDao {
    @Query("SELECT * FROM face_profiles WHERE active = 1 ORDER BY name ASC")
    fun getAllProfiles(): Flow<List<FaceProfileEntity>>

    @Query("SELECT * FROM face_profiles WHERE active = 1 ORDER BY name ASC")
    suspend fun getAllProfilesOneShot(): List<FaceProfileEntity>

    @Query("SELECT COUNT(*) FROM face_profiles WHERE active = 1")
    suspend fun countProfiles(): Int

    @Query("SELECT * FROM face_profiles WHERE id = :id")
    suspend fun getProfileById(id: Long): FaceProfileEntity?

    @Query("SELECT * FROM face_profiles WHERE employeeId = :employeeId LIMIT 1")
    suspend fun getProfileByEmployeeId(employeeId: String): FaceProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: FaceProfileEntity): Long

    @Update
    suspend fun updateProfile(profile: FaceProfileEntity)

    @Delete
    suspend fun deleteProfile(profile: FaceProfileEntity)

    @Query("DELETE FROM face_profiles WHERE employeeId = :employeeId")
    suspend fun deleteByEmployeeId(employeeId: String)

    @Query("DELETE FROM face_profiles")
    suspend fun deleteAllProfiles()

    @Query("DELETE FROM face_profiles WHERE employeeId IN ('EMP-1001', 'EMP-1002', 'EMP-1003')")
    suspend fun deleteDemoSeedProfiles()

    @Query("UPDATE face_profiles SET timesRecognized = timesRecognized + 1, lastSeenAt = :timestamp WHERE id = :id")
    suspend fun incrementRecognizedCount(id: Long, timestamp: Long = System.currentTimeMillis())
}
