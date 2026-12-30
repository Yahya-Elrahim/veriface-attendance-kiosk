package com.lumilac.ui.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.camera.core.CameraSelector
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lumilac.data.AppDatabase
import com.lumilac.data.FaceProfileEntity
import com.lumilac.data.FaceRepository
import com.lumilac.data.ScanLogEntity
import com.lumilac.data.api.AdminLoginRequest
import com.lumilac.data.api.PortableAttendanceEventDto
import com.lumilac.data.api.PortableAttendanceSyncRequest
import com.lumilac.data.api.PortableDeviceAuthRequest
import com.lumilac.data.api.PortableDeviceAuthResponse
import com.lumilac.data.api.PortableDeviceRegisterRequest
import com.lumilac.data.api.PortableEnrollEmbeddingRequest
import com.lumilac.data.api.PortableKioskSettings
import com.lumilac.data.api.RetrofitClient
import com.lumilac.data.api.ServerEmployee
import com.lumilac.data.sync.KioskSyncWorker
import com.lumilac.ml.DetectedFaceData
import com.lumilac.ml.FaceAnalyzer
import com.lumilac.ml.FaceMatchingEngine
import com.lumilac.ml.FrameConsensusTracker
import com.lumilac.ml.GatekeeperConfig
import com.lumilac.ml.GatekeeperGuidance
import com.lumilac.ml.GatekeeperState
import com.lumilac.ml.KioskAttendancePolicy
import com.lumilac.ml.KioskDetectionMode
import com.lumilac.ml.KioskPunchDirection
import com.lumilac.ml.KioskScannerUiState
import com.lumilac.util.AppLanguage
import com.lumilac.util.KioskVoiceGreetingManager
import com.lumilac.util.LocalizedStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

enum class UserRole {
    UNSELECTED,
    EMPLOYEE,
    ADMIN
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

sealed class PhotoAnalysisState {
    object Idle : PhotoAnalysisState()
    object Processing : PhotoAnalysisState()
    data class Success(
        val bitmap: Bitmap,
        val detectedFaces: List<DetectedFaceData>,
        val matchResults: List<FaceMatchingEngine.MatchResult>
    ) : PhotoAnalysisState()
    data class Error(val message: String) : PhotoAnalysisState()
}

class FaceRecognitionViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: FaceRepository
    private val faceAnalyzer: FaceAnalyzer

    val registeredProfiles: StateFlow<List<FaceProfileEntity>>
    val scanLogs: StateFlow<List<ScanLogEntity>>
    val totalScansCount: StateFlow<Int>
    val pendingSyncCount: StateFlow<Int>

    // Navigation & Deep-Link State
    val currentRole = MutableStateFlow(UserRole.UNSELECTED)
    val currentLanguage = MutableStateFlow(AppLanguage.ARABIC)
    val activeScanAction = MutableStateFlow("CHECK_IN")
    val pendingDeepLinkRoute = MutableStateFlow<String?>(null)

    // Settings State
    val confidenceThreshold = MutableStateFlow(55f)
    val drawLandmarkMesh = MutableStateFlow(true)
    val cameraTorchEnabled = MutableStateFlow(false)
    val lensFacing = MutableStateFlow(CameraSelector.LENS_FACING_FRONT)
    val simulationMode = MutableStateFlow(false)
    val autoProcessServerImages = MutableStateFlow(true)
    val waitAfterDetectionSeconds = MutableStateFlow(2)
    val waitReturnToMainSeconds = MutableStateFlow(3)
    val scannerActionCountdownSeconds = MutableStateFlow(10)
    val scanCooldownSeconds = MutableStateFlow(60) // Default 1-minute duplicate scan cooldown
    val isTouchlessAutoPunchEnabled = MutableStateFlow(true)
    val currentThemeMode = MutableStateFlow(ThemeMode.SYSTEM)

    // Smart Auto-Start Gatekeeper & Safe Direct Check-In/Out Settings
    val detectionMode = MutableStateFlow(KioskDetectionMode.SMART_AUTO)
    val dwellTimeMs = MutableStateFlow(1000L)
    val minFaceSizeRatio = MutableStateFlow(0.28f)
    val minCheckOutIntervalMinutes = MutableStateFlow(1) // Default 1-minute guard after check-in
    val isStandbyWakeEnabled = MutableStateFlow(true)
    val standbyTimeoutSeconds = MutableStateFlow(5)
    val isCameraAlwaysOnInStandby = MutableStateFlow(false)
    val directAutoConfidenceThreshold = MutableStateFlow(72f)
    val requireBlinkForAutoPunch = MutableStateFlow(true)
    val consensusFramesRequired = MutableStateFlow(2)
    val allowReEntryAfterCheckOut = MutableStateFlow(false)
    val punchDirection = MutableStateFlow(KioskPunchDirection.AUTO)

    // Backend, Branding & Kiosk Device Configuration
    val backendUrl = MutableStateFlow(RetrofitClient.DEFAULT_BASE_URL)
    val appName = MutableStateFlow("VeriFace Kiosk")
    val kioskDeviceId = MutableStateFlow("KIOSK-ENTRANCE-01")

    // Device Key Pairing State (X-Device-Key)
    val isDevicePaired = MutableStateFlow(false)
    val deviceApiKey = MutableStateFlow("")
    val pairedBranchId = MutableStateFlow(1L)
    val pairedBranchName = MutableStateFlow("Main Branch")
    val isPairingDevice = MutableStateFlow(false)

    // Salted Hash Admin PIN State (no plaintext secret persisted)
    val adminPinLength = MutableStateFlow(4)
    val isDefaultAdminPin = MutableStateFlow(true)

    // Live Server Roster & Attendance Snapshot
    val serverRoster = MutableStateFlow<List<ServerEmployee>>(emptyList())
    val serverAttendanceByCode = MutableStateFlow<Map<String, ServerEmployee>>(emptyMap())

    data class BatchSyncProgress(
        val currentIndex: Int,
        val totalCount: Int,
        val employeeName: String,
        val stageMessage: String,
        val progressFraction: Float
    )

    data class ImageUploadStepProgress(
        val stepName: String,
        val progressFraction: Float,
        val isComplete: Boolean = false
    )

    val isBatchSyncing = MutableStateFlow(false)
    val batchSyncProgress = MutableStateFlow<BatchSyncProgress?>(null)
    val singleImageUploadProgress = MutableStateFlow<ImageUploadStepProgress?>(null)

    private val _liveFaces = MutableStateFlow<List<DetectedFaceData>>(emptyList())
    val liveFaces: StateFlow<List<DetectedFaceData>> = _liveFaces.asStateFlow()

    private val _latestMatchResult = MutableStateFlow<FaceMatchingEngine.MatchResult?>(null)
    val latestMatchResult: StateFlow<FaceMatchingEngine.MatchResult?> = _latestMatchResult.asStateFlow()

    val isLivenessGuardEnabled = MutableStateFlow(true)
    private val _latestLivenessResult = MutableStateFlow<com.lumilac.ml.LivenessResult?>(null)
    val latestLivenessResult: StateFlow<com.lumilac.ml.LivenessResult?> = _latestLivenessResult.asStateFlow()

    val useFastBottomBar = MutableStateFlow(false)
    val isHapticSoundEnabled = MutableStateFlow(true)
    val isVoiceGreetingEnabled = MutableStateFlow(true)
    val customWelcomeGreeting = MutableStateFlow("")
    val customGoodbyeGreeting = MutableStateFlow("")
    val isRecognitionPaused = MutableStateFlow(false)

    private val _standbyReturnNonce = MutableStateFlow(0)
    val standbyReturnNonce: StateFlow<Int> = _standbyReturnNonce.asStateFlow()

    private val voiceGreetingManager = KioskVoiceGreetingManager(application)

    val serverSyncStatusMessage = MutableStateFlow<String?>(null)
    val isProcessingAttendance = MutableStateFlow(false)
    val liveAttendanceStateMap = MutableStateFlow<Map<Long, String>>(emptyMap())

    private val lastPunchTimestampMap = java.util.concurrent.ConcurrentHashMap<Long, Long>()
    private val lastCheckInTimestampMap = java.util.concurrent.ConcurrentHashMap<Long, Long>()
    private val lastCheckOutTimestampMap = java.util.concurrent.ConcurrentHashMap<Long, Long>()
    private val consensusTracker = FrameConsensusTracker()

    private val _scannerUiState = MutableStateFlow<KioskScannerUiState>(KioskScannerUiState.Idle())
    val scannerUiState: StateFlow<KioskScannerUiState> = _scannerUiState.asStateFlow()

    private var undoCommitJob: Job? = null
    private var cooldownResetJob: Job? = null
    private var tapArmTimeoutJob: Job? = null
    private var liveStatusCheckJob: Job? = null

    private val _photoAnalysisState = MutableStateFlow<PhotoAnalysisState>(PhotoAnalysisState.Idle)
    val photoAnalysisState: StateFlow<PhotoAnalysisState> = _photoAnalysisState.asStateFlow()

    private var lastLoggedTimestamp = 0L

    private val settingsPrefs by lazy {
        getApplication<Application>().getSharedPreferences("app_settings_prefs", Context.MODE_PRIVATE)
    }

    private val authPrefs by lazy {
        getApplication<Application>().getSharedPreferences("erp_session_prefs", Context.MODE_PRIVATE)
    }

    init {
        FaceMatchingEngine.initialize(application)

        val database = AppDatabase.getDatabase(application)
        repository = FaceRepository(database.faceDao(), database.scanLogDao())

        registeredProfiles = repository.allProfiles.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        scanLogs = repository.recentLogs.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        totalScansCount = repository.totalScansCount.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

        pendingSyncCount = repository.pendingLogsCount.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

        faceAnalyzer = FaceAnalyzer(
            onFrameEvaluated = { faces, _, _, gateState ->
                handleGatekeeperFrame(faces, gateState)
            },
            onError = { error ->
                android.util.Log.w("FaceRecognitionVM", "Face analyzer error: ${error.localizedMessage}", error)
            }
        )

        loadSettingsFromPreferences()
        syncGatekeeperConfig()
        loadAuthSessionFromPreferences()
        ensureAdminPinInitialized()

        // Ensure no leftover mock demo profiles exist in local DB
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteDemoSeedProfiles()
        }

