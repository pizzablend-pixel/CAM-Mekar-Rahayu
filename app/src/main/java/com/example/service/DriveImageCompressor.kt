package com.example.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.example.data.model.DriveCompressionMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Result of client-side image compression for Google Drive upload.
 * Always call [cleanupTempFile] in a finally block after the upload attempt finishes.
 */
data class DriveCompressedPayload(
    val uploadFile: File,
    val uploadFileName: String,
    val mimeType: String,
    val originalSizeBytes: Long,
    val outputSizeBytes: Long,
    val mode: DriveCompressionMode,
    val isTempFile: Boolean,
    val usedFallback: Boolean = false,
    val fallbackReason: String? = null,
    val skippedRecompression: Boolean = false
) {
    fun cleanupTempFile() {
        if (isTempFile) {
            runCatching {
                if (uploadFile.exists()) {
                    uploadFile.delete()
                }
            }
        }
    }

    fun formatSavingsLabel(): String {
        return if (skippedRecompression) {
            "${DriveImageCompressor.formatFileSize(outputSizeBytes)} (Langsung)"
        } else {
            "${DriveImageCompressor.formatFileSize(originalSizeBytes)} → ${DriveImageCompressor.formatFileSize(outputSizeBytes)}"
        }
    }
}

/**
 * Client-side image compressor tailored for Google Drive uploads, modeled after WhatsApp's
 * Standard (max 1600px, JPEG quality 78%) and HD (max 4096px, JPEG quality 85%) standards.
 *
 * - Never alters or overwrites the original local photo file.
 * - Uses high-quality filtered Canvas downscaling so baked watermarks/text remain crisp.
 * - Never upscales photos smaller than the mode's max long-side resolution.
 * - Releases native bitmap buffers immediately to prevent OOM during batch uploads.
 * - Automatically falls back to the original uncompressed file if compression fails.
 */
object DriveImageCompressor {

    private const val MIME_TYPE_JPEG = "image/jpeg"
    private const val TEMP_DIR_NAME = "drive_upload_tmp"

    /**
     * Downscales a captured camera bitmap right before overlay baking and saving when
     * Camera Capture Compression Mode is ON. Keeps aspect ratio, never upscales, and
     * returns a mutable ARGB_8888 bitmap ready for crisp native-resolution watermark rendering.
     */
    fun downscaleBitmapForCapture(
        source: Bitmap,
        mode: DriveCompressionMode
    ): Bitmap {
        val (targetWidth, targetHeight) = calculateTargetDimensions(
            srcWidth = source.width,
            srcHeight = source.height,
            maxLongSidePx = mode.maxLongSidePx
        )
        if (targetWidth == source.width && targetHeight == source.height) {
            return if (source.isMutable && source.config == Bitmap.Config.ARGB_8888) {
                source
            } else {
                source.copy(Bitmap.Config.ARGB_8888, true).also {
                    if (it != source && !source.isRecycled) source.recycle()
                }
            }
        }

        val scaled = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(scaled)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(
            Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG
        )
        val srcRect = Rect(0, 0, source.width, source.height)
        val dstRect = RectF(0f, 0f, targetWidth.toFloat(), targetHeight.toFloat())
        canvas.drawBitmap(source, srcRect, dstRect, paint)
        if (!source.isRecycled) {
            source.recycle()
        }
        return scaled
    }

    /**
     * Builds a zero-overhead direct upload payload for photos that were already compressed
     * at capture time, avoiding any decode/re-encode pass during Google Drive upload.
     */
    fun buildDirectUploadPayload(
        sourceFile: File,
        originalFileName: String,
        mode: DriveCompressionMode
    ): DriveCompressedPayload {
        val fileSize = if (sourceFile.exists()) sourceFile.length() else 0L
        return DriveCompressedPayload(
            uploadFile = sourceFile,
            uploadFileName = normalizeToJpegFileName(originalFileName),
            mimeType = MIME_TYPE_JPEG,
            originalSizeBytes = fileSize,
            outputSizeBytes = fileSize,
            mode = mode,
            isTempFile = false,
            usedFallback = false,
            skippedRecompression = true
        )
    }

