package com.lumilac.ui.components.employee

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumilac.data.FaceProfileEntity
import com.lumilac.ui.components.common.LumilacTopBar
import com.lumilac.ui.components.common.LumilacTopBarIconButton
import com.lumilac.ui.viewmodel.FaceRecognitionViewModel
import com.lumilac.util.AppLanguage
import com.lumilac.util.LocalAppLanguage
import com.lumilac.util.LocalizedStrings
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun FullPageEmployeeDetailScreen(
    profile: FaceProfileEntity,
    viewModel: FaceRecognitionViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val dateFormat = remember { SimpleDateFormat("EEE, MMM dd, yyyy • hh:mm a", Locale.getDefault()) }
    val punchTimeFormat = remember { SimpleDateFormat("hh:mm:ss a", Locale.getDefault()) }

    var currentProfile by remember { mutableStateOf(profile) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var photoAttachMessage by remember { mutableStateOf<String?>(null) }
    var isProcessingPhoto by remember { mutableStateOf(false) }

    val liveMap by viewModel.liveAttendanceStateMap.collectAsStateWithLifecycle()
    val allLogs by viewModel.scanLogs.collectAsStateWithLifecycle()

    val isCheckedIn = viewModel.isEmployeeCheckedInToday(currentProfile)
    val hasCheckedIn = viewModel.hasCheckedInToday(currentProfile)
    val hasCheckedOut = viewModel.hasCheckedOutToday(currentProfile)
    val checkInTime = viewModel.getTodayCheckInTime(currentProfile)
    val checkOutTime = viewModel.getTodayCheckOutTime(currentProfile)

    val todayEmployeeLogs = remember(allLogs, liveMap, currentProfile) {
        viewModel.getTodayLogsForProfile(currentProfile)
    }

    val todayCheckInLog = remember(todayEmployeeLogs) {
        todayEmployeeLogs.filter { it.actionType == "CHECK_IN" }.minByOrNull { it.timestamp }
    }

    val todayCheckOutLog = remember(todayEmployeeLogs) {
        todayEmployeeLogs.filter { it.actionType == "CHECK_OUT" }.maxByOrNull { it.timestamp }
    }

    val workShiftDurationStr = remember(todayCheckInLog, todayCheckOutLog, isCheckedIn) {
        val inTime = todayCheckInLog?.timestamp
        if (inTime != null) {
            val outTime = todayCheckOutLog?.timestamp ?: System.currentTimeMillis()
            val diffMs = outTime - inTime
            if (diffMs > 0) {
                val hours = diffMs / (1000 * 60 * 60)
                val mins = (diffMs % (1000 * 60 * 60)) / (1000 * 60)
                if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
            } else {
                "--"
            }
        } else {
            "--"
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { selectedUri ->
            isProcessingPhoto = true
            try {
                val uriString = selectedUri.toString()
                viewModel.updateProfileWithPhoto(context, currentProfile, uriString)
                currentProfile = currentProfile.copy(imagePath = uriString)

                context.contentResolver.openInputStream(selectedUri)?.use { stream ->
                    val bmp = BitmapFactory.decodeStream(stream)
                    if (bmp != null) {
                        viewModel.extractFaceVectorFromBitmapWithProgress(
                            bitmap = bmp,
                            onProgress = { },
                            onResult = { vector, _ ->
                                photoAttachMessage = if (vector != null) {
                                    if (lang == AppLanguage.ARABIC) {
                                        "تم إرفاق الصورة وتحديث البصمة الحيوية للوجه!"
                                    } else {
                                        "Photo attached & facial embeddings updated!"
                                    }
                                } else {
                                    if (lang == AppLanguage.ARABIC) {
                                        "تم إرفاق الصورة بنجاح!"
                                    } else {
                                        "Photo attached successfully!"
                                    }
                                }
                                isProcessingPhoto = false
                            }
                        )
                    } else {
                        isProcessingPhoto = false
                        photoAttachMessage = if (lang == AppLanguage.ARABIC) "تم إرفاق الصورة!" else "Photo attached!"
                    }
                }
            } catch (_: Exception) {
                isProcessingPhoto = false
                photoAttachMessage = if (lang == AppLanguage.ARABIC) "تم إرفاق الصورة!" else "Photo attached!"
            }
        }
    }

    BackHandler(onBack = onDismiss)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("full_page_employee_detail_screen"),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                LumilacTopBar(
                    title = LocalizedStrings.get("employee_details_full_page", lang),
                    onBackClick = onDismiss,
                    backTestTag = "full_page_back_button",
                    actions = {
                        LumilacTopBarIconButton(
                            icon = Icons.Default.Close,
                            contentDescription = LocalizedStrings.get("close", lang),
                            onClick = onDismiss
                        )
                    },
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 14.dp)
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    EmployeeHeroProfileCard(
                        profile = currentProfile,
                        isProcessingPhoto = isProcessingPhoto,
                        photoAttachMessage = photoAttachMessage,
                        lang = lang,
                        onPickPhoto = { galleryPickerLauncher.launch("image/*") }
                    )

                    EmployeeAttendanceSummaryCard(
                        isCheckedIn = isCheckedIn,
                        hasCheckedIn = hasCheckedIn,
                        hasCheckedOut = hasCheckedOut,
                        checkInTime = checkInTime,
                        checkOutTime = checkOutTime,
                        workShiftDurationStr = workShiftDurationStr,
                        lang = lang,
                        onManualCheckIn = {
                            viewModel.processAttendanceAction(currentProfile, "CHECK_IN", force = true)
                        },
                        onManualCheckOut = {
                            viewModel.processAttendanceAction(currentProfile, "CHECK_OUT", force = true)
                        }
                    )

                    EmployeeTimelineCard(
                        logs = todayEmployeeLogs,
                        timeFormat = punchTimeFormat,
                        lang = lang
                    )

                    EmployeeSpecsCard(
                        profile = currentProfile,
                        dateFormat = dateFormat,
                        lang = lang
                    )

                    OutlinedButton(
                        onClick = { showDeleteConfirmDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f))
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = LocalizedStrings.get("delete_profile", lang),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(LocalizedStrings.get("confirm_profile_deletion", lang)) },
            text = { Text(String.format(LocalizedStrings.get("confirm_deletion_msg", lang), currentProfile.name)) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteProfile(currentProfile)
                        showDeleteConfirmDialog = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(LocalizedStrings.get("delete", lang), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text(LocalizedStrings.get("cancel", lang))
                }
            }
        )
    }
}
