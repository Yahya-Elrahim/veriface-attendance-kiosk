package com.lumilac.ui.components.scanner

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FaceRetouchingNatural
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumilac.ui.theme.GlowingGreenSuccess
import com.lumilac.ui.theme.GoldAccent
import com.lumilac.ui.theme.GoldAccentSoft
import com.lumilac.ui.theme.LocalIsDarkTheme
import com.lumilac.ui.theme.NavyBrand
import com.lumilac.ui.theme.NavyBrandDeep
import com.lumilac.ui.theme.NavyBrandMid

@Composable
fun GlowingScanButton(
    modifier: Modifier = Modifier,
    buttonSize: Dp = 140.dp,
    isWaiting: Boolean = true,
    isRecognized: Boolean = false,
    testTag: String = "glowing_scan_button",
    onClick: (() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val glowColor by animateColorAsState(
        targetValue = if (isRecognized) GlowingGreenSuccess else MaterialTheme.colorScheme.secondary,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "glow_color_anim"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "pulse_transition")

    val ringScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = if (isWaiting) 1.14f else 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring_scale"
    )

    val ringAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = if (isWaiting) 0.12f else 0.30f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring_alpha"
    )

    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation_angle"
    )

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1.0f,
        animationSpec = spring(stiffness = 480f, dampingRatio = 0.65f),
        label = "press_scale"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(buttonSize + 28.dp)
            .scale(pressScale)
            .testTag(testTag)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
    ) {
        // Outer Ambient Pulse Ring
        Box(
            modifier = Modifier
                .size(buttonSize + 14.dp)
                .scale(ringScale)
                .alpha(ringAlpha)
                .clip(CircleShape)
                .border(1.5.dp, glowColor, CircleShape)
        )

        // Precision Sweeping Gradient Ring
        Box(
            modifier = Modifier
                .size(buttonSize)
                .graphicsLayer { rotationZ = rotationAngle }
                .clip(CircleShape)
                .border(
                    width = 2.5.dp,
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            glowColor,
                            glowColor.copy(alpha = 0.08f),
                            glowColor.copy(alpha = 0.65f),
                            Color.Transparent,
                            glowColor
                        )
                    ),
                    shape = CircleShape
                )
        )

        // Inner Core Orb
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(buttonSize - 20.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            glowColor.copy(alpha = 0.18f),
                            MaterialTheme.colorScheme.surface,
                            glowColor.copy(alpha = 0.08f)
                        )
                    )
                )
                .border(
                    width = 1.5.dp,
                    color = glowColor.copy(alpha = 0.55f),
                    shape = CircleShape
                )
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (isRecognized) Icons.Default.Check else Icons.Default.FaceRetouchingNatural,
                    contentDescription = if (isRecognized) "Verified" else "Biometric Face Scan",
                    tint = glowColor,
                    modifier = Modifier.size(buttonSize * 0.34f)
                )

                if (!isRecognized && buttonSize >= 130.dp) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "SCAN",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.Bold,
                        color = glowColor,
                        letterSpacing = 1.4.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ScanMyFacePillButton(
    modifier: Modifier = Modifier,
    text: String = "Scan My Face",
    testTag: String = "scan_my_face_pill_button",
    accentColor: Color = GoldAccent,
    onClick: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1.0f,
        animationSpec = spring(stiffness = 480f, dampingRatio = 0.7f),
        label = "btn_press_scale"
    )

    val containerBrush = if (isDark) {
        Brush.horizontalGradient(listOf(GoldAccentSoft, GoldAccent))
    } else {
        Brush.horizontalGradient(listOf(NavyBrand, NavyBrandMid))
    }
    val contentColor = if (isDark) NavyBrandDeep else Color.White
    val borderColor = if (isDark) Color.White.copy(alpha = 0.2f) else accentColor.copy(alpha = 0.55f)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .scale(scale)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        shadowElevation = if (isDark || isPressed) 0.dp else 4.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .background(containerBrush)
                .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                .padding(horizontal = 20.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = null,
                    tint = if (isDark) NavyBrandDeep else GoldAccentSoft,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun FaceScanReticleGraphic(
    modifier: Modifier = Modifier,
    accentColor: Color = GoldAccent
) {
    val infiniteTransition = rememberInfiniteTransition(label = "face_reticle_anim")
    val scanPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scan_phase"
    )

    val reticlePulseScale by infiniteTransition.animateFloat(
        initialValue = 0.99f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "reticle_pulse"
    )

    val secondaryRingColor = MaterialTheme.colorScheme.primary

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .scale(reticlePulseScale)
            .padding(6.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Face,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f),
            modifier = Modifier.fillMaxSize(0.62f)
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val bracketLen = minOf(w, h) * 0.18f
            val cornerRadius = minOf(w, h) * 0.08f
            val strokeW = 3.dp.toPx()

            // Precision concentric Face-ID rings
            drawCircle(
                color = secondaryRingColor.copy(alpha = 0.10f),
                radius = minOf(w, h) * 0.44f,
                style = Stroke(width = 1.dp.toPx())
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.18f),
                radius = minOf(w, h) * 0.36f,
                style = Stroke(width = 1.2.dp.toPx())
            )

            // Rounded corner brackets
            val pad = 8.dp.toPx()
            val left = pad
            val top = pad
            val right = w - pad
            val bottom = h - pad

            val path = Path().apply {
                // Top-left
                moveTo(left, top + bracketLen)
                lineTo(left, top + cornerRadius)
                quadraticTo(left, top, left + cornerRadius, top)
                lineTo(left + bracketLen, top)

                // Top-right
                moveTo(right - bracketLen, top)
                lineTo(right - cornerRadius, top)
                quadraticTo(right, top, right, top + cornerRadius)
                lineTo(right, top + bracketLen)

                // Bottom-right
                moveTo(right, bottom - bracketLen)
                lineTo(right, bottom - cornerRadius)
                quadraticTo(right, bottom, right - cornerRadius, bottom)
                lineTo(right - bracketLen, bottom)

                // Bottom-left
                moveTo(left + bracketLen, bottom)
                lineTo(left + cornerRadius, bottom)
                quadraticTo(left, bottom, left, bottom - cornerRadius)
                lineTo(left, bottom - bracketLen)
            }

            drawPath(
                path = path,
                color = accentColor,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )

            // Smooth biometric sweep beam
            val normalizedY = (0.5f - 0.34f * kotlin.math.cos(scanPhase * Math.PI)).toFloat()
            val curY = h * normalizedY
            val curveOffset = (12.dp.toPx() * kotlin.math.sin(scanPhase * Math.PI)).toFloat()

            val beamPath = Path().apply {
                moveTo(left + 12.dp.toPx(), curY)
                quadraticTo(w / 2f, curY + curveOffset, right - 12.dp.toPx(), curY)
            }
            drawPath(
                path = beamPath,
                color = accentColor.copy(alpha = 0.85f),
                style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}