    suspend fun compressForDrive(
        context: Context,
        sourceFile: File,
        originalFileName: String,
        mode: DriveCompressionMode
    ): DriveCompressedPayload = withContext(Dispatchers.Default) {
        val originalSize = if (sourceFile.exists()) sourceFile.length() else 0L
        val normalizedFileName = normalizeToJpegFileName(originalFileName)

        if (!sourceFile.exists() || originalSize <= 0L) {
            return@withContext DriveCompressedPayload(
                uploadFile = sourceFile,
                uploadFileName = normalizedFileName,
                mimeType = MIME_TYPE_JPEG,
                originalSizeBytes = originalSize,
                outputSizeBytes = originalSize,
                mode = mode,
                isTempFile = false,
                usedFallback = true,
                fallbackReason = "File sumber tidak ditemukan atau kosong"
            )
        }

        var decodedBitmap: Bitmap? = null
        var scaledBitmap: Bitmap? = null
        var tempOutputFile: File? = null

        try {
            // Step 1: Read source bounds without allocating pixel memory
            val boundsOptions = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(sourceFile.absolutePath, boundsOptions)
            val srcWidth = boundsOptions.outWidth
            val srcHeight = boundsOptions.outHeight
            if (srcWidth <= 0 || srcHeight <= 0) {
                error("Dimensi gambar tidak dapat dibaca")
            }

            // Step 2: Compute aspect-preserving target dimensions (never upscale)
            val (targetWidth, targetHeight) = calculateTargetDimensions(
                srcWidth = srcWidth,
                srcHeight = srcHeight,
                maxLongSidePx = mode.maxLongSidePx
            )

            // Step 3: Decode with memory-safe power-of-2 subsampling while staying >= target size
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(srcWidth, srcHeight, targetWidth, targetHeight)
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inMutable = false
            }
            decodedBitmap = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOptions)
                ?: error("Gagal mendekode bitmap gambar")

            // Step 4: High-quality filtered downscale via Canvas (equivalent to high smoothing)
            val bitmapToEncode: Bitmap = if (
                decodedBitmap.width != targetWidth || decodedBitmap.height != targetHeight
            ) {
                val outBmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                scaledBitmap = outBmp
                val canvas = Canvas(outBmp)
                canvas.drawColor(Color.WHITE)
                val highQualityPaint = Paint(
                    Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG
                )
                val srcRect = Rect(0, 0, decodedBitmap.width, decodedBitmap.height)
                val dstRect = RectF(0f, 0f, targetWidth.toFloat(), targetHeight.toFloat())
                canvas.drawBitmap(decodedBitmap, srcRect, dstRect, highQualityPaint)
                // Release decoded buffer early before JPEG encoding
                decodedBitmap.recycle()
                decodedBitmap = null
                outBmp
            } else {
                decodedBitmap
            }

            // Step 5: Encode compressed copy into app cache (never touching original local file)
            val tempDir = File(context.cacheDir, TEMP_DIR_NAME).apply {
                if (!exists()) mkdirs()
            }
            val tempFile = File(
                tempDir,
                "drive_${System.nanoTime()}_${mode.storageKey}.jpg"
            )
            tempOutputFile = tempFile

            val encodedOk = FileOutputStream(tempFile).use { fos ->
                val ok = bitmapToEncode.compress(
                    Bitmap.CompressFormat.JPEG,
                    mode.jpegQuality.coerceIn(1, 100),
                    fos
                )
                fos.flush()
                ok
            }

            if (!encodedOk || !tempFile.exists() || tempFile.length() <= 0L) {
                error("Gagal menulis hasil kompresi JPEG")
            }

            val compressedSize = tempFile.length()

