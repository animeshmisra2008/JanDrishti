package com.jandrishti.app.feature.reports.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Copies a camera/gallery photo into app-private storage as a downscaled JPEG under 5 MB.
 * Re-encoding strips EXIF metadata (including GPS) and normalises orientation.
 */
object ImageProcessor {
    private const val MAX_SIDE = 1600
    private const val MIN_SIDE = 64
    private const val MAX_BYTES = 5L * 1024 * 1024

    suspend fun importFromUri(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val bounds = resolver.openInputStream(uri)?.use { stream ->
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(stream, null, options)
            options.outWidth to options.outHeight
        } ?: throw IllegalArgumentException("Could not open the selected photo.")
        val (width, height) = bounds
        if (width <= 0 || height <= 0) throw IllegalArgumentException("That file isn't a supported image.")
        if (minOf(width, height) < MIN_SIDE) throw IllegalArgumentException("Photo is too small. Use an image at least 64 px on the short side.")
        val orientation = resolver.openInputStream(uri)?.use { stream ->
            runCatching { ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
                .getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(width, height) }
        val decoded = resolver.openInputStream(uri)?.use { stream -> BitmapFactory.decodeStream(stream, null, options) }
            ?: throw IllegalArgumentException("Could not decode the selected photo.")
        saveProcessed(context, decoded, orientation)
    }

    suspend fun importFromFile(context: Context, path: String): String = withContext(Dispatchers.IO) {
        val source = File(path)
        if (!source.exists() || source.length() == 0L) throw IllegalArgumentException("The captured photo could not be read.")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IllegalArgumentException("The captured photo could not be read.")
        if (minOf(bounds.outWidth, bounds.outHeight) < MIN_SIDE) throw IllegalArgumentException("Photo is too small. Use an image at least 64 px on the short side.")
        val orientation = runCatching {
            ExifInterface(source.absolutePath).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight) }
        val decoded = BitmapFactory.decodeFile(source.absolutePath, options)
            ?: throw IllegalArgumentException("The captured photo could not be read.")
        saveProcessed(context, decoded, orientation)
    }

    private fun sampleSize(width: Int, height: Int): Int {
        var sample = 1
        while (max(width, height) / (sample * 2) >= MAX_SIDE) sample *= 2
        return sample
    }

    private fun saveProcessed(context: Context, bitmap: Bitmap, orientation: Int): String {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(270f); matrix.postScale(-1f, 1f) }
        }
        val oriented = if (matrix.isIdentity) bitmap else Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        val longest = max(oriented.width, oriented.height)
        val scaled = if (longest > MAX_SIDE) {
            val ratio = MAX_SIDE.toFloat() / longest
            Bitmap.createScaledBitmap(
                oriented,
                (oriented.width * ratio).roundToInt().coerceAtLeast(1),
                (oriented.height * ratio).roundToInt().coerceAtLeast(1),
                true,
            )
        } else {
            oriented
        }
        val dir = File(context.filesDir, "draft_photos").apply { mkdirs() }
        val dest = File(dir, "photo_${UUID.randomUUID()}.jpg")
        var quality = 86
        while (true) {
            FileOutputStream(dest).use { out -> scaled.compress(Bitmap.CompressFormat.JPEG, quality, out) }
            if (dest.length() <= MAX_BYTES || quality <= 50) break
            quality -= 12
        }
        if (dest.length() > MAX_BYTES) {
            val smaller = Bitmap.createScaledBitmap(
                scaled,
                (scaled.width * 0.6f).roundToInt().coerceAtLeast(1),
                (scaled.height * 0.6f).roundToInt().coerceAtLeast(1),
                true,
            )
            FileOutputStream(dest).use { out -> smaller.compress(Bitmap.CompressFormat.JPEG, 70, out) }
        }
        if (dest.length() > MAX_BYTES) {
            dest.delete()
            throw IllegalArgumentException("Photo is too large to upload. Try another image.")
        }
        return dest.absolutePath
    }
}
