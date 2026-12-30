package com.lumilac.ui.components.scanner

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.FaceRetouchingNatural
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumilac.ui.components.common.LumilacBrandBadge
import com.lumilac.ui.theme.AmberWarning
import com.lumilac.ui.theme.GlowingGreenSuccess
import com.lumilac.ui.theme.GoldAccent
import com.lumilac.ui.theme.GoldAccentSoft
import com.lumilac.ui.theme.JetBrainsMonoFamily
import com.lumilac.ui.theme.NavyBrandDeep
import com.lumilac.util.AppLanguage
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val StandbyDeepBg = Color(0xFF060B14)

/**
 * Opaque low-glare standby screen shown over the active CameraX analyzer while waiting for a
 * person to step into view. Keeps the camera visually closed until ML Kit spots a face, then
 * fades away instantly with zero camera-reopen delay.
 */
@Composable
internal fun KioskStandbyOverlay(
    lang: AppLanguage,
    kioskDeviceId: String,
    pendingSyncCount: Int,
    isKioskRoot: Boolean,
    isCameraAlwaysOn: Boolean,
    hasProximitySensor: Boolean,
    onWakeManually: () -> Unit,
    onNavigateBack: () -> Unit,
    onOpenAdmin: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    var timeText by remember { mutableStateOf("") }
    var amPmText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }

    LaunchedEffect(lang) {
        val locale = if (lang == AppLanguage.ARABIC) Locale("ar") else Locale.getDefault()
        val timeFmt = SimpleDateFormat("hh:mm", Locale.US)
        val amPmFmt = SimpleDateFormat("a", locale)
        val dateFmt = SimpleDateFormat("EEEE, dd MMMM", locale)
        while (true) {
            val now = Date()
            timeText = timeFmt.format(now)
            amPmText = amPmFmt.format(now)
            dateText = dateFmt.format(now)
            delay(1000L)
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "standby_breath")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "standby_pulse_scale"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "standby_pulse_alpha"
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StandbyDeepBg)
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(NavyBrandDeep.copy(alpha = 0.55f), StandbyDeepBg)
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            GoldAccent.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.44f),
                        radius = minOf(size.width, size.height) * 0.58f
                    )
                )
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onWakeManually
            )
            .testTag("kiosk_standby_overlay")
    ) {
        // Minimal top controls so Admin / Back remain one tap away even in standby
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isKioskRoot) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("standby_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            } else if (onOpenAdmin != null) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = onOpenAdmin,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("standby_admin_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AdminPanelSettings,
                            contentDescription = if (lang == AppLanguage.ARABIC) "لوحة الإدارة" else "Admin Menu",
                            tint = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.size(48.dp))
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (pendingSyncCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = AmberWarning.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "Queue: $pendingSyncCount",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.Bold,
                            color = AmberWarning,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.06f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Text(
                        text = kioskDeviceId,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Centered ambient clock + brand emblem
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(132.dp)
                        .scale(pulseScale)
                        .alpha(pulseAlpha)
                        .clip(CircleShape)
                        .border(1.5.dp, GoldAccentSoft.copy(alpha = 0.6f), CircleShape)
                )
                LumilacBrandBadge(
                    size = 86.dp,
                    cornerRadius = 22.dp,
                    innerPadding = 10.dp
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = timeText.ifEmpty { "--:--" },
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 62.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-2).sp
                    ),
                    color = Color.White.copy(alpha = 0.94f),
                    maxLines = 1
                )
                if (amPmText.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = amPmText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = GoldAccentSoft,
                        modifier = Modifier.padding(bottom = 11.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = dateText,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.58f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            val pillAccent = if (isCameraAlwaysOn) GlowingGreenSuccess else GoldAccentSoft
            Surface(
                shape = RoundedCornerShape(50),
                color = pillAccent.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, pillAccent.copy(alpha = 0.42f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isCameraAlwaysOn) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .alpha(pulseAlpha.coerceIn(0.45f, 1f))
                                .clip(CircleShape)
                                .background(GlowingGreenSuccess)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.VideocamOff,
                            contentDescription = null,
                            tint = GoldAccentSoft,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = when {
                            isCameraAlwaysOn -> if (lang == AppLanguage.ARABIC) {
                                "استعداد • الكاميرا تراقب لبدء المسح"
                            } else {
                                "Standby • Watching for person"
                            }
                            hasProximitySensor -> if (lang == AppLanguage.ARABIC) {
                                "الكاميرا مغلقة • لوّح بيدك أو المس"
                            } else {
                                "Camera Off • Wave hand or tap"
                            }
                            else -> if (lang == AppLanguage.ARABIC) {
                                "الكاميرا مغلقة • المس الشاشة للمسح"
                            } else {
                                "Camera Off • Tap screen to scan"
                            }
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                }
            }
        }

        // Bottom wake hint
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.FaceRetouchingNatural,
                contentDescription = null,
                tint = GoldAccentSoft.copy(alpha = 0.78f),
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = when {
                    isCameraAlwaysOn -> if (lang == AppLanguage.ARABIC) {
                        "اقترب أمام الكاميرا ليبدأ المسح تلقائياً (أو المس الشاشة)"
                    } else {
                        "Step in front to wake & scan automatically (or tap screen)"
                    }
                    hasProximitySensor -> if (lang == AppLanguage.ARABIC) {
                        "الكاميرا متوقفة لتوفير الطاقة — مستشعر القرب يشغّل المسح تلقائياً"
                    } else {
                        "Zero camera power in standby — proximity sensor wakes the scanner"
                    }
                    else -> if (lang == AppLanguage.ARABIC) {
                        "المس أي مكان لفتح الكاميرا وبدء المسح التلقائي"
                    } else {
                        "Tap anywhere to open the camera and auto-scan"
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.56f),
                textAlign = TextAlign.Center
            )
        }
    }
}
