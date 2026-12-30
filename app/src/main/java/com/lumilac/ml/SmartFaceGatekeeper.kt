package com.lumilac.ml

import android.graphics.Rect
import kotlin.math.abs

enum class KioskDetectionMode {
    SMART_AUTO,
    TAP_TO_START;

    companion object {
        fun fromRaw(raw: String?): KioskDetectionMode {
            return when (raw?.trim()?.uppercase()) {
                "TAP_TO_START", "MANUAL", "CLICK_TO_START" -> TAP_TO_START
                else -> SMART_AUTO
            }
        }
    }
}

data class GatekeeperConfig(
    val detectionMode: KioskDetectionMode = KioskDetectionMode.SMART_AUTO,
    val minFaceSizeRatio: Float = 0.28f,
    val roiCenterX: Float = 0.5f,
    val roiCenterY: Float = 0.46f,
    val roiWidthRatio: Float = 0.56f,
    val roiHeightRatio: Float = 0.56f,
    val maxYawDeg: Float = 18f,
    val maxPitchDeg: Float = 15f,
    val maxRollDeg: Float = 15f,
    val dwellTimeMs: Long = 1000L
)

data class GatekeeperFaceCandidate(
    val trackingId: Int?,
    val boundingBox: Rect,
    val headEulerAngleX: Float,
    val headEulerAngleY: Float,
    val headEulerAngleZ: Float
)

enum class GatekeeperGuidance {
    AWAITING_TAP,
    NO_FACE,
    MOVE_CLOSER,
    CENTER_FACE,
    LOOK_DIRECTLY,
    HOLD_STILL,
    READY
}

sealed class GatekeeperState {
    data class Idle(
        val guidance: GatekeeperGuidance,
        val primaryBoundingBox: Rect? = null,
        val frameWidth: Int = 0,
        val frameHeight: Int = 0
    ) : GatekeeperState()

    data class AligningHolding(
        val trackingId: Int,
        val progress: Float,
        val elapsedMs: Long,
        val targetMs: Long,
        val primaryBoundingBox: Rect,
        val frameWidth: Int,
        val frameHeight: Int
    ) : GatekeeperState()

    data class ReadyToRecognize(
        val trackingId: Int,
        val primaryBoundingBox: Rect,
        val frameWidth: Int,
        val frameHeight: Int
    ) : GatekeeperState()
}

/**
 * Thread-safe biometric gatekeeper plugged into CameraX [ImageAnalysis.Analyzer].
 *
 * Filters out distant passers-by, off-center faces, and sideways glances, and requires the same
 * ML Kit tracked face ([trackingId]) to hold position inside the center ROI continuously for
 * [GatekeeperConfig.dwellTimeMs] (default 1000 ms) before unlocking face embedding & matching.
 */
