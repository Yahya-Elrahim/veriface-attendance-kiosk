package com.lumilac.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.lumilac.data.FaceProfileEntity
import com.lumilac.ml.GatekeeperGuidance
import com.lumilac.ml.KioskDetectionMode
import com.lumilac.ml.KioskScannerUiState
import com.lumilac.ui.components.enrollment.EnrollFaceDialog
import com.lumilac.ui.components.scanner.AttendanceSuccessOverlay
import com.lumilac.ui.components.scanner.CameraPermissionScreen
import com.lumilac.ui.components.scanner.ConfirmBorderlineMatchCard
import com.lumilac.ui.components.scanner.CooldownNoticeCard
import com.lumilac.ui.components.scanner.FaceOverlayCanvas
import com.lumilac.ui.components.scanner.FastBottomVerificationCard
import com.lumilac.ui.components.scanner.FullPageAttendanceActionScreen
import com.lumilac.ui.components.scanner.KioskStandbyOverlay
import com.lumilac.ui.components.scanner.ResultWithUndoCard
import com.lumilac.ui.components.scanner.TapToStartScanOverlay
import com.lumilac.ui.theme.AmberWarning
import com.lumilac.ui.theme.CameraHudBorder
import com.lumilac.ui.theme.CameraHudSurface
import com.lumilac.ui.theme.GlowingGreenSuccess
import com.lumilac.ui.theme.GoldAccentSoft
import com.lumilac.ui.theme.JetBrainsMonoFamily
import com.lumilac.ui.viewmodel.FaceRecognitionViewModel
import com.lumilac.util.AppLanguage
import com.lumilac.util.LocalAppLanguage
import com.lumilac.util.LocalizedStrings
import kotlinx.coroutines.delay
import java.util.concurrent.Executors

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun CameraScanScreen(
    viewModel: FaceRecognitionViewModel,
    onNavigateBack: () -> Unit,
    onOpenAdmin: (() -> Unit)? = null,
    isKioskRoot: Boolean = false,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val cameraPermissionState = rememberPermissionState(Manifest.permission.CAMERA)
    val liveFaces by viewModel.liveFaces.collectAsStateWithLifecycle()
    val matchResult by viewModel.latestMatchResult.collectAsStateWithLifecycle()
    val scannerUiState by viewModel.scannerUiState.collectAsStateWithLifecycle()
    val detectionMode by viewModel.detectionMode.collectAsStateWithLifecycle()
    val drawMesh by viewModel.drawLandmarkMesh.collectAsStateWithLifecycle()
    val confidenceThreshold by viewModel.confidenceThreshold.collectAsStateWithLifecycle()
    val lensFacing by viewModel.lensFacing.collectAsStateWithLifecycle()
    val isTorchEnabled by viewModel.cameraTorchEnabled.collectAsStateWithLifecycle()
    val isProcessingAttendance by viewModel.isProcessingAttendance.collectAsStateWithLifecycle()
    val waitAfterDetectionSeconds by viewModel.waitAfterDetectionSeconds.collectAsStateWithLifecycle()
    val waitReturnToMainSeconds by viewModel.waitReturnToMainSeconds.collectAsStateWithLifecycle()
    val scannerActionCountdownSeconds by viewModel.scannerActionCountdownSeconds.collectAsStateWithLifecycle()
    val livenessResult by viewModel.latestLivenessResult.collectAsStateWithLifecycle()
    val isLivenessGuardEnabled by viewModel.isLivenessGuardEnabled.collectAsStateWithLifecycle()
    val useFastBottomBar by viewModel.useFastBottomBar.collectAsStateWithLifecycle()
    val isTouchlessAutoPunch by viewModel.isTouchlessAutoPunchEnabled.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val isStandbyWakeEnabled by viewModel.isStandbyWakeEnabled.collectAsStateWithLifecycle()
    val standbyTimeoutSeconds by viewModel.standbyTimeoutSeconds.collectAsStateWithLifecycle()
    val isCameraAlwaysOnInStandby by viewModel.isCameraAlwaysOnInStandby.collectAsStateWithLifecycle()
    val isVoiceGreetingEnabled by viewModel.isVoiceGreetingEnabled.collectAsStateWithLifecycle()
    val customWelcomeGreeting by viewModel.customWelcomeGreeting.collectAsStateWithLifecycle()
    val customGoodbyeGreeting by viewModel.customGoodbyeGreeting.collectAsStateWithLifecycle()
    val standbyReturnNonce by viewModel.standbyReturnNonce.collectAsStateWithLifecycle()
    val kioskDeviceId by viewModel.kioskDeviceId.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val sensorManager = remember(context) { context.getSystemService(SensorManager::class.java) }
    val proximitySensor = remember(sensorManager) { sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY) }
    val hasProximitySensor = proximitySensor != null

    val hostView = LocalView.current
    DisposableEffect(hostView) {
        val previousKeepScreenOn = hostView.keepScreenOn
        hostView.keepScreenOn = true
        onDispose { hostView.keepScreenOn = previousKeepScreenOn }
    }

    var showEnrollDialog by remember { mutableStateOf(false) }
    var hasProcessedManualMatch by remember { mutableStateOf(false) }

    val match = matchResult
    val matchedProfile = match?.matchedProfile

    var showActionPanelProfile by remember { mutableStateOf<FaceProfileEntity?>(null) }
    var actionCompletedMessage by remember { mutableStateOf<String?>(null) }
    var actionCompletedIsCheckIn by remember { mutableStateOf(true) }
    var countdownSeconds by remember(scannerActionCountdownSeconds) { mutableStateOf(scannerActionCountdownSeconds) }

    // Standby state: camera stays completely OFF until woken by proximity sensor or tap
    // (unless admin explicitly enables Always-On Camera in Settings for plugged-in kiosks).
    val useStandbyMode = detectionMode == KioskDetectionMode.SMART_AUTO && isStandbyWakeEnabled
    var isAwakeForPerson by remember(useStandbyMode) { mutableStateOf(!useStandbyMode) }
    var manualWakeNonce by remember { mutableStateOf(0) }

    val hasActiveInteraction = liveFaces.isNotEmpty() ||
        scannerUiState !is KioskScannerUiState.Idle ||
        showActionPanelProfile != null ||
        showEnrollDialog

    LaunchedEffect(useStandbyMode, hasActiveInteraction, manualWakeNonce, standbyTimeoutSeconds) {
        if (!useStandbyMode) {
            isAwakeForPerson = true
            return@LaunchedEffect
        }
        if (hasActiveInteraction) {
            isAwakeForPerson = true
        } else if (isAwakeForPerson) {
            delay(standbyTimeoutSeconds.coerceIn(3, 30) * 1000L)
            isAwakeForPerson = false
            viewModel.startScannerSession()
        }
    }

    // Immediately drop back into dark Standby once a success celebration finishes (no extra idle wait)
    LaunchedEffect(standbyReturnNonce) {
        if (standbyReturnNonce > 0 && useStandbyMode) {
            isAwakeForPerson = false
        }
    }

    val isStandbyVisible = useStandbyMode && !isAwakeForPerson && !hasActiveInteraction

    // Real hardware proximity sensor wakes the closed camera with zero idle camera power
    DisposableEffect(sensorManager, proximitySensor, useStandbyMode, isCameraAlwaysOnInStandby) {
        if (sensorManager != null && proximitySensor != null && useStandbyMode && !isCameraAlwaysOnInStandby) {
            val nearThreshold = minOf(proximitySensor.maximumRange, 5f)
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val distance = event.values.firstOrNull() ?: return
                    if (distance < nearThreshold) {
                        isAwakeForPerson = true
                        manualWakeNonce++
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sensorManager.registerListener(listener, proximitySensor, SensorManager.SENSOR_DELAY_NORMAL)
            onDispose { sensorManager.unregisterListener(listener) }
        } else {
            onDispose { }
        }
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.startScannerSession() }
    }

    LaunchedEffect(Unit) {
        viewModel.startScannerSession()
        if (!cameraPermissionState.status.isGranted) {
            cameraPermissionState.launchPermissionRequest()
        }
    }

    // Manual confirmation flow only when Touchless Auto-Punch is explicitly turned off in Settings
    LaunchedEffect(
        match,
        isTouchlessAutoPunch,
        useFastBottomBar,
        waitAfterDetectionSeconds
    ) {
        if (!isTouchlessAutoPunch && !hasProcessedManualMatch && match?.isMatch == true && matchedProfile != null) {
            hasProcessedManualMatch = true
            viewModel.playPunchAudioTone()
            if (!useFastBottomBar) {
                if (waitAfterDetectionSeconds > 0) {
                    delay(waitAfterDetectionSeconds * 500L)
                }
                viewModel.pauseRecognition()
                showActionPanelProfile = matchedProfile
                countdownSeconds = scannerActionCountdownSeconds
            }
        }
    }

    LaunchedEffect(
        showActionPanelProfile,
        match,
        useFastBottomBar,
        isTouchlessAutoPunch,
        actionCompletedMessage,
        scannerActionCountdownSeconds
    ) {
        if (!isTouchlessAutoPunch && actionCompletedMessage == null && (showActionPanelProfile != null || (useFastBottomBar && match?.isMatch == true))) {
            countdownSeconds = scannerActionCountdownSeconds
            while (countdownSeconds > 0) {
                delay(1000)
                countdownSeconds--
            }
            showActionPanelProfile = null
            actionCompletedMessage = null
            hasProcessedManualMatch = false
            viewModel.startScannerSession()
        }
    }

    LaunchedEffect(actionCompletedMessage, useFastBottomBar, waitReturnToMainSeconds) {
        if (!isTouchlessAutoPunch && useFastBottomBar && actionCompletedMessage != null) {
            delay((waitReturnToMainSeconds * 1000).toLong())
            actionCompletedMessage = null
            showActionPanelProfile = null
            hasProcessedManualMatch = false
            viewModel.startScannerSession()
        }
    }

    if (showActionPanelProfile != null) {
        FullPageAttendanceActionScreen(
            profile = showActionPanelProfile!!,
            viewModel = viewModel,
            actionCompletedMessage = actionCompletedMessage,
            actionCompletedIsCheckIn = actionCompletedIsCheckIn,
            countdownSeconds = countdownSeconds,
            isProcessingAttendance = isProcessingAttendance,
            onCheckIn = {
                actionCompletedIsCheckIn = true
                viewModel.processAttendanceAction(showActionPanelProfile!!, "CHECK_IN", force = true) { success, msg ->
                    actionCompletedMessage = if (success) {
                        msg ?: LocalizedStrings.get("check_in_success_msg", lang)
                    } else {
                        "✕ ${msg ?: "Action Failed"}"
                    }
                }
            },
            onCheckOut = {
                actionCompletedIsCheckIn = false
                viewModel.processAttendanceAction(showActionPanelProfile!!, "CHECK_OUT", force = true) { success, msg ->
                    actionCompletedMessage = if (success) {
                        msg ?: LocalizedStrings.get("check_out_success_msg", lang)
                    } else {
                        "✕ ${msg ?: "Action Failed"}"
                    }
                }
            },
            onCancelAndResume = {
                showActionPanelProfile = null
                actionCompletedMessage = null
                hasProcessedManualMatch = false
                viewModel.startScannerSession()
            },
            onNavigateBack = onNavigateBack
        )
    } else if (!cameraPermissionState.status.isGranted) {
        CameraPermissionScreen(
            onBack = onNavigateBack,
            onRequestPermission = { cameraPermissionState.launchPermissionRequest() }
        )
    } else {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("camera_scan_screen")
        ) {
            // Shut CameraX down completely during Standby unless Always-On Camera is explicitly enabled
            if (!isStandbyVisible || isCameraAlwaysOnInStandby) {
                CameraXView(
                    lensFacing = lensFacing,
                    isTorchEnabled = isTorchEnabled,
                    analyzer = viewModel.getAnalyzer(),
                    onCameraUnavailable = {
                        viewModel.simulationMode.value = true
                    }
                )
            }

            if (!isStandbyVisible) {
                FaceOverlayCanvas(
                    faces = liveFaces,
                    scannerUiState = scannerUiState,
                    latestMatchResult = matchResult,
                    drawMesh = drawMesh,
                    isFrontCamera = (lensFacing == CameraSelector.LENS_FACING_FRONT)
                )
            }

            // Top HUD Overlay
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .align(Alignment.TopCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isKioskRoot) {
                        Surface(
                            shape = CircleShape,
                            color = CameraHudSurface,
                            border = BorderStroke(1.dp, CameraHudBorder),
                            modifier = Modifier.size(48.dp)
                        ) {
                            IconButton(
                                onClick = onNavigateBack,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("scanner_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White
                                )
                            }
                        }
                    } else if (onOpenAdmin != null) {
                        Surface(
                            shape = CircleShape,
                            color = CameraHudSurface,
                            border = BorderStroke(1.dp, CameraHudBorder),
                            modifier = Modifier.size(48.dp)
                        ) {
                            IconButton(
                                onClick = onOpenAdmin,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("kiosk_admin_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = if (lang == AppLanguage.ARABIC) "لوحة الإدارة" else "Admin Menu",
                                    tint = Color.White
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (pendingSyncCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = CameraHudSurface,
                                border = BorderStroke(1.dp, AmberWarning)
                            ) {
                                Text(
                                    text = "Queue: $pendingSyncCount",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = AmberWarning,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = CameraHudSurface,
                            border = BorderStroke(1.dp, CameraHudBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = GlowingGreenSuccess,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (detectionMode == KioskDetectionMode.SMART_AUTO) {
                                        if (lang == AppLanguage.ARABIC) "التعرف التلقائي الذكي" else "Smart Auto-Start"
                                    } else {
                                        if (lang == AppLanguage.ARABIC) "المسح بالضغط" else "Tap-to-Start"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                // Live Gatekeeper & State Machine Status Pill
                val statusText = when (val state = scannerUiState) {
                    is KioskScannerUiState.Idle -> {
                        if (state.awaitingTap) {
                            if (lang == AppLanguage.ARABIC) "اضغط لبدء المسح" else "Ready • Tap button below to scan"
                        } else {
                            when (state.guidance) {
                                GatekeeperGuidance.MOVE_CLOSER ->
                                    if (lang == AppLanguage.ARABIC) "اقترب قليلاً من الشاشة" else "Step closer to camera"
                                GatekeeperGuidance.CENTER_FACE ->
                                    if (lang == AppLanguage.ARABIC) "قم بمحاذاة الوجه في المنتصف" else "Center face inside the frame"
                                GatekeeperGuidance.LOOK_DIRECTLY ->
                                    if (lang == AppLanguage.ARABIC) "انظر مباشرة إلى الكاميرا" else "Look directly at the camera"
                                GatekeeperGuidance.HOLD_STILL ->
                                    if (lang == AppLanguage.ARABIC) "يرجى الثبات..." else "Hold steady..."
                                else ->
                                    if (lang == AppLanguage.ARABIC) "بانتظار الوقوف أمام الجهاز" else "Kiosk live — stand in front to scan"
                            }
                        }
                    }
                    is KioskScannerUiState.AligningHolding -> {
                        val pct = (state.progress * 100).toInt().coerceIn(0, 100)
                        if (lang == AppLanguage.ARABIC) "جاري التثبيت... $pct%" else "Holding steady... $pct%"
                    }
                    is KioskScannerUiState.Recognizing ->
                        state.statusMessage?.takeIf { it.isNotBlank() } ?: LocalizedStrings.get("analyzing_features", lang)
                    is KioskScannerUiState.ConfirmBorderline -> state.message
                    is KioskScannerUiState.ResultWithUndo -> {
                        if (lang == AppLanguage.ARABIC) "تم التعرف بنجاح • يمكن التراجع" else "Verified • Confirming punch"
                    }
                    is KioskScannerUiState.Cooldown -> state.message
                }

                val statusDotColor = when (scannerUiState) {
                    is KioskScannerUiState.AligningHolding -> GoldAccentSoft
                    is KioskScannerUiState.Recognizing,
                    is KioskScannerUiState.ResultWithUndo -> GlowingGreenSuccess
                    is KioskScannerUiState.ConfirmBorderline,
                    is KioskScannerUiState.Cooldown -> AmberWarning
                    is KioskScannerUiState.Idle -> GoldAccentSoft
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = CameraHudSurface,
                    border = BorderStroke(1.dp, CameraHudBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusDotColor)
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Real-time Anti-Spoof Liveness Badge during recognition
                if (liveFaces.isNotEmpty() && livenessResult != null && isLivenessGuardEnabled &&
                    scannerUiState !is KioskScannerUiState.Idle
                ) {
                    val isLive = livenessResult!!.isLive
                    val scorePercent = (livenessResult!!.score * 100).toInt()
                    val badgeColor = if (isLive) GlowingGreenSuccess else AmberWarning
                    val badgeLabel = if (isLive) {
                        livenessResult!!.statusLabel
                    } else {
                        LocalizedStrings.get("liveness_photo_spoof", lang)
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = CameraHudSurface,
                        border = BorderStroke(1.dp, badgeColor)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isLive) Icons.Default.Shield else Icons.Default.Warning,
                                contentDescription = null,
                                tint = badgeColor,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "$badgeLabel ($scorePercent%)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor
                            )
                        }
                    }
                }
            }

            // Bottom Overlay Area driven by explicit Scanner State Machine
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                when (val state = scannerUiState) {
                    is KioskScannerUiState.Idle -> {
                        if (state.awaitingTap) {
                            TapToStartScanOverlay(
                                lang = lang,
                                onStartScan = { viewModel.armTapToStartScan() }
                            )
                        } else if (!isTouchlessAutoPunch && useFastBottomBar && liveFaces.isNotEmpty()) {
                            FastBottomVerificationCard(
                                viewModel = viewModel,
                                lang = lang,
                                match = match,
                                matchedProfile = matchedProfile,
                                confidenceThreshold = confidenceThreshold,
                                countdownSeconds = countdownSeconds,
                                scannerActionCountdownSeconds = scannerActionCountdownSeconds,
                                isProcessingAttendance = isProcessingAttendance,
                                onCheckInSuccess = { msg ->
                                    actionCompletedIsCheckIn = true
                                    actionCompletedMessage = msg
                                    viewModel.updateLiveFaces(emptyList())
                                },
                                onCheckOutSuccess = { msg ->
                                    actionCompletedIsCheckIn = false
                                    actionCompletedMessage = msg
                                    viewModel.updateLiveFaces(emptyList())
                                },
                                onError = { msg -> actionCompletedMessage = "✕ $msg" },
                                onOpenFullPanel = { profile ->
                                    showActionPanelProfile = profile
                                    viewModel.pauseRecognition()
                                },
                                onRetry = {
                                    hasProcessedManualMatch = false
                                    viewModel.startScannerSession()
                                }
                            )
                        }
                    }

                    is KioskScannerUiState.ConfirmBorderline -> {
                        ConfirmBorderlineMatchCard(
                            lang = lang,
                            employeeName = state.profile.name,
                            employeeCode = state.profile.employeeId.ifBlank { "EMP-${state.profile.id}" },
                            actionType = state.actionType,
                            formattedTimestamp = state.formattedTimestamp,
                            confidenceScore = state.confidenceScore,
                            message = state.message,
                            onConfirm = { viewModel.confirmBorderlineAttendance() },
                            onReject = { viewModel.rejectBorderlineAttendance() }
                        )
                    }

                    is KioskScannerUiState.ResultWithUndo -> {
                        ResultWithUndoCard(
                            lang = lang,
                            employeeName = state.profile.name,
                            employeeCode = state.profile.employeeId.ifBlank { "EMP-${state.profile.id}" },
                            actionType = state.actionType,
                            formattedTimestamp = state.formattedTimestamp,
                            confidenceScore = state.confidenceScore,
                            remainingMillis = state.remainingMillis,
                            totalUndoMillis = state.totalUndoMillis,
                            onUndo = { viewModel.cancelPendingAttendanceUndo() }
                        )
                    }

                    is KioskScannerUiState.Cooldown -> {
                        if (!state.isSuccessCelebration) {
                            CooldownNoticeCard(
                                employeeName = state.employeeName,
                                message = state.message,
                                isWarning = state.isWarning,
                                actionType = state.actionType,
                                formattedTimestamp = state.formattedTimestamp
                            )
                        }
                    }

                    is KioskScannerUiState.AligningHolding,
                    is KioskScannerUiState.Recognizing -> Unit
                }
            }

            AnimatedVisibility(
                visible = isStandbyVisible,
                enter = fadeIn(animationSpec = tween(durationMillis = 360)),
                exit = fadeOut(animationSpec = tween(durationMillis = 220)),
                modifier = Modifier.fillMaxSize()
            ) {
                KioskStandbyOverlay(
                    lang = lang,
                    kioskDeviceId = kioskDeviceId,
                    pendingSyncCount = pendingSyncCount,
                    isKioskRoot = isKioskRoot,
                    isCameraAlwaysOn = isCameraAlwaysOnInStandby,
                    hasProximitySensor = hasProximitySensor,
                    onWakeManually = {
                        isAwakeForPerson = true
                        manualWakeNonce++
                    },
                    onNavigateBack = onNavigateBack,
                    onOpenAdmin = onOpenAdmin
                )
            }

            // Full-screen animated celebration overlay on confirmed Check-In / Check-Out
            val activeCelebration = (scannerUiState as? KioskScannerUiState.Cooldown)
                ?.takeIf { it.isSuccessCelebration && !it.actionType.isNullOrBlank() }

            AnimatedVisibility(
                visible = activeCelebration != null,
                enter = fadeIn(animationSpec = tween(durationMillis = 280)),
                exit = fadeOut(animationSpec = tween(durationMillis = 360)),
                modifier = Modifier.fillMaxSize()
            ) {
                activeCelebration?.let { state ->
                    AttendanceSuccessOverlay(
                        lang = lang,
                        employeeName = state.employeeName,
                        actionType = state.actionType ?: "CHECK_IN",
                        formattedTimestamp = state.formattedTimestamp,
                        department = state.department,
                        durationMs = state.durationMs,
                        isVoiceGreetingEnabled = isVoiceGreetingEnabled,
                        willReturnToStandby = useStandbyMode,
                        onDismiss = { viewModel.dismissSuccessCelebrationToStandby() },
                        customWelcomeText = customWelcomeGreeting,
                        customGoodbyeText = customGoodbyeGreeting
                    )
                }
            }
        }
    }

    if (showEnrollDialog) {
        val vectorToSave = liveFaces.firstOrNull()?.featureVector
        EnrollFaceDialog(
            detectedFaceVector = vectorToSave,
            viewModel = viewModel,
            onDismiss = { showEnrollDialog = false },
            onSave = { _, _, _, _, _ -> showEnrollDialog = false },
            onSaveWithVector = { name, employeeId, department, category, notes, vector, imagePath ->
                viewModel.registerNewFaceProfile(
                    name = name,
                    employeeId = employeeId,
                    department = department,
                    category = category,
                    notes = notes,
                    featureVector = vector,
                    imagePath = imagePath
                )
                showEnrollDialog = false
            }
        )
    }
}

@Composable
fun CameraXView(
    lensFacing: Int,
    isTorchEnabled: Boolean,
    analyzer: ImageAnalysis.Analyzer,
    onCameraUnavailable: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(lensFacing, isTorchEnabled) {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) {
            onCameraUnavailable?.invoke()
        } else {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            cameraProviderFuture.addListener({
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    val cameraSelector = CameraSelector.Builder()
                        .requireLensFacing(lensFacing)
                        .build()

                    if (!cameraProvider.hasCamera(cameraSelector)) {
                        onCameraUnavailable?.invoke()
                        return@addListener
                    }

                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }

                    val imageAnalysis = ImageAnalysis.Builder()
                        .setTargetResolution(Size(720, 1280))
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build().also {
                            it.setAnalyzer(cameraExecutor, analyzer)
                        }

                    cameraProvider.unbindAll()
                    val camera = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        preview,
                        imageAnalysis
                    )
                    try {
                        if (camera.cameraInfo.hasFlashUnit()) {
                            camera.cameraControl.enableTorch(isTorchEnabled)
                        }
                    } catch (_: Throwable) {
                    }
                } catch (e: Throwable) {
                    e.printStackTrace()
                    onCameraUnavailable?.invoke()
                }
            }, ContextCompat.getMainExecutor(context))
        }

        onDispose {
            try {
                val cameraProvider = ProcessCameraProvider.getInstance(context).get()
                cameraProvider.unbindAll()
            } catch (e: Throwable) {
                e.printStackTrace()
            }
            cameraExecutor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize()
    )
}
