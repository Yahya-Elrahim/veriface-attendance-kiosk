package com.lumilac.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumilac.data.ScanLogEntity
import com.lumilac.ui.components.common.LumilacCard
import com.lumilac.ui.components.common.LumilacEmptyState
import com.lumilac.ui.components.common.LumilacMetricTile
import com.lumilac.ui.components.common.LumilacTopBar
import com.lumilac.ui.components.common.LumilacTopBarIconButton
import com.lumilac.ui.theme.AmberWarning
import com.lumilac.ui.theme.GlowingGreenSuccess
import com.lumilac.ui.theme.GlowingRedAlert
import com.lumilac.ui.theme.JetBrainsMonoFamily
import com.lumilac.ui.viewmodel.FaceRecognitionViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AuditLogScreen(
    viewModel: FaceRecognitionViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scanLogs by viewModel.scanLogs.collectAsStateWithLifecycle()
    val totalScansCount by viewModel.totalScansCount.collectAsStateWithLifecycle()

    val recognizedCount = remember(scanLogs) { scanLogs.count { it.isRecognized } }
    val unknownCount = remember(scanLogs, recognizedCount) { scanLogs.size - recognizedCount }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp)
            .testTag("audit_log_screen")
    ) {
        LumilacTopBar(
            title = "Recognition Audit Log",
            subtitle = "$totalScansCount detection events recorded",
            actions = {
                if (scanLogs.isNotEmpty()) {
                    LumilacTopBarIconButton(
                        icon = Icons.Default.Share,
                        contentDescription = "Export Logs",
                        onClick = {
                            val csvHeader = "Timestamp,Name,EmployeeID,Action,Confidence,Liveness,SyncStatus\n"
                            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                            val csvBody = scanLogs.joinToString("\n") { log ->
                                val date = fmt.format(Date(log.timestamp))
                                val name = (log.personName ?: "Unknown").replace("\"", "\"\"")
                                val empId = (log.employeeId ?: "").replace("\"", "\"\"")
                                val action = log.actionType ?: "SCAN"
                                val conf = "${log.confidence}%"
                                val liveness = if (log.actionType == "SPOOF_BLOCKED") "SPOOF_DETECTED" else "REAL"
                                val status = if (log.isSynced) "Synced" else "Pending"
                                "$date,\"$name\",\"$empId\",$action,$conf,$liveness,$status"
                            }
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "VeriFace Kiosk Audit Log")
                                putExtra(Intent.EXTRA_TEXT, csvHeader + csvBody)
                            }
                            context.startActivity(Intent.createChooser(intent, "Export Audit Log"))
                        },
                        contentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("export_logs_button")
                    )

                    LumilacTopBarIconButton(
                        icon = Icons.Default.Delete,
                        contentDescription = "Clear Logs",
                        onClick = { viewModel.clearLogs() },
                        contentColor = MaterialTheme.colorScheme.error,
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                        modifier = Modifier.testTag("clear_logs_button")
                    )
                }
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LumilacMetricTile(
                value = "$recognizedCount",
                label = "Matches",
                accentColor = GlowingGreenSuccess,
                modifier = Modifier.weight(1f)
            )
            LumilacMetricTile(
                value = "$unknownCount",
                label = "Unknown",
                accentColor = GlowingRedAlert,
                modifier = Modifier.weight(1f)
            )
            LumilacMetricTile(
                value = "${scanLogs.size}",
                label = "Recent Logs",
                accentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (scanLogs.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                LumilacEmptyState(
                    icon = Icons.Default.History,
                    title = "No Scan History Yet",
                    subtitle = "Verified check-ins, unknown faces, and spoof blocks will appear here."
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(scanLogs, key = { it.id }) { log ->
                    ScanLogItem(log = log)
                }
            }
        }
    }
}

@Composable
fun ScanLogItem(log: ScanLogEntity) {
    val timeFormat = remember { SimpleDateFormat("HH:mm:ss • MMM dd", Locale.getDefault()) }
    val isSpoofBlocked = log.actionType == "SPOOF_BLOCKED"
    val cardColor = when {
        isSpoofBlocked -> AmberWarning
        log.isRecognized -> GlowingGreenSuccess
        else -> GlowingRedAlert
    }

    LumilacCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        borderColor = cardColor.copy(alpha = 0.28f),
        elevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(cardColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        isSpoofBlocked -> Icons.Default.Shield
                        log.isRecognized -> Icons.Default.CheckCircle
                        else -> Icons.AutoMirrored.Filled.HelpOutline
                    },
                    contentDescription = null,
                    tint = cardColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isSpoofBlocked) "Spoof / Photo Blocked" else (log.personName ?: "Unknown Face"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = if (isSpoofBlocked) "BLOCKED" else "${String.format(Locale.US, "%.1f", log.confidence)}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        fontWeight = FontWeight.Bold,
                        color = cardColor
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val eyesOpenPct = (((log.leftEyeOpenProbability ?: 0f) + (log.rightEyeOpenProbability ?: 0f)) / 2f * 100).toInt()
                    Text(
                        text = if (isSpoofBlocked) {
                            "Liveness: Photo / Screen Detected"
                        } else {
                            "Eyes: $eyesOpenPct% • Yaw: ${log.headYaw?.toInt() ?: 0}°"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = if (isSpoofBlocked) AmberWarning else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isSpoofBlocked) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (log.actionType == "CHECK_IN" || log.actionType == "CHECK_OUT") {
                            Icon(
                                imageVector = if (log.isSynced) Icons.Default.CloudDone else Icons.Default.CloudQueue,
                                contentDescription = if (log.isSynced) "Synced" else "Pending Sync",
                                tint = if (log.isSynced) GlowingGreenSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = timeFormat.format(Date(log.timestamp)),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
