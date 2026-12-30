package com.example.camera

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.DngCreator
import android.hardware.camera2.TotalCaptureResult
import android.media.Image
import android.media.ImageReader
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.provider.MediaStore
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Real hardware Camera2 Adobe DNG RAW photo capture manager.
 *
 * Temporarily opens the selected sensor directly (after CameraX unbinds) to capture an
 * uncompressed full-resolution `RAW_SENSOR` buffer (e.g., 4064×3048 back / 4096×3072 front on
 * Honor VKJ-NX9) paired with its `TotalCaptureResult` metadata, writes a genuine `.dng` file
 * via `android.hardware.camera2.DngCreator` straight to `Pictures/Lumina`, and closes cleanly
 * so CameraX resumes live preview immediately.
 */
object RawDngCaptureManager {

    private const val GALLERY_FOLDER = "Lumina"

    fun supportsRaw(context: Context, isFrontCamera: Boolean): Boolean {
        return findRawCameraId(context, isFrontCamera) != null
    }

    @SuppressLint("MissingPermission")
    suspend fun captureDng(
        context: Context,
        isFrontCamera: Boolean,
        deviceRotationDegrees: Int,
        lensSummary: String,
    ): Result<CapturedPhoto> = runCatching {
        val manager = context.getSystemService(CameraManager::class.java)
            ?: error("CameraManager unavailable")
        val camId = findRawCameraId(context, isFrontCamera)
            ?: error("RAW (DNG) not supported on this camera lens")

        val chars = manager.getCameraCharacteristics(camId)
        val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            ?: error("Stream configuration unavailable")
        val rawSize = map.getOutputSizes(ImageFormat.RAW_SENSOR)
            ?.maxByOrNull { it.width.toLong() * it.height.toLong() }
            ?: error("No RAW_SENSOR output size found")

        val thread = HandlerThread("LuminaRawDng").apply { start() }
        val handler = Handler(thread.looper)

        var cameraDevice: CameraDevice? = null
        var session: CameraCaptureSession? = null
        var imageReader: ImageReader? = null

        try {
            val device = withTimeoutOrNull(5000L) {
                suspendCancellableCoroutine<CameraDevice> { cont ->
                    try {
                        manager.openCamera(camId, object : CameraDevice.StateCallback() {
                            override fun onOpened(camera: CameraDevice) {
                                if (cont.isActive) cont.resume(camera)
                                else camera.close()
                            }

                            override fun onDisconnected(camera: CameraDevice) {
                                camera.close()
                                if (cont.isActive) {
                                    cont.cancel(IllegalStateException("Camera disconnected"))
                                }
                            }

                            override fun onError(camera: CameraDevice, error: Int) {
                                camera.close()
                                if (cont.isActive) {
                                    cont.cancel(IllegalStateException("Camera error $error"))
                                }
                            }
                        }, handler)
                    } catch (e: Exception) {
                        if (cont.isActive) cont.cancel(e)
                    }
                }
            } ?: error("Timed out opening RAW camera")
            cameraDevice = device

            val reader = ImageReader.newInstance(
                rawSize.width,
                rawSize.height,
                ImageFormat.RAW_SENSOR,
                2,
            )
            imageReader = reader

            var capturedImage: Image? = null
            var capturedResult: TotalCaptureResult? = null

            val captureDone = withTimeoutOrNull(8000L) {
                suspendCancellableCoroutine<Pair<Image, TotalCaptureResult>> { cont ->
                    fun tryComplete() {
                        val img = capturedImage
                        val res = capturedResult
                        if (img != null && res != null && cont.isActive) {
                            cont.resume(img to res)
                        }
                    }

                    reader.setOnImageAvailableListener({ r ->
                        val img = r.acquireLatestImage()
                        if (img != null) {
                            capturedImage?.close()
                            capturedImage = img
                            tryComplete()
                        }
                    }, handler)

                    @Suppress("DEPRECATION")
                    device.createCaptureSession(
                        listOf(reader.surface),
                        object : CameraCaptureSession.StateCallback() {
                            override fun onConfigured(s: CameraCaptureSession) {
                                session = s
                                try {
                                    val req = device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                                        addTarget(reader.surface)
                                        set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                                        set(CaptureRequest.STATISTICS_LENS_SHADING_MAP_MODE, CaptureRequest.STATISTICS_LENS_SHADING_MAP_MODE_ON)
                                    }
                                    s.capture(req.build(), object : CameraCaptureSession.CaptureCallback() {
                                        override fun onCaptureCompleted(
                                            session: CameraCaptureSession,
                                            request: CaptureRequest,
                                            result: TotalCaptureResult,
                                        ) {
                                            capturedResult = result
                                            tryComplete()
                                        }
                                    }, handler)
                                } catch (e: Exception) {
                                    if (cont.isActive) cont.cancel(e)
                                }
                            }

                            override fun onConfigureFailed(s: CameraCaptureSession) {
                                if (cont.isActive) {
                                    cont.cancel(IllegalStateException("RAW session configure failed"))
                                }
                            }
                        },
                        handler,
                    )
                }
            } ?: error("Timed out capturing RAW frame")

            val (rawImage, totalResult) = captureDone
            try {
                val timestamp = System.currentTimeMillis()
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date(timestamp))
                val displayName = "LUMINA_RAW_${stamp}.dng"

                val creator = DngCreator(chars, totalResult).apply {
                    val sensorOrientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
                    val exifOrientation = computeExifOrientation(sensorOrientation, deviceRotationDegrees, isFrontCamera)
                    setOrientation(exifOrientation)
                }

                val saved = writeDngToGallery(
                    context = context,
                    creator = creator,
                    rawImage = rawImage,
                    displayName = displayName,
                    timestamp = timestamp,
                    width = rawSize.width,
                    height = rawSize.height,
                    lensSummary = "$lensSummary · DNG RAW",
                )
                creator.close()
                saved
            } finally {
                rawImage.close()
            }
        } finally {
            runCatching { session?.close() }
            runCatching { cameraDevice?.close() }
            runCatching { imageReader?.close() }
            thread.quitSafely()
        }
    }

    private fun writeDngToGallery(
        context: Context,
        creator: DngCreator,
        rawImage: Image,
        displayName: String,
        timestamp: Long,
        width: Int,
        height: Int,
        lensSummary: String,
    ): CapturedPhoto {
        val resolver = context.contentResolver
        val uri: Uri
        var byteSize = 0L

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/x-adobe-dng")
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/$GALLERY_FOLDER",
                )
                put(MediaStore.Images.Media.DATE_TAKEN, timestamp)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Failed to create DNG MediaStore entry")

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    creator.writeImage(out, rawImage)
                } ?: error("Failed to open DNG output stream")

                resolver.update(uri, ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }, null, null)

                resolver.query(uri, arrayOf(MediaStore.Images.Media.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) byteSize = c.getLong(0)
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
                creator.writeImage(out, rawImage)
            }
            byteSize = file.length()
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/x-adobe-dng")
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
            filterName = "RAW DNG",
            width = width,
            height = height,
            sizeBytes = byteSize,
            lensSummary = lensSummary,
            isRaw = true,
        )
    }

    private fun findRawCameraId(context: Context, isFrontCamera: Boolean): String? {
        return try {
            val mgr = context.getSystemService(CameraManager::class.java) ?: return null
            val wantedFacing = if (isFrontCamera) {
                CameraCharacteristics.LENS_FACING_FRONT
            } else {
                CameraCharacteristics.LENS_FACING_BACK
            }
            mgr.cameraIdList.firstOrNull { id ->
                val chars = mgr.getCameraCharacteristics(id)
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                val caps = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
                facing == wantedFacing &&
                    caps?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW) == true
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun computeExifOrientation(
        sensorOrientation: Int,
        deviceRotationDegrees: Int,
        isFrontCamera: Boolean,
    ): Int {
        val total = if (isFrontCamera) {
            (sensorOrientation - deviceRotationDegrees + 360) % 360
        } else {
            (sensorOrientation + deviceRotationDegrees) % 360
        }
        return when ((total + 45) / 90 * 90 % 360) {
            90 -> android.media.ExifInterface.ORIENTATION_ROTATE_90
            180 -> android.media.ExifInterface.ORIENTATION_ROTATE_180
            270 -> android.media.ExifInterface.ORIENTATION_ROTATE_270
            else -> android.media.ExifInterface.ORIENTATION_NORMAL
        }
    }
}
