package com.lumilac.ml

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.pytorch.executorch.EValue
import org.pytorch.executorch.Module
import org.pytorch.executorch.Tensor
import java.io.File
import java.io.FileOutputStream

class FaceNet(private val context: Context) {
    private val TAG = "FaceNet"
    private val imgSize = 160L
    private var module: Module? = null
    var isModelLoaded = false
        private set

    init {
        try {
            val assetList = context.assets.list("") ?: emptyArray()
            // Find model.pte or any file ending with .pte / containing pte
            val targetModelFile = assetList.firstOrNull { it == "model.pte" }
                ?: assetList.firstOrNull { it.lowercase().endsWith(".pte") }
                ?: assetList.firstOrNull { it.lowercase().contains("vggface2") || it.lowercase().contains("facenet") }

            if (targetModelFile != null) {
                module = Module.load(copyAndReturnPath(targetModelFile))
                isModelLoaded = true
                Log.d(TAG, "FaceNet model loaded successfully from assets/$targetModelFile")
            } else {
                Log.w(TAG, "No .pte model file found in assets. Falling back to statistical/geometric face vector extraction.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load FaceNet model: ${e.message}", e)
        }
    }

    suspend fun getFaceEmbedding(image: Bitmap): FloatArray? =
        withContext(Dispatchers.Default) {
            val mod = module ?: return@withContext null
            return@withContext try {
                runFaceNet(mod, convertBitmapToBuffer(image))[0]
            } catch (e: Exception) {
                Log.e(TAG, "Error running FaceNet model inference: ${e.message}", e)
                null
            }
        }

    private fun runFaceNet(mod: Module, inputs: FloatArray): Array<FloatArray> {
        val imageTensor = Tensor.fromBlob(
            inputs,
            longArrayOf(1, imgSize, imgSize, 3)
        )
        val outputTensor = mod.forward(EValue.from(imageTensor))[0].toTensor()
        val embedding = outputTensor.dataAsFloatArray
        return arrayOf(embedding)
    }

    private fun convertBitmapToBuffer(image: Bitmap): FloatArray {
        val resizedBitmap = image.scale(160, 160, true)
        val pixels = IntArray(160 * 160)
        resizedBitmap.getPixels(pixels, 0, 160, 0, 0, 160, 160)
        val floats = FloatArray(160 * 160 * 3)
        var i = 0
        for (p in pixels) {
            floats[i++] = ((p shr 16) and 0xFF).toFloat()  // R
            floats[i++] = ((p shr 8) and 0xFF).toFloat()   // G
            floats[i++] = (p and 0xFF).toFloat()           // B
        }
        return floats
    }

    private fun copyAndReturnPath(assetsFilepath: String): String {
        val storageFile = File(context.filesDir, assetsFilepath)
        if (!storageFile.exists()) {
            storageFile.parentFile?.mkdirs()
            FileOutputStream(storageFile).use { outputStream ->
                context.assets.open(assetsFilepath).use { inputStream ->
                    inputStream.copyTo(outputStream)
                }
            }
        }
        return storageFile.absolutePath
    }
}
