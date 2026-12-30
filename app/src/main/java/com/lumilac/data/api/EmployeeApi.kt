package com.lumilac.data.api

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class BackendApiResponse<T>(
    val success: Boolean = true,
    val message: String? = null,
    val data: T? = null
)

// ==========================================
// Portable Backend-Agnostic /api/v1/ Contracts
// (Matches Spring Boot & PHP/MySQL 1:1)
// ==========================================

@JsonClass(generateAdapter = true)
data class PortableDeviceAuthRequest(
    @Json(name = "device_code") val deviceCode: String? = null,
    @Json(name = "api_key") val apiKey: String? = null
)

@JsonClass(generateAdapter = true)
data class PortableDeviceRegisterRequest(
    @Json(name = "branch_id") val branchId: Long = 1L,
    @Json(name = "device_code") val deviceCode: String,
    @Json(name = "name") val name: String
)

@JsonClass(generateAdapter = true)
data class AdminLoginRequest(
    @Json(name = "phone") val phone: String? = null,
    @Json(name = "email") val email: String? = null,
    @Json(name = "identifier") val identifier: String,
    @Json(name = "password") val password: String,
    @Json(name = "clientType") val clientType: String = "MOBILE_APP"
)

@JsonClass(generateAdapter = true)
data class AdminLoginData(
    @Json(name = "id") val id: Long = 0L,
    @Json(name = "fullName") val fullName: String? = null,
    @Json(name = "role") val role: String = "",
    @Json(name = "accessToken") val accessToken: String? = null
)

@JsonClass(generateAdapter = true)
data class PortableBranchInfo(
    @Json(name = "id") val id: Long = 1L,
    @Json(name = "code") val code: String = "MAIN",
    @Json(name = "name") val name: String = "Main Branch",
    @Json(name = "timezone") val timezone: String = "Asia/Riyadh",
    @Json(name = "active") val active: Boolean = true
)

@JsonClass(generateAdapter = true)
data class PortableDeviceInfo(
    @Json(name = "id") val id: Long = 0L,
    @Json(name = "device_code") val deviceCode: String = "",
    @Json(name = "name") val name: String = "",
    @Json(name = "status") val status: String = "ACTIVE",
    @Json(name = "last_sync_at") val lastSyncAt: String? = null
)

@JsonClass(generateAdapter = true)
data class PortableKioskSettings(
    @Json(name = "detection_mode") val detectionMode: String = "SMART_AUTO",
    @Json(name = "dwell_time_ms") val dwellTimeMs: Long = 1000L,
    @Json(name = "min_face_size_ratio") val minFaceSizeRatio: Float = 0.28f,
    @Json(name = "min_checkout_interval_minutes") val minCheckoutIntervalMinutes: Int = 30,
    @Json(name = "duplicate_cooldown_seconds") val duplicateCooldownSeconds: Int = 120
)

@JsonClass(generateAdapter = true)
data class PortableDeviceAuthResponse(
    @Json(name = "authenticated") val authenticated: Boolean = false,
    @Json(name = "device") val device: PortableDeviceInfo,
    @Json(name = "branch") val branch: PortableBranchInfo,
    @Json(name = "kiosk_settings") val kioskSettings: PortableKioskSettings? = null,
    @Json(name = "api_key") val apiKey: String? = null,
    @Json(name = "server_time") val serverTime: String = ""
)

