package com.lumilac.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "face_profiles")
data class FaceProfileEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val employeeId: String = "",
    val department: String = "Engineering",
    val category: String = "Employee", // e.g. "Employee", "Family", "VIP", "Security"
    val notes: String = "",
    val imagePath: String? = null, // Local stored photo uri/path if captured
    val featureVectorJson: String, // Normalized FaceNet / geometric embedding JSON array
    val registeredAt: Long = System.currentTimeMillis(),
    val timesRecognized: Int = 0,
    val lastSeenAt: Long = System.currentTimeMillis(),
    val serverEmployeeId: Long = 0L,
    val branchId: Long = 1L,
    val active: Boolean = true,
    val updatedAtIso: String = ""
)
