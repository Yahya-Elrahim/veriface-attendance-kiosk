package com.lumilac.ui.components.scanner

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.lumilac.data.FaceProfileEntity
import com.lumilac.ui.components.common.LumilacCard
import com.lumilac.ui.components.common.LumilacStatusPill
import com.lumilac.ui.components.common.LumilacTopBar
import com.lumilac.ui.theme.AmberWarning
import com.lumilac.ui.theme.GlowingGreenSuccess
import com.lumilac.ui.theme.GlowingRedAlert
import com.lumilac.ui.theme.JetBrainsMonoFamily
import com.lumilac.ui.viewmodel.FaceRecognitionViewModel
import com.lumilac.util.AppLanguage
import com.lumilac.util.LocalAppLanguage
import com.lumilac.util.LocalizedStrings
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FullPageAttendanceActionScreen(
    profile: FaceProfileEntity,
    viewModel: FaceRecognitionViewModel,
    actionCompletedMessage: String?,
    actionCompletedIsCheckIn: Boolean,
    countdownSeconds: Int,
    isProcessingAttendance: Boolean,
    onCheckIn: () -> Unit,
    onCheckOut: () -> Unit,
    onCancelAndResume: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val isCheckedIn = viewModel.isEmployeeCheckedIn(profile)
    val hasCheckedIn = viewModel.hasCheckedInToday(profile)
    val hasCheckedOut = viewModel.hasCheckedOutToday(profile)
    val checkInTime = viewModel.getTodayCheckInTime(profile)
    val checkOutTime = viewModel.getTodayCheckOutTime(profile)
    val isAfter6 = viewModel.isAfter6PM()
    val isWorkDone = hasCheckedIn && hasCheckedOut
    val todayLastPunch = viewModel.getTodayLastPunchTime(profile)
    val waitReturnToMainSeconds by viewModel.waitReturnToMainSeconds.collectAsStateWithLifecycle()
    val isVoiceGreetingEnabled by viewModel.isVoiceGreetingEnabled.collectAsStateWithLifecycle()
    val customWelcomeGreeting by viewModel.customWelcomeGreeting.collectAsStateWithLifecycle()
    val customGoodbyeGreeting by viewModel.customGoodbyeGreeting.collectAsStateWithLifecycle()

    BackHandler {
        if (actionCompletedMessage != null) onNavigateBack() else onCancelAndResume()
    }

    if (actionCompletedMessage != null) {
        val isSuccessResult = !actionCompletedMessage.startsWith("✕")
        val celebrationDurationMs = (waitReturnToMainSeconds.coerceAtLeast(3) * 1000L)
        LaunchedEffect(waitReturnToMainSeconds, isSuccessResult) {
            delay(celebrationDurationMs)
            onNavigateBack()
        }

        if (isSuccessResult) {
            val timestamp = remember {
                SimpleDateFormat("hh:mm a", Locale.US).format(Date())
            }
            AttendanceSuccessOverlay(
                lang = lang,
                employeeName = profile.name,
                actionType = if (actionCompletedIsCheckIn) "CHECK_IN" else "CHECK_OUT",
                formattedTimestamp = timestamp,
                department = profile.department.takeIf { it.isNotBlank() },
                durationMs = celebrationDurationMs,
                isVoiceGreetingEnabled = isVoiceGreetingEnabled,
                willReturnToStandby = false,
                onDismiss = onNavigateBack,
                modifier = Modifier.testTag("attendance_success_panel"),
                customWelcomeText = customWelcomeGreeting,
                customGoodbyeText = customGoodbyeGreeting
            )
        } else {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("attendance_success_panel"),
                color = MaterialTheme.colorScheme.background
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                LumilacCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    borderColor = GlowingGreenSuccess.copy(alpha = 0.45f),
                    elevation = 4.dp
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 36.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(CircleShape)
                                .background(GlowingGreenSuccess.copy(alpha = 0.14f))
                                .border(2.dp, GlowingGreenSuccess, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Success",
                                tint = GlowingGreenSuccess,
                                modifier = Modifier.size(52.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Text(
                            text = LocalizedStrings.get("recorded_successfully", lang),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = GlowingGreenSuccess,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = actionCompletedMessage,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "${profile.name} • ${profile.department}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(28.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = GlowingGreenSuccess,
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = if (lang == AppLanguage.ARABIC) {
                                    "العودة إلى الصفحة الرئيسية خلال $waitReturnToMainSeconds ثوانٍ..."
                                } else {
                                    "Returning in ${waitReturnToMainSeconds}s..."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        }
    } else {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("employee_action_panel"),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    LumilacTopBar(
                        title = LocalizedStrings.get("identity_verified", lang),
                        subtitle = LocalizedStrings.get("scan_action_title", lang) + profile.name,
                        onBackClick = onCancelAndResume,
                        backTestTag = "panel_back_button",
                        actions = {
                            LumilacStatusPill(
                                text = "${countdownSeconds}s",
                                accentColor = MaterialTheme.colorScheme.secondary,
                                showDot = false
                            )
                        }
                    )

                    // Verified Employee Card
                    LumilacCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(26.dp),
                        borderColor = GlowingGreenSuccess.copy(alpha = 0.35f),
                        elevation = 3.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(104.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                                    .border(2.dp, GlowingGreenSuccess, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!profile.imagePath.isNullOrBlank()) {
                                    AsyncImage(
                                        model = profile.imagePath,
                                        contentDescription = "Profile Photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text(
                                        text = profile.name.take(2).uppercase(),
                                        style = MaterialTheme.typography.headlineLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                text = profile.name,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = "${profile.department} • ${profile.category}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = profile.employeeId.ifEmpty { "EMP-${profile.id}" },
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }

                                LumilacStatusPill(
                                    text = if (isCheckedIn) {
                                        LocalizedStrings.get("checked_in", lang)
                                    } else {
                                        LocalizedStrings.get("total_not_checked_in", lang)
                                    },
                                    accentColor = if (isCheckedIn) GlowingGreenSuccess else AmberWarning,
                                    showDot = true
                                )
                            }

                            if (todayLastPunch != null) {
                                Spacer(modifier = Modifier.height(14.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = String.format(LocalizedStrings.get("last_record_today", lang), todayLastPunch),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JetBrainsMonoFamily
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (isWorkDone) {
                                Spacer(modifier = Modifier.height(14.dp))
                                AttendanceNoticeBanner(
                                    title = LocalizedStrings.get("work_done_title", lang),
                                    description = LocalizedStrings.get("work_done_desc", lang),
                                    accentColor = GlowingGreenSuccess,
                                    isSuccess = true
                                )
                            } else if (isAfter6 && !isCheckedIn) {
                                Spacer(modifier = Modifier.height(14.dp))
                                AttendanceNoticeBanner(
                                    title = LocalizedStrings.get("after_hours_title", lang),
                                    description = LocalizedStrings.get("after_hours_desc", lang),
                                    accentColor = GlowingRedAlert,
                                    isSuccess = false
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Bottom Check-In / Check-Out Action Controls
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val nowTimeStr = remember {
                        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = onCheckIn,
                            enabled = (!hasCheckedIn) && (!isAfter6) && (!isProcessingAttendance),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .testTag("panel_check_in_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GlowingGreenSuccess,
                                contentColor = Color.White,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            )
                        ) {
                            if (isProcessingAttendance && actionCompletedIsCheckIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Login,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${LocalizedStrings.get("action_check_in", lang)} (${checkInTime ?: nowTimeStr})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Button(
                            onClick = onCheckOut,
                            enabled = isCheckedIn && (!hasCheckedOut) && (!isProcessingAttendance),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .testTag("panel_check_out_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GlowingRedAlert,
                                contentColor = Color.White,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            )
                        ) {
                            if (isProcessingAttendance && !actionCompletedIsCheckIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${LocalizedStrings.get("action_check_out", lang)} (${checkOutTime ?: nowTimeStr})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onCancelAndResume,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("panel_scan_another_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = LocalizedStrings.get("cancel_and_resume", lang))
                        }

                        Text(
                            text = String.format(LocalizedStrings.get("autoclose_message", lang), countdownSeconds),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceNoticeBanner(
    title: String,
    description: String,
    accentColor: Color,
    isSuccess: Boolean
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accentColor.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
