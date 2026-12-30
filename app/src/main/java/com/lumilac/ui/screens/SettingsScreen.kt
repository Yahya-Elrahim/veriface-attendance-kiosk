package com.lumilac.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumilac.ui.components.common.LumilacCard
import com.lumilac.ui.components.common.LumilacTopBar
import com.lumilac.ui.components.settings.SettingsAdminPasswordCard
import com.lumilac.ui.components.settings.SettingsAppearanceCard
import com.lumilac.ui.components.settings.SettingsArchitectureBanner
import com.lumilac.ui.components.settings.SettingsBiometricsCard
import com.lumilac.ui.components.settings.SettingsBrandingCard
import com.lumilac.ui.components.settings.SettingsDeviceKeyPairingCard
import com.lumilac.ui.components.settings.SettingsPrivacyBanner
import com.lumilac.ui.components.settings.SettingsPunchSafetyCard
import com.lumilac.ui.components.settings.SettingsServerUrlCard
import com.lumilac.ui.components.settings.SettingsSmartGatekeeperCard
import com.lumilac.ui.components.settings.SettingsTimersCard
import com.lumilac.ui.theme.GlowingGreenSuccess
import com.lumilac.ui.viewmodel.FaceRecognitionViewModel
import com.lumilac.util.AppLanguage
import com.lumilac.util.LocalAppLanguage
import com.lumilac.util.LocalizedStrings

