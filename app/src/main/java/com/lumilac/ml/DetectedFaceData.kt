package com.lumilac.ml

import android.graphics.PointF
import android.graphics.Rect

data class LandmarkPoint(
    val type: Int,
    val position: PointF
)

data class FaceContourPoint(
    val type: Int,
    val points: List<PointF>
)

data class DetectedFaceData(
    val trackingId: Int?,
    val boundingBox: Rect,
    val imageWidth: Int,
    val imageHeight: Int,
    val landmarks: List<LandmarkPoint>,
    val contours: List<FaceContourPoint>,
    val headEulerAngleX: Float, // Pitch (up/down tilt)
    val headEulerAngleY: Float, // Yaw (left/right rotation)
    val headEulerAngleZ: Float, // Roll (side tilt)
    val smilingProbability: Float?,
    val leftEyeOpenProbability: Float?,
    val rightEyeOpenProbability: Float?,
    val featureVector: FloatArray // Geometric landmark ratio signature
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as DetectedFaceData
        if (trackingId != other.trackingId) return false
        if (boundingBox != other.boundingBox) return false
        if (!featureVector.contentEquals(other.featureVector)) return false
        return true
    }

    override fun hashCode(): Int {
        var result = trackingId ?: 0
        result = 31 * result + boundingBox.hashCode()
        result = 31 * result + featureVector.contentHashCode()
        return result
    }
}
