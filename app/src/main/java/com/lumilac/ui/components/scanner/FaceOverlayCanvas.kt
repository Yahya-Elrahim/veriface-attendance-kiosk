package com.lumilac.ui.components.scanner

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumilac.ml.DetectedFaceData
import com.lumilac.ml.FaceMatchingEngine
import com.lumilac.ml.GatekeeperGuidance
import com.lumilac.ml.KioskScannerUiState
import com.lumilac.ui.theme.AmberWarning
import com.lumilac.ui.theme.CameraHudSurface
import com.lumilac.ui.theme.GlowingGreenSuccess
import com.lumilac.ui.theme.GoldAccentSoft
import com.lumilac.util.AppLanguage
import com.lumilac.util.LocalAppLanguage

@OptIn(ExperimentalTextApi::class)
@Composable
fun FaceOverlayCanvas(
    faces: List<DetectedFaceData>,
    scannerUiState: KioskScannerUiState = KioskScannerUiState.Idle(),
    latestMatchResult: FaceMatchingEngine.MatchResult? = null,
    drawMesh: Boolean = true,
    isFrontCamera: Boolean = true,
    showGuideOverlay: Boolean = true,
    roiCenterX: Float = 0.5f,
    roiCenterY: Float = 0.46f,
    roiWidthRatio: Float = 0.56f,
    roiHeightRatio: Float = 0.56f,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val lang = LocalAppLanguage.current

    val infiniteTransition = rememberInfiniteTransition(label = "face_flow")
    val flowProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laser_sweep"
    )

    val rotationProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "hud_rotation"
    )

    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hud_pulse"
    )

    val targetProgress = when (scannerUiState) {
        is KioskScannerUiState.AligningHolding -> scannerUiState.progress.coerceIn(0f, 1f)
        is KioskScannerUiState.Recognizing -> 1f
        else -> 0f
    }
    val smoothDwellProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 80, easing = LinearEasing),
        label = "dwell_ring_progress"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val canvasWidth = size.width
        val canvasHeight = size.height

        val guideCenterX = canvasWidth * roiCenterX
        val guideCenterY = canvasHeight * roiCenterY
        val hudRadius = minOf(canvasWidth * roiWidthRatio, canvasHeight * roiHeightRatio) * 0.48f
        val ringDiameter = hudRadius * 2.08f
        val ringTopLeft = Offset(guideCenterX - ringDiameter / 2f, guideCenterY - ringDiameter / 2f)

        val isHolding = scannerUiState is KioskScannerUiState.AligningHolding ||
            scannerUiState is KioskScannerUiState.Recognizing
        val isAwaitingTap = scannerUiState is KioskScannerUiState.Idle && scannerUiState.awaitingTap

        val ringBaseColor = when {
            scannerUiState is KioskScannerUiState.Recognizing -> GlowingGreenSuccess
            isHolding -> lerp(GoldAccentSoft, GlowingGreenSuccess, smoothDwellProgress)
            scannerUiState is KioskScannerUiState.Idle &&
                (scannerUiState.guidance == GatekeeperGuidance.CENTER_FACE ||
                    scannerUiState.guidance == GatekeeperGuidance.LOOK_DIRECTLY ||
                    scannerUiState.guidance == GatekeeperGuidance.MOVE_CLOSER) -> AmberWarning
            else -> GoldAccentSoft
        }

        if (showGuideOverlay) {
            // Subtle outer orbital guide track
            drawCircle(
                color = ringBaseColor.copy(alpha = if (isHolding) 0.25f else pulseAlpha * 0.42f),
                radius = hudRadius * 1.04f,
                center = Offset(guideCenterX, guideCenterY),
                style = Stroke(
                    width = if (isHolding) 5.dp.toPx() else 1.5.dp.toPx(),
                    pathEffect = if (isHolding) null else PathEffect.dashPathEffect(
                        floatArrayOf(18f, 14f),
                        phase = rotationProgress * 1.5f
                    )
                )
            )

            // Smooth circular progress ring around the face guide box as dwell timer fills up
            if (smoothDwellProgress > 0.01f) {
                drawArc(
                    color = ringBaseColor,
                    startAngle = -90f,
                    sweepAngle = 360f * smoothDwellProgress,
                    useCenter = false,
                    topLeft = ringTopLeft,
                    size = Size(ringDiameter, ringDiameter),
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Inner oval face ROI guide
            val faceW = hudRadius * 1.15f
            val faceH = hudRadius * 1.48f
            if (!isAwaitingTap) {
                drawRoundRect(
                    color = ringBaseColor.copy(alpha = if (isHolding) 0.55f else 0.28f),
                    topLeft = Offset(guideCenterX - faceW / 2f, guideCenterY - faceH / 2f),
                    size = Size(faceW, faceH),
                    cornerRadius = CornerRadius(faceW * 0.45f, faceH * 0.45f),
                    style = Stroke(width = if (isHolding) 2.5.dp.toPx() else 1.8.dp.toPx())
                )
            }

            // Idle laser sweep when waiting in center ROI with no active face
            if (faces.isEmpty() && !isAwaitingTap &&
                scannerUiState !is KioskScannerUiState.ResultWithUndo &&
                scannerUiState !is KioskScannerUiState.Cooldown
            ) {
                val scanLineY = (guideCenterY - faceH / 2f) + (faceH * flowProgress)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            ringBaseColor.copy(alpha = 0f),
                            ringBaseColor.copy(alpha = 0.28f),
                            Color.White.copy(alpha = 0.65f),
                            ringBaseColor.copy(alpha = 0.28f),
                            ringBaseColor.copy(alpha = 0f)
                        ),
                        startY = scanLineY - 12.dp.toPx(),
                        endY = scanLineY + 12.dp.toPx()
                    ),
                    topLeft = Offset(guideCenterX - faceW / 2f + 4.dp.toPx(), scanLineY - 12.dp.toPx()),
                    size = Size(faceW - 8.dp.toPx(), 24.dp.toPx())
                )

                drawLine(
                    color = Color.White.copy(alpha = 0.88f),
                    start = Offset(guideCenterX - faceW / 2f + 8.dp.toPx(), scanLineY),
                    end = Offset(guideCenterX + faceW / 2f - 8.dp.toPx(), scanLineY),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Guidance / Progress label directly below guide ring
        val guidePromptText = when (scannerUiState) {
            is KioskScannerUiState.AligningHolding -> {
                val pct = (smoothDwellProgress * 100).toInt().coerceIn(0, 100)
                if (lang == AppLanguage.ARABIC) "يرجى الثبات • $pct%" else "HOLD STILL • $pct%"
            }
            is KioskScannerUiState.Recognizing -> {
                scannerUiState.statusMessage?.takeIf { it.isNotBlank() }?.uppercase()
                    ?: if (lang == AppLanguage.ARABIC) "جاري التحقق من الهوية..." else "RECOGNIZING..."
            }
            is KioskScannerUiState.Idle -> {
                when (scannerUiState.guidance) {
                    GatekeeperGuidance.AWAITING_TAP -> ""
                    GatekeeperGuidance.MOVE_CLOSER ->
                        if (lang == AppLanguage.ARABIC) "اقترب قليلاً من الكاميرا" else "STEP CLOSER TO CAMERA"
                    GatekeeperGuidance.CENTER_FACE ->
                        if (lang == AppLanguage.ARABIC) "ضع الوجه في منتصف الدائرة" else "CENTER FACE IN GUIDE"
                    GatekeeperGuidance.LOOK_DIRECTLY ->
                        if (lang == AppLanguage.ARABIC) "انظر مباشرة إلى الكاميرا" else "LOOK DIRECTLY AT CAMERA"
                    GatekeeperGuidance.HOLD_STILL ->
                        if (lang == AppLanguage.ARABIC) "حافظ على ثبات الوجه" else "HOLD STEADY IN GUIDE"
                    GatekeeperGuidance.NO_FACE, GatekeeperGuidance.READY ->
                        if (lang == AppLanguage.ARABIC) "قف داخل الإطار للمسح التلقائي" else "STAND IN FRAME FOR CHECK-IN"
                }
            }
            else -> ""
        }

        if (showGuideOverlay && guidePromptText.isNotBlank()) {
            val textResult = textMeasurer.measure(
                text = guidePromptText,
                style = TextStyle(
                    color = if (isHolding) ringBaseColor else Color.White.copy(alpha = 0.92f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = if (lang == AppLanguage.ARABIC) 0.sp else 0.9.sp
                )
            )
            val pillW = textResult.size.width + 26.dp.toPx()
            val pillH = textResult.size.height + 14.dp.toPx()
            val pillLeft = (guideCenterX - pillW / 2f).coerceIn(12f, (canvasWidth - pillW - 12f).coerceAtLeast(12f))
            val pillTop = (guideCenterY + ringDiameter / 2f + 16.dp.toPx())
                .coerceAtMost(canvasHeight - pillH - 24.dp.toPx())

            drawRoundRect(
                color = CameraHudSurface,
                topLeft = Offset(pillLeft, pillTop),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(pillH / 2f)
            )
            drawRoundRect(
                color = ringBaseColor.copy(alpha = 0.7f),
                topLeft = Offset(pillLeft, pillTop),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(pillH / 2f),
                style = Stroke(width = 1.dp.toPx())
            )
            drawText(
                textLayoutResult = textResult,
                topLeft = Offset(
                    pillLeft + (pillW - textResult.size.width) / 2f,
                    pillTop + (pillH - textResult.size.height) / 2f
                )
            )
        }

        // Draw tracked face bounding brackets & optional 3D mesh
        for (face in faces) {
            val imgWidth = if (face.imageWidth > 0) face.imageWidth.toFloat() else canvasWidth
            val imgHeight = if (face.imageHeight > 0) face.imageHeight.toFloat() else canvasHeight

            val scale = maxOf(canvasWidth / imgWidth, canvasHeight / imgHeight)
            val offsetX = (canvasWidth - imgWidth * scale) / 2f
            val offsetY = (canvasHeight - imgHeight * scale) / 2f

            fun mapX(x: Float): Float {
                val px = x * scale + offsetX
                return if (isFrontCamera) canvasWidth - px else px
            }

            fun mapY(y: Float): Float = y * scale + offsetY

            val bounds = face.boundingBox
            val rawLeft = bounds.left.toFloat()
            val rawRight = bounds.right.toFloat()
            val rawTop = bounds.top.toFloat()
            val rawBottom = bounds.bottom.toFloat()

            val left = if (isFrontCamera) mapX(rawRight) else mapX(rawLeft)
            val right = if (isFrontCamera) mapX(rawLeft) else mapX(rawRight)
            val top = mapY(rawTop)
            val bottom = mapY(rawBottom)

            val width = (right - left).coerceAtLeast(10f)
            val height = (bottom - top).coerceAtLeast(10f)

            val isMatched = latestMatchResult?.isMatch == true
            val boxColor = if (isMatched || isHolding) ringBaseColor else GoldAccentSoft
            val strokePx = 2.8.dp.toPx()
            val cornerLen = (width * 0.22f).coerceIn(18.dp.toPx(), 48.dp.toPx())
            val cornerRadius = 14.dp.toPx()

            val cornerPath = Path().apply {
                moveTo(left, top + cornerLen)
                lineTo(left, top + cornerRadius)
                quadraticTo(left, top, left + cornerRadius, top)
                lineTo(left + cornerLen, top)

                moveTo(right - cornerLen, top)
                lineTo(right - cornerRadius, top)
                quadraticTo(right, top, right, top + cornerRadius)
                lineTo(right, top + cornerLen)

                moveTo(right, bottom - cornerLen)
                lineTo(right, bottom - cornerRadius)
                quadraticTo(right, bottom, right - cornerRadius, bottom)
                lineTo(right - cornerLen, bottom)

                moveTo(left + cornerLen, bottom)
                lineTo(left + cornerRadius, bottom)
                quadraticTo(left, bottom, left, bottom - cornerRadius)
                lineTo(left, bottom - cornerLen)
            }

            drawPath(
                path = cornerPath,
                color = boxColor.copy(alpha = 0.9f),
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            if (drawMesh) {
                val mappedLandmarks = face.landmarks.map { lm ->
                    Offset(mapX(lm.position.x), mapY(lm.position.y))
                }

                if (mappedLandmarks.size >= 3) {
                    for (i in mappedLandmarks.indices) {
                        for (j in i + 1 until mappedLandmarks.size) {
                            val dist = (mappedLandmarks[i] - mappedLandmarks[j]).getDistance()
                            if (dist < width * 0.52f) {
                                drawLine(
                                    color = boxColor.copy(alpha = 0.16f + 0.16f * flowProgress),
                                    start = mappedLandmarks[i],
                                    end = mappedLandmarks[j],
                                    strokeWidth = 1.dp.toPx()
                                )
                            }
                        }
                    }
                }

                for (contour in face.contours) {
                    val points = contour.points
                    if (points.size > 1) {
                        val contourPath = Path()
                        val mappedPoints = points.map { Offset(mapX(it.x), mapY(it.y)) }
                        contourPath.moveTo(mappedPoints[0].x, mappedPoints[0].y)
                        for (i in 1 until mappedPoints.size) {
                            val pPrev = mappedPoints[i - 1]
                            val pCurr = mappedPoints[i]
                            contourPath.quadraticTo(
                                pPrev.x,
                                pPrev.y,
                                (pPrev.x + pCurr.x) / 2f,
                                (pPrev.y + pCurr.y) / 2f
                            )
                        }
                        contourPath.lineTo(mappedPoints.last().x, mappedPoints.last().y)
                        drawPath(
                            path = contourPath,
                            color = boxColor.copy(alpha = 0.42f),
                            style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }
            }
        }
    }
}
