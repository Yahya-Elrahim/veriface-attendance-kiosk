package com.lumilac.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PointF
import android.util.Log
import com.lumilac.data.FaceProfileEntity
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceLandmark
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object FaceMatchingEngine {

    const val VECTOR_SIZE = 64

    private var faceNet: FaceNet? = null

    fun initialize(context: Context) {
        if (faceNet == null) {
            faceNet = FaceNet(context)
            Log.d("FaceMatchingEngine", "Initialized FaceMatchingEngine with FaceNet. Loaded: ${faceNet?.isModelLoaded}")
        }
    }

    val isFaceNetLoaded: Boolean
        get() = faceNet?.isModelLoaded == true

    /**
     * Extracts a normalized feature vector from ML Kit Face and source bitmap
     * Uses FaceNet deep learning if model is loaded, otherwise falls back to a 64-element geometric feature vector.
     */
    fun extractFeatureVector(face: Face, sourceBitmap: Bitmap? = null): FloatArray {
        if (sourceBitmap != null) {
            try {
                val bounds = face.boundingBox
                val left = max(0, bounds.left)
                val top = max(0, bounds.top)
                val right = min(sourceBitmap.width, bounds.right)
                val bottom = min(sourceBitmap.height, bounds.bottom)
                val width = right - left
                val height = bottom - top
                if (width > 0 && height > 0) {
                    val croppedFace = Bitmap.createBitmap(sourceBitmap, left, top, width, height)
                    
                    // If FaceNet deep-learning engine is loaded, extract high-precision 128/512 embedding
                    val net = faceNet
                    if (net != null && net.isModelLoaded) {
                        val embedding = runBlocking { net.getFaceEmbedding(croppedFace) }
                        if (embedding != null) {
                            return l2Normalize(embedding)
                        }
                    }

                    // Otherwise, fall back to high-performance statistical geometric descriptor
                    val scaled = Bitmap.createScaledBitmap(croppedFace, 32, 32, true)
                    val pixels = IntArray(32 * 32)
                    scaled.getPixels(pixels, 0, 32, 0, 0, 32, 32)
                    
                    val gray = FloatArray(32 * 32)
                    for (i in pixels.indices) {
                        val p = pixels[i]
                        val r = ((p shr 16) and 0xFF) / 255f
                        val g = ((p shr 8) and 0xFF) / 255f
                        val b = (p and 0xFF) / 255f
                        gray[i] = 0.299f * r + 0.587f * g + 0.114f * b
                    }
                    
                    val vector = FloatArray(VECTOR_SIZE)
                    var vIdx = 0
                    
                    // 4x4 grid of blocks, each block is 8x8 pixels
                    for (by in 0 until 4) {
                        for (bx in 0 until 4) {
                            val startX = bx * 8
                            val startY = by * 8
                            
                            var sum = 0f
                            var sumSq = 0f
                            var gradH = 0f
                            var gradV = 0f
                            
                            var count = 0
                            var countH = 0
                            var countV = 0
                            
                            for (dy in 0 until 8) {
                                for (dx in 0 until 8) {
                                    val x = startX + dx
                                    val y = startY + dy
                                    val valCurrent = gray[y * 32 + x]
                                    
                                    sum += valCurrent
                                    sumSq += valCurrent * valCurrent
                                    count++
                                    
                                    if (dx > 0) {
                                        val valLeft = gray[y * 32 + (x - 1)]
                                        gradH += abs(valCurrent - valLeft)
                                        countH++
                                    }
                                    if (dy > 0) {
                                        val valAbove = gray[(y - 1) * 32 + x]
                                        gradV += abs(valCurrent - valAbove)
                                        countV++
                                    }
                                }
                            }
                            
                            val mean = sum / count
                            val variance = maxOf(0f, (sumSq / count) - (mean * mean))
                            val stdDev = sqrt(variance)
                            val avgGradH = if (countH > 0) gradH / countH else 0f
                            val avgGradV = if (countV > 0) gradV / countV else 0f
                            
                            if (vIdx < VECTOR_SIZE) vector[vIdx++] = mean
                            if (vIdx < VECTOR_SIZE) vector[vIdx++] = stdDev
                            if (vIdx < VECTOR_SIZE) vector[vIdx++] = avgGradH
                            if (vIdx < VECTOR_SIZE) vector[vIdx++] = avgGradV
                        }
                    }
                    
                    return l2Normalize(vector)
                }
            } catch (e: Exception) {
                // fallback to landmark proportions below
            }
        }

        val bounds = face.boundingBox
        val faceW = maxOf(1f, bounds.width().toFloat())
        val faceH = maxOf(1f, bounds.height().toFloat())

        val leftEye = face.getLandmark(FaceLandmark.LEFT_EYE)?.position
        val rightEye = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position
        val nose = face.getLandmark(FaceLandmark.NOSE_BASE)?.position
        val mouthLeft = face.getLandmark(FaceLandmark.MOUTH_LEFT)?.position
        val mouthRight = face.getLandmark(FaceLandmark.MOUTH_RIGHT)?.position
        val mouthBottom = face.getLandmark(FaceLandmark.MOUTH_BOTTOM)?.position

        // 16 static anatomical proportions of the human face
        val rawProportions = FloatArray(16)
        val averages = floatArrayOf(
            1.35f, // 0: faceH / faceW
            0.42f, // 1: eye-to-eye / faceW
            0.32f, // 2: leftEye-to-nose / faceH
            0.32f, // 3: rightEye-to-nose / faceH
            0.28f, // 4: nose-to-mouthBottom / faceH
            0.38f, // 5: mouthW / faceW
            0.45f, // 6: leftEye-to-mouthLeft / faceH
            0.45f, // 7: rightEye-to-mouthRight / faceH
            0.52f, // 8: leftEye-to-mouthRight / faceH
            0.52f, // 9: rightEye-to-mouthLeft / faceH
            0.24f, // 10: nose-to-mouthLeft / faceH
            0.24f, // 11: nose-to-mouthRight / faceH
            0.52f, // 12: eye-span-to-nose / faceW
            0.36f, // 13: mouth-span-to-nose / faceW
            0.55f, // 14: leftEye-to-mouthBottom / faceH
            0.55f  // 15: rightEye-to-mouthBottom / faceH
        )

        rawProportions[0] = faceH / faceW
        rawProportions[1] = if (leftEye != null && rightEye != null) distance(leftEye, rightEye) / faceW else averages[1]
        rawProportions[2] = if (leftEye != null && nose != null) distance(leftEye, nose) / faceH else averages[2]
        rawProportions[3] = if (rightEye != null && nose != null) distance(rightEye, nose) / faceH else averages[3]
        rawProportions[4] = if (nose != null && mouthBottom != null) distance(nose, mouthBottom) / faceH else averages[4]
        rawProportions[5] = if (mouthLeft != null && mouthRight != null) distance(mouthLeft, mouthRight) / faceW else averages[5]
        rawProportions[6] = if (leftEye != null && mouthLeft != null) distance(leftEye, mouthLeft) / faceH else averages[6]
        rawProportions[7] = if (rightEye != null && mouthRight != null) distance(rightEye, mouthRight) / faceH else averages[7]
        rawProportions[8] = if (leftEye != null && mouthRight != null) distance(leftEye, mouthRight) / faceH else averages[8]
        rawProportions[9] = if (rightEye != null && mouthLeft != null) distance(rightEye, mouthLeft) / faceH else averages[9]
        rawProportions[10] = if (nose != null && mouthLeft != null) distance(nose, mouthLeft) / faceH else averages[10]
        rawProportions[11] = if (nose != null && mouthRight != null) distance(nose, mouthRight) / faceH else averages[11]
        rawProportions[12] = if (leftEye != null && rightEye != null && nose != null) (distance(leftEye, nose) + distance(rightEye, nose)) / faceW else averages[12]
        rawProportions[13] = if (mouthLeft != null && mouthRight != null && nose != null) (distance(mouthLeft, nose) + distance(mouthRight, nose)) / faceW else averages[13]
        rawProportions[14] = if (leftEye != null && mouthBottom != null) distance(leftEye, mouthBottom) / faceH else averages[14]
        rawProportions[15] = if (rightEye != null && mouthBottom != null) distance(rightEye, mouthBottom) / faceH else averages[15]

        // Calculate zero-centered deviation from average human face to maximize variance between individuals
        val diff = FloatArray(16)
        for (i in 0 until 16) {
            diff[i] = rawProportions[i] - averages[i]
        }

        // L2-normalize the 16-element difference array
        var sumSq = 0f
        for (v in diff) {
            sumSq += v * v
        }
        val norm = sqrt(sumSq)
        if (norm > 0f) {
            for (i in diff.indices) {
                diff[i] /= norm
            }
        }

        // Tile (repeat) the 16 elements 4 times to fill the 64-element feature vector (for database compatibility)
        val finalVector = FloatArray(VECTOR_SIZE)
        for (i in 0 until VECTOR_SIZE) {
            finalVector[i] = diff[i % 16]
        }

        return l2Normalize(finalVector)
    }

    fun l2Normalize(vec: FloatArray): FloatArray {
        var sumSq = 0f
        for (v in vec) {
            sumSq += v * v
        }
        val norm = sqrt(sumSq)
        if (norm > 0f) {
            for (i in vec.indices) {
                vec[i] /= norm
            }
        }
        return vec
    }

    /**
     * Extracts a fallback spatial grid feature vector from any bitmap image.
     * Uses FaceNet deep learning if model is loaded, otherwise falls back to 64-element statistical features.
     */
    fun extractImageFallbackVector(bitmap: Bitmap): FloatArray {
        val vector = FloatArray(VECTOR_SIZE)
        try {
            if (!bitmap.isRecycled && bitmap.width > 0 && bitmap.height > 0) {
                // If FaceNet deep-learning engine is loaded, extract high-quality deep-learning embedding
                val net = faceNet
                if (net != null && net.isModelLoaded) {
                    val embedding = runBlocking { net.getFaceEmbedding(bitmap) }
                    if (embedding != null) {
                        return l2Normalize(embedding)
                    }
                }

                val scaled = Bitmap.createScaledBitmap(bitmap, 64, 64, true)
                val pixels = IntArray(64 * 64)
                scaled.getPixels(pixels, 0, 64, 0, 0, 64, 64)

                for (gy in 0 until 8) {
                    for (gx in 0 until 8) {
                        var rSum = 0f
                        var gSum = 0f
                        var bSum = 0f
                        for (py in (gy * 8) until ((gy + 1) * 8)) {
                            for (px in (gx * 8) until ((gx + 1) * 8)) {
                                val pixel = pixels[py * 64 + px]
                                rSum += ((pixel shr 16) and 0xFF) / 255f
                                gSum += ((pixel shr 8) and 0xFF) / 255f
                                bSum += (pixel and 0xFF) / 255f
                            }
                        }
                        val avgR = rSum / 64f
                        val avgG = gSum / 64f
                        val avgB = bSum / 64f
                        val luminance = 0.299f * avgR + 0.587f * avgG + 0.114f * avgB
                        vector[gy * 8 + gx] = luminance
                    }
                }
            } else {
                for (i in 0 until VECTOR_SIZE) {
                    vector[i] = ((i * 13) % 100) / 100f
                }
            }
        } catch (e: Exception) {
            for (i in 0 until VECTOR_SIZE) {
                vector[i] = ((i * 17) % 100) / 100f
            }
        }
        return l2Normalize(vector)
    }

    private fun distance(p1: PointF, p2: PointF): Float {
        val dx = p1.x - p2.x
        val dy = p1.y - p2.y
        return sqrt(dx * dx + dy * dy)
    }

    fun vectorToJson(vector: FloatArray): String {
        val jsonArray = JSONArray()
        for (v in vector) {
            jsonArray.put(v.toDouble())
        }
        return jsonArray.toString()
    }

    fun jsonToVector(json: String): FloatArray {
        if (json.isBlank()) return FloatArray(0)
        return try {
            val array = JSONArray(json)
            if (array.length() == 0) return FloatArray(0)
            val result = FloatArray(array.length())
            for (i in 0 until array.length()) {
                result[i] = array.getDouble(i).toFloat()
            }
            l2Normalize(result)
        } catch (e: Exception) {
            FloatArray(0)
        }
    }

    /**
     * Cosine similarity matching ImagesVectorDB.kt / ImageVectorUseCase.kt
     */
    fun cosineSimilarity(x1: FloatArray, x2: FloatArray): Float {
        if (x1.isEmpty() || x2.isEmpty()) return 0f
        val len = minOf(x1.size, x2.size)
        var product = 0f
        var mag1 = 0f
        var mag2 = 0f
        for (i in 0 until len) {
            product += x1[i] * x2[i]
            mag1 += x1[i] * x1[i]
            mag2 += x2[i] * x2[i]
        }
        mag1 = sqrt(mag1)
        mag2 = sqrt(mag2)
        if (mag1 == 0f || mag2 == 0f) return 0f
        return product / (mag1 * mag2)
    }

    data class MatchResult(
        val matchedProfile: FaceProfileEntity?,
        val confidenceScore: Float, // 0 to 100%
        val isMatch: Boolean
    )

    fun findBestMatch(
        targetVector: FloatArray,
        registeredProfiles: List<FaceProfileEntity>,
        confidenceThreshold: Float = 50f
    ): MatchResult {
        if (registeredProfiles.isEmpty()) {
            return MatchResult(null, 0f, false)
        }

        var bestProfile: FaceProfileEntity? = null
        var maxSimilarity = -1f

        for (profile in registeredProfiles) {
            val profileVector = jsonToVector(profile.featureVectorJson)
            if (profileVector.isEmpty()) continue
            val similarity = cosineSimilarity(targetVector, profileVector)
            if (similarity > maxSimilarity) {
                maxSimilarity = similarity
                bestProfile = profile
            }
        }

        val scorePercentage = maxOf(0f, minOf(99.9f, maxSimilarity * 100f))
        val isMatch = scorePercentage >= confidenceThreshold

        return MatchResult(
            matchedProfile = if (isMatch) bestProfile else null,
            confidenceScore = scorePercentage,
            isMatch = isMatch
        )
    }

    fun computeSimilarityScore(v1: FloatArray, v2: FloatArray): Float {
        val sim = cosineSimilarity(v1, v2)
        return maxOf(0f, minOf(99.9f, sim * 100f))
    }
}

