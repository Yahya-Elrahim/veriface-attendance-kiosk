package com.lumilac.ui.components.settings

import androidx.camera.core.CameraSelector
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CameraFront
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lumilac.ml.FaceMatchingEngine
import com.lumilac.ml.KioskDetectionMode
import com.lumilac.ml.KioskPunchDirection
import com.lumilac.ui.components.common.LumilacCard
import com.lumilac.ui.theme.JetBrainsMonoFamily
import com.lumilac.util.AppLanguage
import com.lumilac.util.KioskVoiceGreetingManager
import com.lumilac.util.LocalizedStrings
import kotlin.math.roundToInt

@Composable
internal fun SettingsSmartGatekeeperCard(
    lang: AppLanguage,
    detectionMode: KioskDetectionMode,
    dwellTimeMs: Long,
    minFaceSizeRatio: Float,
    isStandbyWakeEnabled: Boolean,
    standbyTimeoutSeconds: Int,
    isCameraAlwaysOnInStandby: Boolean,
    onSelectDetectionMode: (KioskDetectionMode) -> Unit,
    onDwellTimeChange: (Long) -> Unit,
    onMinFaceSizeRatioChange: (Float) -> Unit,
    onToggleStandbyWake: () -> Unit,
    onStandbyTimeoutChange: (Int) -> Unit,
    onToggleCameraAlwaysOnInStandby: () -> Unit
) {
    LumilacCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SettingsIconTile(icon = Icons.Default.CenterFocusStrong)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (lang == AppLanguage.ARABIC) "وضع التشغيل والكشف الذكي" else "Kiosk Detection Mode",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (lang == AppLanguage.ARABIC) {
                            "اختر بين المسح التلقائي الذكي أو الضغط لبدء المسح في الممرات المزدحمة."
                        } else {
                            "Hands-free Smart Auto-Start or Tap-to-Start for crowded hallways."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val isSmartAuto = detectionMode == KioskDetectionMode.SMART_AUTO
                Surface(
                    onClick = { onSelectDetectionMode(KioskDetectionMode.SMART_AUTO) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSmartAuto) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isSmartAuto) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("detection_mode_smart_auto_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CenterFocusStrong,
                            contentDescription = null,
                            tint = if (isSmartAuto) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (lang == AppLanguage.ARABIC) "تلقائي ذكي" else "Smart Auto",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isSmartAuto) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                val isTap = detectionMode == KioskDetectionMode.TAP_TO_START
                Surface(
                    onClick = { onSelectDetectionMode(KioskDetectionMode.TAP_TO_START) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isTap) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isTap) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("detection_mode_tap_to_start_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.TouchApp,
                            contentDescription = null,
                            tint = if (isTap) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (lang == AppLanguage.ARABIC) "بالضغط" else "Tap to Start",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isTap) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            SettingsDivider()

            SliderSettingBlock(
                icon = Icons.Default.Timer,
                title = if (lang == AppLanguage.ARABIC) "مدة الثبات قبل التعرف" else "Smart Dwell Stability Timer",
                description = if (lang == AppLanguage.ARABIC) {
                    "المدة المطلوبة لبقاء نفس الوجه داخل الإطار قبل تسجيل الدخول (الافتراضي 1000 مللي ثانية)."
                } else {
                    "Continuous time the same tracked face must remain aligned (default 1000 ms)."
                },
                valueLabel = "${dwellTimeMs} ms",
                value = dwellTimeMs.toFloat(),
                valueRange = 500f..2500f,
                steps = 7,
                onValueChange = { raw ->
                    val snapped = ((raw / 250f).roundToInt() * 250L).coerceIn(500L, 2500L)
                    onDwellTimeChange(snapped)
                },
                sliderTestTag = "dwell_time_slider"
            )

            SettingsDivider()

            val pct = (minFaceSizeRatio * 100f).roundToInt()
            SliderSettingBlock(
                icon = Icons.Default.Tune,
                title = if (lang == AppLanguage.ARABIC) "فلتر القرب وحجم الوجه" else "Proximity / Min Face Size",
                description = if (lang == AppLanguage.ARABIC) {
                    "تجاهل العابرين البعيدين؛ التفعيل فقط عندما يشغل الوجه هذه النسبة من الإطار."
                } else {
                    "Ignore distant passers-by; require primary face box to occupy at least this frame ratio."
                },
                valueLabel = "$pct%",
                value = pct.toFloat(),
                valueRange = 20f..45f,
                steps = 24,
                onValueChange = { raw ->
                    onMinFaceSizeRatioChange((raw.roundToInt() / 100f).coerceIn(0.20f, 0.45f))
                },
                sliderTestTag = "min_face_size_slider"
            )

            SettingsDivider()

            SwitchSettingRow(
                icon = Icons.Default.VisibilityOff,
                title = if (lang == AppLanguage.ARABIC) "الاستعداد حتى ظهور شخص" else "Standby Until Person Detected",
                description = if (lang == AppLanguage.ARABIC) {
                    "إبقاء شاشة الكاميرا مغلقة حتى يقف شخص أمام الجهاز ثم يبدأ المسح تلقائياً."
                } else {
                    "Keep camera screen closed in dark standby until a person steps in view, then wake & scan."
                },
                checked = isStandbyWakeEnabled,
                onCheckedChange = { onToggleStandbyWake() },
                switchTestTag = "standby_wake_switch"
            )

            if (isStandbyWakeEnabled) {
                SettingsDivider()

                SliderSettingBlock(
                    icon = Icons.Default.Timer,
                    title = if (lang == AppLanguage.ARABIC) "العودة لوضع الاستعداد" else "Return to Standby Delay",
                    description = if (lang == AppLanguage.ARABIC) {
                        "إغلاق عرض الكاميرا تلقائياً بعد هذه المدة عند عدم وجود أي شخص."
                    } else {
                        "Close the scanner back into standby after this long with no person visible."
                    },
                    valueLabel = "${standbyTimeoutSeconds}s",
                    value = standbyTimeoutSeconds.toFloat(),
                    valueRange = 3f..30f,
                    steps = 26,
                    onValueChange = { onStandbyTimeoutChange(it.roundToInt()) },
                    sliderTestTag = "standby_timeout_slider"
                )

                SettingsDivider()

                SwitchSettingRow(
                    icon = Icons.Default.CameraFront,
                    title = if (lang == AppLanguage.ARABIC) "إبقاء الكاميرا تعمل أثناء الاستعداد" else "Keep Camera On in Standby",
                    description = if (lang == AppLanguage.ARABIC) {
                        "إيقافه يغلق الكاميرا تماماً لتوفير البطارية والحرارة (تعمل بمستشعر القرب أو اللمس). فعّله فقط للأجهزة الموصولة بالكهرباء دائماً."
                    } else {
                        "OFF completely closes the camera until woken by proximity sensor or tap. Turn ON only for plugged-in wall kiosks."
                    },
                    checked = isCameraAlwaysOnInStandby,
                    onCheckedChange = { onToggleCameraAlwaysOnInStandby() },
                    switchTestTag = "camera_always_on_standby_switch"
                )
            }
        }
    }
}

