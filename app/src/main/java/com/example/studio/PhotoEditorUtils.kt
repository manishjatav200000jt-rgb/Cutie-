package com.example.studio

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class PhotoPreset(
    val label: String,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val warmth: Float = 0f
) {
    ORIGINAL("Original", 0f, 1f, 1f, 0f),
    NEON("Cyber Glow", 10f, 1.25f, 1.35f, -12f),
    GOLDEN("Golden", 12f, 1.12f, 1.22f, 24f),
    DREAMY("Dreamy", 18f, 0.92f, 1.15f, 10f),
    NOIR("Noir", -8f, 1.35f, 0f, 0f),
    RETRO("Vintage", 6f, 1.05f, 0.78f, 18f)
}

object PhotoEditorUtils {

    suspend fun loadScaledBitmap(context: Context, uri: Uri, maxDim: Int = 1280): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                var sample = 1
                while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            }.getOrNull()
        }

    fun applyAdjustments(
        source: Bitmap,
        brightness: Float,
        contrast: Float,
        saturation: Float,
        warmth: Float
    ): Bitmap {
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)

        val satMatrix = ColorMatrix().apply { setSaturation(saturation.coerceIn(0f, 2.5f)) }

        val t = (-0.5f * contrast + 0.5f) * 255f + brightness
        val rWarm = warmth.coerceIn(-40f, 40f)
        val bWarm = -warmth.coerceIn(-40f, 40f)

        val adjustMatrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, t + rWarm,
                0f, contrast, 0f, 0f, t + (rWarm * 0.25f),
                0f, 0f, contrast, 0f, t + bWarm,
                0f, 0f, 0f, 1f, 0f
            )
        )
        satMatrix.postConcat(adjustMatrix)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(satMatrix)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return result
    }

    suspend fun saveBitmapToGallery(context: Context, bitmap: Bitmap, title: String = "CutieEdit"): Uri? =
        withContext(Dispatchers.IO) {
            runCatching {
                val filename = "${title}_${System.currentTimeMillis()}.jpg"
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/CutieStudio")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching null
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                uri
            }.getOrNull()
        }
}