            DriveCompressedPayload(
                uploadFile = tempFile,
                uploadFileName = normalizedFileName,
                mimeType = MIME_TYPE_JPEG,
                originalSizeBytes = originalSize,
                outputSizeBytes = compressedSize,
                mode = mode,
                isTempFile = true,
                usedFallback = false
            )
        } catch (t: Throwable) {
            // Clean up any partial temp file on failure
            runCatching { tempOutputFile?.delete() }
            DriveCompressedPayload(
                uploadFile = sourceFile,
                uploadFileName = normalizedFileName,
                mimeType = MIME_TYPE_JPEG,
                originalSizeBytes = originalSize,
                outputSizeBytes = originalSize,
                mode = mode,
                isTempFile = false,
                usedFallback = true,
                fallbackReason = t.message ?: t.javaClass.simpleName
            )
        } finally {
            // Explicit memory cleanup after every photo to avoid OOM in batch uploads
            if (scaledBitmap != null && scaledBitmap != decodedBitmap && !scaledBitmap!!.isRecycled) {
                scaledBitmap!!.recycle()
            }
            if (decodedBitmap != null && !decodedBitmap!!.isRecycled) {
                decodedBitmap!!.recycle()
            }
        }
    }

    /**
     * Computes target width/height keeping aspect ratio intact and capping the longest side
     * to [maxLongSidePx]. Never upscales if the image is already within bounds.
     */
    fun calculateTargetDimensions(
        srcWidth: Int,
        srcHeight: Int,
        maxLongSidePx: Int
    ): Pair<Int, Int> {
        if (srcWidth <= 0 || srcHeight <= 0) return 1 to 1
        val longestSide = max(srcWidth, srcHeight)
        if (longestSide <= maxLongSidePx) {
            return srcWidth to srcHeight
        }
        val scale = maxLongSidePx.toDouble() / longestSide.toDouble()
        val targetWidth = (srcWidth * scale).roundToInt().coerceAtLeast(1)
        val targetHeight = (srcHeight * scale).roundToInt().coerceAtLeast(1)
        return targetWidth to targetHeight
    }

    /**
     * Computes largest power-of-2 subsampling factor that keeps decoded dimensions
     * >= target dimensions so Canvas downscaling still operates with maximum sharpness.
     */
    fun calculateInSampleSize(
        srcWidth: Int,
        srcHeight: Int,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        var inSampleSize = 1
        if (srcHeight > reqHeight || srcWidth > reqWidth) {
            val halfHeight = srcHeight / 2
            val halfWidth = srcWidth / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    /**
     * Keeps existing filename pattern while normalizing non-JPEG image extensions
     * (.png, .webp, .jpeg, .heic, etc.) to .jpg for Google Drive JPEG upload consistency.
     */
    fun normalizeToJpegFileName(fileName: String): String {
        val trimmed = fileName.trim().ifBlank { "FieldCam_${System.currentTimeMillis()}.jpg" }
        val lower = trimmed.lowercase(Locale.US)
        return when {
            lower.endsWith(".jpg") -> trimmed
            lower.endsWith(".jpeg") -> trimmed.dropLast(5) + ".jpg"
            lower.endsWith(".png") -> trimmed.dropLast(4) + ".jpg"
            lower.endsWith(".webp") -> trimmed.dropLast(5) + ".jpg"
            lower.endsWith(".heic") -> trimmed.dropLast(5) + ".jpg"
            lower.endsWith(".bmp") -> trimmed.dropLast(4) + ".jpg"
            trimmed.contains('.') -> trimmed.substringBeforeLast('.') + ".jpg"
            else -> "$trimmed.jpg"
        }
    }

    /**
     * Formats byte counts into compact human-readable strings (e.g., "3.8 MB", "240 KB").
     */
    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = bytes / 1024.0
        if (kb < 1024.0) {
            return "${kb.roundToInt().coerceAtLeast(1)} KB"
        }
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.1f MB", mb)
    }
}