@Composable
internal fun SettingsBiometricsCard(
    lang: AppLanguage,
    confidenceThreshold: Float,
    drawMesh: Boolean,
    autoProcessServerImages: Boolean,
    simulationMode: Boolean,
    lensFacing: Int,
    isFastBottomBar: Boolean,
    isTouchlessAutoPunch: Boolean,
    isSoundEnabled: Boolean,
    isVoiceGreetingEnabled: Boolean,
    customWelcomeGreeting: String,
    customGoodbyeGreeting: String,
    onConfidenceChange: (Float) -> Unit,
    onToggleMesh: () -> Unit,
    onToggleAutoProcess: () -> Unit,
    onToggleSimulationMode: () -> Unit,
    onToggleLens: () -> Unit,
    onToggleUiMode: () -> Unit,
    onToggleTouchlessAutoPunch: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleVoiceGreeting: () -> Unit,
    onCustomWelcomeChange: (String) -> Unit,
    onCustomGoodbyeChange: (String) -> Unit
) {
    LumilacCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            SliderSettingBlock(
                icon = Icons.Default.Tune,
                title = LocalizedStrings.get("match_confidence_threshold", lang),
                description = LocalizedStrings.get("matching_confidence_desc", lang),
                valueLabel = "${confidenceThreshold.toInt()}%",
                value = confidenceThreshold,
                valueRange = 50f..95f,
                steps = 8,
                onValueChange = onConfidenceChange,
                sliderTestTag = "confidence_threshold_slider"
            )

            SettingsDivider()

            SwitchSettingRow(
                icon = Icons.Default.GridOn,
                title = LocalizedStrings.get("draw_mesh_overlay", lang),
                description = LocalizedStrings.get("mesh_overlay_desc", lang),
                checked = drawMesh,
                onCheckedChange = { onToggleMesh() },
                switchTestTag = "mesh_toggle_switch"
            )

            SettingsDivider()

            SwitchSettingRow(
                icon = Icons.Default.CloudSync,
                title = LocalizedStrings.get("auto_process_server_images", lang),
                description = LocalizedStrings.get("auto_process_desc", lang),
                checked = autoProcessServerImages,
                onCheckedChange = { onToggleAutoProcess() },
                switchTestTag = "auto_process_server_images_switch"
            )

            SettingsDivider()

            SwitchSettingRow(
                icon = Icons.Default.Memory,
                title = LocalizedStrings.get("biometric_simulation_engine", lang),
                description = LocalizedStrings.get("biometric_simulation_desc", lang),
                checked = simulationMode,
                onCheckedChange = { onToggleSimulationMode() },
                switchTestTag = "simulation_mode_switch"
            )

            SettingsDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    SettingsIconTile(icon = Icons.Default.CameraFront)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = LocalizedStrings.get("camera_lens_setting", lang),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
                                LocalizedStrings.get("front_camera", lang)
                            } else {
                                LocalizedStrings.get("rear_camera", lang)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                OutlinedButton(
                    onClick = onToggleLens,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_lens_switch_button")
                ) {
                    Text(
                        text = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
                            LocalizedStrings.get("front", lang)
                        } else {
                            LocalizedStrings.get("back", lang)
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            SettingsDivider()

            SwitchSettingRow(
                icon = Icons.Default.ViewCarousel,
                title = "Touchless Kiosk Auto-Punch",
                description = "Automatically log Check-In / Check-Out upon verified live match with cooldown guard.",
                checked = isTouchlessAutoPunch,
                onCheckedChange = { onToggleTouchlessAutoPunch() },
                switchTestTag = "touchless_auto_punch_switch"
            )

            SettingsDivider()

            SwitchSettingRow(
                icon = Icons.Default.ViewCarousel,
                title = "Fast Bottom Bar Mode",
                description = "Use minimal popup instead of full check-in screen when touchless auto-punch is off.",
                checked = isFastBottomBar,
                onCheckedChange = { onToggleUiMode() }
            )

            SettingsDivider()

            SwitchSettingRow(
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                title = LocalizedStrings.get("haptic_sound_setting", lang),
                description = LocalizedStrings.get("haptic_sound_desc", lang),
                checked = isSoundEnabled,
                onCheckedChange = { onToggleSound() }
            )

            SettingsDivider()

            SwitchSettingRow(
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                title = if (lang == AppLanguage.ARABIC) "الترحيب الصوتي بالاسم" else "Voice Greeting (Welcome / Goodbye)",
                description = if (lang == AppLanguage.ARABIC) {
                    "نطق «أهلاً وسهلاً» عند الدخول و«مع السلامة» عند الخروج مع اسم الموظف."
                } else {
                    "Speak \"Welcome, [Name]\" on Check-In and \"Goodbye, [Name]\" on Check-Out using on-device voice."
                },
                checked = isVoiceGreetingEnabled,
                onCheckedChange = { onToggleVoiceGreeting() },
                switchTestTag = "voice_greeting_switch"
            )

            Spacer(modifier = Modifier.height(14.dp))

            val defaultWelcomePlaceholder = if (lang == AppLanguage.ARABIC) "أهلاً وسهلاً" else "Welcome"
            val defaultGoodbyePlaceholder = if (lang == AppLanguage.ARABIC) "مع السلامة" else "Goodbye"

            OutlinedTextField(
                value = customWelcomeGreeting,
                onValueChange = onCustomWelcomeChange,
                singleLine = true,
                label = {
                    Text(if (lang == AppLanguage.ARABIC) "عبارة الترحيب (تسجيل الدخول)" else "Check-In Welcome Word")
                },
                placeholder = { Text(defaultWelcomePlaceholder) },
                trailingIcon = if (customWelcomeGreeting.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = { onCustomWelcomeChange("") },
                            modifier = Modifier.testTag("clear_welcome_greeting_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = if (lang == AppLanguage.ARABIC) "استعادة الافتراضي" else "Reset to default",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else null,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_welcome_greeting_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = customGoodbyeGreeting,
                onValueChange = onCustomGoodbyeChange,
                singleLine = true,
                label = {
                    Text(if (lang == AppLanguage.ARABIC) "عبارة الوداع (تسجيل الخروج)" else "Check-Out Goodbye Word")
                },
                placeholder = { Text(defaultGoodbyePlaceholder) },
                trailingIcon = if (customGoodbyeGreeting.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = { onCustomGoodbyeChange("") },
                            modifier = Modifier.testTag("clear_goodbye_greeting_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = if (lang == AppLanguage.ARABIC) "استعادة الافتراضي" else "Reset to default",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else null,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_goodbye_greeting_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            val previewIn = KioskVoiceGreetingManager.formatSpokenGreeting(
                employeeName = if (lang == AppLanguage.ARABIC) "أحمد" else "Alex",
                actionType = "CHECK_IN",
                language = lang,
                customWelcome = customWelcomeGreeting,
                customGoodbye = customGoodbyeGreeting
            )
            val previewOut = KioskVoiceGreetingManager.formatSpokenGreeting(
                employeeName = if (lang == AppLanguage.ARABIC) "أحمد" else "Alex",
                actionType = "CHECK_OUT",
                language = lang,
                customWelcome = customWelcomeGreeting,
                customGoodbye = customGoodbyeGreeting
            )
            Text(
                text = if (lang == AppLanguage.ARABIC) {
                    "معاينة: \"$previewIn\"  •  \"$previewOut\""
                } else {
                    "Preview: \"$previewIn\"  •  \"$previewOut\""
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun SettingsTimersCard(
    lang: AppLanguage,
    scanCooldownSeconds: Int,
    minCheckOutIntervalMinutes: Int,
    waitAfterDetectionSeconds: Int,
    waitReturnToMainSeconds: Int,
    scannerActionCountdownSeconds: Int,
    onScanCooldownChange: (Int) -> Unit,
    onMinCheckOutIntervalChange: (Int) -> Unit,
    onWaitAfterDetectionChange: (Int) -> Unit,
    onWaitReturnToMainChange: (Int) -> Unit,
    onActionCountdownChange: (Int) -> Unit
) {
    LumilacCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            SliderSettingBlock(
                icon = Icons.Default.Timer,
                title = if (lang == AppLanguage.ARABIC) "الحد الأدنى لفاصل الخروج" else "Min Check-Out Interval",
                description = if (lang == AppLanguage.ARABIC) {
                    "منع تسجيل الخروج العرضي بعد الدخول مباشرة قبل مرور هذه المدة (الافتراضي 1 دقيقة)."
                } else {
                    "Block accidental CHECK_OUT right after CHECK_IN until this duration passes (default 1m)."
                },
                valueLabel = "${minCheckOutIntervalMinutes}m",
                value = minCheckOutIntervalMinutes.toFloat(),
                valueRange = 1f..120f,
                steps = 0,
                onValueChange = { onMinCheckOutIntervalChange(it.roundToInt().coerceIn(1, 120)) },
                sliderTestTag = "min_checkout_interval_slider"
            )

            SettingsDivider()

            SliderSettingBlock(
                icon = Icons.Default.Timer,
                title = if (lang == AppLanguage.ARABIC) "فترة التبريد لتكرار المسح" else "Duplicate Scan Cooldown",
                description = if (lang == AppLanguage.ARABIC) {
                    "تجاهل تكرار مسح نفس الموظف خلال هذه المدة (محفوظة بعد إعادة التشغيل، الافتراضي 60 ثانية)."
                } else {
                    "Ignore repeat scans of the same employee for this window (persisted across restarts, default 60s)."
                },
                valueLabel = "${scanCooldownSeconds}s",
                value = scanCooldownSeconds.toFloat(),
                valueRange = 15f..300f,
                steps = 18,
                onValueChange = { onScanCooldownChange(it.toInt()) },
                sliderTestTag = "scan_cooldown_slider"
            )

            SettingsDivider()

            SliderSettingBlock(
                icon = Icons.Default.Timer,
                title = LocalizedStrings.get("detection_delay_title", lang),
                description = LocalizedStrings.get("detection_delay_desc", lang),
                valueLabel = if (lang == AppLanguage.ARABIC) "${waitAfterDetectionSeconds} ث" else "${waitAfterDetectionSeconds}s",
                value = waitAfterDetectionSeconds.toFloat(),
                valueRange = 1f..10f,
                steps = 8,
                onValueChange = { onWaitAfterDetectionChange(it.toInt()) },
                sliderTestTag = "detection_delay_slider"
            )

            SettingsDivider()

            SliderSettingBlock(
                icon = Icons.Default.Timer,
                title = LocalizedStrings.get("return_delay_title", lang),
                description = LocalizedStrings.get("return_delay_desc", lang),
                valueLabel = if (lang == AppLanguage.ARABIC) "${waitReturnToMainSeconds} ث" else "${waitReturnToMainSeconds}s",
                value = waitReturnToMainSeconds.toFloat(),
                valueRange = 1f..15f,
                steps = 13,
                onValueChange = { onWaitReturnToMainChange(it.toInt()) },
                sliderTestTag = "return_delay_slider"
            )

            SettingsDivider()

            SliderSettingBlock(
                icon = Icons.Default.Timer,
                title = LocalizedStrings.get("action_countdown_title", lang),
                description = LocalizedStrings.get("action_countdown_desc", lang),
                valueLabel = if (lang == AppLanguage.ARABIC) "${scannerActionCountdownSeconds} ث" else "${scannerActionCountdownSeconds}s",
                value = scannerActionCountdownSeconds.toFloat(),
                valueRange = 3f..30f,
                steps = 26,
                onValueChange = { onActionCountdownChange(it.toInt()) },
                sliderTestTag = "action_countdown_slider"
            )
        }
    }
}

@Composable
internal fun SettingsArchitectureBanner(lang: AppLanguage) {
    LumilacCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        elevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Psychology,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = LocalizedStrings.get("on_device_architecture", lang),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = buildString {
                    appendLine(LocalizedStrings.get("architecture_detector", lang))
                    if (FaceMatchingEngine.isFaceNetLoaded) {
                        appendLine(LocalizedStrings.get("architecture_embedder_active", lang))
                    } else {
                        appendLine(LocalizedStrings.get("architecture_embedder_fallback", lang))
                    }
                    appendLine(LocalizedStrings.get("architecture_metric", lang))
                    append(LocalizedStrings.get("architecture_storage", lang))
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SwitchSettingRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            SettingsIconTile(icon = icon)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            ),
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier
        )
    }
}

@Composable
private fun SliderSettingBlock(
    icon: ImageVector,
    title: String,
    description: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
    sliderTestTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                SettingsIconTile(icon = icon)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = valueLabel,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(sliderTestTag)
        )
    }
}

@Composable
internal fun SettingsPunchSafetyCard(
    lang: AppLanguage,
    punchDirection: KioskPunchDirection,
    directAutoConfidenceThreshold: Float,
    consensusFramesRequired: Int,
    requireBlinkForAutoPunch: Boolean,
    allowReEntryAfterCheckOut: Boolean,
    onSelectPunchDirection: (KioskPunchDirection) -> Unit,
    onDirectAutoConfidenceChange: (Float) -> Unit,
    onConsensusFramesChange: (Int) -> Unit,
    onToggleRequireBlink: () -> Unit,
    onToggleAllowReEntry: () -> Unit
) {
    LumilacCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SettingsIconTile(icon = Icons.Default.Shield)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (lang == AppLanguage.ARABIC) "حماية التسجيل المباشر" else "Direct Punch Safety",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (lang == AppLanguage.ARABIC) {
                            "التحقق من السيرفر المباشر، الرمش، تطابق الإطارات، وحد الثقة الآمن."
                        } else {
                            "Live server status check, blink check, multi-frame consensus, and hybrid confidence gate."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.SwapHoriz,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (lang == AppLanguage.ARABIC) "اتجاه الجهاز" else "Tablet Punch Direction",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val options = listOf(
                    KioskPunchDirection.AUTO to (if (lang == AppLanguage.ARABIC) "تلقائي" else "Auto"),
                    KioskPunchDirection.CHECK_IN_ONLY to (if (lang == AppLanguage.ARABIC) "دخول فقط" else "In Only"),
                    KioskPunchDirection.CHECK_OUT_ONLY to (if (lang == AppLanguage.ARABIC) "خروج فقط" else "Out Only")
                )
                options.forEach { (dir, label) ->
                    val selected = punchDirection == dir
                    Surface(
                        onClick = { onSelectPunchDirection(dir) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("punch_direction_${dir.name.lowercase()}_btn")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            SettingsDivider()

            SliderSettingBlock(
                icon = Icons.Default.Shield,
                title = if (lang == AppLanguage.ARABIC) "حد الثقة للتسجيل المباشر" else "Direct Auto-Punch Confidence",
                description = if (lang == AppLanguage.ARABIC) {
                    "أعلى من الحد يسجّل مباشرة؛ التطابق المتوسط يطلب تأكيداً سريعاً."
                } else {
                    "Matches at or above auto-punch directly; borderline matches ask for quick confirmation."
                },
                valueLabel = "${directAutoConfidenceThreshold.toInt()}%",
                value = directAutoConfidenceThreshold,
                valueRange = 60f..95f,
                steps = 6,
                onValueChange = { onDirectAutoConfidenceChange(it) },
                sliderTestTag = "direct_auto_confidence_slider"
            )

            SettingsDivider()

            SliderSettingBlock(
                icon = Icons.Default.CenterFocusStrong,
                title = if (lang == AppLanguage.ARABIC) "إطارات تأكيد التطابق" else "Match Consensus Frames",
                description = if (lang == AppLanguage.ARABIC) {
                    "عدد الإطارات المتتالية المطلوب اتفاقها على نفس الموظف قبل التسجيل."
                } else {
                    "Matching frames required to agree on the same employee before punching."
                },
                valueLabel = "${consensusFramesRequired}x",
                value = consensusFramesRequired.toFloat(),
                valueRange = 1f..4f,
                steps = 2,
                onValueChange = { onConsensusFramesChange(it.roundToInt()) },
                sliderTestTag = "consensus_frames_slider"
            )

            SettingsDivider()

            SwitchSettingRow(
                icon = Icons.Default.Shield,
                title = if (lang == AppLanguage.ARABIC) "اشتراط الرمش للتحقق من الحيوية" else "Require Blink Before Auto-Punch",
                description = if (lang == AppLanguage.ARABIC) {
                    "يمنع الصور والشاشات المسطحة؛ يطلب رمشة طبيعية قبل التسجيل التلقائي."
                } else {
                    "Blocks flat photos/screens by asking for a natural blink before auto-punching."
                },
                checked = requireBlinkForAutoPunch,
                onCheckedChange = { onToggleRequireBlink() },
                switchTestTag = "require_blink_switch"
            )

            SettingsDivider()

            SwitchSettingRow(
                icon = Icons.Default.SwapHoriz,
                title = if (lang == AppLanguage.ARABIC) "السماح بالدخول بعد الخروج اليوم" else "Allow Re-Entry After Check-Out",
                description = if (lang == AppLanguage.ARABIC) {
                    "إيقافه يمنع فتح تسجيل دخول جديد تلقائياً بعد تسجيل الخروج اليوم."
                } else {
                    "OFF blocks opening a second CHECK_IN after the employee already checked out today."
                },
                checked = allowReEntryAfterCheckOut,
                onCheckedChange = { onToggleAllowReEntry() },
                switchTestTag = "allow_re_entry_switch"
            )
        }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 14.dp),
        color = MaterialTheme.colorScheme.outline
    )
}