@Composable
fun SettingsScreen(
    viewModel: FaceRecognitionViewModel,
    onNavigateBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val confidenceThreshold by viewModel.confidenceThreshold.collectAsStateWithLifecycle()
    val drawMesh by viewModel.drawLandmarkMesh.collectAsStateWithLifecycle()
    val simulationMode by viewModel.simulationMode.collectAsStateWithLifecycle()
    val autoProcessServerImages by viewModel.autoProcessServerImages.collectAsStateWithLifecycle()
    val currentLanguage by viewModel.currentLanguage.collectAsStateWithLifecycle()
    val waitAfterDetectionSeconds by viewModel.waitAfterDetectionSeconds.collectAsStateWithLifecycle()
    val waitReturnToMainSeconds by viewModel.waitReturnToMainSeconds.collectAsStateWithLifecycle()
    val scannerActionCountdownSeconds by viewModel.scannerActionCountdownSeconds.collectAsStateWithLifecycle()
    val scanCooldownSeconds by viewModel.scanCooldownSeconds.collectAsStateWithLifecycle()
    val minCheckOutIntervalMinutes by viewModel.minCheckOutIntervalMinutes.collectAsStateWithLifecycle()
    val detectionMode by viewModel.detectionMode.collectAsStateWithLifecycle()
    val dwellTimeMs by viewModel.dwellTimeMs.collectAsStateWithLifecycle()
    val minFaceSizeRatio by viewModel.minFaceSizeRatio.collectAsStateWithLifecycle()
    val isStandbyWakeEnabled by viewModel.isStandbyWakeEnabled.collectAsStateWithLifecycle()
    val standbyTimeoutSeconds by viewModel.standbyTimeoutSeconds.collectAsStateWithLifecycle()
    val isCameraAlwaysOnInStandby by viewModel.isCameraAlwaysOnInStandby.collectAsStateWithLifecycle()
    val punchDirection by viewModel.punchDirection.collectAsStateWithLifecycle()
    val directAutoConfidenceThreshold by viewModel.directAutoConfidenceThreshold.collectAsStateWithLifecycle()
    val consensusFramesRequired by viewModel.consensusFramesRequired.collectAsStateWithLifecycle()
    val requireBlinkForAutoPunch by viewModel.requireBlinkForAutoPunch.collectAsStateWithLifecycle()
    val allowReEntryAfterCheckOut by viewModel.allowReEntryAfterCheckOut.collectAsStateWithLifecycle()
    val themeMode by viewModel.currentThemeMode.collectAsStateWithLifecycle()
    val currentLens by viewModel.lensFacing.collectAsStateWithLifecycle()
    val isFastBottomBar by viewModel.useFastBottomBar.collectAsStateWithLifecycle()
    val isTouchlessAutoPunch by viewModel.isTouchlessAutoPunchEnabled.collectAsStateWithLifecycle()
    val isSoundEnabled by viewModel.isHapticSoundEnabled.collectAsStateWithLifecycle()
    val isVoiceGreetingEnabled by viewModel.isVoiceGreetingEnabled.collectAsStateWithLifecycle()
    val customWelcomeGreeting by viewModel.customWelcomeGreeting.collectAsStateWithLifecycle()
    val customGoodbyeGreeting by viewModel.customGoodbyeGreeting.collectAsStateWithLifecycle()

    val backendUrl by viewModel.backendUrl.collectAsStateWithLifecycle()
    val appName by viewModel.appName.collectAsStateWithLifecycle()
    val kioskDeviceId by viewModel.kioskDeviceId.collectAsStateWithLifecycle()

    val isDevicePaired by viewModel.isDevicePaired.collectAsStateWithLifecycle()
    val pairedBranchName by viewModel.pairedBranchName.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val isPairingDevice by viewModel.isPairingDevice.collectAsStateWithLifecycle()

    var urlInput by remember(backendUrl) { mutableStateOf(backendUrl) }
    var deviceIdInput by remember(kioskDeviceId) { mutableStateOf(kioskDeviceId) }
    var appNameInput by remember(appName) { mutableStateOf(appName) }

    var configFeedbackMsg by remember { mutableStateOf<String?>(null) }
    var isFeedbackError by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp)
            .testTag("settings_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        LumilacTopBar(
            title = LocalizedStrings.get("ml_settings_title", lang),
            subtitle = LocalizedStrings.get("ml_settings_subtitle", lang),
            onBackClick = onNavigateBack
        )

        configFeedbackMsg?.let { msg ->
            val container = if (isFeedbackError) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                GlowingGreenSuccess.copy(alpha = 0.14f)
            }
            val border = if (isFeedbackError) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
            } else {
                GlowingGreenSuccess.copy(alpha = 0.4f)
            }
            val contentColor = if (isFeedbackError) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            }

            LumilacCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                containerColor = container,
                borderColor = border,
                elevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = contentColor
                    )
                }
            }
        }

        SettingsPrivacyBanner(lang = lang)

        SettingsDeviceKeyPairingCard(
            lang = lang,
            isDevicePaired = isDevicePaired,
            pairedBranchName = pairedBranchName,
            deviceCode = kioskDeviceId,
            pendingSyncCount = pendingSyncCount,
            isPairingDevice = isPairingDevice,
            onGenerateAndPairWithAdmin = { adminId, adminPass, code, name, branchId, onClearSecrets ->
                viewModel.generateAndPairWithAdmin(
                    adminIdentifier = adminId,
                    adminPassword = adminPass,
                    deviceCode = code,
                    deviceName = name,
                    branchId = branchId
                ) { ok, msg ->
                    isFeedbackError = !ok
                    configFeedbackMsg = msg
                    if (ok) {
                        onClearSecrets()
                        viewModel.fetchAndUpdateEmployeeList(incrementalOnly = false)
                    }
                }
            },
            onSyncNow = {
                viewModel.fetchAndUpdateEmployeeList(incrementalOnly = false)
                configFeedbackMsg = "Delta sync & attendance batch upload started"
                isFeedbackError = false
            },
            onUnpair = {
                viewModel.unpairDeviceKey()
                configFeedbackMsg = "Device API Key cleared"
                isFeedbackError = false
            }
        )

        SettingsServerUrlCard(
            lang = lang,
            urlInput = urlInput,
            deviceIdInput = deviceIdInput,
            onUrlChange = { urlInput = it },
            onDeviceIdChange = { deviceIdInput = it },
            onSaveServerConfig = {
                viewModel.updateBackendUrl(urlInput)
                viewModel.updateKioskDeviceId(deviceIdInput)
                configFeedbackMsg = LocalizedStrings.get("url_updated_success", lang)
                isFeedbackError = false
            },
            onFetchRemoteConfig = {
                viewModel.fetchAndApplyRemoteConfig { success, message ->
                    isFeedbackError = !success
                    configFeedbackMsg = if (success) {
                        "Kiosk config synced ($kioskDeviceId)"
                    } else {
                        "Sync failed: $message"
                    }
                }
            }
        )

        SettingsBrandingCard(
            lang = lang,
            appNameInput = appNameInput,
            onAppNameChange = { appNameInput = it },
            onSaveAppName = {
                viewModel.updateAppName(appNameInput)
                configFeedbackMsg = LocalizedStrings.get("app_name_updated_success", lang)
                isFeedbackError = false
            }
        )

        SettingsAdminPasswordCard(
            lang = lang,
            onUpdatePassword = { current, newPass, confirm, onCleared ->
                if (newPass != confirm) {
                    configFeedbackMsg = LocalizedStrings.get("password_mismatch", lang)
                    isFeedbackError = true
                } else {
                    viewModel.updateAdminPassword(
                        currentPass = current,
                        newPass = newPass
                    ) { success, code ->
                        if (!success) {
                            isFeedbackError = true
                            configFeedbackMsg = if (code == "INCORRECT_CURRENT") {
                                LocalizedStrings.get("incorrect_current_password", lang)
                            } else {
                                "Update failed: $code"
                            }
                        } else {
                            isFeedbackError = false
                            configFeedbackMsg = LocalizedStrings.get("password_updated_success", lang)
                            onCleared()
                        }
                    }
                }
            }
        )

        SettingsAppearanceCard(
            lang = lang,
            currentLanguage = currentLanguage,
            themeMode = themeMode,
            onToggleLanguage = {
                viewModel.setLanguage(
                    if (currentLanguage == AppLanguage.ARABIC) AppLanguage.ENGLISH else AppLanguage.ARABIC
                )
            },
            onSelectThemeMode = { viewModel.setThemeMode(it) }
        )

        SettingsSmartGatekeeperCard(
            lang = lang,
            detectionMode = detectionMode,
            dwellTimeMs = dwellTimeMs,
            minFaceSizeRatio = minFaceSizeRatio,
            isStandbyWakeEnabled = isStandbyWakeEnabled,
            standbyTimeoutSeconds = standbyTimeoutSeconds,
            isCameraAlwaysOnInStandby = isCameraAlwaysOnInStandby,
            onSelectDetectionMode = { viewModel.setDetectionMode(it) },
            onDwellTimeChange = { viewModel.setDwellTimeMs(it) },
            onMinFaceSizeRatioChange = { viewModel.setMinFaceSizeRatio(it) },
            onToggleStandbyWake = { viewModel.toggleStandbyWake() },
            onStandbyTimeoutChange = { viewModel.setStandbyTimeoutSeconds(it) },
            onToggleCameraAlwaysOnInStandby = { viewModel.toggleCameraAlwaysOnInStandby() }
        )

        SettingsPunchSafetyCard(
            lang = lang,
            punchDirection = punchDirection,
            directAutoConfidenceThreshold = directAutoConfidenceThreshold,
            consensusFramesRequired = consensusFramesRequired,
            requireBlinkForAutoPunch = requireBlinkForAutoPunch,
            allowReEntryAfterCheckOut = allowReEntryAfterCheckOut,
            onSelectPunchDirection = { viewModel.setPunchDirection(it) },
            onDirectAutoConfidenceChange = { viewModel.setDirectAutoConfidenceThreshold(it) },
            onConsensusFramesChange = { viewModel.setConsensusFramesRequired(it) },
            onToggleRequireBlink = { viewModel.toggleRequireBlinkForAutoPunch() },
            onToggleAllowReEntry = { viewModel.toggleAllowReEntryAfterCheckOut() }
        )

        SettingsBiometricsCard(
            lang = lang,
            confidenceThreshold = confidenceThreshold,
            drawMesh = drawMesh,
            autoProcessServerImages = autoProcessServerImages,
            simulationMode = simulationMode,
            lensFacing = currentLens,
            isFastBottomBar = isFastBottomBar,
            isTouchlessAutoPunch = isTouchlessAutoPunch,
            isSoundEnabled = isSoundEnabled,
            isVoiceGreetingEnabled = isVoiceGreetingEnabled,
            customWelcomeGreeting = customWelcomeGreeting,
            customGoodbyeGreeting = customGoodbyeGreeting,
            onConfidenceChange = { viewModel.setConfidenceThreshold(it) },
            onToggleMesh = { viewModel.toggleLandmarkMesh() },
            onToggleAutoProcess = { viewModel.toggleAutoProcessServerImages() },
            onToggleSimulationMode = { viewModel.toggleSimulationMode() },
            onToggleLens = { viewModel.toggleCameraLens() },
            onToggleUiMode = { viewModel.toggleAttendanceUiMode() },
            onToggleTouchlessAutoPunch = { viewModel.toggleTouchlessAutoPunch() },
            onToggleSound = { viewModel.toggleHapticSound() },
            onToggleVoiceGreeting = { viewModel.toggleVoiceGreeting() },
            onCustomWelcomeChange = { viewModel.setCustomWelcomeGreeting(it) },
            onCustomGoodbyeChange = { viewModel.setCustomGoodbyeGreeting(it) }
        )

        SettingsTimersCard(
            lang = lang,
            scanCooldownSeconds = scanCooldownSeconds,
            minCheckOutIntervalMinutes = minCheckOutIntervalMinutes,
            waitAfterDetectionSeconds = waitAfterDetectionSeconds,
            waitReturnToMainSeconds = waitReturnToMainSeconds,
            scannerActionCountdownSeconds = scannerActionCountdownSeconds,
            onScanCooldownChange = { viewModel.setScanCooldownSeconds(it) },
            onMinCheckOutIntervalChange = { viewModel.setMinCheckOutIntervalMinutes(it) },
            onWaitAfterDetectionChange = { viewModel.setWaitAfterDetectionSeconds(it) },
            onWaitReturnToMainChange = { viewModel.setWaitReturnToMainSeconds(it) },
            onActionCountdownChange = { viewModel.setScannerActionCountdownSeconds(it) }
        )

        SettingsArchitectureBanner(lang = lang)

        Spacer(modifier = Modifier.height(12.dp))
    }
}
