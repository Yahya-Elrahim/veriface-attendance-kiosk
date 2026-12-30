package com.lumilac.ui.components.scanner

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumilac.data.FaceProfileEntity
import com.lumilac.ml.FaceMatchingEngine
import com.lumilac.ui.components.common.LumilacCard
import com.lumilac.ui.components.common.LumilacStatusPill
import com.lumilac.ui.components.common.LumilacTopBar
import com.lumilac.ui.theme.AmberWarning
import com.lumilac.ui.theme.GlowingGreenSuccess
import com.lumilac.ui.theme.GlowingRedAlert
import com.lumilac.ui.theme.JetBrainsMonoFamily
import com.lumilac.ui.viewmodel.FaceRecognitionViewModel
import com.lumilac.util.AppLanguage
import com.lumilac.util.LocalizedStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun CameraPermissionScreen(
    onBack: () -> Unit,
    onRequestPermission: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        LumilacTopBar(title = "Biometric Scanner", onBackClick = onBack)

        LumilacCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            elevation = 3.dp
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 36.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .border(1.5.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(40.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Camera Permission Required",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Grant camera access to enable real-time ML Kit face detection for secure check-ins.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = onRequestPermission,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LockOpen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Grant Permission",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
internal fun FastBottomVerificationCard(
    viewModel: FaceRecognitionViewModel,
    lang: AppLanguage,
    match: FaceMatchingEngine.MatchResult?,
    matchedProfile: FaceProfileEntity?,
    confidenceThreshold: Float,
    countdownSeconds: Int,
    scannerActionCountdownSeconds: Int,
    isProcessingAttendance: Boolean,
    onCheckInSuccess: (String) -> Unit,
    onCheckOutSuccess: (String) -> Unit,
    onError: (String) -> Unit,
    onOpenFullPanel: (FaceProfileEntity) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    LumilacCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_recognition_card"),
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        elevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                GlowingScanButton(
                    buttonSize = 96.dp,
                    isWaiting = match?.isMatch != true,
                    isRecognized = match?.isMatch == true,
                    testTag = "camera_glowing_button"
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (match?.isMatch == true && matchedProfile != null) {
                val isCheckedIn = viewModel.isEmployeeCheckedIn(matchedProfile)
                val hasCheckedIn = viewModel.hasCheckedInToday(matchedProfile)
                val hasCheckedOut = viewModel.hasCheckedOutToday(matchedProfile)
                val todayLastPunch = viewModel.getTodayLastPunchTime(matchedProfile)
                val checkInTime = viewModel.getTodayCheckInTime(matchedProfile)
                val checkOutTime = viewModel.getTodayCheckOutTime(matchedProfile)

                val maxCountdown = if (scannerActionCountdownSeconds > 0) scannerActionCountdownSeconds else 5
                val progressFraction = (countdownSeconds.toFloat() / maxCountdown.toFloat()).coerceIn(0f, 1f)
                val animatedProgress by animateFloatAsState(
                    targetValue = progressFraction,
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                    label = "bottom_countdown_bar"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "✓ ${LocalizedStrings.get("identity_verified", lang)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = GlowingGreenSuccess
                    )
                    Text(
                        text = "${LocalizedStrings.get("auto_reset_label", lang)} ${countdownSeconds}s",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))

                val statusText = when {
                    checkOutTime != null -> "${LocalizedStrings.get("status_checked_out", lang)} ($checkOutTime)"
                    isCheckedIn -> "${LocalizedStrings.get("status_checked_in", lang)} ${checkInTime?.let { "($it)" } ?: ""}"
                    else -> LocalizedStrings.get("status_not_checked_in", lang)
                }
                val statusColor = when {
                    checkOutTime != null -> GlowingRedAlert
                    isCheckedIn -> GlowingGreenSuccess
                    else -> AmberWarning
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = matchedProfile.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    LumilacStatusPill(text = statusText, accentColor = statusColor, showDot = false)
                }

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BottomDetailRow(Icons.Default.Badge, matchedProfile.name, isMono = false)
                        BottomDetailRow(
                            Icons.Default.Pin,
                            matchedProfile.employeeId.ifEmpty { "EMP-${matchedProfile.id}" },
                            isMono = true
                        )
                        BottomDetailRow(
                            Icons.Default.Work,
                            "${matchedProfile.department} • ${matchedProfile.category}",
                            isMono = false
                        )
                        if (todayLastPunch != null) {
                            BottomDetailRow(Icons.Default.CloudDone, todayLastPunch, isMono = true, tint = GlowingGreenSuccess)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                val nowTimeStr = remember {
                    SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            viewModel.processAttendanceAction(matchedProfile, "CHECK_IN", force = true) { success, msg ->
                                if (success) onCheckInSuccess(msg ?: LocalizedStrings.get("check_in_success_msg", lang))
                                else onError(msg ?: "Action Failed")
                            }
                        },
                        enabled = (!hasCheckedIn) && (!isProcessingAttendance),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("action_check_in_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GlowingGreenSuccess,
                            contentColor = Color.White,
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        )
                    ) {
                        if (isProcessingAttendance && !isCheckedIn) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${LocalizedStrings.get("action_check_in", lang)} (${checkInTime ?: nowTimeStr})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.processAttendanceAction(matchedProfile, "CHECK_OUT", force = true) { success, msg ->
                                if (success) onCheckOutSuccess(msg ?: LocalizedStrings.get("check_out_success_msg", lang))
                                else onError(msg ?: "Action Failed")
                            }
                        },
                        enabled = isCheckedIn && (!hasCheckedOut) && (!isProcessingAttendance),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("action_check_out_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GlowingRedAlert,
                            contentColor = Color.White,
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        )
                    ) {
                        if (isProcessingAttendance && isCheckedIn) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${LocalizedStrings.get("action_check_out", lang)} (${checkOutTime ?: nowTimeStr})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                TextButton(
                    onClick = { onOpenFullPanel(matchedProfile) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (lang == AppLanguage.ARABIC) "عرض شاشة التفاصيل الكاملة ↗" else "Open Full Attendance Details ↗",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = GlowingRedAlert,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = LocalizedStrings.get("no_match_found", lang),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = GlowingRedAlert
                            )
                            Text(
                                text = if (lang == AppLanguage.ARABIC) {
                                    "لا يوجد تطابق يتجاوز ${confidenceThreshold.toInt()}%"
                                } else {
                                    "No match above ${confidenceThreshold.toInt()}%"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onRetry,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("retry_scan_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(LocalizedStrings.get("retry_scan", lang))
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val score = match?.confidenceScore ?: 0f
            LinearProgressIndicator(
                progress = { (score / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape),
                color = if (match?.isMatch == true) GlowingGreenSuccess else GlowingRedAlert,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

@Composable
private fun BottomDetailRow(
    icon: ImageVector,
    text: String,
    isMono: Boolean,
    tint: Color = MaterialTheme.colorScheme.secondary
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = if (isMono) {
                MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.SemiBold)
            } else {
                MaterialTheme.typography.bodySmall
            },
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun TapToStartScanOverlay(
    lang: AppLanguage,
    onStartScan: () -> Unit,
    modifier: Modifier = Modifier
) {
    LumilacCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("tap_to_start_card"),
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        elevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (lang == AppLanguage.ARABIC) {
                    "وضع المسح اليدوي مفعّل"
                } else {
                    "Tap-to-Start Mode Active"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (lang == AppLanguage.ARABIC) {
                    "اضغط على الزر أدناه عند الوقوف أمام الكاميرا لتسجيل الحضور"
                } else {
                    "Stand in front of the camera and tap below when ready to scan."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onStartScan,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("tap_to_start_scan_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (lang == AppLanguage.ARABIC) "ابدأ مسح الوجه" else "Tap to Start Scan",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
internal fun ResultWithUndoCard(
    lang: AppLanguage,
    employeeName: String,
    employeeCode: String,
    actionType: String,
    formattedTimestamp: String,
    confidenceScore: Float,
    remainingMillis: Long,
    totalUndoMillis: Long,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCheckIn = actionType == "CHECK_IN"
    val accent = if (isCheckIn) GlowingGreenSuccess else GlowingRedAlert
    val progress = (remainingMillis.toFloat() / totalUndoMillis.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val remainingSecText = String.format(Locale.US, "%.1fs", remainingMillis / 1000f)

    LumilacCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("result_with_undo_card"),
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        borderColor = accent,
        elevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isCheckIn) Icons.AutoMirrored.Filled.Login else Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isCheckIn) "CHECK IN" else "CHECK OUT",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                }

                Text(
                    text = if (lang == AppLanguage.ARABIC) {
                        "الحفظ خلال $remainingSecText"
                    } else {
                        "Confirming in $remainingSecText"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = employeeName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "${employeeCode.ifBlank { "STAFF" }} • $formattedTimestamp • ${confidenceScore.toInt()}%",
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(14.dp))

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = accent,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedButton(
                onClick = onUndo,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("undo_attendance_btn")
            ) {
                Text(
                    text = if (lang == AppLanguage.ARABIC) "إلغاء / تراجع" else "Cancel / Undo",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
internal fun CooldownNoticeCard(
    employeeName: String,
    message: String,
    isWarning: Boolean,
    actionType: String? = null,
    formattedTimestamp: String? = null,
    modifier: Modifier = Modifier
) {
    val accent = when {
        isWarning -> AmberWarning
        actionType == "CHECK_OUT" -> GlowingRedAlert
        else -> GlowingGreenSuccess
    }

    LumilacCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("cooldown_notice_card"),
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        borderColor = accent,
        elevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isWarning) Icons.Default.Warning else Icons.Default.CloudDone,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(26.dp)
                )
                if (actionType != null) {
                    LumilacStatusPill(
                        text = if (actionType == "CHECK_IN") "CHECK IN" else "CHECK OUT",
                        accentColor = accent,
                        showDot = false
                    )
                }
            }

            if (employeeName.isNotBlank()) {
                Text(
                    text = employeeName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            }

            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                textAlign = TextAlign.Center
            )

            if (!formattedTimestamp.isNullOrBlank()) {
                Text(
                    text = formattedTimestamp,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun ConfirmBorderlineMatchCard(
    lang: AppLanguage,
    employeeName: String,
    employeeCode: String,
    actionType: String,
    formattedTimestamp: String,
    confidenceScore: Float,
    message: String,
    onConfirm: () -> Unit,
    onReject: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCheckIn = actionType == "CHECK_IN"
    val accent = if (isCheckIn) GlowingGreenSuccess else GlowingRedAlert

    LumilacCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("confirm_borderline_card"),
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        borderColor = AmberWarning,
        elevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LumilacStatusPill(
                text = message,
                accentColor = AmberWarning,
                showDot = true
            )

            Text(
                text = employeeName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "${employeeCode.ifBlank { "STAFF" }} • $formattedTimestamp • ${confidenceScore.toInt()}%",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onReject,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("borderline_reject_btn")
                ) {
                    Text(
                        text = if (lang == AppLanguage.ARABIC) "ليس أنا" else "Not Me",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = onConfirm,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(50.dp)
                        .testTag("borderline_confirm_btn")
                ) {
                    Icon(
                        imageVector = if (isCheckIn) Icons.AutoMirrored.Filled.Login else Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isCheckIn) {
                            if (lang == AppLanguage.ARABIC) "تأكيد الدخول" else "Confirm In"
                        } else {
                            if (lang == AppLanguage.ARABIC) "تأكيد الخروج" else "Confirm Out"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}


