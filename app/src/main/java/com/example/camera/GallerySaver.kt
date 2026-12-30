package com.example.camera

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Decodes captured CameraX JPEG frames with exact EXIF orientation & front-camera mirroring,
 * center-crops to match the viewfinder aspect ratio, bakes the exact selected filter directly
 * into the full-resolution bitmap, and saves straight into the user's Gallery (Pictures/Lumina).
 */
object GallerySaver {

    private const val GALLERY_FOLDER = "Lumina"

    suspend fun processAndSaveJpeg(
        context: Context,
        jpegBytes: ByteArray,
        preset: FilterPreset,
        intensity: Float,
        aspectRatio: CameraAspectRatio,
        isPortraitMode: Boolean,
        isFrontCamera: Boolean,
        mirrorFrontCamera: Boolean,
        lensSummary: String,
    ): Result<CapturedPhoto> = withContext(Dispatchers.Default) {
        runCatching {
            val orientation = readExifOrientation(jpegBytes)
            val decoded = decodeSafeBitmap(jpegBytes)
                ?: error("Unable to decode captured image")

            // Apply EXIF rotation and front camera mirror option
            val oriented = applyOrientation(
                source = decoded,
                exifOrientation = orientation,
                mirrorHorizontal = isFrontCamera && mirrorFrontCamera,
            )
            if (oriented !== decoded) decoded.recycle()

            // Center-crop to match exact selected viewfinder aspect ratio
            val cropped = centerCropToRatio(oriented, aspectRatio)
            if (cropped !== oriented) oriented.recycle()

            // Bake exact live filter + vignette + glow directly on capture
            val filtered = FilterMath.applyToBitmap(
                source = cropped,
                preset = preset,
                intensity = intensity,
                isPortraitMode = isPortraitMode,
            )
            if (filtered !== cropped) cropped.recycle()

            val result = writeBitmapToGallery(
                context = context,
                bitmap = filtered,
                filterName = preset.displayName,
                lensSummary = lensSummary,
            )
            filtered.recycle()
            result
        }
    }

    suspend fun refilterAndSaveCopy(
        context: Context,
        sourceUri: Uri,
        preset: FilterPreset,
        intensity: Float,
        lensSummary: String,
    ): Result<CapturedPhoto> = withContext(Dispatchers.Default) {
        runCatching {
            val bytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                ?: error("Unable to read original photo")
            val decoded = decodeSafeBitmap(bytes) ?: error("Unable to decode photo")
            val filtered = FilterMath.applyToBitmap(
                source = decoded,
                preset = preset,
                intensity = intensity,
                isPortraitMode = false,
            )
            if (filtered !== decoded) decoded.recycle()

            val saved = writeBitmapToGallery(
                context = context,
                bitmap = filtered,
                filterName = preset.displayName,
                lensSummary = lensSummary,
            )
            filtered.recycle()
            saved
        }
    }

    suspend fun deletePhoto(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.delete(uri, null, null) > 0
        }.getOrDefault(false)
    }

    private fun readExifOrientation(bytes: ByteArray): Int {
        return try {
            val exif = ExifInterface(ByteArrayInputStream(bytes))
            exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    private fun decodeSafeBitmap(bytes: ByteArray): Bitmap? {
        val options = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inSampleSize = 1
        }
        return try {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        } catch (_: OutOfMemoryError) {
            options.inSampleSize = 2
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        }
    }

    private fun applyOrientation(
        source: Bitmap,
        exifOrientation: Int,
        mirrorHorizontal: Boolean,
    ): Bitmap {
        val matrix = Matrix()
        when (exifOrientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
        }
        if (mirrorHorizontal) {
            matrix.postScale(-1f, 1f)
        }
        return if (matrix.isIdentity) {
            source
        } else {
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        }
    }

    private fun centerCropToRatio(source: Bitmap, aspectRatio: CameraAspectRatio): Bitmap {
        val w = source.width
        val h = source.height
        val targetRatio = if (w >= h) aspectRatio.landscapeRatio() else aspectRatio.portraitRatio()
        val currentRatio = w.toFloat() / h.toFloat()

        if (kotlin.math.abs(currentRatio - targetRatio) < 0.02f) {
            return source
        }

        val (cropW, cropH) = if (currentRatio > targetRatio) {
            (h * targetRatio).roundToInt() to h
        } else {
            w to (w / targetRatio).roundToInt()
        }
        val safeW = min(w, cropW).coerceAtLeast(1)
        val safeH = min(h, cropH).coerceAtLeast(1)
        val left = ((w - safeW) / 2).coerceAtLeast(0)
        val top = ((h - safeH) / 2).coerceAtLeast(0)
        return Bitmap.createBitmap(source, left, top, safeW, safeH)
    }

    private fun writeBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        filterName: String,
        lensSummary: String,
    ): CapturedPhoto {
        val timestamp = System.currentTimeMillis()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date(timestamp))
        val safeFilter = filterName.replace(Regex("[^A-Za-z0-9]"), "")
        val displayName = "LUMINA_${stamp}_${safeFilter}.jpg"

        val resolver = context.contentResolver
        val uri: Uri
        var byteSize = 0L

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/$GALLERY_FOLDER",
                )
                put(MediaStore.Images.Media.DATE_TAKEN, timestamp)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Failed to create MediaStore entry")

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 96, out)
                } ?: error("Failed to open output stream")

                val publish = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, publish, null, null)

                resolver.query(
                    uri,
                    arrayOf(MediaStore.Images.Media.SIZE),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        byteSize = cursor.getLong(0)
                    }
                }
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                GALLERY_FOLDER,
            )
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, displayName)
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 96, out)
            }
            byteSize = file.length()
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.DATE_TAKEN, timestamp)
                @Suppress("DEPRECATION")
                put(MediaStore.Images.Media.DATA, file.absolutePath)
            }
            uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: Uri.fromFile(file)
        }

        return CapturedPhoto(
            uri = uri,
            displayName = displayName,
            timestampMs = timestamp,
            filterName = filterName,
            width = bitmap.width,
            height = bitmap.height,
            sizeBytes = byteSize,
            lensSummary = lensSummary,
        )
    }
}
