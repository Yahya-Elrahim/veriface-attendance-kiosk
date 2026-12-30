package com.lumilac.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumilac.ui.components.common.LumilacCard
import com.lumilac.ui.components.common.LumilacEmptyState
import com.lumilac.ui.components.common.LumilacSectionHeader
import com.lumilac.ui.components.common.LumilacTopBar
import com.lumilac.ui.components.common.LumilacTopBarIconButton
import com.lumilac.ui.theme.AmberWarning
import com.lumilac.ui.theme.GlowingGreenSuccess
import com.lumilac.ui.theme.JetBrainsMonoFamily
import com.lumilac.ui.viewmodel.FaceRecognitionViewModel
import com.lumilac.util.LocalAppLanguage
import com.lumilac.util.LocalizedStrings

/**
 * Server Sync Batch Screen (opened from the Admin Panel refresh/sync button).
 *
 * Responsibilities:
 * - Automatically triggers an employee roster and biometric sync when paired with X-Device-Key.
 * - Displays live batch-processing progress for each employee downloaded from the server.
 * - Guides unpaired tablets to Settings to enter their Device API Key.
 */
@Composable
fun ServerSyncBatchScreen(
    viewModel: FaceRecognitionViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Active UI language (English or Arabic) for localized labels
    val lang = LocalAppLanguage.current

    // Live sync state flows observed from the shared FaceRecognitionViewModel
    val isBatchSyncing by viewModel.isBatchSyncing.collectAsState()
    val batchSyncProgress by viewModel.batchSyncProgress.collectAsState()
    val autoProcessServerImages by viewModel.autoProcessServerImages.collectAsState()
    val serverRoster by viewModel.serverRoster.collectAsState()
    val isDevicePaired by viewModel.isDevicePaired.collectAsState()
    val pairedBranchName by viewModel.pairedBranchName.collectAsState()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsState()
    val syncStatusMessage by viewModel.serverSyncStatusMessage.collectAsState()

    val isConnected = isDevicePaired

    // Trigger an automatic roster fetch whenever the screen opens with an active Device Key
    LaunchedEffect(isConnected) {
        if (isConnected) {
            viewModel.fetchAndUpdateEmployeeList(incrementalOnly = false)
        }
    }

    // Build top bar subtitle based on pairing status and offline queue state
    val subtitleText = if (isConnected) {
        val baseLabel = when {
            pairedBranchName.isNotBlank() -> "Branch: $pairedBranchName"
            autoProcessServerImages -> LocalizedStrings.get("server_sync_desc_auto", lang)
            else -> LocalizedStrings.get("server_sync_desc_manual", lang)
        }
        if (pendingSyncCount > 0) "$baseLabel • $pendingSyncCount offline queued" else baseLabel
    } else {
        "Device Key Pairing Required"
    }

    // Root container without an explicit background fill (inherits cleanly from Scaffold)
    // and padded away from system status/navigation bars for edge-to-edge safety
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp)
            .testTag("server_sync_batch_screen")
    ) {
        // Header with Back navigation, Settings shortcut, and Refresh trigger
        LumilacTopBar(
            title = LocalizedStrings.get("server_sync_title", lang),
            subtitle = subtitleText,
            onBackClick = onNavigateBack,
            backTestTag = "server_sync_back_button",
            actions = {
                LumilacTopBarIconButton(
                    icon = Icons.Default.Settings,
                    contentDescription = "Server Settings",
                    onClick = onNavigateToSettings,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                )
                LumilacTopBarIconButton(
                    icon = Icons.Default.Refresh,
                    contentDescription = "Re-Sync",
                    onClick = { viewModel.fetchAndUpdateEmployeeList(incrementalOnly = false) },
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    contentColor = MaterialTheme.colorScheme.primary,
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    enabled = isConnected,
                    isLoading = isBatchSyncing,
                    modifier = Modifier.testTag("refresh_server_sync_button")
                )
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Live Sync Status & Progress Card (transparent background with crisp hairline outline)
        val statusAccent = if (isConnected) MaterialTheme.colorScheme.primary else AmberWarning
        LumilacCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            containerColor = Color.Transparent,
            borderColor = statusAccent.copy(alpha = 0.35f),
            elevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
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
                        Icon(
                            imageVector = if (isConnected) Icons.Default.CloudSync else Icons.Default.Lock,
                            contentDescription = null,
                            tint = statusAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = when {
                                isBatchSyncing -> LocalizedStrings.get("syncing_server_roster", lang)
                                !isConnected -> "Kiosk Not Paired"
                                else -> syncStatusMessage ?: LocalizedStrings.get("server_sync_complete", lang)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = statusAccent,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Show current/total item counter only while batch processing is running
                    if (isBatchSyncing && batchSyncProgress != null) {
                        Text(
                            text = "${batchSyncProgress!!.currentIndex}/${batchSyncProgress!!.totalCount}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.Bold,
                            color = statusAccent
                        )
                    }
                }

                // Detailed per-employee extraction stage & linear progress bar during active sync
                if (isBatchSyncing && batchSyncProgress != null) {
                    val progress = batchSyncProgress!!
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${progress.employeeName}: ${progress.stageMessage}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { progress.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Roster section heading displaying the total number of fetched employees
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LumilacSectionHeader(
                title = "${LocalizedStrings.get("server_employee_list", lang)} (${serverRoster.size})",
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.testTag("resync_roster_button"))
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Branch 1: Kiosk is not paired or signed in -> prompt to open Settings
        if (!isConnected) {
            LumilacCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                containerColor = Color.Transparent,
                borderColor = AmberWarning.copy(alpha = 0.4f),
                elevation = 0.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = AmberWarning,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Pair Kiosk Tablet to Server",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Open Settings and sign in once with an Admin account to auto-generate this tablet's device key and sync employees.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onNavigateToSettings,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open Device Pairing Settings", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (serverRoster.isEmpty() && !isBatchSyncing) {
            // Branch 2: Authenticated, sync finished, but ERP returned an empty active roster
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                LumilacEmptyState(
                    icon = Icons.Default.CloudSync,
                    title = syncStatusMessage ?: "No active employees returned from ERP"
                )
            }
        } else {
            // Branch 3: Render each fetched ERP employee and their real-time sync progress state
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(serverRoster, key = { _, emp -> emp.employeeCode }) { idx, emp ->
                    val currentBatchIdx = batchSyncProgress?.currentIndex ?: 0
                    val isCurrentlyProcessing = isBatchSyncing && currentBatchIdx == (idx + 1)
                    val isAlreadyProcessed = !isBatchSyncing || currentBatchIdx > (idx + 1)
                    val hasTodayCheckIn = !emp.todayCheckIn.isNullOrBlank()
                    val hasTodayCheckOut = !emp.todayCheckOut.isNullOrBlank()

                    // Select accent color based on processing state (active / complete / queued)
                    val cardAccent = when {
                        isCurrentlyProcessing -> MaterialTheme.colorScheme.primary
                        isAlreadyProcessed -> GlowingGreenSuccess
                        else -> MaterialTheme.colorScheme.outline
                    }

                    LumilacCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        containerColor = Color.Transparent,
                        borderColor = cardAccent.copy(alpha = if (isCurrentlyProcessing || isAlreadyProcessed) 0.4f else 0.85f),
                        elevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                // Initials badge with thin border
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .border(1.dp, cardAccent.copy(alpha = 0.55f), CircleShape)
                                ) {
                                    Text(
                                        text = emp.fullName.take(2).uppercase(),
                                        fontWeight = FontWeight.Bold,
                                        color = if (isAlreadyProcessed) GlowingGreenSuccess else MaterialTheme.colorScheme.primary,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = emp.fullName,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f, fill = false),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        // Employee code chip
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color.Transparent,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                                        ) {
                                            Text(
                                                text = emp.employeeCode,
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(3.dp))

                                    Text(
                                        text = "${emp.departmentName} • ${emp.positionTitle}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    // Show today's attendance summary if employee has already punched in/out on ERP
                                    if (hasTodayCheckIn) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = if (hasTodayCheckOut) {
                                                "Today: Checked Out (${emp.todayStatus})"
                                            } else {
                                                "Today: Checked In (${emp.todayStatus})"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (hasTodayCheckOut) AmberWarning else GlowingGreenSuccess
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            // Right-side indicator: spinner (active), checkmark (done), or hourglass (queued)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(28.dp)
                            ) {
                                when {
                                    isCurrentlyProcessing -> CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    isAlreadyProcessed -> Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Synchronized",
                                        tint = GlowingGreenSuccess,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    else -> Icon(
                                        imageVector = Icons.Default.HourglassTop,
                                        contentDescription = "Queued",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
