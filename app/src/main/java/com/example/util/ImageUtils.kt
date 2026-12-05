package com.example.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.scale
import java.io.ByteArrayOutputStream
import kotlin.math.max

object ImageUtils {

    fun compressBitmapToBase64(bitmap: Bitmap, maxDimension: Int = 320, quality: Int = 65): String {
        val width = bitmap.width
        val height = bitmap.height
        val scaleFactor = if (max(width, height) > maxDimension) {
            maxDimension.toFloat() / max(width, height).toFloat()
        } else {
            1f
        }
        val targetW = max(1, (width * scaleFactor).toInt())
        val targetH = max(1, (height * scaleFactor).toInt())
        val resized = if (scaleFactor < 1f) {
            bitmap.scale(targetW, targetH, filter = true)
        } else {
            bitmap
        }
        val output = ByteArrayOutputStream()
        resized.compress(Bitmap.CompressFormat.JPEG, quality, output)
        return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    }

    fun decodeBase64ToImageBitmap(base64: String?): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    fun rotateAndMirrorSelfie(bitmap: Bitmap, rotationDegrees: Int): Bitmap {
        val matrix = Matrix().apply {
            if (rotationDegrees != 0) {
                postRotate(rotationDegrees.toFloat())
            }
            postScale(-1f, 1f)
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