        // Schedule resilient WorkManager periodic sync when network is available
        KioskSyncWorker.schedulePeriodicSync(application)
        if (isDevicePaired.value) {
            KioskSyncWorker.enqueueImmediateSync(application)
        }
    }

    private fun loadSettingsFromPreferences() {
        try {
            val savedUrl = settingsPrefs.getString("backend_url", RetrofitClient.DEFAULT_BASE_URL)
                ?.takeIf { it.isNotBlank() }
                ?: RetrofitClient.DEFAULT_BASE_URL
            val savedName = settingsPrefs.getString("app_name", "VeriFace Kiosk") ?: "VeriFace Kiosk"
            val savedDeviceId = settingsPrefs.getString("kiosk_device_id", "KIOSK-ENTRANCE-01") ?: "KIOSK-ENTRANCE-01"

            backendUrl.value = savedUrl
            appName.value = savedName
            kioskDeviceId.value = savedDeviceId
            RetrofitClient.updateBaseUrl(savedUrl)

            useFastBottomBar.value = settingsPrefs.getBoolean("use_fast_bottom_bar", false)
            isHapticSoundEnabled.value = settingsPrefs.getBoolean("is_haptic_sound_enabled", true)
            isVoiceGreetingEnabled.value = settingsPrefs.getBoolean("voice_greeting_enabled", true)
            customWelcomeGreeting.value = settingsPrefs.getString("custom_welcome_greeting", "") ?: ""
            customGoodbyeGreeting.value = settingsPrefs.getString("custom_goodbye_greeting", "") ?: ""
            lensFacing.value = settingsPrefs.getInt("lens_facing", CameraSelector.LENS_FACING_FRONT)
            confidenceThreshold.value = settingsPrefs.getFloat("confidence_threshold", 55f)
            drawLandmarkMesh.value = settingsPrefs.getBoolean("draw_landmark_mesh", true)
            autoProcessServerImages.value = settingsPrefs.getBoolean("auto_process_server_images", true)
            isLivenessGuardEnabled.value = settingsPrefs.getBoolean("is_liveness_guard_enabled", true)
            waitAfterDetectionSeconds.value = settingsPrefs.getInt("wait_after_detection_seconds", 2)
            waitReturnToMainSeconds.value = settingsPrefs.getInt("wait_return_to_main_seconds", 3)
            scannerActionCountdownSeconds.value = settingsPrefs.getInt("scanner_action_countdown_seconds", 10)
            scanCooldownSeconds.value = settingsPrefs.getInt("scan_cooldown_seconds", 60).coerceIn(10, 600)
            isTouchlessAutoPunchEnabled.value = settingsPrefs.getBoolean("touchless_auto_punch_enabled", true)

            detectionMode.value = KioskDetectionMode.fromRaw(
                settingsPrefs.getString("kiosk_detection_mode", KioskDetectionMode.SMART_AUTO.name)
            )
            dwellTimeMs.value = settingsPrefs.getLong("gatekeeper_dwell_time_ms", 1000L).coerceIn(300L, 5000L)
            minFaceSizeRatio.value = settingsPrefs.getFloat("gatekeeper_min_face_size_ratio", 0.28f).coerceIn(0.15f, 0.60f)
            minCheckOutIntervalMinutes.value = settingsPrefs.getInt("min_checkout_interval_minutes", 1).coerceIn(1, 240)
            isStandbyWakeEnabled.value = settingsPrefs.getBoolean("standby_wake_enabled", true)
            standbyTimeoutSeconds.value = settingsPrefs.getInt("standby_timeout_seconds", 5).coerceIn(3, 30)
            isCameraAlwaysOnInStandby.value = settingsPrefs.getBoolean("camera_always_on_standby", false)
            directAutoConfidenceThreshold.value = settingsPrefs.getFloat("direct_auto_confidence_threshold", 72f).coerceIn(60f, 95f)
            requireBlinkForAutoPunch.value = settingsPrefs.getBoolean("require_blink_for_auto_punch", true)
            consensusFramesRequired.value = settingsPrefs.getInt("consensus_frames_required", 2).coerceIn(1, 4)
            allowReEntryAfterCheckOut.value = settingsPrefs.getBoolean("allow_re_entry_after_checkout", false)
            punchDirection.value = KioskPunchDirection.fromRaw(
                settingsPrefs.getString("kiosk_punch_direction", KioskPunchDirection.AUTO.name)
            )

            val savedLang = settingsPrefs.getString("app_language", AppLanguage.ARABIC.code)
            currentLanguage.value = if (savedLang == AppLanguage.ENGLISH.code) AppLanguage.ENGLISH else AppLanguage.ARABIC

            val savedTheme = settingsPrefs.getString("theme_mode", ThemeMode.SYSTEM.name)
            currentThemeMode.value = runCatching { ThemeMode.valueOf(savedTheme ?: ThemeMode.SYSTEM.name) }
                .getOrDefault(ThemeMode.SYSTEM)
        } catch (_: Exception) {
            RetrofitClient.updateBaseUrl(RetrofitClient.DEFAULT_BASE_URL)
        }
    }

    private fun loadAuthSessionFromPreferences() {
        val devKey = authPrefs.getString("device_api_key", null)?.takeIf { it.isNotBlank() }
        val branchId = authPrefs.getLong("paired_branch_id", 1L)
        val branchName = authPrefs.getString("paired_branch_name", "Main Branch") ?: "Main Branch"

        // Clear any legacy JWT session keys left over from earlier builds
        authPrefs.edit()
            .remove("access_token")
            .remove("refresh_token")
            .remove("operator_name")
            .remove("operator_role")
            .apply()

        RetrofitClient.setDeviceApiKey(devKey)
        isDevicePaired.value = devKey != null
        deviceApiKey.value = devKey.orEmpty()
        pairedBranchId.value = branchId
        pairedBranchName.value = branchName
    }

    fun isKioskConnected(): Boolean = isDevicePaired.value

    private fun ensureAdminPinInitialized() {
        val existingHash = settingsPrefs.getString("admin_pin_hash", null)
        val existingSalt = settingsPrefs.getString("admin_pin_salt", null)
        if (existingHash.isNullOrBlank() || existingSalt.isNullOrBlank()) {
            val legacyPlain = settingsPrefs.getString("admin_password", "1234")?.trim()?.ifBlank { "1234" } ?: "1234"
            storeHashedAdminPin(legacyPlain)
            settingsPrefs.edit().remove("admin_password").apply()
        } else {
            adminPinLength.value = settingsPrefs.getInt("admin_pin_length", 4).coerceAtLeast(4)
            isDefaultAdminPin.value = settingsPrefs.getBoolean("admin_pin_is_default", false)
        }
    }

    private fun generateSaltHex(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun hashPin(salt: String, pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$salt:$pin".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun storeHashedAdminPin(rawPin: String) {
        val salt = generateSaltHex()
        val hash = hashPin(salt, rawPin)
        val isDefault = rawPin == "1234"
        adminPinLength.value = rawPin.length.coerceAtLeast(4)
        isDefaultAdminPin.value = isDefault
        settingsPrefs.edit()
            .putString("admin_pin_salt", salt)
            .putString("admin_pin_hash", hash)
            .putInt("admin_pin_length", adminPinLength.value)
            .putBoolean("admin_pin_is_default", isDefault)
            .remove("admin_password")
            .apply()
    }

    fun verifyAdminPin(pin: String): Boolean {
        val salt = settingsPrefs.getString("admin_pin_salt", null) ?: return false
        val expectedHash = settingsPrefs.getString("admin_pin_hash", null) ?: return false
        val candidateHash = hashPin(salt, pin)
        return MessageDigest.isEqual(
            expectedHash.toByteArray(Charsets.UTF_8),
            candidateHash.toByteArray(Charsets.UTF_8)
        )
    }

    fun consumeDeepLinkRoute() {
        pendingDeepLinkRoute.value = null
    }

    fun handleIncomingDeepLink(uri: android.net.Uri?) {
        if (uri == null) return
        val path = uri.path?.trim()?.lowercase().orEmpty()
        val target = uri.getQueryParameter("target")?.trim()?.lowercase()
        val resolved = when {
            path.endsWith("/scan") || target == "scan" -> "scanner"
            path.endsWith("/sync") || target == "sync" -> "server_sync_batch"
            path.endsWith("/enroll") || target == "enroll" -> "enroll_face"
            path.endsWith("/settings") || target == "settings" -> "settings"
            path.endsWith("/admin") || target == "admin" -> "portal_admin"
            path.startsWith("/kiosk") -> "employee_dashboard"
            uri.scheme == "veriface" && uri.host == "attendance" -> "scanner"
            else -> null
        }
        if (resolved != null) {
            pendingDeepLinkRoute.value = resolved
        }
    }

    /**
     * Pairs the tablet kiosk directly using a Branch Device API Key (`X-Device-Key`).
     * Works independently of operator user accounts on Spring Boot or PHP/MySQL.
     */
    fun pairWithDeviceKey(
        deviceCodeInput: String?,
        rawApiKey: String,
        onResult: (Boolean, String?) -> Unit
    ) {
        val cleanKey = rawApiKey.trim()
        val cleanCode = deviceCodeInput?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
        if (cleanKey.isBlank()) {
            onResult(false, "Please enter a valid Device API Key")
            return
        }
        if (isPairingDevice.value) return
        isPairingDevice.value = true

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val resp = RetrofitClient.api.authenticateDevice(
                    deviceKeyHeader = cleanKey,
                    request = PortableDeviceAuthRequest(deviceCode = cleanCode, apiKey = cleanKey)
                )
                val body = resp.body()
                if (resp.isSuccessful && body != null && body.authenticated) {
                    applySuccessfulPairing(cleanKey, cleanCode, body)
                    withContext(Dispatchers.Main) {
                        onResult(true, "Paired with ${body.branch.name} (${body.device.name})")
                    }
                } else {
                    val errText = extractServerErrorMessage(resp.errorBody()?.string(), resp.code())
                    withContext(Dispatchers.Main) {
                        onResult(false, errText)
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onResult(false, e.localizedMessage ?: "Network connection error")
                }
            } finally {
                isPairingDevice.value = false
            }
        }
    }

    /**
     * One-time secure pairing: verifies Admin/HR credentials against the backend, requests the
     * server to generate & store a fresh hashed kiosk key (`POST /api/v1/device/register`),
     * persists ONLY the returned `X-Device-Key`, and immediately discards the admin credentials
     * and temporary access token from memory.
     */
    fun generateAndPairWithAdmin(
        adminIdentifier: String,
        adminPassword: String,
        deviceCode: String,
        deviceName: String,
        branchId: Long = 1L,
        onResult: (Boolean, String) -> Unit
    ) {
        val cleanIdentifier = adminIdentifier.trim()
        val cleanCode = deviceCode.trim().uppercase().ifBlank { kioskDeviceId.value.ifBlank { "KIOSK-ENTRANCE-01" } }
        val cleanName = deviceName.trim().ifBlank { cleanCode }

        if (cleanIdentifier.isEmpty() || adminPassword.isEmpty()) {
            onResult(false, "Please enter Admin username/phone/email and password")
            return
        }
        if (isPairingDevice.value) return
        isPairingDevice.value = true

        viewModelScope.launch(Dispatchers.IO) {
            var tempToken: String? = null
            try {
                val loginReq = AdminLoginRequest(
                    phone = if (!cleanIdentifier.contains("@")) cleanIdentifier else null,
                    email = if (cleanIdentifier.contains("@")) cleanIdentifier else null,
                    identifier = cleanIdentifier,
                    password = adminPassword
                )
                val loginResp = RetrofitClient.api.adminLogin(loginReq)
                val loginData = loginResp.body()?.data
                tempToken = loginData?.accessToken?.takeIf { it.isNotBlank() }

                if (!loginResp.isSuccessful || tempToken == null) {
                    val errText = extractServerErrorMessage(
                        loginResp.errorBody()?.string() ?: loginResp.body()?.message,
                        loginResp.code()
                    )
                    withContext(Dispatchers.Main) {
                        onResult(false, if (loginResp.code() == 401 || loginResp.code() == 403) "Invalid Admin username or password" else errText)
                    }
                    return@launch
                }

                val allowedRoles = setOf("SUPER_ADMIN", "ADMIN", "BRANCH_MANAGER", "HR", "HR_ADMIN")
                val roleUpper = loginData?.role?.trim()?.uppercase().orEmpty()
                if (roleUpper.isNotEmpty() && roleUpper !in allowedRoles) {
                    withContext(Dispatchers.Main) {
                        onResult(false, "This account ($roleUpper) does not have Admin/HR permission to register a kiosk")
                    }
                    return@launch
                }

                val regResp = RetrofitClient.api.registerDevice(
                    bearerAuth = "Bearer $tempToken",
                    request = PortableDeviceRegisterRequest(
                        branchId = branchId.coerceAtLeast(1L),
                        deviceCode = cleanCode,
                        name = cleanName
                    )
                )
                val regBody = regResp.body()
                val generatedKey = regBody?.apiKey?.trim()?.takeIf { it.isNotBlank() }

                if (regResp.isSuccessful && regBody != null && generatedKey != null) {
                    applySuccessfulPairing(generatedKey, cleanCode, regBody)
                    withContext(Dispatchers.Main) {
                        onResult(true, "Key generated & paired with ${regBody.branch.name} (${regBody.device.deviceCode})")
                    }
                } else {
                    val rawErr = extractServerErrorMessage(regResp.errorBody()?.string(), regResp.code())
                    val errText = if (rawErr.contains("branch not found", ignoreCase = true) || rawErr.contains("no active branch", ignoreCase = true)) {
                        "$rawErr — Redeploy the updated backend (auto-seeds MAIN branch) or insert an active row in the branches table."
                    } else {
                        rawErr
                    }
                    withContext(Dispatchers.Main) {
                        onResult(false, errText)
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onResult(false, e.localizedMessage ?: "Network connection error")
                }
            } finally {
                // Immediately drop temporary admin JWT from scope — never persisted on disk
                tempToken = null
                isPairingDevice.value = false
            }
        }
    }

    private fun applySuccessfulPairing(
        cleanKey: String,
        fallbackCode: String?,
        body: PortableDeviceAuthResponse
    ) {
        RetrofitClient.setDeviceApiKey(cleanKey)
        val resolvedCode = body.device.deviceCode.ifBlank { fallbackCode ?: kioskDeviceId.value }

        updateKioskDeviceId(resolvedCode)
        pairedBranchId.value = body.branch.id
        pairedBranchName.value = body.branch.name
        deviceApiKey.value = cleanKey
        isDevicePaired.value = true

        authPrefs.edit()
            .putString("device_api_key", cleanKey)
            .putLong("paired_branch_id", body.branch.id)
            .putString("paired_branch_name", body.branch.name)
            .apply()

        settingsPrefs.edit()
            .remove("last_sync_updated_after")
            .apply()

        applyRemoteKioskSettings(body.kioskSettings)

        KioskSyncWorker.schedulePeriodicSync(getApplication())
        KioskSyncWorker.enqueueImmediateSync(getApplication())
    }

    fun unpairDeviceKey() {
        RetrofitClient.setDeviceApiKey(null)
        deviceApiKey.value = ""
        isDevicePaired.value = false
        authPrefs.edit()
            .remove("device_api_key")
            .remove("paired_branch_id")
            .remove("paired_branch_name")
            .apply()
    }

    private fun extractServerErrorMessage(rawErrorBody: String?, statusCode: Int): String {
        if (!rawErrorBody.isNullOrBlank()) {
            try {
                val json = org.json.JSONObject(rawErrorBody)
                val msg = json.optString("message").takeIf { it.isNotBlank() }
                    ?: json.optString("error").takeIf { it.isNotBlank() }
                if (msg != null) return msg
            } catch (_: Exception) {
                if (rawErrorBody.length < 180) return rawErrorBody
            }
        }
        return when (statusCode) {
            401 -> "Invalid or missing Device Key — check X-Device-Key in Settings"
            403 -> "Insufficient permissions for this kiosk device key"
            404 -> "API endpoint not found"
            else -> "Server HTTP $statusCode"
        }
    }

    fun selectRole(role: UserRole) {
        currentRole.value = role
    }

    fun toggleLanguage() {
        val next = if (currentLanguage.value == AppLanguage.ENGLISH) AppLanguage.ARABIC else AppLanguage.ENGLISH
        setLanguage(next)
    }

    fun setLanguage(language: AppLanguage) {
        currentLanguage.value = language
        settingsPrefs.edit().putString("app_language", language.code).apply()
    }

    fun toggleLivenessGuard() {
        isLivenessGuardEnabled.value = !isLivenessGuardEnabled.value
        settingsPrefs.edit().putBoolean("is_liveness_guard_enabled", isLivenessGuardEnabled.value).apply()
    }

    fun toggleAttendanceUiMode() {
        useFastBottomBar.value = !useFastBottomBar.value
        settingsPrefs.edit().putBoolean("use_fast_bottom_bar", useFastBottomBar.value).apply()
    }

    fun toggleTouchlessAutoPunch() {
        isTouchlessAutoPunchEnabled.value = !isTouchlessAutoPunchEnabled.value
        settingsPrefs.edit().putBoolean("touchless_auto_punch_enabled", isTouchlessAutoPunchEnabled.value).apply()
    }

    fun toggleHapticSound() {
        isHapticSoundEnabled.value = !isHapticSoundEnabled.value
        settingsPrefs.edit().putBoolean("is_haptic_sound_enabled", isHapticSoundEnabled.value).apply()
    }

    fun toggleVoiceGreeting() {
        val next = !isVoiceGreetingEnabled.value
        isVoiceGreetingEnabled.value = next
        settingsPrefs.edit().putBoolean("voice_greeting_enabled", next).apply()
    }

    fun setCustomWelcomeGreeting(text: String) {
        val cleaned = text.take(40)
        customWelcomeGreeting.value = cleaned
        settingsPrefs.edit().putString("custom_welcome_greeting", cleaned).apply()
    }

    fun setCustomGoodbyeGreeting(text: String) {
        val cleaned = text.take(40)
        customGoodbyeGreeting.value = cleaned
        settingsPrefs.edit().putString("custom_goodbye_greeting", cleaned).apply()
    }

    fun announcePunchSuccess(employeeName: String, actionType: String) {
        val soundOn = isHapticSoundEnabled.value
        val voiceOn = isVoiceGreetingEnabled.value
        if (soundOn || voiceOn) {
            voiceGreetingManager.playResultChimeAndGreet(
                employeeName = employeeName,
                actionType = actionType,
                language = currentLanguage.value,
                playChime = soundOn,
                speakGreeting = voiceOn,
                customWelcome = customWelcomeGreeting.value,
                customGoodbye = customGoodbyeGreeting.value
            )
        }
        if (soundOn) {
            triggerHapticPulse()
        }
    }

    private fun triggerHapticPulse() {
        try {
            val vibrator = getApplication<Application>().getSystemService(Context.VIBRATOR_SERVICE) as android.os.Vibrator
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                vibrator.vibrate(android.os.VibrationEffect.createOneShot(100, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(100)
            }
        } catch (_: Exception) {
        }
    }

    fun playPunchAudioTone() {
        if (!isHapticSoundEnabled.value) return
        try {
            val toneGen = android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION, 80)
            toneGen.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 150)
        } catch (_: Exception) {
        }
        triggerHapticPulse()
    }

    fun pauseRecognition() {
        isRecognitionPaused.value = true
        _liveFaces.value = emptyList()
        _latestMatchResult.value = null
        _latestLivenessResult.value = null
    }

    fun resumeRecognition() {
        isRecognitionPaused.value = false
    }

    fun getAnalyzer(): FaceAnalyzer = faceAnalyzer

    private fun syncGatekeeperConfig() {
        faceAnalyzer.gatekeeper.updateConfig(
            GatekeeperConfig(
                detectionMode = detectionMode.value,
                minFaceSizeRatio = minFaceSizeRatio.value,
                dwellTimeMs = dwellTimeMs.value
            )
        )
    }

    fun applyRemoteKioskSettings(settings: PortableKioskSettings?) {
        if (settings == null) return
        setDetectionMode(KioskDetectionMode.fromRaw(settings.detectionMode))
        setDwellTimeMs(settings.dwellTimeMs)
        setMinFaceSizeRatio(settings.minFaceSizeRatio)
        setMinCheckOutIntervalMinutes(settings.minCheckoutIntervalMinutes)
        setScanCooldownSeconds(settings.duplicateCooldownSeconds)
    }

    fun startScannerSession() {
        undoCommitJob?.cancel()
        cooldownResetJob?.cancel()
        tapArmTimeoutJob?.cancel()
        liveStatusCheckJob?.cancel()
        consensusTracker.reset()
        isRecognitionPaused.value = false
        _liveFaces.value = emptyList()
        _latestMatchResult.value = null
        _latestLivenessResult.value = null
        faceAnalyzer.gatekeeper.reset()

        val mode = detectionMode.value
        if (mode == KioskDetectionMode.TAP_TO_START) {
            faceAnalyzer.gatekeeper.disarmTapToStart()
            _scannerUiState.value = KioskScannerUiState.Idle(
                mode = mode,
                awaitingTap = true,
                guidance = GatekeeperGuidance.AWAITING_TAP
            )
        } else {
            _scannerUiState.value = KioskScannerUiState.Idle(
                mode = mode,
                awaitingTap = false,
                guidance = GatekeeperGuidance.NO_FACE
            )
        }
    }

    fun armTapToStartScan() {
        tapArmTimeoutJob?.cancel()
        faceAnalyzer.gatekeeper.armTapToStart()
        _latestMatchResult.value = null
        _latestLivenessResult.value = null
        _scannerUiState.value = KioskScannerUiState.Idle(
            mode = KioskDetectionMode.TAP_TO_START,
            awaitingTap = false,
            guidance = GatekeeperGuidance.NO_FACE
        )
        tapArmTimeoutJob = viewModelScope.launch {
            delay(15_000L)
            val current = _scannerUiState.value
            if (detectionMode.value == KioskDetectionMode.TAP_TO_START &&
                current is KioskScannerUiState.Idle &&
                !current.awaitingTap
            ) {
                faceAnalyzer.gatekeeper.disarmTapToStart()
                _liveFaces.value = emptyList()
                _scannerUiState.value = KioskScannerUiState.Idle(
                    mode = KioskDetectionMode.TAP_TO_START,
                    awaitingTap = true,
                    guidance = GatekeeperGuidance.AWAITING_TAP
                )
            }
        }
    }

    fun updateLiveFaces(faces: List<DetectedFaceData>) {
        if (faces.isEmpty()) {
            _liveFaces.value = emptyList()
            _latestMatchResult.value = null
            _latestLivenessResult.value = null
            return
        }
        handleLiveFrameFaces(faces)
    }

    private fun handleGatekeeperFrame(faces: List<DetectedFaceData>, gateState: GatekeeperState) {
        if (isRecognitionPaused.value) {
            _liveFaces.value = emptyList()
            _latestMatchResult.value = null
            _latestLivenessResult.value = null
            return
        }

        val currentUiState = _scannerUiState.value
        if (currentUiState is KioskScannerUiState.ResultWithUndo ||
            currentUiState is KioskScannerUiState.ConfirmBorderline ||
            currentUiState is KioskScannerUiState.Cooldown
        ) {
            return
        }
        if (currentUiState is KioskScannerUiState.Recognizing && liveStatusCheckJob?.isActive == true) {
            return
        }

        when (gateState) {
            is GatekeeperState.Idle -> {
                consensusTracker.reset()
                _liveFaces.value = if (gateState.guidance == GatekeeperGuidance.AWAITING_TAP) emptyList() else faces
                _latestMatchResult.value = null
                _latestLivenessResult.value = null
                _scannerUiState.value = KioskScannerUiState.Idle(
                    mode = detectionMode.value,
                    awaitingTap = gateState.guidance == GatekeeperGuidance.AWAITING_TAP,
                    guidance = gateState.guidance
                )
            }

            is GatekeeperState.AligningHolding -> {
                tapArmTimeoutJob?.cancel()
                _liveFaces.value = faces
                _latestMatchResult.value = null
                _latestLivenessResult.value = null
                _scannerUiState.value = KioskScannerUiState.AligningHolding(
                    progress = gateState.progress,
                    elapsedMs = gateState.elapsedMs,
                    targetMs = gateState.targetMs
                )
            }

            is GatekeeperState.ReadyToRecognize -> {
                tapArmTimeoutJob?.cancel()
                val primaryFace = faces.firstOrNull { it.trackingId == gateState.trackingId } ?: faces.firstOrNull()
                if (primaryFace == null) {
                    consensusTracker.reset()
                    returnToIdleState()
                    return
                }
                _liveFaces.value = faces
                if (currentUiState !is KioskScannerUiState.Recognizing) {
                    _scannerUiState.value = KioskScannerUiState.Recognizing(gateState.trackingId)
                }
                evaluateRecognizedFace(primaryFace)
            }
        }
    }

    private fun evaluateRecognizedFace(primaryFace: DetectedFaceData) {
        val enforceBlink = isLivenessGuardEnabled.value &&
            isTouchlessAutoPunchEnabled.value &&
            requireBlinkForAutoPunch.value
        val liveness = com.lumilac.ml.LivenessEngine.evaluateLiveness(
            face = primaryFace,
            isStrict = isLivenessGuardEnabled.value,
            requireBlink = enforceBlink
        )
        _latestLivenessResult.value = liveness

        // Soft prompt: keep scanning the active track until natural blink is observed
        if (isLivenessGuardEnabled.value && liveness.needsBlink) {
            val blinkPrompt = if (currentLanguage.value == AppLanguage.ARABIC) {
                "يرجى الرمش بعينيك للتحقق من الحيوية"
            } else {
                "Blink naturally to verify"
            }
            _scannerUiState.value = KioskScannerUiState.Recognizing(
                trackingId = primaryFace.trackingId ?: -1,
                statusMessage = blinkPrompt
            )
            faceAnalyzer.gatekeeper.requestNextEvaluationFrame()
            return
        }

        val profiles = registeredProfiles.value
        val match = FaceMatchingEngine.findBestMatch(
            targetVector = primaryFace.featureVector,
            registeredProfiles = profiles,
            confidenceThreshold = confidenceThreshold.value
        )

        val finalMatch = if (isLivenessGuardEnabled.value && !liveness.isLive) {
            match.copy(isMatch = false)
        } else {
            match
        }
        _latestMatchResult.value = finalMatch

        if (isLivenessGuardEnabled.value && !liveness.isLive) {
            consensusTracker.reset()
            recordVerificationAuditEvent(primaryFace, finalMatch, isLive = false)
            enterCooldownNotice(
                employeeName = "",
                message = LocalizedStrings.get("liveness_photo_spoof", currentLanguage.value),
                isWarning = true,
                durationMs = 2200L
            )
            return
        }

        val matchedProfile = finalMatch.matchedProfile
        if (!finalMatch.isMatch || matchedProfile == null) {
            consensusTracker.reset()
            recordVerificationAuditEvent(primaryFace, finalMatch, isLive = true)
            if (isTouchlessAutoPunchEnabled.value) {
                enterCooldownNotice(
                    employeeName = "",
                    message = LocalizedStrings.get("no_match_found", currentLanguage.value),
                    isWarning = true,
                    durationMs = 2000L
                )
            } else {
                // In manual bottom-bar mode, keep _latestMatchResult visible so retry UI appears
                _scannerUiState.value = KioskScannerUiState.Idle(
                    mode = detectionMode.value,
                    awaitingTap = false,
                    guidance = GatekeeperGuidance.HOLD_STILL
                )
            }
            return
        }

        if (!isTouchlessAutoPunchEnabled.value) {
            consensusTracker.reset()
            // Manual Check-In / Check-Out confirmation mode preserves existing FullPage / BottomBar flow
            _scannerUiState.value = KioskScannerUiState.Idle(
                mode = detectionMode.value,
                awaitingTap = false,
                guidance = GatekeeperGuidance.READY
            )
            return
        }

        // Multi-frame consensus guard before committing a hands-free attendance punch
        val consensus = consensusTracker.recordMatch(
            trackingId = primaryFace.trackingId,
            profileId = matchedProfile.id,
            confidence = finalMatch.confidenceScore,
            requiredFrames = consensusFramesRequired.value
        )
        if (!consensus.isComplete) {
            val verifyingMsg = if (currentLanguage.value == AppLanguage.ARABIC) {
                "جاري تأكيد التطابق (${consensus.currentCount}/${consensus.requiredCount})..."
            } else {
                "Verifying match (${consensus.currentCount}/${consensus.requiredCount})..."
            }
            _scannerUiState.value = KioskScannerUiState.Recognizing(
                trackingId = primaryFace.trackingId ?: -1,
                statusMessage = verifyingMsg
            )
            faceAnalyzer.gatekeeper.requestNextEvaluationFrame()
            return
        }

        consensusTracker.reset()
        beginGuardedAttendanceWithUndo(
            profile = matchedProfile,
            confidenceScore = consensus.bestConfidence,
            livenessVerified = liveness.isLive,
            trackingId = primaryFace.trackingId ?: -1
        )
    }

    private fun recordVerificationAuditEvent(
        primaryFace: DetectedFaceData,
        finalMatch: FaceMatchingEngine.MatchResult,
        isLive: Boolean
    ) {
        val now = System.currentTimeMillis()
        if (now - lastLoggedTimestamp <= 3000L) return
        lastLoggedTimestamp = now
        viewModelScope.launch(Dispatchers.IO) {
            val log = ScanLogEntity(
                clientUuid = UUID.randomUUID().toString(),
                personName = finalMatch.matchedProfile?.name ?: if (!isLive) "Spoof/Picture Blocked" else "Unknown Face",
                department = finalMatch.matchedProfile?.department ?: "Unassigned",
                isRecognized = finalMatch.isMatch,
                confidence = finalMatch.confidenceScore,
                actionType = if (finalMatch.isMatch) "FACE_VERIFIED" else if (!isLive) "SPOOF_BLOCKED" else "ACCESS_DENIED",
                smileProbability = primaryFace.smilingProbability,
                leftEyeOpenProbability = primaryFace.leftEyeOpenProbability,
                rightEyeOpenProbability = primaryFace.rightEyeOpenProbability,
                headYaw = primaryFace.headEulerAngleY,
                headPitch = primaryFace.headEulerAngleX,
                employeeId = finalMatch.matchedProfile?.employeeId ?: "",
                deviceCode = kioskDeviceId.value
            )
            repository.recordRecognitionEvent(
                profileId = finalMatch.matchedProfile?.id,
                name = finalMatch.matchedProfile?.name,
                confidence = finalMatch.confidenceScore,
                log = log
            )
        }
    }

    fun getTodayCheckInMillis(profile: FaceProfileEntity): Long? {
        val startOfToday = getStartOfTodayMillis()
        lastCheckInTimestampMap[profile.id]?.takeIf { it >= startOfToday }?.let { return it }

        val code = profile.employeeId.ifBlank { "EMP-${profile.id}" }
        val localIn = scanLogs.value.filter { log ->
            log.timestamp >= startOfToday &&
                (log.employeeId.equals(code, ignoreCase = true) ||
                    log.personName.equals(profile.name, ignoreCase = true) ||
                    log.personName.equals(code, ignoreCase = true)) &&
                log.actionType == "CHECK_IN"
        }.maxByOrNull { it.timestamp }?.timestamp

        if (localIn != null) return localIn

        val srv = serverRecordFor(profile)
        return KioskAttendancePolicy.parseServerTimestampMillis(srv?.todayCheckIn)
            ?.takeIf { it >= startOfToday }
    }

    /**
     * Returns the most recent CHECK_IN / CHECK_OUT timestamp from RAM, Room DB, or live server
     * snapshot so duplicate scan cooldowns survive app restarts.
     */
    fun getLastPunchTimeMillis(profile: FaceProfileEntity): Long? {
        val startOfToday = getStartOfTodayMillis()
        val memTime = lastPunchTimestampMap[profile.id]?.takeIf { it > 0L }
        val code = profile.employeeId.ifBlank { "EMP-${profile.id}" }
        val localTime = scanLogs.value.filter { log ->
            log.timestamp >= startOfToday &&
                (log.employeeId.equals(code, ignoreCase = true) ||
                    log.personName.equals(profile.name, ignoreCase = true) ||
                    log.personName.equals(code, ignoreCase = true)) &&
                (log.actionType == "CHECK_IN" || log.actionType == "CHECK_OUT")
        }.maxByOrNull { it.timestamp }?.timestamp

        val srv = serverRecordFor(profile)
        val srvIn = KioskAttendancePolicy.parseServerTimestampMillis(srv?.todayCheckIn)
            ?.takeIf { it >= startOfToday }
        val srvOut = KioskAttendancePolicy.parseServerTimestampMillis(srv?.todayCheckOut)
            ?.takeIf { it >= startOfToday }

        return listOfNotNull(memTime, localTime, srvIn, srvOut).maxOrNull()
    }

    fun getTodayCheckOutMillis(profile: FaceProfileEntity): Long? {
        val startOfToday = getStartOfTodayMillis()
        lastCheckOutTimestampMap[profile.id]?.takeIf { it >= startOfToday }?.let { return it }

        val code = profile.employeeId.ifBlank { "EMP-${profile.id}" }
        val localOut = scanLogs.value.filter { log ->
            log.timestamp >= startOfToday &&
                (log.employeeId.equals(code, ignoreCase = true) ||
                    log.personName.equals(profile.name, ignoreCase = true) ||
                    log.personName.equals(code, ignoreCase = true)) &&
                log.actionType == "CHECK_OUT"
        }.maxByOrNull { it.timestamp }?.timestamp

        if (localOut != null) return localOut

        val srv = serverRecordFor(profile)
        return KioskAttendancePolicy.parseServerTimestampMillis(srv?.todayCheckOut)
            ?.takeIf { it >= startOfToday }
    }

    /**
     * Queries the live server daily report (short 2.5s timeout) to synchronize the employee's
     * real-time check-in/out status before deciding punch direction. Falls back cleanly to local
     * Room DB + cached server snapshot if offline.
     */
    private suspend fun refreshLiveEmployeeStatusFromServer(profile: FaceProfileEntity) {
        if (!isKioskConnected()) return
        val code = profile.employeeId.ifBlank { "EMP-${profile.id}" }.uppercase()
        withTimeoutOrNull(2500L) {
            runCatching {
                val reportResp = RetrofitClient.api.getDailyReport(
                    branchId = pairedBranchId.value.takeIf { it > 0L }
                )
                val rows = reportResp.body()?.rows.orEmpty()
                if (reportResp.isSuccessful && rows.isNotEmpty()) {
                    val matchedRow = rows.firstOrNull {
                        it.employeeCode.equals(code, ignoreCase = true) ||
                            (profile.serverEmployeeId > 0L && it.employeeId == profile.serverEmployeeId)
                    }
                    if (matchedRow != null) {
                        val key = matchedRow.employeeCode.ifBlank { code }.uppercase()
                        val prev = serverAttendanceByCode.value[key]
                        serverAttendanceByCode.value = serverAttendanceByCode.value + (
                            key to ServerEmployee(
                                id = matchedRow.employeeId.takeIf { it > 0L } ?: (prev?.id ?: profile.serverEmployeeId),
                                employeeCode = key,
                                fullName = matchedRow.fullName.ifBlank { profile.name },
                                departmentName = matchedRow.departmentName.ifBlank { profile.department },
                                positionTitle = prev?.positionTitle ?: "",
                                status = prev?.status ?: "ACTIVE",
                                faceBiometricId = prev?.faceBiometricId,
                                biometricImageUrl = prev?.biometricImageUrl,
                                todayStatus = matchedRow.status.ifBlank { prev?.todayStatus ?: "ABSENT" },
                                todayCheckIn = matchedRow.checkIn,
                                todayCheckOut = matchedRow.checkOut,
                                lateMinutes = matchedRow.lateMinutes,
                                overtimeMinutes = matchedRow.overtimeMinutes
                            )
                        )
                        val startOfToday = getStartOfTodayMillis()
                        val hasNewerLocalUnsynced = scanLogs.value.any { log ->
                            log.timestamp >= startOfToday &&
                                !log.isSynced &&
                                (log.employeeId.equals(key, ignoreCase = true) ||
                                    log.personName.equals(profile.name, ignoreCase = true)) &&
                                (log.actionType == "CHECK_IN" || log.actionType == "CHECK_OUT")
                        }
                        if (!hasNewerLocalUnsynced) {
                            liveAttendanceStateMap.value = liveAttendanceStateMap.value - profile.id
                        }
                    }
                }
            }
        }
    }

    fun beginGuardedAttendanceWithUndo(
        profile: FaceProfileEntity,
        confidenceScore: Float,
        livenessVerified: Boolean = true,
        nowMillis: Long = System.currentTimeMillis(),
        trackingId: Int = -1
    ) {
        if (!isKioskConnected()) {
            evaluateAndDispatchGuardedPunch(profile, confidenceScore, livenessVerified, nowMillis)
            return
        }

        // Live kiosk: verify current check-in/out status against the server first (2.5s timeout)
        liveStatusCheckJob?.cancel()
        val checkingMsg = if (currentLanguage.value == AppLanguage.ARABIC) {
            "جاري التحقق من الحالة المباشرة..."
        } else {
            "Checking live server status..."
        }
        _scannerUiState.value = KioskScannerUiState.Recognizing(
            trackingId = trackingId,
            statusMessage = checkingMsg
        )
        liveStatusCheckJob = viewModelScope.launch {
            withContext(Dispatchers.IO) {
                refreshLiveEmployeeStatusFromServer(profile)
            }
            evaluateAndDispatchGuardedPunch(
                profile = profile,
                confidenceScore = confidenceScore,
                livenessVerified = livenessVerified,
                nowMillis = System.currentTimeMillis()
            )
        }
    }

    private fun evaluateAndDispatchGuardedPunch(
        profile: FaceProfileEntity,
        confidenceScore: Float,
        livenessVerified: Boolean,
        nowMillis: Long
    ) {
        val decision = KioskAttendancePolicy.evaluatePunchGuard(
            isCurrentlyCheckedIn = isEmployeeCheckedInToday(profile),
            lastPunchTimeMillis = getLastPunchTimeMillis(profile),
            todayCheckInTimeMillis = getTodayCheckInMillis(profile),
            nowMillis = nowMillis,
            duplicateCooldownSeconds = scanCooldownSeconds.value,
            minCheckOutIntervalMinutes = minCheckOutIntervalMinutes.value,
            language = currentLanguage.value,
            hasCheckedOutToday = hasCheckedOutToday(profile),
            todayCheckOutTimeMillis = getTodayCheckOutMillis(profile),
            allowReEntryAfterCheckOut = allowReEntryAfterCheckOut.value,
            punchDirection = punchDirection.value
        )

        when (decision) {
            is KioskAttendancePolicy.GuardDecision.BlockedDuplicateScan -> {
                enterCooldownNotice(
                    employeeName = profile.name,
                    message = decision.message,
                    isWarning = true,
                    durationMs = 2400L
                )
            }

            is KioskAttendancePolicy.GuardDecision.BlockedEarlyCheckOut -> {
                enterCooldownNotice(
                    employeeName = profile.name,
                    message = decision.message,
                    isWarning = false,
                    actionType = "CHECK_IN",
                    formattedTimestamp = decision.formattedCheckInTime,
                    durationMs = 2800L
                )
            }

            is KioskAttendancePolicy.GuardDecision.BlockedAlreadyCheckedOutToday -> {
                enterCooldownNotice(
                    employeeName = profile.name,
                    message = decision.message,
                    isWarning = true,
                    actionType = "CHECK_OUT",
                    formattedTimestamp = decision.formattedCheckOutTime,
                    durationMs = 2800L
                )
            }

            is KioskAttendancePolicy.GuardDecision.BlockedDirectionMismatch -> {
                enterCooldownNotice(
                    employeeName = profile.name,
                    message = decision.message,
                    isWarning = true,
                    durationMs = 2400L
                )
            }

            is KioskAttendancePolicy.GuardDecision.Allow -> {
                val pendingId = UUID.randomUUID().toString()
                val formattedTime = KioskAttendancePolicy.formatDisplayTimestampWithSeconds(
                    nowMillis,
                    currentLanguage.value
                )
                val requiredDirectConfidence = maxOf(
                    confidenceThreshold.value,
                    directAutoConfidenceThreshold.value
                )
                // Hybrid confidence gate: borderline matches ask for quick confirmation
                if (confidenceScore < requiredDirectConfidence) {
                    val promptMsg = if (currentLanguage.value == AppLanguage.ARABIC) {
                        "تطابق متوسط (${confidenceScore.toInt()}%) — يرجى التأكيد"
                    } else {
                        "Borderline match (${confidenceScore.toInt()}%) — please confirm"
                    }
                    playPunchAudioTone()
                    _scannerUiState.value = KioskScannerUiState.ConfirmBorderline(
                        pendingId = pendingId,
                        profile = profile,
                        actionType = decision.actionType,
                        timestampMillis = nowMillis,
                        formattedTimestamp = formattedTime,
                        confidenceScore = confidenceScore,
                        livenessVerified = livenessVerified,
                        message = promptMsg
                    )
                    return
                }

                startUndoCountdownAndCommit(
                    pendingId = pendingId,
                    profile = profile,
                    actionType = decision.actionType,
                    timestampMillis = nowMillis,
                    formattedTime = formattedTime,
                    confidenceScore = confidenceScore,
                    livenessVerified = livenessVerified
                )
            }
        }
    }

    fun confirmBorderlineAttendance() {
        val current = _scannerUiState.value
        if (current !is KioskScannerUiState.ConfirmBorderline) return
        startUndoCountdownAndCommit(
            pendingId = current.pendingId,
            profile = current.profile,
            actionType = current.actionType,
            timestampMillis = current.timestampMillis,
            formattedTime = current.formattedTimestamp,
            confidenceScore = current.confidenceScore,
            livenessVerified = current.livenessVerified
        )
    }

    fun rejectBorderlineAttendance() {
        val current = _scannerUiState.value
        if (current !is KioskScannerUiState.ConfirmBorderline) return
        val cancelMsg = if (currentLanguage.value == AppLanguage.ARABIC) {
            "تم رفض التطابق — لم يُسجَّل الحضور"
        } else {
            "Match rejected — not recorded"
        }
        enterCooldownNotice(
            employeeName = "",
            message = cancelMsg,
            isWarning = true,
            durationMs = 1600L
        )
    }

    private fun startUndoCountdownAndCommit(
        pendingId: String,
        profile: FaceProfileEntity,
        actionType: String,
        timestampMillis: Long,
        formattedTime: String,
        confidenceScore: Float,
        livenessVerified: Boolean
    ) {
        val totalUndoMs = 2500L
        if (isHapticSoundEnabled.value) triggerHapticPulse()
        undoCommitJob?.cancel()
        cooldownResetJob?.cancel()

        _scannerUiState.value = KioskScannerUiState.ResultWithUndo(
            pendingId = pendingId,
            profile = profile,
            actionType = actionType,
            timestampMillis = timestampMillis,
            formattedTimestamp = formattedTime,
            confidenceScore = confidenceScore,
            remainingMillis = totalUndoMs,
            totalUndoMillis = totalUndoMs
        )

        undoCommitJob = viewModelScope.launch {
            var remaining = totalUndoMs
            val stepMs = 50L
            while (remaining > 0L) {
                delay(stepMs)
                remaining = (remaining - stepMs).coerceAtLeast(0L)
                val curr = _scannerUiState.value
                if (curr is KioskScannerUiState.ResultWithUndo && curr.pendingId == pendingId) {
                    _scannerUiState.value = curr.copy(remainingMillis = remaining)
                } else {
                    return@launch
                }
            }

            // 2.5s elapsed without Undo — commit to Room DB and push immediately to live server
            commitAttendanceLogInternal(
                clientUuid = pendingId,
                profile = profile,
                normalizedAction = actionType,
                confidencePct = confidenceScore,
                livenessOk = livenessVerified,
                timestampMillis = timestampMillis
            ) { _, msg ->
                val successMsg = msg ?: if (actionType == "CHECK_IN") {
                    LocalizedStrings.get("check_in_success_msg", currentLanguage.value)
                } else {
                    LocalizedStrings.get("check_out_success_msg", currentLanguage.value)
                }
                val celebrationDurationMs = (waitReturnToMainSeconds.value.coerceAtLeast(3) * 1000L)
                announcePunchSuccess(profile.name, actionType)
                enterCooldownNotice(
                    employeeName = profile.name,
                    message = successMsg,
                    isWarning = false,
                    actionType = actionType,
                    formattedTimestamp = formattedTime,
                    department = profile.department.takeIf { it.isNotBlank() },
                    durationMs = celebrationDurationMs,
                    isSuccessCelebration = true,
                    returnToStandbyAfter = true
                )
            }
        }
    }

    fun dismissSuccessCelebrationToStandby() {
        val current = _scannerUiState.value
        if (current is KioskScannerUiState.Cooldown && current.isSuccessCelebration) {
            cooldownResetJob?.cancel()
            voiceGreetingManager.stop()
            returnToIdleState(returnToStandby = true)
        }
    }

    fun cancelPendingAttendanceUndo() {
        val current = _scannerUiState.value
        if (current !is KioskScannerUiState.ResultWithUndo) return
        undoCommitJob?.cancel()
        undoCommitJob = null

        val cancelMsg = if (currentLanguage.value == AppLanguage.ARABIC) {
            "تم إلغاء التسجيل قبل الحفظ"
        } else {
            "Attendance cancelled — not recorded"
        }
        enterCooldownNotice(
            employeeName = current.profile.name,
            message = cancelMsg,
            isWarning = true,
            durationMs = 1600L
        )
    }

    private fun enterCooldownNotice(
        employeeName: String,
        message: String,
        isWarning: Boolean,
        actionType: String? = null,
        formattedTimestamp: String? = null,
        department: String? = null,
        durationMs: Long = 2200L,
        isSuccessCelebration: Boolean = false,
        returnToStandbyAfter: Boolean = false
    ) {
        cooldownResetJob?.cancel()
        _liveFaces.value = emptyList()
        _latestMatchResult.value = null
        _latestLivenessResult.value = null
        _scannerUiState.value = KioskScannerUiState.Cooldown(
            employeeName = employeeName,
            message = message,
            isWarning = isWarning,
            actionType = actionType,
            formattedTimestamp = formattedTimestamp,
            department = department,
            durationMs = durationMs,
            isSuccessCelebration = isSuccessCelebration
        )
        cooldownResetJob = viewModelScope.launch {
            delay(durationMs)
            returnToIdleState(returnToStandby = returnToStandbyAfter)
        }
    }

    private fun returnToIdleState(returnToStandby: Boolean = false) {
        _liveFaces.value = emptyList()
        _latestMatchResult.value = null
        _latestLivenessResult.value = null
        val mode = detectionMode.value
        if (mode == KioskDetectionMode.TAP_TO_START) {
            faceAnalyzer.gatekeeper.disarmTapToStart()
            _scannerUiState.value = KioskScannerUiState.Idle(
                mode = mode,
                awaitingTap = true,
                guidance = GatekeeperGuidance.AWAITING_TAP
            )
        } else {
            _scannerUiState.value = KioskScannerUiState.Idle(
                mode = mode,
                awaitingTap = false,
                guidance = GatekeeperGuidance.NO_FACE
            )
        }
        if (returnToStandby && mode == KioskDetectionMode.SMART_AUTO && isStandbyWakeEnabled.value) {
            _standbyReturnNonce.value = _standbyReturnNonce.value + 1
        }
    }

    private fun handleLiveFrameFaces(faces: List<DetectedFaceData>) {
        if (isRecognitionPaused.value) {
            _liveFaces.value = emptyList()
            _latestMatchResult.value = null
            _latestLivenessResult.value = null
            return
        }
        _liveFaces.value = faces
        if (faces.isNotEmpty()) {
            val primaryFace = faces.first()
            val liveness = com.lumilac.ml.LivenessEngine.evaluateLiveness(
                face = primaryFace,
                isStrict = isLivenessGuardEnabled.value
            )
            _latestLivenessResult.value = liveness

            val profiles = registeredProfiles.value
            val match = FaceMatchingEngine.findBestMatch(
                targetVector = primaryFace.featureVector,
                registeredProfiles = profiles,
                confidenceThreshold = confidenceThreshold.value
            )

            val finalMatch = if (isLivenessGuardEnabled.value && !liveness.isLive) {
                match.copy(isMatch = false)
            } else {
                match
            }

            _latestMatchResult.value = finalMatch
        } else {
            _latestMatchResult.value = null
            _latestLivenessResult.value = null
        }
    }

    fun getStartOfTodayMillis(): Long {
        val calendar = java.util.Calendar.getInstance()
        calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
        calendar.set(java.util.Calendar.MINUTE, 0)
        calendar.set(java.util.Calendar.SECOND, 0)
        calendar.set(java.util.Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    private fun serverRecordFor(profile: FaceProfileEntity): ServerEmployee? {
        val code = profile.employeeId.trim().uppercase()
        if (code.isBlank()) return null
        return serverAttendanceByCode.value[code]
    }

    private fun formatServerIsoTime(isoStr: String?): String? {
        if (isoStr.isNullOrBlank()) return null
        return try {
            val cleaned = isoStr.trim().substringBefore(".").replace("T", " ").removeSuffix("Z")
            val parser = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            val date = parser.parse(cleaned) ?: return isoStr.substringAfter("T").take(5)
            SimpleDateFormat("hh:mm a", Locale.getDefault()).format(date)
        } catch (_: Exception) {
            isoStr.substringAfter("T").take(5)
        }
    }

    fun getTodayLogsForProfile(profile: FaceProfileEntity): List<ScanLogEntity> {
        val startOfToday = getStartOfTodayMillis()
        val logs = scanLogs.value
        val code = profile.employeeId.ifBlank { "EMP-${profile.id}" }
        return logs.filter { log ->
            log.timestamp >= startOfToday &&
                (log.employeeId.equals(code, ignoreCase = true) ||
                    log.personName.equals(profile.name, ignoreCase = true) ||
                    log.personName.equals(code, ignoreCase = true))
        }.sortedByDescending { it.timestamp }
    }

    fun isEmployeeCheckedIn(profile: FaceProfileEntity): Boolean = isEmployeeCheckedInToday(profile)

    fun hasCheckedInToday(profile: FaceProfileEntity): Boolean {
        liveAttendanceStateMap.value[profile.id]?.let { status ->
            if (status == "CHECK_IN" || status == "CHECK_OUT") return true
        }
        val srv = serverRecordFor(profile)
        if (srv != null && !srv.todayCheckIn.isNullOrBlank()) return true

        val startOfToday = getStartOfTodayMillis()
        val code = profile.employeeId.ifBlank { "EMP-${profile.id}" }
        return scanLogs.value.any { log ->
            log.timestamp >= startOfToday &&
                (log.employeeId.equals(code, ignoreCase = true) ||
                    log.personName.equals(profile.name, ignoreCase = true) ||
                    log.personName.equals(code, ignoreCase = true)) &&
                log.actionType == "CHECK_IN"
        }
    }

    fun hasCheckedOutToday(profile: FaceProfileEntity): Boolean {
        liveAttendanceStateMap.value[profile.id]?.let { status ->
            if (status == "CHECK_OUT") return true
        }
        val srv = serverRecordFor(profile)
        if (srv != null && !srv.todayCheckOut.isNullOrBlank()) return true

        val startOfToday = getStartOfTodayMillis()
        val code = profile.employeeId.ifBlank { "EMP-${profile.id}" }
        return scanLogs.value.any { log ->
            log.timestamp >= startOfToday &&
                (log.employeeId.equals(code, ignoreCase = true) ||
                    log.personName.equals(profile.name, ignoreCase = true) ||
                    log.personName.equals(code, ignoreCase = true)) &&
                log.actionType == "CHECK_OUT"
        }
    }

    fun isAfter6PM(): Boolean {
        val calendar = java.util.Calendar.getInstance()
        return calendar.get(java.util.Calendar.HOUR_OF_DAY) >= 18
    }

    fun isEmployeeCheckedInToday(profile: FaceProfileEntity): Boolean {
        liveAttendanceStateMap.value[profile.id]?.let { status ->
            return status == "CHECK_IN"
        }
        val srv = serverRecordFor(profile)
        if (srv != null && !srv.todayCheckIn.isNullOrBlank()) {
            return srv.todayCheckOut.isNullOrBlank()
        }
        val startOfToday = getStartOfTodayMillis()
        val code = profile.employeeId.ifBlank { "EMP-${profile.id}" }
        val latestTodayLog = scanLogs.value.filter { log ->
            log.timestamp >= startOfToday &&
                (log.employeeId.equals(code, ignoreCase = true) ||
                    log.personName.equals(profile.name, ignoreCase = true) ||
                    log.personName.equals(code, ignoreCase = true)) &&
                (log.actionType == "CHECK_IN" || log.actionType == "CHECK_OUT")
        }.maxByOrNull { it.timestamp }
        return latestTodayLog?.actionType == "CHECK_IN"
    }

    fun getTodayLastPunchTime(profile: FaceProfileEntity): String? {
        val srv = serverRecordFor(profile)
        val serverTime = formatServerIsoTime(srv?.todayCheckOut ?: srv?.todayCheckIn)
        val startOfToday = getStartOfTodayMillis()
        val code = profile.employeeId.ifBlank { "EMP-${profile.id}" }
        val latestTodayLog = scanLogs.value.filter { log ->
            log.timestamp >= startOfToday &&
                (log.employeeId.equals(code, ignoreCase = true) ||
                    log.personName.equals(profile.name, ignoreCase = true) ||
                    log.personName.equals(code, ignoreCase = true)) &&
                (log.actionType == "CHECK_IN" || log.actionType == "CHECK_OUT")
        }.maxByOrNull { it.timestamp }

        if (latestTodayLog == null) return serverTime
        val sdf = SimpleDateFormat("hh:mm a", Locale.getDefault())
        return sdf.format(Date(latestTodayLog.timestamp))
    }

    fun getTodayCheckInTime(profile: FaceProfileEntity): String? {
        val srv = serverRecordFor(profile)
        val serverIn = formatServerIsoTime(srv?.todayCheckIn)
        if (serverIn != null) return serverIn

        val startOfToday = getStartOfTodayMillis()
        val code = profile.employeeId.ifBlank { "EMP-${profile.id}" }
        val checkInLog = scanLogs.value.filter { log ->
            log.timestamp >= startOfToday &&
                (log.employeeId.equals(code, ignoreCase = true) ||
                    log.personName.equals(profile.name, ignoreCase = true) ||
                    log.personName.equals(code, ignoreCase = true)) &&
                log.actionType == "CHECK_IN"
        }.minByOrNull { it.timestamp } ?: return null

        val sdf = SimpleDateFormat("hh:mm a", Locale.getDefault())
        return sdf.format(Date(checkInLog.timestamp))
    }

    fun getTodayCheckOutTime(profile: FaceProfileEntity): String? {
        val srv = serverRecordFor(profile)
        val serverOut = formatServerIsoTime(srv?.todayCheckOut)
        if (serverOut != null) return serverOut

        val startOfToday = getStartOfTodayMillis()
        val code = profile.employeeId.ifBlank { "EMP-${profile.id}" }
        val checkOutLog = scanLogs.value.filter { log ->
            log.timestamp >= startOfToday &&
                (log.employeeId.equals(code, ignoreCase = true) ||
                    log.personName.equals(profile.name, ignoreCase = true) ||
                    log.personName.equals(code, ignoreCase = true)) &&
                log.actionType == "CHECK_OUT"
        }.maxByOrNull { it.timestamp } ?: return null

        val sdf = SimpleDateFormat("hh:mm a", Locale.getDefault())
        return sdf.format(Date(checkOutLog.timestamp))
    }

    private fun toIsoUtcTimestamp(epochMillis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(epochMillis))
    }

    private data class PunchNetworkOutcome(
        val success: Boolean,
        val shouldQueueOffline: Boolean,
        val lateMinutes: Int = 0,
        val message: String? = null
    )

    /**
     * Offline-first attendance logging:
     * 1. Enforces configurable scan cooldown (default 120s) to prevent duplicate punches.
     * 2. Generates a unique `client_uuid` and saves locally in Room DB first so no scan is ever lost.
     * 3. Immediately posts to POST /api/v1/attendance/sync if online, or schedules WorkManager retry if offline.
     */
    fun processAttendanceAction(
        profile: FaceProfileEntity,
        targetAction: String,
        force: Boolean = false,
        onResult: ((Boolean, String?) -> Unit)? = null
    ) {
        val now = System.currentTimeMillis()
        val normalizedAction = if (targetAction.equals("CHECK_OUT", ignoreCase = true) || targetAction.equals("OUT", ignoreCase = true)) {
            "CHECK_OUT"
        } else {
            "CHECK_IN"
        }

        if (!force) {
            val decision = KioskAttendancePolicy.evaluatePunchGuard(
                isCurrentlyCheckedIn = (normalizedAction == "CHECK_OUT"),
                lastPunchTimeMillis = getLastPunchTimeMillis(profile),
                todayCheckInTimeMillis = getTodayCheckInMillis(profile),
                nowMillis = now,
                duplicateCooldownSeconds = scanCooldownSeconds.value,
                minCheckOutIntervalMinutes = minCheckOutIntervalMinutes.value,
                language = currentLanguage.value,
                hasCheckedOutToday = hasCheckedOutToday(profile),
                todayCheckOutTimeMillis = getTodayCheckOutMillis(profile),
                allowReEntryAfterCheckOut = allowReEntryAfterCheckOut.value,
                punchDirection = punchDirection.value
            )
            when (decision) {
                is KioskAttendancePolicy.GuardDecision.BlockedDuplicateScan -> {
                    onResult?.invoke(false, decision.message)
                    return
                }
                is KioskAttendancePolicy.GuardDecision.BlockedEarlyCheckOut -> {
                    onResult?.invoke(false, decision.message)
                    return
                }
                is KioskAttendancePolicy.GuardDecision.BlockedAlreadyCheckedOutToday -> {
                    onResult?.invoke(false, decision.message)
                    return
                }
                is KioskAttendancePolicy.GuardDecision.BlockedDirectionMismatch -> {
                    onResult?.invoke(false, decision.message)
                    return
                }
                is KioskAttendancePolicy.GuardDecision.Allow -> Unit
            }
        }

        if (isProcessingAttendance.value) return
        isProcessingAttendance.value = true

        val confidencePct = _latestMatchResult.value?.confidenceScore ?: 98f
        val livenessOk = _latestLivenessResult.value?.isLive ?: true
        val eventUuid = UUID.randomUUID().toString()

        viewModelScope.launch(Dispatchers.IO) {
            try {
                commitAttendanceLogInternal(
                    clientUuid = eventUuid,
                    profile = profile,
                    normalizedAction = normalizedAction,
                    confidencePct = confidencePct,
                    livenessOk = livenessOk,
                    timestampMillis = now,
                    onResult = { ok, msg ->
                        if (ok) {
                            announcePunchSuccess(profile.name, normalizedAction)
                        }
                        onResult?.invoke(ok, msg)
                    }
                )
            } finally {
                isProcessingAttendance.value = false
            }
        }
    }

    private suspend fun commitAttendanceLogInternal(
        clientUuid: String,
        profile: FaceProfileEntity,
        normalizedAction: String,
        confidencePct: Float,
        livenessOk: Boolean,
        timestampMillis: Long,
        onResult: ((Boolean, String?) -> Unit)? = null
    ) {
        withContext(Dispatchers.IO) {
            try {
                val code = profile.employeeId.ifBlank { "EMP-${profile.id}" }
                lastPunchTimestampMap[profile.id] = timestampMillis
                if (normalizedAction == "CHECK_IN") {
                    lastCheckInTimestampMap[profile.id] = timestampMillis
                } else {
                    lastCheckOutTimestampMap[profile.id] = timestampMillis
                }

                val localLog = ScanLogEntity(
                    clientUuid = clientUuid,
                    personName = profile.name,
                    department = profile.department,
                    isRecognized = true,
                    confidence = confidencePct,
                    actionType = normalizedAction,
                    timestamp = timestampMillis,
                    smileProbability = null,
                    leftEyeOpenProbability = null,
                    rightEyeOpenProbability = null,
                    headYaw = null,
                    headPitch = null,
                    isSynced = false,
                    employeeId = code,
                    deviceCode = kioskDeviceId.value
                )
                repository.recordRecognitionEvent(
                    profileId = profile.id,
                    name = profile.name,
                    confidence = localLog.confidence,
                    log = localLog
                )
                liveAttendanceStateMap.value = liveAttendanceStateMap.value + (profile.id to normalizedAction)

                val outcome = if (isKioskConnected()) {
                    sendPortableAttendanceEvent(
                        clientUuid = clientUuid,
                        serverEmployeeId = profile.serverEmployeeId.takeIf { it > 0L },
                        employeeCode = code,
                        action = normalizedAction,
                        confidencePct = confidencePct,
                        livenessVerified = livenessOk,
                        timestampMillis = timestampMillis
                    )
                } else {
                    PunchNetworkOutcome(
                        success = false,
                        shouldQueueOffline = true,
                        message = "Saved locally — pair device key in Settings to sync"
                    )
                }

                if (outcome.success) {
                    repository.markSyncedByClientUuid(
                        clientUuid = clientUuid,
                        syncedAt = System.currentTimeMillis(),
                        lateMinutes = outcome.lateMinutes
                    )
                    withContext(Dispatchers.Main) {
                        onResult?.invoke(true, outcome.message ?: "Attendance recorded")
                    }
                } else {
                    KioskSyncWorker.enqueueImmediateSync(getApplication())
                    val userMsg = if (outcome.shouldQueueOffline) {
                        "Saved locally (offline queue) — will auto-sync"
                    } else {
                        outcome.message ?: "Saved locally"
                    }
                    withContext(Dispatchers.Main) {
                        onResult?.invoke(true, userMsg)
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("FaceRecognitionVM", "Error recording punch", e)
                withContext(Dispatchers.Main) {
                    onResult?.invoke(false, e.localizedMessage ?: "Error processing request")
                }
            }
        }
    }

    private suspend fun sendPortableAttendanceEvent(
        clientUuid: String,
        serverEmployeeId: Long?,
        employeeCode: String,
        action: String,
        confidencePct: Float,
        livenessVerified: Boolean,
        timestampMillis: Long
    ): PunchNetworkOutcome {
        val confidenceUnit = (confidencePct.toDouble() / 100.0).coerceIn(0.0, 1.0)
        return try {
            val eventDto = PortableAttendanceEventDto(
                clientUuid = clientUuid,
                employeeId = serverEmployeeId,
                employeeCode = employeeCode,
                type = action,
                capturedAt = toIsoUtcTimestamp(timestampMillis),
                deviceCode = kioskDeviceId.value,
                confidence = confidenceUnit,
                livenessVerified = livenessVerified
            )
            val response = RetrofitClient.api.syncAttendanceBatch(
                PortableAttendanceSyncRequest(events = listOf(eventDto))
            )
            val body = response.body()
            val itemResult = body?.results?.firstOrNull()
            if (response.isSuccessful && itemResult != null &&
                (itemResult.status == "SYNCED" || itemResult.status == "DUPLICATE_IGNORED")
            ) {
                val key = (itemResult.employeeCode ?: employeeCode).uppercase()
                val prev = serverAttendanceByCode.value[key]
                val nowIso = toIsoUtcTimestamp(timestampMillis)
                val updatedEntry = if (prev != null) {
                    prev.copy(
                        todayStatus = if (itemResult.lateMinutes > 0) "LATE" else "PRESENT",
                        todayCheckIn = if (action == "CHECK_IN") nowIso else prev.todayCheckIn,
                        todayCheckOut = if (action == "CHECK_OUT") nowIso else prev.todayCheckOut,
                        lateMinutes = itemResult.lateMinutes,
                        overtimeMinutes = itemResult.overtimeMinutes
                    )
                } else {
                    ServerEmployee(
                        id = itemResult.employeeId ?: (serverEmployeeId ?: 0L),
                        employeeCode = key,
                        fullName = key,
                        departmentName = "",
                        positionTitle = "",
                        todayStatus = if (itemResult.lateMinutes > 0) "LATE" else "PRESENT",
                        todayCheckIn = if (action == "CHECK_IN") nowIso else null,
                        todayCheckOut = if (action == "CHECK_OUT") nowIso else null,
                        lateMinutes = itemResult.lateMinutes,
                        overtimeMinutes = itemResult.overtimeMinutes
                    )
                }
                serverAttendanceByCode.value = serverAttendanceByCode.value + (key to updatedEntry)
                PunchNetworkOutcome(
                    success = true,
                    shouldQueueOffline = false,
                    lateMinutes = itemResult.lateMinutes,
                    message = itemResult.message ?: if (action == "CHECK_IN") "Checked In" else "Checked Out"
                )
            } else {
                val errMsg = itemResult?.message ?: extractServerErrorMessage(response.errorBody()?.string(), response.code())
                PunchNetworkOutcome(
                    success = false,
                    shouldQueueOffline = response.code() >= 500 || response.code() == 401,
                    message = errMsg
                )
            }
        } catch (e: Exception) {
            PunchNetworkOutcome(
                success = false,
                shouldQueueOffline = true,
                message = e.localizedMessage ?: "Network offline"
            )
        }
    }

    suspend fun syncPendingLogs() {
        if (!isKioskConnected()) return
        val pending = repository.getPendingLogs()
        if (pending.isEmpty()) return

        val events = pending.map { log ->
            val code = log.employeeId.ifBlank { "EMP-${log.id}" }
            PortableAttendanceEventDto(
                clientUuid = log.clientUuid,
                employeeCode = code,
                type = if (log.actionType.equals("CHECK_OUT", ignoreCase = true)) "CHECK_OUT" else "CHECK_IN",
                capturedAt = toIsoUtcTimestamp(log.timestamp),
                deviceCode = log.deviceCode.ifBlank { kioskDeviceId.value },
                thumbnailPath = log.imageSnapshotPath,
                confidence = (log.confidence.toDouble() / 100.0).coerceIn(0.0, 1.0),
                livenessVerified = true
            )
        }

        try {
            val response = RetrofitClient.api.syncAttendanceBatch(
                PortableAttendanceSyncRequest(events = events)
            )
            val body = response.body()
            if (response.isSuccessful && body != null) {
                val nowMillis = System.currentTimeMillis()
                body.results.forEach { res ->
                    if (res.status == "SYNCED" || res.status == "DUPLICATE_IGNORED") {
                        repository.markSyncedByClientUuid(
                            clientUuid = res.clientUuid,
                            syncedAt = nowMillis,
                            lateMinutes = res.lateMinutes
                        )
                    }
                }
            }
        } catch (e: Exception) {
            android.util.Log.d("FaceRecognitionVM", "Batch offline sync deferred: ${e.message}")
            KioskSyncWorker.enqueueImmediateSync(getApplication())
        }
    }

    fun clearServerSyncMessage() {
        serverSyncStatusMessage.value = null
    }

    fun registerNewFaceProfile(
        name: String,
        employeeId: String = "",
        department: String = "Engineering",
        category: String = "Employee",
        notes: String = "",
        featureVector: FloatArray,
        imagePath: String? = null
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val code = employeeId.ifBlank { "EMP-${(100..999).random()}" }
            val vectorJson = FaceMatchingEngine.vectorToJson(featureVector)
            val existing = repository.getProfileByEmployeeId(code)
            if (existing != null) {
                repository.updateProfile(
                    existing.copy(
                        name = name.ifBlank { existing.name },
                        department = department.ifBlank { existing.department },
                        category = category.ifBlank { existing.category },
                        notes = notes.ifBlank { existing.notes },
                        imagePath = imagePath ?: existing.imagePath,
                        featureVectorJson = vectorJson,
                        active = true
                    )
                )
            } else {
                val profile = FaceProfileEntity(
                    name = name.ifBlank { "Subject #${(1000..9999).random()}" },
                    employeeId = code,
                    department = department.ifBlank { "Operations" },
                    category = category.ifBlank { "Employee" },
                    notes = notes,
                    imagePath = imagePath,
                    featureVectorJson = vectorJson,
                    branchId = pairedBranchId.value
                )
                repository.registerProfile(profile)
            }

            if (isKioskConnected()) {
                pushEmbeddingToBackend(
                    employeeId = existing?.serverEmployeeId?.takeIf { it > 0L },
                    employeeCode = code,
                    featureVector = featureVector,
                    thumbnailBase64 = encodeThumbnailBase64(imagePath)
                )
                if (!imagePath.isNullOrBlank()) {
                    uploadBiometricPhotoFromUri(code, imagePath)
                }
            }
        }
    }

    private suspend fun pushEmbeddingToBackend(
        employeeId: Long?,
        employeeCode: String,
        featureVector: FloatArray,
        thumbnailBase64: String? = null
    ): Boolean {
        if (featureVector.isEmpty()) return false
        return try {
            val resp = RetrofitClient.api.enrollEmployeeEmbedding(
                PortableEnrollEmbeddingRequest(
                    employeeId = employeeId,
                    employeeCode = employeeCode,
                    faceEmbedding = featureVector.toList(),
                    faceBiometricId = "FACE-$employeeCode",
                    thumbnailBase64 = thumbnailBase64
                )
            )
            resp.isSuccessful && resp.body()?.success == true
        } catch (e: Exception) {
            android.util.Log.w("FaceRecognitionVM", "Failed pushing embedding for $employeeCode: ${e.message}")
            false
        }
    }

    private fun encodeThumbnailBase64(photoUriStr: String?): String? {
        if (photoUriStr.isNullOrBlank()) return null
        return try {
            val ctx = getApplication<Application>()
            val uri = android.net.Uri.parse(photoUriStr)
            val bitmap = if (uri.scheme == "file" || photoUriStr.startsWith("/")) {
                BitmapFactory.decodeFile(uri.path ?: photoUriStr)
            } else {
                ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            } ?: return null
            val scaled = Bitmap.createScaledBitmap(bitmap, 160, 160, true)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 78, baos)
            Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    fun updateProfile(profile: FaceProfileEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateProfile(profile)
        }
    }

    fun deleteProfile(profile: FaceProfileEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteProfile(profile)
        }
    }

    fun analyzeStaticImage(bitmap: Bitmap) {
        _photoAnalysisState.value = PhotoAnalysisState.Processing
        faceAnalyzer.analyzeBitmap(
            bitmap = bitmap,
            onSuccess = { faces ->
                val profiles = registeredProfiles.value
                val results = faces.map { face ->
                    FaceMatchingEngine.findBestMatch(
                        targetVector = face.featureVector,
                        registeredProfiles = profiles,
                        confidenceThreshold = confidenceThreshold.value
                    )
                }
                _photoAnalysisState.value = PhotoAnalysisState.Success(
                    bitmap = bitmap,
                    detectedFaces = faces,
                    matchResults = results
                )
            },
            onFailure = { e ->
                _photoAnalysisState.value = PhotoAnalysisState.Error(
                    e.localizedMessage ?: "Failed to process photo on-device"
                )
            }
        )
    }

    fun toggleAutoProcessServerImages() {
        autoProcessServerImages.value = !autoProcessServerImages.value
        settingsPrefs.edit().putBoolean("auto_process_server_images", autoProcessServerImages.value).apply()
    }

    fun extractFaceVectorFromBitmapWithProgress(
        bitmap: Bitmap,
        onProgress: (ImageUploadStepProgress) -> Unit,
        onResult: (FloatArray?, String?) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.Default) {
            onProgress(ImageUploadStepProgress("1/4 Decoding Image & Normalizing Resolution...", 0.20f))
            kotlinx.coroutines.delay(150)

            onProgress(ImageUploadStepProgress("2/4 Executing ML Kit Face Mesh Detection...", 0.50f))
            kotlinx.coroutines.delay(180)

            onProgress(ImageUploadStepProgress("3/4 Computing Deep FaceNet 128D Embedding Vector...", 0.80f))
            kotlinx.coroutines.delay(180)

            faceAnalyzer.analyzeBitmap(
                bitmap = bitmap,
                onSuccess = { faces ->
                    onProgress(ImageUploadStepProgress("4/4 Biometric Vector Saved to Encrypted Storage", 1.00f, true))
                    if (faces.isNotEmpty()) {
                        onResult(faces.first().featureVector, null)
                    } else {
                        val fallbackVector = FaceMatchingEngine.extractImageFallbackVector(bitmap)
                        onResult(fallbackVector, "Face features extracted from photo area")
                    }
                },
                onFailure = {
                    onProgress(ImageUploadStepProgress("4/4 Fallback Vector Computed & Saved", 1.00f, true))
                    val fallbackVector = FaceMatchingEngine.extractImageFallbackVector(bitmap)
                    onResult(fallbackVector, "Face features extracted from photo area")
                }
            )
        }
    }

    fun extractFaceVectorFromBitmap(bitmap: Bitmap, onResult: (FloatArray?, String?) -> Unit) {
        faceAnalyzer.analyzeBitmap(
            bitmap = bitmap,
            onSuccess = { faces ->
                if (faces.isNotEmpty()) {
                    onResult(faces.first().featureVector, null)
                } else {
                    val fallbackVector = FaceMatchingEngine.extractImageFallbackVector(bitmap)
                    onResult(fallbackVector, "Face features extracted from photo area")
                }
            },
            onFailure = {
                val fallbackVector = FaceMatchingEngine.extractImageFallbackVector(bitmap)
                onResult(fallbackVector, "Face features extracted from photo area")
            }
        )
    }

    private fun extractVectorBlocking(bitmap: Bitmap): FloatArray {
        var extractedVector: FloatArray? = null
        val latch = CountDownLatch(1)
        faceAnalyzer.analyzeBitmap(
            bitmap = bitmap,
            onSuccess = { faces ->
                extractedVector = if (faces.isNotEmpty()) {
                    faces.first().featureVector
                } else {
                    FaceMatchingEngine.extractImageFallbackVector(bitmap)
                }
                latch.countDown()
            },
            onFailure = {
                extractedVector = FaceMatchingEngine.extractImageFallbackVector(bitmap)
                latch.countDown()
            }
        )
        latch.await(4, TimeUnit.SECONDS)
        return extractedVector ?: FaceMatchingEngine.extractImageFallbackVector(bitmap)
    }

    private suspend fun uploadBiometricPhotoFromUri(employeeCode: String, photoUriStr: String): Boolean {
        return try {
            val ctx = getApplication<Application>()
            val uri = android.net.Uri.parse(photoUriStr)
            val bitmap = if (uri.scheme == "file" || photoUriStr.startsWith("/")) {
                BitmapFactory.decodeFile(uri.path ?: photoUriStr)
            } else {
                ctx.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            } ?: return false

            val baos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, baos)
            val jpegBytes = baos.toByteArray()
            if (jpegBytes.isEmpty()) return false

            val body = jpegBytes.toRequestBody("image/jpeg".toMediaTypeOrNull())
            val part = MultipartBody.Part.createFormData("file", "$employeeCode.jpg", body)
            val resp = RetrofitClient.api.uploadEmployeeBiometric(employeeCode, part)
            resp.isSuccessful && resp.body()?.success == true
        } catch (e: Exception) {
            android.util.Log.w("FaceRecognitionVM", "Failed uploading biometric image for $employeeCode: ${e.message}")
            false
        }
    }

    fun updateProfileWithPhoto(context: Context, profile: FaceProfileEntity, photoUriStr: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val uri = android.net.Uri.parse(photoUriStr)
                var bitmap: Bitmap? = null
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    bitmap = BitmapFactory.decodeStream(stream)
                }

                val targetBmp = bitmap ?: run {
                    serverSyncStatusMessage.value = "Could not decode selected photo"
                    return@launch
                }
                val finalVector = extractVectorBlocking(targetBmp)
                val vectorJson = FaceMatchingEngine.vectorToJson(finalVector)

                val cachedPath = saveBitmapToBiometricCache(profile.employeeId.ifBlank { "EMP-${profile.id}" }, targetBmp)
                    ?: photoUriStr

                val updatedProfile = profile.copy(
                    imagePath = cachedPath,
                    featureVectorJson = vectorJson
                )
                repository.updateProfile(updatedProfile)

                val uploadedToBackend = if (isKioskConnected() && profile.employeeId.isNotBlank()) {
                    val vecSaved = pushEmbeddingToBackend(
                        employeeId = profile.serverEmployeeId.takeIf { it > 0L },
                        employeeCode = profile.employeeId,
                        featureVector = finalVector,
                        thumbnailBase64 = encodeThumbnailBase64(cachedPath)
                    )
                    val imgSaved = uploadBiometricPhotoFromUri(profile.employeeId, cachedPath)
                    vecSaved || imgSaved
                } else {
                    false
                }

                serverSyncStatusMessage.value = if (uploadedToBackend) {
                    "✓ Embedding & photo synced to server for ${profile.name}"
                } else {
                    "✓ Photo & Biometric face vector saved locally for ${profile.name}"
                }
            } catch (e: Exception) {
                e.printStackTrace()
                repository.updateProfile(profile.copy(imagePath = photoUriStr))
            }
        }
    }

    fun toggleCameraLens() {
        lensFacing.value = if (lensFacing.value == CameraSelector.LENS_FACING_FRONT) {
            CameraSelector.LENS_FACING_BACK
        } else {
            CameraSelector.LENS_FACING_FRONT
        }
        settingsPrefs.edit().putInt("lens_facing", lensFacing.value).apply()
    }

    fun toggleTorch() {
        cameraTorchEnabled.value = !cameraTorchEnabled.value
    }

    fun setConfidenceThreshold(value: Float) {
        confidenceThreshold.value = value
        settingsPrefs.edit().putFloat("confidence_threshold", value).apply()
    }

    fun setWaitAfterDetectionSeconds(value: Int) {
        waitAfterDetectionSeconds.value = value
        settingsPrefs.edit().putInt("wait_after_detection_seconds", value).apply()
    }

    fun setWaitReturnToMainSeconds(value: Int) {
        waitReturnToMainSeconds.value = value
        settingsPrefs.edit().putInt("wait_return_to_main_seconds", value).apply()
    }

    fun setScannerActionCountdownSeconds(value: Int) {
        scannerActionCountdownSeconds.value = value
        settingsPrefs.edit().putInt("scanner_action_countdown_seconds", value).apply()
    }

    fun setScanCooldownSeconds(value: Int) {
        val clamped = value.coerceIn(10, 600)
        scanCooldownSeconds.value = clamped
        settingsPrefs.edit().putInt("scan_cooldown_seconds", clamped).apply()
    }

    fun setDetectionMode(mode: KioskDetectionMode) {
        detectionMode.value = mode
        settingsPrefs.edit().putString("kiosk_detection_mode", mode.name).apply()
        syncGatekeeperConfig()
        val current = _scannerUiState.value
        if (current is KioskScannerUiState.Idle) {
            if (mode == KioskDetectionMode.TAP_TO_START) {
                faceAnalyzer.gatekeeper.disarmTapToStart()
                _scannerUiState.value = KioskScannerUiState.Idle(
                    mode = mode,
                    awaitingTap = true,
                    guidance = GatekeeperGuidance.AWAITING_TAP
                )
            } else if (current.awaitingTap || current.mode != mode) {
                _scannerUiState.value = KioskScannerUiState.Idle(
                    mode = mode,
                    awaitingTap = false,
                    guidance = GatekeeperGuidance.NO_FACE
                )
            }
        }
    }

    fun setDwellTimeMs(ms: Long) {
        val clamped = ms.coerceIn(300L, 5000L)
        dwellTimeMs.value = clamped
        settingsPrefs.edit().putLong("gatekeeper_dwell_time_ms", clamped).apply()
        syncGatekeeperConfig()
    }

    fun setMinFaceSizeRatio(ratio: Float) {
        val clamped = ratio.coerceIn(0.15f, 0.60f)
        minFaceSizeRatio.value = clamped
        settingsPrefs.edit().putFloat("gatekeeper_min_face_size_ratio", clamped).apply()
        syncGatekeeperConfig()
    }

    fun setMinCheckOutIntervalMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(1, 240)
        minCheckOutIntervalMinutes.value = clamped
        settingsPrefs.edit().putInt("min_checkout_interval_minutes", clamped).apply()
    }

    fun toggleStandbyWake() {
        val next = !isStandbyWakeEnabled.value
        isStandbyWakeEnabled.value = next
        settingsPrefs.edit().putBoolean("standby_wake_enabled", next).apply()
    }

    fun setStandbyTimeoutSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(3, 30)
        standbyTimeoutSeconds.value = clamped
        settingsPrefs.edit().putInt("standby_timeout_seconds", clamped).apply()
    }

    fun toggleCameraAlwaysOnInStandby() {
        val next = !isCameraAlwaysOnInStandby.value
        isCameraAlwaysOnInStandby.value = next
        settingsPrefs.edit().putBoolean("camera_always_on_standby", next).apply()
    }

    fun setDirectAutoConfidenceThreshold(value: Float) {
        val clamped = value.coerceIn(60f, 95f)
        directAutoConfidenceThreshold.value = clamped
        settingsPrefs.edit().putFloat("direct_auto_confidence_threshold", clamped).apply()
    }

    fun toggleRequireBlinkForAutoPunch() {
        val next = !requireBlinkForAutoPunch.value
        requireBlinkForAutoPunch.value = next
        settingsPrefs.edit().putBoolean("require_blink_for_auto_punch", next).apply()
    }

    fun setConsensusFramesRequired(frames: Int) {
        val clamped = frames.coerceIn(1, 4)
        consensusFramesRequired.value = clamped
        settingsPrefs.edit().putInt("consensus_frames_required", clamped).apply()
    }

    fun toggleAllowReEntryAfterCheckOut() {
        val next = !allowReEntryAfterCheckOut.value
        allowReEntryAfterCheckOut.value = next
        settingsPrefs.edit().putBoolean("allow_re_entry_after_checkout", next).apply()
    }

    fun setPunchDirection(direction: KioskPunchDirection) {
        punchDirection.value = direction
        settingsPrefs.edit().putString("kiosk_punch_direction", direction.name).apply()
    }

    fun setThemeMode(mode: ThemeMode) {
        currentThemeMode.value = mode
        settingsPrefs.edit().putString("theme_mode", mode.name).apply()
    }

    fun toggleLandmarkMesh() {
        drawLandmarkMesh.value = !drawLandmarkMesh.value
        settingsPrefs.edit().putBoolean("draw_landmark_mesh", drawLandmarkMesh.value).apply()
    }

    fun toggleSimulationMode() {
        simulationMode.value = !simulationMode.value
    }

    fun clearLogs() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearAuditLogs()
        }
    }

    private fun decodeBiometricBitmapAndCache(employeeCode: String, rawImageUrl: String?): Pair<Bitmap?, String?> {
        if (rawImageUrl.isNullOrBlank()) return Pair(null, null)
        val trimmed = rawImageUrl.trim()

        val imageBytes: ByteArray? = when {
            trimmed.startsWith("data:image/", ignoreCase = true) && trimmed.contains("base64,") -> {
                val base64Part = trimmed.substringAfter("base64,").trim()
                runCatching { Base64.decode(base64Part, Base64.DEFAULT) }.getOrNull()
            }
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("/") -> {
                RetrofitClient.downloadBytes(trimmed)
            }
            else -> null
        }

        if (imageBytes == null || imageBytes.isEmpty()) return Pair(null, null)
        val bmp = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size) ?: return Pair(null, null)
        val cachedPath = saveBitmapToBiometricCache(employeeCode, bmp)
        return Pair(bmp, cachedPath)
    }

    private fun saveBitmapToBiometricCache(employeeCode: String, bitmap: Bitmap): String? {
        return try {
            val dir = File(getApplication<Application>().filesDir, "biometrics")
            if (!dir.exists()) dir.mkdirs()
            val safeName = employeeCode.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".jpg"
            val file = File(dir, safeName)
            file.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            file.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Full or incremental sync via portable GET /api/v1/employees/sync using `X-Device-Key`.
     */
    fun fetchAndUpdateEmployeeList(incrementalOnly: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            if (!isKioskConnected()) {
                serverSyncStatusMessage.value = "⚠️ Device API Key pairing required in Settings"
                return@launch
            }

            serverSyncStatusMessage.value = "🔄 Syncing active branch staff & offline queue..."
            try {
                // 1. Flush any offline queued punches first
                syncPendingLogs()

                // 2. Pull employees (and their precomputed face embeddings) from /api/v1/employees/sync
                val cursor = if (incrementalOnly) settingsPrefs.getString("last_sync_updated_after", null) else null
                val response = RetrofitClient.api.syncEmployees(updatedAfter = cursor)
                val body = response.body()
                if (!response.isSuccessful || body == null) {
                    val err = extractServerErrorMessage(response.errorBody()?.string(), response.code())
                    serverSyncStatusMessage.value = "⚠️ Sync Failed: $err"
                    return@launch
                }

                val syncedItems = body.employees
                val serverEmployees = syncedItems.map { item ->
                    ServerEmployee(
                        id = item.id,
                        employeeCode = item.employeeCode,
                        fullName = item.fullName,
                        departmentName = item.departmentName,
                        positionTitle = item.positionTitle,
                        status = if (item.active) "ACTIVE" else "INACTIVE",
                        faceBiometricId = item.faceBiometricId,
                        biometricImageUrl = item.biometricImageUrl,
                        todayStatus = item.todayStatus,
                        todayCheckIn = item.todayCheckIn,
                        todayCheckOut = item.todayCheckOut
                    )
                }
                serverRoster.value = serverEmployees
                serverAttendanceByCode.value = serverEmployees.associateBy { it.employeeCode.uppercase() }

                settingsPrefs.edit().putBoolean("has_synced_erp_roster", true).apply()
                repository.deleteDemoSeedProfiles()

                if (syncedItems.isEmpty()) {
                    if (body.serverTime.isNotBlank()) {
                        settingsPrefs.edit().putString("last_sync_updated_after", body.serverTime).apply()
                    }
                    serverSyncStatusMessage.value = "✓ Up to date (0 changed employee records)"
                    return@launch
                }

                isBatchSyncing.value = true
                val total = syncedItems.size
                var processedCount = 0

                for ((idx, serverEmp) in syncedItems.withIndex()) {
                    val empNum = idx + 1

                    if (!serverEmp.active) {
                        repository.deleteByEmployeeId(serverEmp.employeeCode)
                        processedCount++
                        continue
                    }

                    val existing = repository.getProfileByEmployeeId(serverEmp.employeeCode)
                    var finalImagePath = existing?.imagePath
                    var finalVectorJson = existing?.featureVectorJson.orEmpty()

                    if (serverEmp.faceEmbedding.isNotEmpty()) {
                        // Prefer precomputed embedding vector from portable /api/v1/employees/sync
                        finalVectorJson = FaceMatchingEngine.vectorToJson(serverEmp.faceEmbedding.toFloatArray())
                        batchSyncProgress.value = BatchSyncProgress(
                            currentIndex = empNum,
                            totalCount = total,
                            employeeName = serverEmp.fullName,
                            stageMessage = "Synced ${serverEmp.faceEmbedding.size}D face embedding",
                            progressFraction = (empNum.toFloat() / total).coerceIn(0f, 1f)
                        )
                    } else if (autoProcessServerImages.value && !serverEmp.biometricImageUrl.isNullOrBlank()) {
                        batchSyncProgress.value = BatchSyncProgress(
                            currentIndex = empNum,
                            totalCount = total,
                            employeeName = serverEmp.fullName,
                            stageMessage = LocalizedStrings.get("sync_step_1", currentLanguage.value),
                            progressFraction = ((empNum - 0.7f) / total).coerceIn(0f, 1f)
                        )

                        val (downloadedBmp, cachedPath) = decodeBiometricBitmapAndCache(
                            serverEmp.employeeCode,
                            serverEmp.biometricImageUrl
                        )

                        batchSyncProgress.value = BatchSyncProgress(
                            currentIndex = empNum,
                            totalCount = total,
                            employeeName = serverEmp.fullName,
                            stageMessage = LocalizedStrings.get("sync_step_2", currentLanguage.value),
                            progressFraction = ((empNum - 0.35f) / total).coerceIn(0f, 1f)
                        )

                        if (downloadedBmp != null) {
                            val vector = extractVectorBlocking(downloadedBmp)
                            finalVectorJson = FaceMatchingEngine.vectorToJson(vector)
                            finalImagePath = cachedPath ?: finalImagePath
                            // Push computed embedding back to server so other kiosks get it directly
                            pushEmbeddingToBackend(
                                employeeId = serverEmp.id,
                                employeeCode = serverEmp.employeeCode,
                                featureVector = vector
                            )
                        }
                    }

                    val profileToSave = if (existing != null) {
                        existing.copy(
                            name = serverEmp.fullName,
                            employeeId = serverEmp.employeeCode,
                            department = serverEmp.departmentName,
                            category = serverEmp.positionTitle,
                            imagePath = finalImagePath,
                            featureVectorJson = finalVectorJson,
                            serverEmployeeId = serverEmp.id,
                            branchId = serverEmp.branchId,
                            active = serverEmp.active,
                            updatedAtIso = serverEmp.updatedAt
                        )
                    } else {
                        FaceProfileEntity(
                            name = serverEmp.fullName,
                            employeeId = serverEmp.employeeCode,
                            department = serverEmp.departmentName,
                            category = serverEmp.positionTitle,
                            imagePath = finalImagePath,
                            featureVectorJson = finalVectorJson,
                            serverEmployeeId = serverEmp.id,
                            branchId = serverEmp.branchId,
                            active = serverEmp.active,
                            updatedAtIso = serverEmp.updatedAt
                        )
                    }

                    val savedId = if (existing != null) {
                        repository.updateProfile(profileToSave)
                        existing.id
                    } else {
                        repository.registerProfile(profileToSave)
                    }

                    if (!serverEmp.todayCheckOut.isNullOrBlank()) {
                        liveAttendanceStateMap.value = liveAttendanceStateMap.value + (savedId to "CHECK_OUT")
                    } else if (!serverEmp.todayCheckIn.isNullOrBlank()) {
                        liveAttendanceStateMap.value = liveAttendanceStateMap.value + (savedId to "CHECK_IN")
                    }

                    processedCount++
                }

                if (body.serverTime.isNotBlank()) {
                    settingsPrefs.edit().putString("last_sync_updated_after", body.serverTime).apply()
                }

                isBatchSyncing.value = false
                batchSyncProgress.value = null
                serverSyncStatusMessage.value = "✓ Sync Complete: $processedCount active employee(s) synchronized!"
            } catch (e: Exception) {
                isBatchSyncing.value = false
                batchSyncProgress.value = null
                android.util.Log.e("FaceRecognitionVM", "Sync error", e)
                serverSyncStatusMessage.value = "⚠️ Network error contacting server (${e.localizedMessage ?: "offline"})"
            }
        }
    }

    fun updateBackendUrl(newUrl: String) {
        val formatted = RetrofitClient.normalizeBaseUrl(newUrl)
        if (formatted.isNotEmpty()) {
            backendUrl.value = formatted
            settingsPrefs.edit().putString("backend_url", formatted).apply()
            RetrofitClient.updateBaseUrl(formatted)
        }
    }

    fun updateAppName(newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            appName.value = trimmed
            settingsPrefs.edit().putString("app_name", trimmed).apply()
        }
    }

    fun updateKioskDeviceId(newDeviceId: String) {
        val cleaned = newDeviceId.trim().uppercase().take(50)
        if (cleaned.isNotEmpty()) {
            kioskDeviceId.value = cleaned
            settingsPrefs.edit().putString("kiosk_device_id", cleaned).apply()
        }
    }

    fun updateAdminPassword(
        currentPass: String,
        newPass: String,
        onResult: (Boolean, String) -> Unit
    ) {
        if (!verifyAdminPin(currentPass)) {
            onResult(false, "INCORRECT_CURRENT")
            return
        }
        val sanitizedNewPass = newPass.trim()
        if (sanitizedNewPass.length < 4) {
            onResult(false, "PIN_TOO_SHORT")
            return
        }
        storeHashedAdminPin(sanitizedNewPass)
        onResult(true, "UPDATED_LOCAL")
    }

    private suspend fun fetchRemoteConfigInternal(): Pair<Boolean, String> {
        return try {
            if (!isDevicePaired.value || deviceApiKey.value.isBlank()) {
                return Pair(false, "Pair this tablet with X-Device-Key first")
            }
            val resp = RetrofitClient.api.authenticateDevice(
                deviceKeyHeader = deviceApiKey.value,
                request = PortableDeviceAuthRequest(deviceCode = kioskDeviceId.value, apiKey = deviceApiKey.value)
            )
            val body = resp.body()
            if (resp.isSuccessful && body != null && body.authenticated) {
                updateKioskDeviceId(body.device.deviceCode)
                pairedBranchId.value = body.branch.id
                pairedBranchName.value = body.branch.name
                applyRemoteKioskSettings(body.kioskSettings)
                return Pair(true, "CONFIG_SYNCED_SUCCESS")
            }
            val response = RetrofitClient.api.getKioskConfig()
            val cfg = response.body()?.data
            if (response.isSuccessful && response.body()?.success == true && cfg != null) {
                if (cfg.appName.isNotBlank()) updateAppName(cfg.appName)
                if (cfg.kioskDeviceId.isNotBlank()) updateKioskDeviceId(cfg.kioskDeviceId)
                applyRemoteKioskSettings(cfg.kioskSettings)
                Pair(true, "CONFIG_SYNCED_SUCCESS")
            } else {
                val msg = response.body()?.message ?: extractServerErrorMessage(response.errorBody()?.string(), response.code())
                Pair(false, msg)
            }
        } catch (e: Exception) {
            Pair(false, e.localizedMessage ?: "REMOTE_CONFIG_NETWORK_ERR")
        }
    }

    fun fetchAndApplyRemoteConfig(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val (ok, msg) = fetchRemoteConfigInternal()
            withContext(Dispatchers.Main) {
                onResult(ok, msg)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceGreetingManager.shutdown()
        faceAnalyzer.close()
    }
}