class SmartFaceGatekeeper(
    initialConfig: GatekeeperConfig = GatekeeperConfig(),
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private val lock = Any()
    private var config: GatekeeperConfig = initialConfig
    private var tapSessionArmed: Boolean = false

    private var activeTrackingId: Int? = null
    private var dwellStartMs: Long = 0L
    private var hasTriggeredForActiveTrack: Boolean = false

    fun getConfig(): GatekeeperConfig = synchronized(lock) { config }

    fun updateConfig(newConfig: GatekeeperConfig) {
        synchronized(lock) {
            val modeChanged = config.detectionMode != newConfig.detectionMode
            config = newConfig.copy(
                minFaceSizeRatio = newConfig.minFaceSizeRatio.coerceIn(0.15f, 0.60f),
                dwellTimeMs = newConfig.dwellTimeMs.coerceIn(300L, 5000L),
                maxYawDeg = newConfig.maxYawDeg.coerceIn(5f, 35f),
                maxPitchDeg = newConfig.maxPitchDeg.coerceIn(5f, 35f),
                maxRollDeg = newConfig.maxRollDeg.coerceIn(5f, 35f)
            )
            if (modeChanged) {
                tapSessionArmed = false
                resetDwellLocked()
            }
        }
    }

    fun armTapToStart() {
        synchronized(lock) {
            tapSessionArmed = true
            resetDwellLocked()
        }
    }

    fun disarmTapToStart() {
        synchronized(lock) {
            tapSessionArmed = false
            resetDwellLocked()
        }
    }

    fun isTapSessionArmed(): Boolean = synchronized(lock) {
        config.detectionMode == KioskDetectionMode.SMART_AUTO || tapSessionArmed
    }

    fun reset() {
        synchronized(lock) {
            resetDwellLocked()
        }
    }

    fun acknowledgeRecognitionDispatched() {
        synchronized(lock) {
            hasTriggeredForActiveTrack = true
            if (config.detectionMode == KioskDetectionMode.TAP_TO_START) {
                tapSessionArmed = false
            }
        }
    }

    /**
     * Re-arms the active trackingId for one more evaluation frame (used while waiting for
     * multi-frame match consensus or natural blink verification) without resetting the dwell timer.
     */
    fun requestNextEvaluationFrame() {
        synchronized(lock) {
            if (activeTrackingId != null) {
                hasTriggeredForActiveTrack = false
                if (config.detectionMode == KioskDetectionMode.TAP_TO_START) {
                    tapSessionArmed = true
                }
            }
        }
    }

    fun evaluate(
        faces: List<GatekeeperFaceCandidate>,
        frameWidth: Int,
        frameHeight: Int,
        nowMs: Long = clockMs()
    ): GatekeeperState {
        synchronized(lock) {
            val cfg = config
            if (cfg.detectionMode == KioskDetectionMode.TAP_TO_START && !tapSessionArmed) {
                resetDwellLocked()
                return GatekeeperState.Idle(
                    guidance = GatekeeperGuidance.AWAITING_TAP,
                    frameWidth = frameWidth,
                    frameHeight = frameHeight
                )
            }

            if (faces.isEmpty() || frameWidth <= 0 || frameHeight <= 0) {
                resetDwellLocked()
                return GatekeeperState.Idle(
                    guidance = GatekeeperGuidance.NO_FACE,
                    frameWidth = frameWidth,
                    frameHeight = frameHeight
                )
            }

            // Pick the primary (largest) face by bounding box area
            val primary = faces.maxByOrNull { face ->
                face.boundingBox.width().coerceAtLeast(0).toLong() *
                    face.boundingBox.height().coerceAtLeast(0).toLong()
            } ?: run {
                resetDwellLocked()
                return GatekeeperState.Idle(GatekeeperGuidance.NO_FACE)
            }

            val box = primary.boundingBox
            val boxW = box.width().coerceAtLeast(0).toFloat()
            val boxH = box.height().coerceAtLeast(0).toFloat()
            val widthRatio = boxW / frameWidth.toFloat()
            val heightRatio = boxH / frameHeight.toFloat()
            val dominantSizeRatio = maxOf(widthRatio, heightRatio)
            val minorSizeRatio = minOf(widthRatio, heightRatio)

            // 1. Proximity / Face Size Filter
            if (dominantSizeRatio < cfg.minFaceSizeRatio || minorSizeRatio < (cfg.minFaceSizeRatio * 0.55f)) {
                resetDwellLocked()
                return GatekeeperState.Idle(
                    guidance = GatekeeperGuidance.MOVE_CLOSER,
                    primaryBoundingBox = box,
                    frameWidth = frameWidth,
                    frameHeight = frameHeight
                )
            }

            // 2. Center Alignment ROI Filter
            val normCenterX = box.exactCenterX() / frameWidth.toFloat()
            val normCenterY = box.exactCenterY() / frameHeight.toFloat()
            val halfRoiW = cfg.roiWidthRatio / 2f
            val halfRoiH = cfg.roiHeightRatio / 2f
            val inCenterRoi = abs(normCenterX - cfg.roiCenterX) <= halfRoiW &&
                abs(normCenterY - cfg.roiCenterY) <= halfRoiH

            if (!inCenterRoi) {
                resetDwellLocked()
                return GatekeeperState.Idle(
                    guidance = GatekeeperGuidance.CENTER_FACE,
                    primaryBoundingBox = box,
                    frameWidth = frameWidth,
                    frameHeight = frameHeight
                )
            }

            // 3. Head Pose Filter (looking directly at camera)
            val isLookingAtCamera = abs(primary.headEulerAngleY) < cfg.maxYawDeg &&
                abs(primary.headEulerAngleX) < cfg.maxPitchDeg &&
                abs(primary.headEulerAngleZ) < cfg.maxRollDeg

            if (!isLookingAtCamera) {
                resetDwellLocked()
                return GatekeeperState.Idle(
                    guidance = GatekeeperGuidance.LOOK_DIRECTLY,
                    primaryBoundingBox = box,
                    frameWidth = frameWidth,
                    frameHeight = frameHeight
                )
            }

            // 4. Dwell Time / Stability Timer for the same trackingId
            val trackId = primary.trackingId
            if (trackId == null) {
                resetDwellLocked()
                return GatekeeperState.Idle(
                    guidance = GatekeeperGuidance.HOLD_STILL,
                    primaryBoundingBox = box,
                    frameWidth = frameWidth,
                    frameHeight = frameHeight
                )
            }

            if (activeTrackingId != trackId) {
                activeTrackingId = trackId
                dwellStartMs = nowMs
                hasTriggeredForActiveTrack = false
            }

            val elapsed = (nowMs - dwellStartMs).coerceAtLeast(0L)
            val targetMs = cfg.dwellTimeMs.coerceAtLeast(1L)
            val progress = (elapsed.toFloat() / targetMs.toFloat()).coerceIn(0f, 1f)

            return if (elapsed >= targetMs && !hasTriggeredForActiveTrack) {
                GatekeeperState.ReadyToRecognize(
                    trackingId = trackId,
                    primaryBoundingBox = box,
                    frameWidth = frameWidth,
                    frameHeight = frameHeight
                )
            } else if (hasTriggeredForActiveTrack) {
                // Keep progress ring full cleanly while recognition/cooldown handles the result
                GatekeeperState.AligningHolding(
                    trackingId = trackId,
                    progress = 1f,
                    elapsedMs = targetMs,
                    targetMs = targetMs,
                    primaryBoundingBox = box,
                    frameWidth = frameWidth,
                    frameHeight = frameHeight
                )
            } else {
                GatekeeperState.AligningHolding(
                    trackingId = trackId,
                    progress = progress,
                    elapsedMs = elapsed,
                    targetMs = targetMs,
                    primaryBoundingBox = box,
                    frameWidth = frameWidth,
                    frameHeight = frameHeight
                )
            }
        }
    }

    private fun resetDwellLocked() {
        activeTrackingId = null
        dwellStartMs = 0L
        hasTriggeredForActiveTrack = false
    }
}
