package com.lumilac.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumilac.ui.components.common.LumilacBrandBadge
import com.lumilac.ui.components.common.LumilacCard
import com.lumilac.ui.components.common.LumilacStatusPill
import com.lumilac.ui.components.common.LumilacTopBar
import com.lumilac.ui.components.scanner.FaceScanReticleGraphic
import com.lumilac.ui.components.scanner.ScanMyFacePillButton
import com.lumilac.ui.theme.GlowingGreenSuccess
import com.lumilac.ui.theme.GoldAccent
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
fun PersonnelDashboardScreen(
    viewModel: FaceRecognitionViewModel,
    onNavigateToScan: () -> Unit,
    onNavigateToEnroll: () -> Unit = {},
    onNavigateToSync: () -> Unit = {},
    onSwitchRole: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val registeredProfiles by viewModel.registeredProfiles.collectAsState()
    val kioskDeviceId by viewModel.kioskDeviceId.collectAsState()
    val detectionMode by viewModel.detectionMode.collectAsState()

    var currentTimeMain by remember { mutableStateOf("") }
    var currentTimeAmPm by remember { mutableStateOf("") }
    var currentDateString by remember { mutableStateOf("") }

    LaunchedEffect(lang) {
        val locale = if (lang == AppLanguage.ARABIC) Locale("ar") else Locale.getDefault()
        val timeFormat = SimpleDateFormat("hh:mm:ss", Locale.US)
        val amPmFormat = SimpleDateFormat("a", locale)
        val dateFormat = SimpleDateFormat("EEEE, dd MMMM yyyy", locale)
        while (true) {
            val now = Date()
            currentTimeMain = timeFormat.format(now)
            currentTimeAmPm = amPmFormat.format(now)
            currentDateString = dateFormat.format(now)
            delay(1000)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Unified Executive Top Bar
        LumilacTopBar(
            title = LocalizedStrings.get("company_name", lang),
            subtitle = LocalizedStrings.get("app_name", lang),
            onBackClick = onSwitchRole,
            backTestTag = "personnel_back_button",
            leadingContent = {
                LumilacBrandBadge(size = 44.dp, cornerRadius = 12.dp, innerPadding = 5.dp)
            },
            actions = {
                LumilacStatusPill(
                    text = if (lang == AppLanguage.ARABIC) "نشط" else "ONLINE",
                    accentColor = GlowingGreenSuccess,
                    showDot = true
                )
            }
        )

        // Precision Digital Clock & Kiosk Readiness Card
        LumilacCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            elevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LumilacStatusPill(
                    text = LocalizedStrings.get("digital_clock", lang),
                    accentColor = GlowingGreenSuccess,
                    showDot = true
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = currentTimeMain.ifEmpty { "12:00:00" },
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-1).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    if (currentTimeAmPm.isNotBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.padding(bottom = 6.dp)
                        ) {
                            Text(
                                text = currentTimeAmPm,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = currentDateString,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Devices,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = kioskDeviceId,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${registeredProfiles.size} " +
                                if (lang == AppLanguage.ARABIC) "ملف مسجل" else "Enrolled",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFamily
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Responsive Hero Biometric Verification Card
        LumilacCard(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .heightIn(min = 300.dp)
                .testTag("hero_scan_card"),
            shape = RoundedCornerShape(28.dp),
            borderColor = GoldAccent.copy(alpha = 0.35f),
            elevation = 3.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.32f),
                                MaterialTheme.colorScheme.surface
                            )
                        )
                    )
                    .clickable { onNavigateToScan() }
                    .padding(horizontal = 20.dp, vertical = 24.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (lang == AppLanguage.ARABIC) "جاهز للتحقق من الهوية" else "Ready for Biometric Check-In",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    LumilacStatusPill(
                        text = if (detectionMode == com.lumilac.ml.KioskDetectionMode.SMART_AUTO) {
                            if (lang == AppLanguage.ARABIC) "التشغيل التلقائي الذكي" else "Smart Auto-Start Mode"
                        } else {
                            if (lang == AppLanguage.ARABIC) "المسح بالضغط اليدوي" else "Tap-to-Start Mode"
                        },
                        accentColor = GoldAccent,
                        showDot = true
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    FaceScanReticleGraphic(
                        modifier = Modifier
                            .size(176.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .clickable { onNavigateToScan() },
                        accentColor = MaterialTheme.colorScheme.secondary
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    ScanMyFacePillButton(
                        text = if (detectionMode == com.lumilac.ml.KioskDetectionMode.SMART_AUTO) {
                            if (lang == AppLanguage.ARABIC) "فتح كشك المسح التلقائي الذكي" else "Open Smart Auto-Start Kiosk"
                        } else {
                            LocalizedStrings.get("start_scan_hero", lang)
                        },
                        testTag = "scan_my_face_start_button",
                        accentColor = GoldAccent,
                        onClick = onNavigateToScan
                    )
                }
            }
        }
    }
}