@JsonClass(generateAdapter = true)
data class PortableEmployeeSyncItem(
    @Json(name = "id") val id: Long = 0L,
    @Json(name = "branch_id") val branchId: Long = 1L,
    @Json(name = "department_id") val departmentId: Long = 0L,
    @Json(name = "department_name") val departmentName: String = "",
    @Json(name = "position_title") val positionTitle: String = "",
    @Json(name = "full_name") val fullName: String = "",
    @Json(name = "employee_code") val employeeCode: String = "",
    @Json(name = "active") val active: Boolean = true,
    @Json(name = "face_biometric_id") val faceBiometricId: String? = null,
    @Json(name = "face_embedding") val faceEmbedding: List<Float> = emptyList(),
    @Json(name = "biometric_image_url") val biometricImageUrl: String? = null,
    @Json(name = "today_status") val todayStatus: String = "ABSENT",
    @Json(name = "today_check_in") val todayCheckIn: String? = null,
    @Json(name = "today_check_out") val todayCheckOut: String? = null,
    @Json(name = "updated_at") val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class PortableEmployeeSyncResponse(
    @Json(name = "branch_id") val branchId: Long = 1L,
    @Json(name = "server_time") val serverTime: String = "",
    @Json(name = "total") val total: Int = 0,
    @Json(name = "employees") val employees: List<PortableEmployeeSyncItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PortableEnrollEmbeddingRequest(
    @Json(name = "employee_id") val employeeId: Long? = null,
    @Json(name = "employee_code") val employeeCode: String? = null,
    @Json(name = "face_embedding") val faceEmbedding: List<Float>,
    @Json(name = "face_biometric_id") val faceBiometricId: String? = null,
    @Json(name = "thumbnail_base64") val thumbnailBase64: String? = null
)

@JsonClass(generateAdapter = true)
data class PortableEnrollEmbeddingResponse(
    @Json(name = "success") val success: Boolean = false,
    @Json(name = "employee_id") val employeeId: Long = 0L,
    @Json(name = "employee_code") val employeeCode: String = "",
    @Json(name = "face_biometric_id") val faceBiometricId: String = "",
    @Json(name = "embedding_dimensions") val embeddingDimensions: Int = 0,
    @Json(name = "updated_at") val updatedAt: String = ""
)

@JsonClass(generateAdapter = true)
data class PortableAttendanceEventDto(
    @Json(name = "client_uuid") val clientUuid: String,
    @Json(name = "employee_id") val employeeId: Long? = null,
    @Json(name = "employee_code") val employeeCode: String? = null,
    @Json(name = "type") val type: String,
    @Json(name = "captured_at") val capturedAt: String,
    @Json(name = "device_code") val deviceCode: String? = null,
    @Json(name = "thumbnail_path") val thumbnailPath: String? = null,
    @Json(name = "confidence") val confidence: Double = 0.98,
    @Json(name = "liveness_verified") val livenessVerified: Boolean = true
)

@JsonClass(generateAdapter = true)
data class PortableAttendanceSyncRequest(
    @Json(name = "events") val events: List<PortableAttendanceEventDto>
)

@JsonClass(generateAdapter = true)
data class PortableAttendanceSyncItemResult(
    @Json(name = "client_uuid") val clientUuid: String = "",
    @Json(name = "status") val status: String = "",
    @Json(name = "employee_id") val employeeId: Long? = null,
    @Json(name = "employee_code") val employeeCode: String? = null,
    @Json(name = "type") val type: String? = null,
    @Json(name = "late_minutes") val lateMinutes: Int = 0,
    @Json(name = "overtime_minutes") val overtimeMinutes: Int = 0,
    @Json(name = "synced_at") val syncedAt: String? = null,
    @Json(name = "message") val message: String? = null
)

@JsonClass(generateAdapter = true)
data class PortableAttendanceSyncResponse(
    @Json(name = "server_time") val serverTime: String = "",
    @Json(name = "total_received") val totalReceived: Int = 0,
    @Json(name = "synced_count") val syncedCount: Int = 0,
    @Json(name = "duplicate_count") val duplicateCount: Int = 0,
    @Json(name = "rejected_count") val rejectedCount: Int = 0,
    @Json(name = "results") val results: List<PortableAttendanceSyncItemResult> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PortableDailyReportRow(
    @Json(name = "employee_id") val employeeId: Long = 0L,
    @Json(name = "employee_code") val employeeCode: String = "",
    @Json(name = "full_name") val fullName: String = "",
    @Json(name = "department_name") val departmentName: String = "",
    @Json(name = "branch_id") val branchId: Long = 1L,
    @Json(name = "work_date") val workDate: String = "",
    @Json(name = "check_in") val checkIn: String? = null,
    @Json(name = "check_out") val checkOut: String? = null,
    @Json(name = "late_minutes") val lateMinutes: Int = 0,
    @Json(name = "overtime_minutes") val overtimeMinutes: Int = 0,
    @Json(name = "worked_minutes") val workedMinutes: Int = 0,
    @Json(name = "status") val status: String = ""
)

@JsonClass(generateAdapter = true)
data class PortableDailyReportResponse(
    @Json(name = "date") val date: String = "",
    @Json(name = "branch_id") val branchId: Long? = null,
    @Json(name = "total_employees") val totalEmployees: Int = 0,
    @Json(name = "present_count") val presentCount: Int = 0,
    @Json(name = "late_count") val lateCount: Int = 0,
    @Json(name = "absent_count") val absentCount: Int = 0,
    @Json(name = "rows") val rows: List<PortableDailyReportRow> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PortableMonthlyReportRow(
    @Json(name = "employee_id") val employeeId: Long = 0L,
    @Json(name = "employee_code") val employeeCode: String = "",
    @Json(name = "full_name") val fullName: String = "",
    @Json(name = "department_name") val departmentName: String = "",
    @Json(name = "month") val month: String = "",
    @Json(name = "present_days") val presentDays: Int = 0,
    @Json(name = "late_days") val lateDays: Int = 0,
    @Json(name = "absent_days") val absentDays: Int = 0,
    @Json(name = "total_late_minutes") val totalLateMinutes: Int = 0,
    @Json(name = "total_overtime_minutes") val totalOvertimeMinutes: Int = 0,
    @Json(name = "total_worked_minutes") val totalWorkedMinutes: Int = 0
)

@JsonClass(generateAdapter = true)
data class PortableMonthlyReportResponse(
    @Json(name = "month") val month: String = "",
    @Json(name = "branch_id") val branchId: Long? = null,
    @Json(name = "total_employees") val totalEmployees: Int = 0,
    @Json(name = "rows") val rows: List<PortableMonthlyReportRow> = emptyList()
)

// ==========================================
// UI Roster Snapshot & Legacy Compatibility
// ==========================================

@JsonClass(generateAdapter = true)
data class ServerEmployee(
    val id: Long = 0,
    val employeeCode: String,
    val fullName: String,
    val departmentName: String,
    val positionTitle: String,
    val status: String = "ACTIVE",
    val faceBiometricId: String? = null,
    val biometricImageUrl: String? = null,
    val notes: String? = null,
    val todayStatus: String = "ABSENT",
    val todayCheckIn: String? = null,
    val todayCheckOut: String? = null,
    val lateMinutes: Int = 0,
    val overtimeMinutes: Int = 0
)

@JsonClass(generateAdapter = true)
data class KioskConfigData(
    val appName: String = "VeriFace Kiosk",
    val kioskDeviceId: String = "KIOSK-ENTRANCE-01",
    val serverTime: String = "",
    val activeEmployeesCount: Int = 0,
    val kioskSettings: PortableKioskSettings? = null
)

interface EmployeeApi {
    // One-time Admin verification for generating & pairing a kiosk device key
    @POST("api/v1/auth/login")
    suspend fun adminLogin(
        @Body request: AdminLoginRequest
    ): Response<BackendApiResponse<AdminLoginData>>

    @POST("api/v1/device/register")
    suspend fun registerDevice(
        @Header("Authorization") bearerAuth: String,
        @Body request: PortableDeviceRegisterRequest
    ): Response<PortableDeviceAuthResponse>

    // Portable Backend-Agnostic /api/v1/ Endpoints (X-Device-Key auth)
    @POST("api/v1/device/auth")
    suspend fun authenticateDevice(
        @Header("X-Device-Key") deviceKeyHeader: String? = null,
        @Body request: PortableDeviceAuthRequest
    ): Response<PortableDeviceAuthResponse>

    @GET("api/v1/employees/sync")
    suspend fun syncEmployees(
        @Query("updatedAfter") updatedAfter: String? = null,
        @Query("branchId") branchId: Long? = null
    ): Response<PortableEmployeeSyncResponse>

    @POST("api/v1/employees/enroll")
    suspend fun enrollEmployeeEmbedding(
        @Body request: PortableEnrollEmbeddingRequest
    ): Response<PortableEnrollEmbeddingResponse>

    @POST("api/v1/attendance/sync")
    suspend fun syncAttendanceBatch(
        @Body request: PortableAttendanceSyncRequest
    ): Response<PortableAttendanceSyncResponse>

    @GET("api/v1/reports/daily")
    suspend fun getDailyReport(
        @Query("date") date: String? = null,
        @Query("branchId") branchId: Long? = null
    ): Response<PortableDailyReportResponse>

    @GET("api/v1/reports/monthly")
    suspend fun getMonthlyReport(
        @Query("month") month: String? = null,
        @Query("branchId") branchId: Long? = null
    ): Response<PortableMonthlyReportResponse>

    // Legacy / ERP Multipart Upload Support
    @GET("api/v1/hr/kiosk/config")
    suspend fun getKioskConfig(): Response<BackendApiResponse<KioskConfigData>>

    @Multipart
    @POST("api/v1/hr/kiosk/employees/{employeeCode}/biometric-image")
    suspend fun uploadEmployeeBiometric(
        @Path("employeeCode") employeeCode: String,
        @Part file: MultipartBody.Part
    ): Response<BackendApiResponse<ServerEmployee>>
}
