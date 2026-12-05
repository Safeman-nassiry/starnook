package com.starnook.app.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import coil3.imageLoader
import com.starnook.app.core.CostAndQuotaGuard
import com.starnook.app.core.ErrorTracker
import com.starnook.app.core.SlidingWindowRateLimiter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.min

/**
 * Copies, EXIF-orients, crops, and compresses user-selected images into app-private storage.
 * - Uses WebP lossy compression on Android 11+ (35-45% smaller than JPEG) with JPEG fallback on API 26-29.
 * - Validates input stream size and bounds to prevent OOM or oversized file abuse.
 * - Never deletes active place/visit/avatar photos when clearing caches.
 */
class ImageStorageManager(
    private val context: Context,
    private val rateLimiter: SlidingWindowRateLimiter = SlidingWindowRateLimiter(),
    private val quotaGuard: CostAndQuotaGuard? = null,
    private val errorTracker: ErrorTracker? = null,
) {

    val photosDir: File
        get() = File(context.filesDir, "photos").apply { if (!exists()) mkdirs() }

    suspend fun importAndCompress(uri: Uri, maxDimensionPx: Int = 1280): String? =
        withContext(Dispatchers.IO) {
            val rateDecision = rateLimiter.tryAcquire("photo_import", SlidingWindowRateLimiter.Policies.PHOTO_IMPORT)
            if (rateDecision is SlidingWindowRateLimiter.Decision.Denied) {
                return@withContext null
            }
            runCatching {
                if (!validateInputSize(uri)) return@runCatching null
                val decoded = decodeSampledBitmapWithExif(uri, maxDimensionPx) ?: return@runCatching null
                val scaled = scaleDownIfNeeded(decoded, maxDimensionPx)
                val (format, ext) = preferredFormatAndExtension()
                val destFile = File(photosDir, "${UUID.randomUUID()}.$ext")
                FileOutputStream(destFile).use { out ->
                    scaled.compress(format, 82, out)
                }
                if (scaled !== decoded) decoded.recycle()
                scaled.recycle()
                quotaGuard?.recordUploadedPhotoBytes(destFile.length())
                destFile.absolutePath
            }.onFailure { err ->
                errorTracker?.recordError("image_import", err)
            }.getOrNull()
        }

    suspend fun decodePreviewBitmap(uri: Uri, maxDimensionPx: Int = 1080): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!validateInputSize(uri)) return@runCatching null
                val decoded = decodeSampledBitmapWithExif(uri, maxDimensionPx) ?: return@runCatching null
                val scaled = scaleDownIfNeeded(decoded, maxDimensionPx)
                if (scaled !== decoded) decoded.recycle()
                scaled
            }.onFailure { err ->
                errorTracker?.recordError("image_preview", err)
            }.getOrNull()
        }

    /**
     * Crops the square viewport chosen by the user in AvatarCropDialog.
     * [normOffsetX] and [normOffsetY] represent normalized pan offsets in [-1f, 1f]
     * relative to the square crop viewport, matching ContentScale.Crop at base zoom = 1f.
     */
    suspend fun importAndCropAvatar(
        uri: Uri,
        zoom: Float,
        normOffsetX: Float,
        normOffsetY: Float,
        rotationDegrees: Float,
        outputSizePx: Int = 512,
    ): String? = withContext(Dispatchers.IO) {
        val rateDecision = rateLimiter.tryAcquire("avatar_import", SlidingWindowRateLimiter.Policies.PHOTO_IMPORT)
        if (rateDecision is SlidingWindowRateLimiter.Decision.Denied) {
            return@withContext null
        }
        runCatching {
            if (!validateInputSize(uri)) return@runCatching null
            val base = decodeSampledBitmapWithExif(uri, 1440) ?: return@runCatching null
            val rotated = if ((rotationDegrees % 360f) != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                Bitmap.createBitmap(base, 0, 0, base.width, base.height, matrix, true).also {
                    if (it !== base) base.recycle()
                }
            } else {
                base
            }

            val output = createBitmap(outputSizePx, outputSizePx)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            val minSide = min(rotated.width, rotated.height).toFloat()
            val scale = (outputSizePx.toFloat() / minSide) * zoom.coerceIn(1f, 4f)
            val drawnWidth = rotated.width * scale
            val drawnHeight = rotated.height * scale
            val maxShiftX = ((drawnWidth - outputSizePx) / 2f).coerceAtLeast(0f)
            val maxShiftY = ((drawnHeight - outputSizePx) / 2f).coerceAtLeast(0f)

            val translateX = (outputSizePx / 2f) + (normOffsetX.coerceIn(-1f, 1f) * maxShiftX)
            val translateY = (outputSizePx / 2f) + (normOffsetY.coerceIn(-1f, 1f) * maxShiftY)

            val drawMatrix = Matrix().apply {
                postTranslate(-rotated.width / 2f, -rotated.height / 2f)
                postScale(scale, scale)
                postTranslate(translateX, translateY)
            }
            canvas.drawBitmap(rotated, drawMatrix, paint)
            rotated.recycle()

            val (format, ext) = preferredFormatAndExtension()
            val destFile = File(photosDir, "avatar_${UUID.randomUUID()}.$ext")
            FileOutputStream(destFile).use { out ->
                output.compress(format, 85, out)
            }
            output.recycle()
            quotaGuard?.recordUploadedPhotoBytes(destFile.length())
            destFile.absolutePath
        }.onFailure { err ->
            errorTracker?.recordError("avatar_crop", err)
        }.getOrNull()
    }

    fun isOwnedPhotoPath(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        return runCatching {
            val file = File(path)
            file.canonicalPath.startsWith(photosDir.canonicalPath + File.separator)
        }.getOrDefault(false)
    }

    /**
     * Allows either an app-private local photo file or a remote HTTPS avatar URL
     * (such as a synced Supabase Storage avatar or Google profile photo).
     */
    fun isAllowedAvatarPath(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val trimmed = path.trim()
        if (trimmed.startsWith("https://", ignoreCase = true)) return true
        return isOwnedPhotoPath(trimmed)
    }

    suspend fun deletePhoto(path: String) = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            if (file.exists() && isOwnedPhotoPath(path)) {
                file.delete()
            }
        }
    }

    /**
     * Clears Coil memory/disk caches, stale temporary camera/export files, and only orphaned
     * local photo files that are not referenced by any place, visit, or avatar.
     */
    suspend fun clearNonActiveCaches(activeReferencedPaths: Set<String>): Int = withContext(Dispatchers.IO) {
        var deletedCount = 0
        runCatching {
            context.imageLoader.memoryCache?.clear()
            context.imageLoader.diskCache?.clear()
        }
        val now = System.currentTimeMillis()
        listOf("camera", "exports").forEach { sub ->
            val dir = File(context.cacheDir, sub)
            dir.listFiles()?.forEach { file ->
                if (now - file.lastModified() > 60 * 60 * 1000L && file.delete()) {
                    deletedCount++
                }
            }
        }
        val activeCanon = activeReferencedPaths.mapNotNull { path ->
            runCatching { File(path).canonicalPath }.getOrNull()
        }.toSet()
        photosDir.listFiles()?.forEach { file ->
            val canon = runCatching { file.canonicalPath }.getOrNull()
            if (canon != null && canon !in activeCanon && file.delete()) {
                deletedCount++
            }
        }
        deletedCount
    }

    suspend fun clearAllPhotos() = withContext(Dispatchers.IO) {
        runCatching {
            photosDir.listFiles()?.forEach { it.delete() }
        }
    }

    fun totalPhotosBytes(): Long = runCatching {
        photosDir.listFiles()?.sumOf { it.length() } ?: 0L
    }.getOrDefault(0L)

    private fun validateInputSize(uri: Uri): Boolean {
        val reportedSize = runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        }.getOrDefault(-1L)
        return reportedSize <= MAX_INPUT_IMAGE_BYTES
    }

    private fun decodeSampledBitmapWithExif(uri: Uri, maxDimensionPx: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null
        if (boundsOpts.outWidth > MAX_DECODE_DIMENSION_PX || boundsOpts.outHeight > MAX_DECODE_DIMENSION_PX) {
            // Still allow downsampling via inSampleSize for ultra-high-res camera photos, up to 24k px.
            if (boundsOpts.outWidth > 24_000 || boundsOpts.outHeight > 24_000) return null
        }

        val sampleSize = calculateInSampleSize(
            boundsOpts.outWidth,
            boundsOpts.outHeight,
            maxDimensionPx,
        )
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = readExifOrientation(uri)
        return applyExifOrientation(bitmap, orientation)
    }

    private fun readExifOrientation(uri: Uri): Int = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
                if (it !== bitmap) bitmap.recycle()
            }
        }.getOrDefault(bitmap)
    }

    private fun preferredFormatAndExtension(): Pair<Bitmap.CompressFormat, String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY to "webp"
        } else {
            Bitmap.CompressFormat.JPEG to "jpg"
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        while (width / sample > maxDim * 2 || height / sample > maxDim * 2) {
            sample *= 2
        }
        return sample
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = maxOf(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return bitmap.scale(targetW, targetH)
    }

    companion object {
        private const val MAX_INPUT_IMAGE_BYTES = 20L * 1024L * 1024L
        private const val MAX_DECODE_DIMENSION_PX = 16_000
    }
}
