package com.lumilac.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PeopleOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.lumilac.data.FaceProfileEntity
import com.lumilac.ui.components.admin.AdminSettingsDialog
import com.lumilac.ui.components.common.LumilacCard
import com.lumilac.ui.components.common.LumilacEmptyState
import com.lumilac.ui.components.common.LumilacMetricTile
import com.lumilac.ui.components.common.LumilacStatusPill
import com.lumilac.ui.components.common.LumilacTopBar
import com.lumilac.ui.components.common.LumilacTopBarIconButton
import com.lumilac.ui.components.employee.FullPageEmployeeDetailScreen
import com.lumilac.ui.theme.AmberWarning
import com.lumilac.ui.theme.GlowingGreenSuccess
import com.lumilac.ui.theme.GlowingRedAlert
import com.lumilac.ui.theme.JetBrainsMonoFamily
import com.lumilac.ui.viewmodel.FaceRecognitionViewModel
import com.lumilac.util.LocalAppLanguage
import com.lumilac.util.LocalizedStrings

@Composable
fun AdminPanelScreen(
    viewModel: FaceRecognitionViewModel,
    onSwitchRole: () -> Unit,
    onNavigateToScan: () -> Unit,
    onNavigateToEnroll: () -> Unit = {},
    onNavigateToServerSync: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val registeredProfiles by viewModel.registeredProfiles.collectAsState()
    val scanLogs by viewModel.scanLogs.collectAsState()
    val liveAttendanceState by viewModel.liveAttendanceStateMap.collectAsState()
    val serverAttendanceByCode by viewModel.serverAttendanceByCode.collectAsState()
    val isBatchSyncing by viewModel.isBatchSyncing.collectAsState()
    val batchSyncProgress by viewModel.batchSyncProgress.collectAsState()

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedProfileForDetail by remember { mutableStateOf<FaceProfileEntity?>(null) }
    var showAdminSettingsDialog by remember { mutableStateOf(false) }

    val currentlyCheckedInCount = remember(registeredProfiles, scanLogs, liveAttendanceState, serverAttendanceByCode) {
        registeredProfiles.count { viewModel.isEmployeeCheckedInToday(it) }
    }
    val checkedOutCount = remember(registeredProfiles, scanLogs, liveAttendanceState, serverAttendanceByCode) {
        registeredProfiles.count { viewModel.hasCheckedOutToday(it) }
    }
    val notCheckedInCount = remember(registeredProfiles, scanLogs, liveAttendanceState, serverAttendanceByCode) {
        registeredProfiles.count { !viewModel.hasCheckedInToday(it) }
    }

    if (selectedProfileForDetail != null || showAdminSettingsDialog) {
        BackHandler {
            if (showAdminSettingsDialog) {
                showAdminSettingsDialog = false
            } else {
                selectedProfileForDetail = null
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp)
    ) {
        LumilacTopBar(
            title = LocalizedStrings.get("employee_management", lang),
            subtitle = "${registeredProfiles.size} ${LocalizedStrings.get("enrolled_profiles", lang)}",
            onBackClick = onSwitchRole,
            backTestTag = "admin_back_button",
            actions = {
                LumilacTopBarIconButton(
                    icon = Icons.Default.Settings,
                    contentDescription = LocalizedStrings.get("admin_settings_title", lang),
                    onClick = { showAdminSettingsDialog = true },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                    modifier = Modifier.testTag("admin_topbar_settings_button")
                )
                LumilacTopBarIconButton(
                    icon = Icons.Default.Refresh,
                    contentDescription = LocalizedStrings.get("update_employee_list", lang),
                    onClick = onNavigateToServerSync,
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    contentColor = MaterialTheme.colorScheme.primary,
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    isLoading = isBatchSyncing,
                    modifier = Modifier.testTag("admin_topbar_update_button")
                )
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        // KPI Metrics Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LumilacMetricTile(
                value = "$currentlyCheckedInCount",
                label = LocalizedStrings.get("total_checked_in", lang),
                accentColor = GlowingGreenSuccess,
                modifier = Modifier.weight(1f)
            )
            LumilacMetricTile(
                value = "$checkedOutCount",
                label = LocalizedStrings.get("total_checked_out", lang),
                accentColor = AmberWarning,
                modifier = Modifier.weight(1f)
            )
            LumilacMetricTile(
                value = "$notCheckedInCount",
                label = LocalizedStrings.get("total_not_checked_in", lang),
                accentColor = GlowingRedAlert,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Segmented Pill Tabs
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val tabs = listOf(
                    0 to LocalizedStrings.get("checked_in_list", lang),
                    1 to LocalizedStrings.get("not_checked_in_list", lang),
                    2 to LocalizedStrings.get("all_employees", lang)
                )

                tabs.forEach { (index, title) ->
                    val isSelected = selectedTabIndex == index
                    Surface(
                        onClick = { selectedTabIndex = index },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_tab_$index")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Live Real-Time Server Sync Progress Banner
        if (isBatchSyncing && batchSyncProgress != null) {
            val progress = batchSyncProgress!!
            LumilacCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                shape = RoundedCornerShape(16.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                elevation = 0.dp
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${LocalizedStrings.get("server_sync_processing", lang)} ${progress.currentIndex}/${progress.totalCount}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${(progress.progressFraction * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${LocalizedStrings.get("subject", lang)}: ${progress.employeeName} • ${progress.stageMessage}",
                        style = MaterialTheme.typography.bodySmall,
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

        // Crisp Hairline Search Input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    text = LocalizedStrings.get("search_hint", lang),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = LocalizedStrings.get("search_hint", lang),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_search_input"),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            )
        )

        Spacer(modifier = Modifier.height(14.dp))

        val filteredByTab = when (selectedTabIndex) {
            0 -> registeredProfiles.filter { viewModel.isEmployeeCheckedInToday(it) }
            1 -> registeredProfiles.filter { !viewModel.isEmployeeCheckedInToday(it) }
            else -> registeredProfiles
        }

        val filteredProfiles = filteredByTab.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.employeeId.contains(searchQuery, ignoreCase = true) ||
                it.department.contains(searchQuery, ignoreCase = true)
        }

        if (filteredProfiles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                LumilacEmptyState(
                    icon = Icons.Default.PeopleOutline,
                    title = when (selectedTabIndex) {
                        0 -> LocalizedStrings.get("no_personnel_checked_in", lang)
                        1 -> LocalizedStrings.get("all_personnel_checked_in", lang)
                        else -> LocalizedStrings.get("no_enrolled_profiles", lang)
                    }
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filteredProfiles, key = { it.id }) { profile ->
                    val checkedIn = viewModel.isEmployeeCheckedInToday(profile)
                    EmployeeRosterRowCard(
                        profile = profile,
                        isCheckedIn = checkedIn,
                        statusLabel = if (checkedIn) LocalizedStrings.get("checked_in_status", lang) else LocalizedStrings.get("not_checked_in_status", lang),
                        photoHint = if (profile.imagePath.isNullOrEmpty()) LocalizedStrings.get("tap_to_add_photo", lang) else LocalizedStrings.get("photo_attached", lang),
                        onClick = { selectedProfileForDetail = profile }
                    )
                }
            }
        }
    }

    selectedProfileForDetail?.let { profile ->
        FullPageEmployeeDetailScreen(
            profile = profile,
            viewModel = viewModel,
            onDismiss = { selectedProfileForDetail = null }
        )
    }

    if (showAdminSettingsDialog) {
        AdminSettingsDialog(
            viewModel = viewModel,
            onNavigateToFullSettings = {
                showAdminSettingsDialog = false
                onNavigateToSettings()
            },
            onDismiss = { showAdminSettingsDialog = false }
        )
    }
}

@Composable
private fun EmployeeRosterRowCard(
    profile: FaceProfileEntity,
    isCheckedIn: Boolean,
    statusLabel: String,
    photoHint: String,
    onClick: () -> Unit
) {
    val statusColor = if (isCheckedIn) GlowingGreenSuccess else GlowingRedAlert
    val hasPhoto = !profile.imagePath.isNullOrEmpty()

    LumilacCard(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        borderColor = if (isCheckedIn) GlowingGreenSuccess.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline,
        elevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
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
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (hasPhoto) {
                        AsyncImage(
                            model = profile.imagePath,
                            contentDescription = profile.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = profile.name.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        LumilacStatusPill(
                            text = statusLabel,
                            accentColor = statusColor,
                            showDot = true
                        )
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = "${profile.employeeId.ifEmpty { "N/A" }} • ${profile.department}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = photoHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasPhoto) GlowingGreenSuccess else MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(onClick = onClick) {
                Icon(
                    imageVector = if (hasPhoto) Icons.Default.ChevronRight else Icons.Default.AddAPhoto,
                    contentDescription = if (hasPhoto) "View Employee Details" else "Upload Photo",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
