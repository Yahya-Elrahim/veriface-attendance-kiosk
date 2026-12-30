package com.lumilac.ml

import android.graphics.Bitmap
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions

class FaceAnalyzer(
    val gatekeeper: SmartFaceGatekeeper = SmartFaceGatekeeper(),
    private val onFrameEvaluated: (List<DetectedFaceData>, Int, Int, GatekeeperState) -> Unit,
    private val onError: (Exception) -> Unit = {}
) : ImageAnalysis.Analyzer {

    private val detectorDelegate = lazy {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
            .setMinFaceSize(0.15f)
            .enableTracking()
            .build()

        FaceDetection.getClient(options)
    }

    private val detector: FaceDetector by detectorDelegate

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        val rotationDegrees = imageProxy.imageInfo.rotationDegrees
        val image = InputImage.fromMediaImage(mediaImage, rotationDegrees)

        // For correct UI bounding box rotation mapping
        val width = if (rotationDegrees == 90 || rotationDegrees == 270) imageProxy.height else imageProxy.width
        val height = if (rotationDegrees == 90 || rotationDegrees == 270) imageProxy.width else imageProxy.height

        // When TAP_TO_START is waiting for manual tap, skip ML Kit + bitmap work completely
        if (!gatekeeper.isTapSessionArmed()) {
            val state = gatekeeper.evaluate(emptyList(), width, height)
            onFrameEvaluated(emptyList(), width, height, state)
            imageProxy.close()
            return
        }

        detector.process(image)
            .addOnSuccessListener { faces ->
                val candidates = faces.map { face ->
                    GatekeeperFaceCandidate(
                        trackingId = face.trackingId,
                        boundingBox = face.boundingBox,
                        headEulerAngleX = face.headEulerAngleX,
                        headEulerAngleY = face.headEulerAngleY,
                        headEulerAngleZ = face.headEulerAngleZ
                    )
                }

                val gateState = gatekeeper.evaluate(candidates, width, height)

                // Only decode frame bitmap & extract FaceNet 128D embeddings once the dwell timer
                // unlocks ReadyToRecognize — preventing background passers-by from wasting CPU.
                val detectedList = if (gateState is GatekeeperState.ReadyToRecognize) {
                    val frameBitmap = extractRotatedBitmap(imageProxy, rotationDegrees)
                    gatekeeper.acknowledgeRecognitionDispatched()
                    faces.map { face ->
                        val isPrimaryTarget = face.trackingId == gateState.trackingId
                        parseFace(
                            face = face,
                            imgWidth = width,
                            imgHeight = height,
                            sourceBitmap = if (isPrimaryTarget) frameBitmap else null,
                            extractEmbedding = isPrimaryTarget
                        )
                    }
                } else {
                    faces.map { face ->
                        parseFace(
                            face = face,
                            imgWidth = width,
                            imgHeight = height,
                            sourceBitmap = null,
                            extractEmbedding = false
                        )
                    }
                }

                onFrameEvaluated(detectedList, width, height, gateState)
            }
            .addOnFailureListener { e ->
                onError(e)
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }

    private fun extractRotatedBitmap(imageProxy: ImageProxy, rotationDegrees: Int): Bitmap? {
        return try {
            val bmp = imageProxy.toBitmap()
            if (rotationDegrees != 0) {
                val matrix = android.graphics.Matrix()
                matrix.postRotate(rotationDegrees.toFloat())
                Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
            } else {
                bmp
            }
        } catch (_: Exception) {
            null
        }
    }

    fun analyzeBitmap(
        bitmap: Bitmap,
        onSuccess: (List<DetectedFaceData>) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        val image = InputImage.fromBitmap(bitmap, 0)
        detector.process(image)
            .addOnSuccessListener { faces ->
                val parsed = faces.map { parseFace(it, bitmap.width, bitmap.height, bitmap, extractEmbedding = true) }
                onSuccess(parsed)
            }
            .addOnFailureListener { e ->
                onFailure(e)
            }
    }

    private fun parseFace(
        face: Face,
        imgWidth: Int,
        imgHeight: Int,
        sourceBitmap: Bitmap? = null,
        extractEmbedding: Boolean = true
    ): DetectedFaceData {
        val landmarks = face.allLandmarks.map {
            LandmarkPoint(it.landmarkType, it.position)
        }

        val contours = face.allContours.map {
            FaceContourPoint(it.faceContourType, it.points)
        }

        val featureVector = if (extractEmbedding) {
            FaceMatchingEngine.extractFeatureVector(face, sourceBitmap)
        } else {
            FloatArray(0)
        }

        return DetectedFaceData(
            trackingId = face.trackingId,
            boundingBox = face.boundingBox,
            imageWidth = imgWidth,
            imageHeight = imgHeight,
            landmarks = landmarks,
            contours = contours,
            headEulerAngleX = face.headEulerAngleX,
            headEulerAngleY = face.headEulerAngleY,
            headEulerAngleZ = face.headEulerAngleZ,
            smilingProbability = face.smilingProbability,
            leftEyeOpenProbability = face.leftEyeOpenProbability,
            rightEyeOpenProbability = face.rightEyeOpenProbability,
            featureVector = featureVector
        )
    }

    fun close() {
        try {
            if (detectorDelegate.isInitialized()) {
                detector.close()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
