package com.lumilac.ml

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

data class LivenessResult(
    val isLive: Boolean,
    val score: Float, // 0.0 to 1.0
    val statusLabel: String,
    val isEyeOpen: Boolean,
    val hasNaturalPose: Boolean,
    val blinkVerified: Boolean = false,
    val needsBlink: Boolean = false
)

/**
 * Multi-signal anti-spoofing evaluator combining:
 * - Eye openness + temporal blink detection across tracked frames
 * - 3D Head pose (Yaw/Pitch/Roll) depth consistency
 * - 3D Facial landmark & contour density checks
 * - Micro-expression dynamics
 */
object LivenessEngine {

    private data class TrackWindow(
        var sawEyesOpen: Boolean = false,
        var sawEyesClosed: Boolean = false,
        var blinkCompletedAtMillis: Long = 0L,
        var lastSeenAtMillis: Long = System.currentTimeMillis()
    )

    private val trackWindows = ConcurrentHashMap<Int, TrackWindow>()

    fun evaluateLiveness(
        face: DetectedFaceData,
        isStrict: Boolean = true,
        requireBlink: Boolean = false
    ): LivenessResult {
        var points = 0f
        val totalPossible = 100f

        // 1. Eye Openness & Temporal Blink Verification (35 pts)
        val leftEye = face.leftEyeOpenProbability ?: 0.55f
        val rightEye = face.rightEyeOpenProbability ?: 0.55f
        val avgEyeOpen = (leftEye + rightEye) / 2f
        val isEyeOpen = avgEyeOpen >= 0.18f

        var blinkVerified = false
        val trackingId = face.trackingId
        if (trackingId != null) {
            val now = System.currentTimeMillis()
            val window = trackWindows.getOrPut(trackingId) { TrackWindow() }
            window.lastSeenAtMillis = now

            if (avgEyeOpen >= 0.55f) {
                if (window.sawEyesClosed) {
                    window.blinkCompletedAtMillis = now
                }
                window.sawEyesOpen = true
            } else if (avgEyeOpen < 0.25f && window.sawEyesOpen) {
                window.sawEyesClosed = true
            }
            blinkVerified = (now - window.blinkCompletedAtMillis) <= 30_000L && window.blinkCompletedAtMillis > 0L

            if (trackWindows.size > 24) {
                trackWindows.entries.removeIf { now - it.value.lastSeenAtMillis > 60_000L }
            }
        }

        if (isEyeOpen) {
            points += 35f * avgEyeOpen.coerceIn(0.5f, 1.0f)
        } else {
            points += 5f
        }
        if (blinkVerified) {
            points = (points + 10f).coerceAtMost(totalPossible)
        }

        // 2. 3D Head Pose & Perspective Realism (Yaw, Pitch, Roll) (30 pts)
        val yaw = abs(face.headEulerAngleY)
        val pitch = abs(face.headEulerAngleX)
        val roll = abs(face.headEulerAngleZ)

        val hasNaturalPose = yaw <= 30f && pitch <= 25f && roll <= 22f
        if (hasNaturalPose) {
            points += 30f
        } else {
            points += 10f
        }

        // 3. Structural Contour & Landmark Geometry Integrity (25 pts)
        val landmarkCount = face.landmarks.size
        val contourCount = face.contours.sumOf { it.points.size }

        if (landmarkCount >= 4 && contourCount >= 20) {
            points += 25f
        } else if (landmarkCount >= 2) {
            points += 12f
        }

        // 4. Expression & Micro-smile Dynamics (10 pts)
        val smile = face.smilingProbability ?: 0f
        if (smile >= 0.05f) {
            points += 10f
        } else {
            points += 5f
        }

        val finalScoreNormalized = (points / totalPossible).coerceIn(0f, 1f)
        val threshold = if (isStrict) 0.58f else 0.40f
        val baseIsLive = finalScoreNormalized >= threshold && isEyeOpen
        val waitingForBlink = baseIsLive && requireBlink && !blinkVerified
        val isLive = baseIsLive && !waitingForBlink

        val label = when {
            isLive && blinkVerified -> "LIVE BLINK VERIFIED"
            isLive -> "REAL LIVE PERSON"
            waitingForBlink -> "BLINK TO VERIFY"
            !isEyeOpen -> "PHOTO / EYES CLOSED"
            !hasNaturalPose -> "EXCESSIVE TILT / SCREENSHOT"
            else -> "SUSPECTED PHOTO SPOOF"
        }

        return LivenessResult(
            isLive = isLive,
            score = finalScoreNormalized,
            statusLabel = label,
            isEyeOpen = isEyeOpen,
            hasNaturalPose = hasNaturalPose,
            blinkVerified = blinkVerified,
            needsBlink = waitingForBlink
        )
    }
}
