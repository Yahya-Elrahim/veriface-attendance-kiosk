package com.lumilac.ui.components.scanner

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumilac.ui.theme.GlowingGreenSuccess
import com.lumilac.ui.theme.GlowingRedAlert
import com.lumilac.ui.theme.GoldAccent
import com.lumilac.ui.theme.GoldAccentSoft
import com.lumilac.ui.theme.JetBrainsMonoFamily
import com.lumilac.ui.theme.NavyBrandDeep
import com.lumilac.util.AppLanguage
import com.lumilac.util.KioskVoiceGreetingManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val CelebrationDeepBg = Color(0xFF060B14)

/**
 * Full-screen choreographed celebration overlay shown after a confirmed Check-In or Check-Out.
 * Uses the midnight navy base so it dissolves seamlessly into KioskStandbyOverlay once complete.
 */
@Composable
internal fun AttendanceSuccessOverlay(
    lang: AppLanguage,
    employeeName: String,
    actionType: String,
    formattedTimestamp: String?,
    department: String?,
    durationMs: Long,
    isVoiceGreetingEnabled: Boolean,
    willReturnToStandby: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    customWelcomeText: String = "",
    customGoodbyeText: String = ""
) {
    val isCheckIn = actionType == "CHECK_IN"
    val primaryAccent = if (isCheckIn) GlowingGreenSuccess else GlowingRedAlert
    val softAccent = if (isCheckIn) Color(0xFF6EE7B7) else Color(0xFFFCA5A5)
    val deepTint = if (isCheckIn) Color(0xFF063225) else Color(0xFF331117)

    val badgeScale = remember { Animatable(0.4f) }
    val ringSweep = remember { Animatable(0f) }
    val glyphProgress = remember { Animatable(0f) }
    val rippleOne = remember { Animatable(0f) }
    val rippleTwo = remember { Animatable(0f) }
    val sparkleBurst = remember { Animatable(0f) }
    val timerProgress = remember { Animatable(1f) }
    var showTextBlock by remember { mutableStateOf(false) }

    val safeDurationMs = durationMs.coerceAtLeast(2400L)

    LaunchedEffect(employeeName, actionType, formattedTimestamp) {
        badgeScale.snapTo(0.45f)
        ringSweep.snapTo(0f)
        glyphProgress.snapTo(0f)
        rippleOne.snapTo(0f)
        rippleTwo.snapTo(0f)
        sparkleBurst.snapTo(0f)
        timerProgress.snapTo(1f)
        showTextBlock = false

        launch {
            badgeScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.52f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            ringSweep.animateTo(
                targetValue = 360f,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(180L)
            glyphProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            )
        }
        launch {
            rippleOne.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 980, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(160L)
            rippleTwo.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1050, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(220L)
            sparkleBurst.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(140L)
            showTextBlock = true
        }
        launch {
            timerProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = safeDurationMs.toInt(), easing = LinearEasing)
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "celebration_ambient")
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    val greetingWord = KioskVoiceGreetingManager.resolveGreetingWord(
        actionType = actionType,
        language = lang,
        customWelcome = customWelcomeText,
        customGoodbye = customGoodbyeText
    )
    val statusChipLabel = when (lang) {
        AppLanguage.ARABIC -> if (isCheckIn) "تم تسجيل الدخول" else "تم تسجيل الخروج"
        AppLanguage.ENGLISH -> if (isCheckIn) "CHECKED IN" else "CHECKED OUT"
    }
    val subMessage = when (lang) {
        AppLanguage.ARABIC -> if (isCheckIn) "نتمنى لك يوماً موفقاً" else "شكراً لك، نراك قريباً"
        AppLanguage.ENGLISH -> if (isCheckIn) "Have a wonderful day ahead" else "See you next time"
    }
    val returnLabel = when (lang) {
        AppLanguage.ARABIC -> if (willReturnToStandby) "العودة لوضع الاستعداد..." else "جاري العودة..."
        AppLanguage.ENGLISH -> if (willReturnToStandby) "Returning to standby..." else "Returning to scanner..."
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CelebrationDeepBg)
            .drawBehind {
                val center = Offset(size.width * 0.5f, size.height * 0.41f)
                val maxRadius = maxOf(size.width, size.height) * 0.62f * glowPulse
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryAccent.copy(alpha = 0.34f),
                            deepTint.copy(alpha = 0.55f),
                            NavyBrandDeep.copy(alpha = 0.25f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = maxRadius
                    ),
                    radius = maxRadius,
                    center = center
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onDismiss
            )
            .semantics {
                contentDescription = "$statusChipLabel. $greetingWord $employeeName"
            }
            .testTag("attendance_success_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Status Chip
            AnimatedVisibility(
                visible = showTextBlock,
                enter = fadeIn(tween(260)) + slideInVertically(tween(300)) { -it / 2 }
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = primaryAccent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(primaryAccent)
                        )
                        Text(
                            text = if (!formattedTimestamp.isNullOrBlank()) {
                                "$statusChipLabel  •  $formattedTimestamp"
                            } else {
                                statusChipLabel
                            },
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFamily,
                                letterSpacing = 0.8.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = softAccent
                        )
                    }
                }
            }

            // Centerpiece Animated Medallion + Greeting Copy
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 520.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(232.dp)
                ) {
                    // Expanding Ripple Rings + Radial Sparkle Burst
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val baseR = size.minDimension * 0.27f
                        val maxRippleR = size.minDimension * 0.49f

                        // Ripple 1
                        val r1 = baseR + (maxRippleR - baseR) * rippleOne.value
                        val a1 = (1f - rippleOne.value).coerceIn(0f, 1f) * 0.55f
                        drawCircle(
                            color = primaryAccent.copy(alpha = a1),
                            radius = r1,
                            center = center,
                            style = Stroke(width = 3.dp.toPx())
                        )

                        // Ripple 2
                        val r2 = baseR + (maxRippleR - baseR) * rippleTwo.value
                        val a2 = (1f - rippleTwo.value).coerceIn(0f, 1f) * 0.35f
                        drawCircle(
                            color = GoldAccentSoft.copy(alpha = a2),
                            radius = r2,
                            center = center,
                            style = Stroke(width = 2.dp.toPx())
                        )

                        // Celebratory radial particle burst
                        val particleCount = 12
                        val burst = sparkleBurst.value
                        val particleAlpha = (1f - (burst * 0.85f)).coerceIn(0f, 1f) * if (burst > 0.02f) 1f else 0f
                        for (i in 0 until particleCount) {
                            val angle = (i * (360f / particleCount) - 90f) * (PI / 180.0)
                            val radiusOffset = if (i % 2 == 0) 0.46f else 0.39f
                            val dist = baseR + (size.minDimension * radiusOffset - baseR) * burst
                            val px = center.x + (cos(angle) * dist).toFloat()
                            val py = center.y + (sin(angle) * dist).toFloat()
                            val dotColor = if (i % 2 == 0) GoldAccentSoft else softAccent
                            val dotRadius = (if (i % 2 == 0) 4.5.dp else 3.2.dp).toPx() * (1f - burst * 0.35f)
                            drawCircle(
                                color = dotColor.copy(alpha = particleAlpha),
                                radius = dotRadius.coerceAtLeast(1f),
                                center = Offset(px, py)
                            )
                        }
                    }

                    // Core Medallion
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(134.dp)
                            .scale(badgeScale.value)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeW = 5.dp.toPx()
                            val inset = strokeW / 2f + 2.dp.toPx()
                            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)

                            // Inner translucent obsidian glass fill
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        primaryAccent.copy(alpha = 0.28f),
                                        deepTint.copy(alpha = 0.92f)
                                    )
                                ),
                                radius = (size.minDimension / 2f) - strokeW
                            )

                            // Subtle champagne gold orbital track
                            drawArc(
                                color = GoldAccent.copy(alpha = 0.22f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = 2.dp.toPx())
                            )

                            // Animated main ring sweep
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = listOf(primaryAccent, GoldAccentSoft, softAccent, primaryAccent)
                                ),
                                startAngle = -90f,
                                sweepAngle = ringSweep.value,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )

                            // Hand-drawn animated glyph inside medallion
                            val p = glyphProgress.value.coerceIn(0f, 1f)
                            if (p > 0f) {
                                val w = size.width
                                val h = size.height
                                val glyphStroke = Stroke(
                                    width = 6.5.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                                if (isCheckIn) {
                                    // Sweeping Checkmark
                                    val start = Offset(w * 0.31f, h * 0.52f)
                                    val mid = Offset(w * 0.45f, h * 0.65f)
                                    val end = Offset(w * 0.71f, h * 0.36f)
                                    val path = Path().apply {
                                        moveTo(start.x, start.y)
                                        if (p <= 0.38f) {
                                            val t = p / 0.38f
                                            lineTo(
                                                start.x + (mid.x - start.x) * t,
                                                start.y + (mid.y - start.y) * t
                                            )
                                        } else {
                                            lineTo(mid.x, mid.y)
                                            val t = (p - 0.38f) / 0.62f
                                            lineTo(
                                                mid.x + (end.x - mid.x) * t,
                                                mid.y + (end.y - mid.y) * t
                                            )
                                        }
                                    }
                                    drawPath(path = path, color = Color.White, style = glyphStroke)
                                } else {
                                    // Warm Departure Arrow + subtle vertical gate bar
                                    val barProgress = (p / 0.35f).coerceIn(0f, 1f)
                                    val gateTopY = h * 0.33f
                                    val gateBotY = h * 0.67f
                                    drawLine(
                                        color = GoldAccentSoft.copy(alpha = 0.9f),
                                        start = Offset(w * 0.34f, gateTopY),
                                        end = Offset(w * 0.34f, gateTopY + (gateBotY - gateTopY) * barProgress),
                                        strokeWidth = 5.5.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                    if (p > 0.25f) {
                                        val shaftT = ((p - 0.25f) / 0.4f).coerceIn(0f, 1f)
                                        val sx = w * 0.44f
                                        val ex = w * 0.71f
                                        val cy = h * 0.50f
                                        drawLine(
                                            color = Color.White,
                                            start = Offset(sx, cy),
                                            end = Offset(sx + (ex - sx) * shaftT, cy),
                                            strokeWidth = 6.dp.toPx(),
                                            cap = StrokeCap.Round
                                        )
                                    }
                                    if (p > 0.55f) {
                                        val headT = ((p - 0.55f) / 0.45f).coerceIn(0f, 1f)
                                        val tip = Offset(w * 0.71f, h * 0.50f)
                                        val topWing = Offset(w * 0.59f, h * 0.37f)
                                        val botWing = Offset(w * 0.59f, h * 0.63f)
                                        drawLine(
                                            color = Color.White,
                                            start = tip,
                                            end = Offset(
                                                tip.x + (topWing.x - tip.x) * headT,
                                                tip.y + (topWing.y - tip.y) * headT
                                            ),
                                            strokeWidth = 6.dp.toPx(),
                                            cap = StrokeCap.Round
                                        )
                                        drawLine(
                                            color = Color.White,
                                            start = tip,
                                            end = Offset(
                                                tip.x + (botWing.x - tip.x) * headT,
                                                tip.y + (botWing.y - tip.y) * headT
                                            ),
                                            strokeWidth = 6.dp.toPx(),
                                            cap = StrokeCap.Round
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                AnimatedVisibility(
                    visible = showTextBlock,
                    enter = fadeIn(tween(300)) + slideInVertically(
                        spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
                    ) { it / 2 }
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = greetingWord,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 24.sp,
                                letterSpacing = 0.6.sp
                            ),
                            fontWeight = FontWeight.Medium,
                            color = softAccent,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = employeeName,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 34.sp,
                                lineHeight = 40.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (!department.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = department,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.66f),
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = subMessage,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center
                        )

                        if (isVoiceGreetingEnabled) {
                            Spacer(modifier = Modifier.height(16.dp))
                            VoiceGreetingPulseBars(color = primaryAccent)
                        }
                    }
                }
            }

            // Bottom Return-to-Standby Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp)
                    .padding(bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(timerProgress.value.coerceIn(0f, 1f))
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(primaryAccent, GoldAccentSoft)
                                )
                            )
                    )
                }

                Text(
                    text = returnLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.56f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun VoiceGreetingPulseBars(color: Color) {
    val transition = rememberInfiniteTransition(label = "voice_bars")
    val barScales = listOf(0, 120, 240, 150, 60).mapIndexed { idx, delayMs ->
        val animated by transition.animateFloat(
            initialValue = 0.3f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 480 + (idx % 2) * 140,
                    delayMillis = delayMs,
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "voice_bar_$idx"
        )
        animated
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .alpha(0.88f)
            .padding(vertical = 4.dp)
    ) {
        barScales.forEach { scale ->
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height((8f + 16f * scale).dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}
