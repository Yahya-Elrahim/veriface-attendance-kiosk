package com.lumilac.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "scan_logs",
    indices = [Index(value = ["clientUuid"], unique = true)]
)
data class ScanLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val clientUuid: String = UUID.randomUUID().toString(),
    val personName: String?,
    val department: String? = null,
    val isRecognized: Boolean,
    val confidence: Float,
    val actionType: String = "CHECK_IN", // "CHECK_IN", "CHECK_OUT", "ACCESS_DENIED", "SPOOF_BLOCKED"
    val timestamp: Long = System.currentTimeMillis(),
    val smileProbability: Float?,
    val leftEyeOpenProbability: Float?,
    val rightEyeOpenProbability: Float?,
    val headYaw: Float?,
    val headPitch: Float?,
    val imageSnapshotPath: String? = null,
    val isSynced: Boolean = false,
    val employeeId: String = "",
    val deviceCode: String = "KIOSK-ENTRANCE-01",
    val lateMinutes: Int = 0,
    val syncedAt: Long? = null
)
