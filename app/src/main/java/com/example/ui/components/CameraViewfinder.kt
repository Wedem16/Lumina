package com.example.ui.components

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.net.Uri
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Range
import android.view.Surface
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.rememberCoroutineScope
import com.example.camera.CameraAspectRatio
import com.example.camera.CameraMode
import com.example.camera.CameraUiState
import com.example.camera.CapturedPhoto
import com.example.camera.FilterMath
import com.example.camera.FilterPreset
import com.example.camera.FilteredCameraRenderer
import com.example.camera.FlashOption
import com.example.camera.RawDngCaptureManager
import com.example.camera.StabilizationMode
import com.example.camera.VideoHdrMode
import com.example.camera.VideoResolution
import com.example.camera.WhiteBalanceMode
import com.example.ui.theme.CameraGold
import com.example.ui.theme.HairlineGrid
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Controller handle passed up so the shutter/volume buttons can trigger capture or video recording.
 */
class CameraControllerHandle {
    var captureAction: (() -> Unit)? = null
    var toggleRecordAction: ((withAudio: Boolean) -> Unit)? = null
    var togglePauseAction: (() -> Unit)? = null

    fun capture() {
        captureAction?.invoke()
    }

    fun toggleRecording(withAudio: Boolean) {
        toggleRecordAction?.invoke(withAudio)
    }

    fun togglePauseRecording() {
        togglePauseAction?.invoke()
    }
}

@OptIn(ExperimentalCamera2Interop::class)
@Composable
fun CameraViewfinder(
    state: CameraUiState,
    controller: CameraControllerHandle,
    onLiveThumbnail: (Bitmap) -> Unit,
    onZoomRangeReady: (Float, Float) -> Unit,
    onZoomChanged: (Float) -> Unit,
    onExposureRangeReady: (Int, Int, Float) -> Unit,
    onExposureChanged: (Int) -> Unit,
    onActiveHardwareFps: (Int) -> Unit,
    onActiveDynamicRangeLabel: (String) -> Unit,
    onRawPhotoSaved: (CapturedPhoto) -> Unit,
    onFocusTap: (Float, Float, Boolean) -> Unit,
    onSwipeMode: (Int) -> Unit,
    onJpegCaptured: (ByteArray) -> Unit,
    onCaptureFailed: (String) -> Unit,
    onRecordingStarted: () -> Unit,
    onRecordingPaused: (Boolean) -> Unit,
    onRecordingFinalized: (Uri?, Long, String?) -> Unit,
    onCameraError: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val useRenderEffect = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val currentCallback by rememberUpdatedState(onLiveThumbnail)
    val currentOnJpeg by rememberUpdatedState(onJpegCaptured)
    val currentOnFail by rememberUpdatedState(onCaptureFailed)
    val currentOnRawSaved by rememberUpdatedState(onRawPhotoSaved)
    val currentOnDrLabel by rememberUpdatedState(onActiveDynamicRangeLabel)
    val currentOnRecStart by rememberUpdatedState(onRecordingStarted)
    val currentOnRecPause by rememberUpdatedState(onRecordingPaused)
    val currentOnRecDone by rememberUpdatedState(onRecordingFinalized)
    val currentFlash by rememberUpdatedState(state.flashOption)
    val currentRotation by rememberUpdatedState(state.deviceRotationDegrees)
    val currentExposure by rememberUpdatedState(state.exposureIndex)
    val currentMicEnabled by rememberUpdatedState(state.micEnabled)
    val currentRawPhoto by rememberUpdatedState(state.rawPhotoEnabled)
    val currentMode by rememberUpdatedState(state.mode)
    val currentIsFront by rememberUpdatedState(state.isFrontCamera)
    val currentLensSpec by rememberUpdatedState(state.activeLensSpec)

    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var recordingHasStarted by remember { mutableStateOf(false) }
    var recordingStartMs by remember { mutableStateOf(0L) }
    var pendingStopAfterStart by remember { mutableStateOf(false) }
    var videoSupportedQualities by remember { mutableStateOf<List<Quality>>(emptyList()) }
    var rebindTrigger by remember { mutableStateOf(0) }
    var viewfinderSize by remember { mutableStateOf(IntSize.Zero) }
    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    val captureExecutor = remember { Executors.newSingleThreadExecutor() }

    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var rendererRef by remember { mutableStateOf<FilteredCameraRenderer?>(null) }
    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }

    // Real horizon level sensor (gravity/accelerometer)
    var rollDegrees by remember { mutableFloatStateOf(0f) }
    DisposableEffect(context, state.levelEnabled) {
        if (!state.levelEnabled) {
            return@DisposableEffect onDispose {}
        }
        val sm = context.getSystemService(SensorManager::class.java)
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val x = event.values[0]
                val y = event.values[1]
                val angle = Math.toDegrees(atan2(x.toDouble(), y.toDouble())).toFloat()
                // Smooth low-pass filter so line never jitters
                rollDegrees = rollDegrees * 0.78f + angle * 0.22f
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sensor != null) {
            sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose {
            sm?.unregisterListener(listener)
        }
    }

    DisposableEffect(lifecycleOwner, glViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> glViewRef?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activeRecording?.let { rec ->
                if (recordingHasStarted) {
                    runCatching { rec.stop() }
                } else {
                    runCatching { rec.close() }
                }
            }
            activeRecording = null
            recordingHasStarted = false
            rendererRef?.release()
            captureExecutor.shutdown()
        }
    }

    // Wire photo capture & video recording controls
    LaunchedEffect(imageCapture, videoCapture, boundCamera, activeRecording) {
        controller.captureAction = {
            val wantsDng = currentRawPhoto &&
                (currentMode == CameraMode.PHOTO || currentMode == CameraMode.PRO)
            if (wantsDng && RawDngCaptureManager.supportsRaw(context, currentIsFront)) {
                scope.launch {
                    val provider = runCatching { ProcessCameraProvider.getInstance(context).get() }.getOrNull()
                    provider?.unbindAll()
                    val lensLabel = buildString {
                        append(if (currentIsFront) "Front" else "Main")
                        currentLensSpec?.let { spec ->
                            append(" · ")
                            append(spec.badgeLabel)
                        }
                    }
                    val result = RawDngCaptureManager.captureDng(
                        context = context,
                        isFrontCamera = currentIsFront,
                        deviceRotationDegrees = currentRotation,
                        lensSummary = lensLabel,
                    )
                    result.onSuccess { dngPhoto ->
                        currentOnRawSaved(dngPhoto)
                    }.onFailure { err ->
                        currentOnFail(err.message ?: "RAW DNG capture failed")
                    }
                    rebindTrigger++
                }
            } else {
                val capture = imageCapture
                if (capture == null) {
                    currentOnFail("Camera is still initializing")
                } else {
                    capture.flashMode = currentFlash.toImageCaptureFlashMode()
                    capture.targetRotation = degreesToSurfaceRotation(currentRotation)
                    capture.takePicture(
                        captureExecutor,
                        object : ImageCapture.OnImageCapturedCallback() {
                            override fun onCaptureSuccess(image: ImageProxy) {
                                try {
                                    val buffer = image.planes[0].buffer
                                    val bytes = ByteArray(buffer.remaining())
                                    buffer.get(bytes)
                                    image.close()
                                    ContextCompat.getMainExecutor(context).execute {
                                        currentOnJpeg(bytes)
                                    }
                                } catch (e: Exception) {
                                    image.close()
                                    ContextCompat.getMainExecutor(context).execute {
                                        currentOnFail(e.message ?: "Capture read error")
                                    }
                                }
                            }

                            override fun onError(exception: ImageCaptureException) {
                                ContextCompat.getMainExecutor(context).execute {
                                    currentOnFail(exception.message ?: "Capture failed")
                                }
                            }
                        },
                    )
                }
            }
        }

        controller.toggleRecordAction = { hasAudioPermission ->
            val currentRec = activeRecording
            if (currentRec != null) {
                if (!recordingHasStarted) {
                    // Wait for the video track to start before stopping to prevent MPEG4Writer errors
                    pendingStopAfterStart = true
                } else {
                    val elapsed = System.currentTimeMillis() - recordingStartMs
                    if (elapsed >= 600L) {
                        runCatching { currentRec.stop() }
                        activeRecording = null
                        recordingHasStarted = false
                    }
                }
            } else {
                val vc = videoCapture
                if (vc == null) {
                    currentOnRecDone(null, 0L, "Video encoder unavailable on this camera lens")
                } else {
                    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                    val name = "LUMINA_${state.videoResolution.label}_${state.activeHardwareFps}fps_$stamp.mp4"
                    val values = ContentValues().apply {
                        put(MediaStore.Video.Media.DISPLAY_NAME, name)
                        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(
                                MediaStore.Video.Media.RELATIVE_PATH,
                                "${Environment.DIRECTORY_MOVIES}/Lumina",
                            )
                        }
                    }
                    val options = MediaStoreOutputOptions.Builder(
                        context.contentResolver,
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    )
                        .setContentValues(values)
                        .build()

                    @SuppressLint("MissingPermission")
                    val pending = vc.output.prepareRecording(context, options).apply {
                        if (hasAudioPermission && currentMicEnabled) {
                            withAudioEnabled()
                        }
                    }

                    recordingHasStarted = false
                    pendingStopAfterStart = false
                    recordingStartMs = System.currentTimeMillis()
                    activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
                        when (event) {
                            is VideoRecordEvent.Start -> {
                                recordingHasStarted = true
                                recordingStartMs = System.currentTimeMillis()
                                currentOnRecStart()
                                if (pendingStopAfterStart) {
                                    pendingStopAfterStart = false
                                    runCatching { activeRecording?.stop() }
                                }
                            }
                            is VideoRecordEvent.Pause -> {
                                currentOnRecPause(true)
                            }
                            is VideoRecordEvent.Resume -> {
                                currentOnRecPause(false)
                            }
                            is VideoRecordEvent.Finalize -> {
                                val hadStarted = recordingHasStarted
                                activeRecording = null
                                recordingHasStarted = false
                                pendingStopAfterStart = false
                                val duration = System.currentTimeMillis() - recordingStartMs
                                if (event.hasError()) {
                                    val friendlyMsg = when (event.error) {
                                        VideoRecordEvent.Finalize.ERROR_NO_VALID_DATA ->
                                            if (!hadStarted) "No video frames received from camera"
                                            else "Recording too short — hold a second longer"
                                        VideoRecordEvent.Finalize.ERROR_SOURCE_INACTIVE ->
                                            "Camera stopped while recording"
                                        VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE ->
                                            "Not enough storage to save video"
                                        VideoRecordEvent.Finalize.ERROR_ENCODING_FAILED ->
                                            "Video encoder not supported at this resolution/FPS"
                                        else ->
                                            "Recording stopped (${event.cause?.message ?: "error ${event.error}"})"
                                    }
                                    currentOnRecDone(null, 0L, friendlyMsg)
                                } else {
                                    currentOnRecDone(event.outputResults.outputUri, duration, null)
                                }
                            }
                        }
                    }
                }
            }
        }

        controller.togglePauseAction = {
            val rec = activeRecording
            if (rec != null && recordingHasStarted) {
                runCatching {
                    if (state.isRecordingPaused) rec.resume() else rec.pause()
                }
            }
        }
    }

    // Live Camera2Interop options: EIS/OIS/BYPASS + Pro manual ISO/Shutter/WB/Focus (zero rebind!)
    LaunchedEffect(
        boundCamera,
        state.stabilizationMode,
        state.proIso,
        state.proShutterNs,
        state.proWhiteBalance,
        state.proFocusDistance,
        state.mode,
    ) {
        val cam = boundCamera ?: return@LaunchedEffect
        runCatching {
            val c2 = Camera2CameraControl.from(cam.cameraControl)
            val builder = CaptureRequestOptions.Builder()

            // EIS / OIS / DUAL / BYPASS
            val spec = state.activeLensSpec
            val canEis = spec?.supportsEis ?: false
            val canOis = spec?.supportsOis ?: false
            when (state.stabilizationMode) {
                StabilizationMode.BYPASS -> {
                    builder.setCaptureRequestOption(
                        CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                        CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_OFF,
                    )
                    builder.setCaptureRequestOption(
                        CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                        CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_OFF,
                    )
                }
                StabilizationMode.EIS -> {
                    builder.setCaptureRequestOption(
                        CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                        if (canEis) CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON
                        else CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_OFF,
                    )
                    builder.setCaptureRequestOption(
                        CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                        CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_OFF,
                    )
                }
                StabilizationMode.OIS -> {
                    builder.setCaptureRequestOption(
                        CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                        CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_OFF,
                    )
                    builder.setCaptureRequestOption(
                        CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                        if (canOis) CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON
                        else CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_OFF,
                    )
                }
                StabilizationMode.EIS_OIS -> {
                    builder.setCaptureRequestOption(
                        CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                        if (canEis) CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON
                        else CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_OFF,
                    )
                    builder.setCaptureRequestOption(
                        CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                        if (canOis) CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON
                        else CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_OFF,
                    )
                }
            }

            // White Balance (applies in Pro mode or when manually overridden)
            if (state.mode == CameraMode.PRO && state.proWhiteBalance != WhiteBalanceMode.AUTO) {
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AWB_MODE,
                    state.proWhiteBalance.camera2Mode,
                )
            } else {
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AWB_MODE,
                    CameraMetadata.CONTROL_AWB_MODE_AUTO,
                )
            }

            // RAW Video flat/unsharpened pipeline (minimal processing for grading headroom)
            if (state.mode == CameraMode.VIDEO && state.rawVideoEnabled) {
                builder.setCaptureRequestOption(
                    CaptureRequest.EDGE_MODE,
                    CameraMetadata.EDGE_MODE_OFF,
                )
                builder.setCaptureRequestOption(
                    CaptureRequest.NOISE_REDUCTION_MODE,
                    CameraMetadata.NOISE_REDUCTION_MODE_OFF,
                )
            } else {
                builder.setCaptureRequestOption(
                    CaptureRequest.EDGE_MODE,
                    CameraMetadata.EDGE_MODE_FAST,
                )
                builder.setCaptureRequestOption(
                    CaptureRequest.NOISE_REDUCTION_MODE,
                    CameraMetadata.NOISE_REDUCTION_MODE_FAST,
                )
            }

            // Manual ISO & Shutter Speed (when supported in Pro mode)
            val useManualAe = state.mode == CameraMode.PRO &&
                (state.proIso != null || state.proShutterNs != null)
            if (useManualAe) {
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_MODE,
                    CameraMetadata.CONTROL_AE_MODE_OFF,
                )
                state.proIso?.let { iso ->
                    builder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, iso)
                }
                state.proShutterNs?.let { ns ->
                    builder.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, ns)
                }
            } else {
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_MODE,
                    CameraMetadata.CONTROL_AE_MODE_ON,
                )
            }

            // Manual Focus Distance
            if (state.mode == CameraMode.PRO && state.proFocusDistance != null) {
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    CameraMetadata.CONTROL_AF_MODE_OFF,
                )
                builder.setCaptureRequestOption(
                    CaptureRequest.LENS_FOCUS_DISTANCE,
                    state.proFocusDistance,
                )
            }

            c2.setCaptureRequestOptions(builder.build())
        }
    }

    // Apply live filter color matrix on API 31+ PreviewView RenderEffect or API 24-30 GL shader
    LaunchedEffect(
        state.selectedFilter,
        state.filterIntensity,
        state.mode,
        state.mirrorFrontCamera,
        state.isFrontCamera,
        previewViewRef,
        rendererRef,
    ) {
        val isPortrait = state.mode == CameraMode.PORTRAIT
        if (useRenderEffect) {
            val pv = previewViewRef ?: return@LaunchedEffect
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (state.selectedFilter == FilterPreset.ORIGINAL && !isPortrait) {
                    pv.setRenderEffect(null)
                } else {
                    val mat = FilterMath.buildColorMatrix(
                        preset = state.selectedFilter,
                        intensity = state.filterIntensity,
                        isPortraitBoost = isPortrait,
                    )
                    pv.setRenderEffect(
                        RenderEffect.createColorFilterEffect(
                            ColorMatrixColorFilter(ColorMatrix(mat))
                        )
                    )
                }
            }
            pv.scaleX = if (state.isFrontCamera && !state.mirrorFrontCamera) -1f else 1f
        } else {
            rendererRef?.updateFilter(
                preset = state.selectedFilter,
                intensity = state.filterIntensity,
                isPortraitMode = isPortrait,
                mirrorFront = state.mirrorFrontCamera,
                isFrontCamera = state.isFrontCamera,
            )
        }
    }

    // Live mini-thumbnails while filter strip is open
    LaunchedEffect(state.showFilterStrip, previewViewRef, rendererRef) {
        if (useRenderEffect) {
            val pv = previewViewRef ?: return@LaunchedEffect
            if (!state.showFilterStrip) return@LaunchedEffect
            while (isActive) {
                if (pv.isAttachedToWindow && pv.width > 0 && pv.height > 0) {
                    val thumb = runCatching {
                        val raw = pv.bitmap ?: return@runCatching null
                        val scaled = Bitmap.createScaledBitmap(raw, THUMB_SIZE, THUMB_SIZE, true)
                        if (scaled !== raw) raw.recycle()
                        scaled
                    }.getOrNull()
                    if (thumb != null) currentCallback(thumb)
                }
                delay(380L)
            }
        } else {
            rendererRef?.setLiveThumbnailsEnabled(state.showFilterStrip)
        }
    }

    // Sync zoom smoothly
    LaunchedEffect(state.zoomRatio, boundCamera) {
        boundCamera?.cameraControl?.setZoomRatio(state.zoomRatio)
    }

    // Sync torch
    LaunchedEffect(state.flashOption, state.isFrontCamera, boundCamera) {
        val cam = boundCamera ?: return@LaunchedEffect
        if (cam.cameraInfo.hasFlashUnit()) {
            cam.cameraControl.enableTorch(state.flashOption == FlashOption.TORCH && !state.isFrontCamera)
        }
    }

    // Sync exposure compensation
    LaunchedEffect(state.exposureIndex, boundCamera) {
        val cam = boundCamera ?: return@LaunchedEffect
        val range = cam.cameraInfo.exposureState.exposureCompensationRange
        if (range.contains(state.exposureIndex)) {
            cam.cameraControl.setExposureCompensationIndex(state.exposureIndex)
        }
    }

    // Bind / rebind CameraX when lens, mode class (video vs photo), video/pro resolution, FPS, DV HDR, RAW video, or aspect changes
    val isVideoMode = state.mode.isVideoLike
    val isWideRatio = state.effectiveAspectRatio == CameraAspectRatio.RATIO_16_9
    val targetVideoQuality = state.videoResolution.quality
    val targetProSize = if (state.mode == CameraMode.PRO) state.proResolution.targetSize else null
    val targetFps = state.effectiveFpsTarget
    val wantsDolbyVision = state.mode == CameraMode.VIDEO && state.videoHdrMode == VideoHdrMode.DOLBY_VISION
    val isRawVideo = state.mode == CameraMode.VIDEO && state.rawVideoEnabled

    LaunchedEffect(
        state.isFrontCamera,
        isVideoMode,
        isWideRatio,
        targetVideoQuality,
        targetProSize,
        targetFps,
        wantsDolbyVision,
        isRawVideo,
        rebindTrigger,
        previewViewRef,
        rendererRef,
        lifecycleOwner,
    ) {
        val surfaceProvider: Preview.SurfaceProvider = if (useRenderEffect) {
            previewViewRef?.surfaceProvider ?: return@LaunchedEffect
        } else {
            rendererRef ?: return@LaunchedEffect
        }

        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                provider.unbindAll()

                val selector = if (state.isFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                // Choose best hardware-supported FPS range matching targetFps (30/60/120)
                val bestFpsRange = chooseBestFpsRange(
                    context = context,
                    isFront = state.isFrontCamera,
                    targetFps = targetFps,
                )
                onActiveHardwareFps(bestFpsRange.upper)

                val targetAspect = if (isWideRatio || isVideoMode) AspectRatio.RATIO_16_9 else AspectRatio.RATIO_4_3
                val photoResSelector = if (targetProSize != null) {
                    ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                targetProSize,
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER,
                            )
                        )
                        .build()
                } else {
                    ResolutionSelector.Builder()
                        .setAspectRatioStrategy(
                            AspectRatioStrategy(targetAspect, AspectRatioStrategy.FALLBACK_RULE_AUTO)
                        )
                        .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
                        .build()
                }

                val displayRotation = view.display?.rotation ?: Surface.ROTATION_0
                val filteredInfo = selector.filter(provider.availableCameraInfos).firstOrNull()

                // Negotiate Dolby Vision / HDR DynamicRange strictly for VIDEO mode
                val chosenDynamicRange: DynamicRange = if (wantsDolbyVision && filteredInfo != null) {
                    val supportedDrs = runCatching {
                        Recorder.getVideoCapabilities(filteredInfo).supportedDynamicRanges
                    }.getOrDefault(emptySet())
                    when {
                        DynamicRange.DOLBY_VISION_10_BIT in supportedDrs -> DynamicRange.DOLBY_VISION_10_BIT
                        DynamicRange.DOLBY_VISION_8_BIT in supportedDrs -> DynamicRange.DOLBY_VISION_8_BIT
                        DynamicRange.HLG_10_BIT in supportedDrs -> DynamicRange.HLG_10_BIT
                        DynamicRange.HDR10_PLUS_10_BIT in supportedDrs -> DynamicRange.HDR10_PLUS_10_BIT
                        DynamicRange.HDR10_10_BIT in supportedDrs -> DynamicRange.HDR10_10_BIT
                        else -> DynamicRange.SDR
                    }
                } else {
                    DynamicRange.SDR
                }

                val drLabel = when (chosenDynamicRange) {
                    DynamicRange.DOLBY_VISION_10_BIT -> "DV 10b"
                    DynamicRange.DOLBY_VISION_8_BIT -> "DV 8b"
                    DynamicRange.HLG_10_BIT -> "HLG HDR"
                    DynamicRange.HDR10_PLUS_10_BIT -> "HDR10+"
                    DynamicRange.HDR10_10_BIT -> "HDR10"
                    else -> "SDR"
                }
                currentOnDrLabel(drLabel)

                val previewBuilder = Preview.Builder()
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setAspectRatioStrategy(
                                AspectRatioStrategy(targetAspect, AspectRatioStrategy.FALLBACK_RULE_AUTO)
                            )
                            .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
                            .build()
                    )
                    .setTargetRotation(displayRotation)

                if (chosenDynamicRange != DynamicRange.SDR) {
                    previewBuilder.setDynamicRange(chosenDynamicRange)
                }

                Camera2Interop.Extender(previewBuilder)
                    .setCaptureRequestOption(
                        CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                        bestFpsRange,
                    )

                val preview = previewBuilder.build().also { it.setSurfaceProvider(surfaceProvider) }

                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .setResolutionSelector(photoResSelector)
                    .setTargetRotation(displayRotation)
                    .setFlashMode(currentFlash.toImageCaptureFlashMode())
                    .build()

                val camera: Camera = if (isVideoMode) {
                    val supportedQualities = if (filteredInfo != null) {
                        runCatching {
                            Recorder.getVideoCapabilities(filteredInfo)
                                .getSupportedQualities(chosenDynamicRange)
                                .ifEmpty {
                                    Recorder.getVideoCapabilities(filteredInfo)
                                        .getSupportedQualities(DynamicRange.SDR)
                                }
                        }.getOrDefault(emptyList())
                    } else {
                        emptyList()
                    }
                    videoSupportedQualities = supportedQualities

                    if (supportedQualities.isEmpty()) {
                        videoCapture = null
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                    } else {
                        val ordered = buildList {
                            if (targetVideoQuality in supportedQualities) {
                                add(targetVideoQuality)
                            }
                            supportedQualities.forEach { q ->
                                if (q != targetVideoQuality) add(q)
                            }
                        }
                        val qualitySelector = QualitySelector.fromOrderedList(
                            ordered,
                            FallbackStrategy.lowerQualityOrHigherThan(ordered.first()),
                        )
                        val recorderBuilder = Recorder.Builder()
                            .setQualitySelector(qualitySelector)
                        if (isRawVideo) {
                            // High bitrate flat/unsharpened capture for color-grading headroom
                            val rawBitrate = when (state.videoResolution) {
                                VideoResolution.UHD_4K -> 50_000_000
                                VideoResolution.FHD_1080P -> 25_000_000
                                VideoResolution.HD_720P -> 12_000_000
                            }
                            recorderBuilder.setTargetVideoEncodingBitRate(rawBitrate)
                        }
                        val recorder = recorderBuilder.build()
                        val vcBuilder = VideoCapture.Builder(recorder)
                            .setVideoStabilizationEnabled(
                                !isRawVideo && (
                                    state.stabilizationMode == StabilizationMode.EIS ||
                                        state.stabilizationMode == StabilizationMode.EIS_OIS
                                    )
                            )
                        if (chosenDynamicRange != DynamicRange.SDR) {
                            vcBuilder.setDynamicRange(chosenDynamicRange)
                        }
                        val supportedRanges = filteredInfo?.supportedFrameRateRanges.orEmpty()
                        if (supportedRanges.contains(bestFpsRange)) {
                            vcBuilder.setTargetFrameRate(bestFpsRange)
                        }
                        val vc = vcBuilder.build()
                        videoCapture = vc
                        try {
                            provider.bindToLifecycle(lifecycleOwner, selector, preview, vc, capture)
                        } catch (_: Exception) {
                            provider.unbindAll()
                            try {
                                provider.bindToLifecycle(lifecycleOwner, selector, preview, vc)
                            } catch (_: Exception) {
                                // Safe SDR fallback if concurrent HDR preview combo is rejected
                                provider.unbindAll()
                                val sdrPreview = Preview.Builder()
                                    .setTargetRotation(displayRotation)
                                    .build()
                                    .also { it.setSurfaceProvider(surfaceProvider) }
                                val sdrVc = VideoCapture.Builder(
                                    Recorder.Builder().setQualitySelector(qualitySelector).build()
                                ).build()
                                videoCapture = sdrVc
                                currentOnDrLabel("SDR")
                                provider.bindToLifecycle(lifecycleOwner, selector, sdrPreview, sdrVc)
                            }
                        }
                    }
                } else {
                    videoCapture = null
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                }

                boundCamera = camera
                imageCapture = capture
                onCameraError(null)

                camera.cameraInfo.zoomState.value?.let { z ->
                    onZoomRangeReady(z.minZoomRatio, z.maxZoomRatio)
                }
                val exp = camera.cameraInfo.exposureState
                if (exp.isExposureCompensationSupported) {
                    onExposureRangeReady(
                        exp.exposureCompensationRange.lower,
                        exp.exposureCompensationRange.upper,
                        exp.exposureCompensationStep.toFloat(),
                    )
                }
                if (!useRenderEffect) {
                    rendererRef?.updateFilter(
                        preset = state.selectedFilter,
                        intensity = state.filterIntensity,
                        isPortraitMode = state.mode == CameraMode.PORTRAIT,
                        mirrorFront = state.mirrorFrontCamera,
                        isFrontCamera = state.isFrontCamera,
                    )
                }
                camera.cameraControl.setExposureCompensationIndex(currentExposure)
            } catch (e: Exception) {
                onCameraError(e.message ?: "Unable to start camera")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    val viewfinderAspect = when (state.effectiveAspectRatio) {
        CameraAspectRatio.RATIO_4_3 -> 3f / 4f
        CameraAspectRatio.RATIO_16_9 -> 9f / 16f
        CameraAspectRatio.RATIO_1_1 -> 1f
    }

    val reticleScale by animateFloatAsState(
        targetValue = if (state.focusIndicator.visible) 1f else 1.25f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "focus_scale",
    )

    val liveVignette = remember(state.selectedFilter, state.filterIntensity, state.mode) {
        FilterMath.vignetteStrength(
            preset = state.selectedFilter,
            intensity = state.filterIntensity,
            isPortraitMode = state.mode == CameraMode.PORTRAIT,
        )
    }
    val liveGlow = remember(state.selectedFilter, state.filterIntensity) {
        FilterMath.glowStrength(state.selectedFilter, state.filterIntensity)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .aspectRatio(viewfinderAspect, matchHeightConstraintsFirst = false)
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianBlack)
                .onSizeChanged { viewfinderSize = it }
                .pointerInput(boundCamera, state.minZoomRatio, state.maxZoomRatio) {
                    detectTransformGestures { _, _, zoomChange, _ ->
                        if (zoomChange != 1f) {
                            onZoomChanged(state.zoomRatio * zoomChange)
                        }
                    }
                }
                .pointerInput(boundCamera, viewfinderSize, previewViewRef) {
                    detectTapGestures(
                        onTap = { offset ->
                            val cam = boundCamera ?: return@detectTapGestures
                            if (viewfinderSize.width <= 0 || viewfinderSize.height <= 0) {
                                return@detectTapGestures
                            }
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onFocusTap(offset.x, offset.y, false)
                            val factory = previewViewRef?.meteringPointFactory
                                ?: SurfaceOrientedMeteringPointFactory(
                                    viewfinderSize.width.toFloat(),
                                    viewfinderSize.height.toFloat(),
                                )
                            val point = factory.createPoint(offset.x, offset.y)
                            val action = FocusMeteringAction.Builder(
                                point,
                                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE,
                            )
                                .setAutoCancelDuration(4, TimeUnit.SECONDS)
                                .build()
                            cam.cameraControl.startFocusAndMetering(action)
                        },
                        onLongPress = { offset ->
                            val cam = boundCamera ?: return@detectTapGestures
                            if (viewfinderSize.width <= 0 || viewfinderSize.height <= 0) {
                                return@detectTapGestures
                            }
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onFocusTap(offset.x, offset.y, true)
                            val factory = previewViewRef?.meteringPointFactory
                                ?: SurfaceOrientedMeteringPointFactory(
                                    viewfinderSize.width.toFloat(),
                                    viewfinderSize.height.toFloat(),
                                )
                            val point = factory.createPoint(offset.x, offset.y)
                            val action = FocusMeteringAction.Builder(
                                point,
                                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE,
                            )
                                .disableAutoCancel()
                                .build()
                            cam.cameraControl.startFocusAndMetering(action)
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccumulator = 0f },
                        onDragEnd = {
                            if (dragAccumulator > 110f) {
                                onSwipeMode(-1)
                            } else if (dragAccumulator < -110f) {
                                onSwipeMode(1)
                            }
                            dragAccumulator = 0f
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            dragAccumulator += dragAmount
                        },
                    )
                },
        ) {
            if (useRenderEffect) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            previewViewRef = this
                        }
                    },
                )

                if (liveGlow > 0.01f) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val glowAlpha = min(1f, liveGlow) * 0.165f
                        val tint = if (state.selectedFilter == FilterPreset.GOLDEN) {
                            Color(1f, 0.88f, 0.66f, glowAlpha)
                        } else {
                            Color(1f, 0.96f, 0.93f, glowAlpha)
                        }
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(tint, Color.Transparent),
                                center = Offset(size.width * 0.5f, size.height * 0.45f),
                                radius = max(size.width, size.height) * 0.72f,
                            )
                        )
                    }
                }

                if (liveVignette > 0.01f) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val edgeAlpha = min(0.85f, liveVignette) * 0.82f
                        drawRect(
                            brush = Brush.radialGradient(
                                0f to Color.Transparent,
                                0.45f to Color.Transparent,
                                0.76f to Color.Black.copy(alpha = edgeAlpha * 0.42f),
                                1f to Color.Black.copy(alpha = edgeAlpha),
                                center = Offset(size.width * 0.5f, size.height * 0.5f),
                                radius = max(size.width, size.height) * 0.68f,
                            )
                        )
                    }
                }
            } else {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        GLSurfaceView(ctx).apply {
                            setEGLContextClientVersion(2)
                            setEGLConfigChooser(8, 8, 8, 0, 0, 0)
                            preserveEGLContextOnPause = true
                            val renderer = FilteredCameraRenderer(this) { bmp ->
                                currentCallback(bmp)
                            }
                            setRenderer(renderer)
                            renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
                            rendererRef = renderer
                            glViewRef = this
                        }
                    },
                )
            }

            // Crisp iPhone rule-of-thirds grid overlay
            if (state.gridEnabled) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val stroke = 0.75.dp.toPx()
                    drawLine(HairlineGrid, Offset(w / 3f, 0f), Offset(w / 3f, h), stroke)
                    drawLine(HairlineGrid, Offset(2f * w / 3f, 0f), Offset(2f * w / 3f, h), stroke)
                    drawLine(HairlineGrid, Offset(0f, h / 3f), Offset(w, h / 3f), stroke)
                    drawLine(HairlineGrid, Offset(0f, 2f * h / 3f), Offset(w, 2f * h / 3f), stroke)
                }
            }

            // Real iPhone Horizon Level Line (snaps gold within ±1.5°)
            if (state.levelEnabled && abs(rollDegrees) < 28f) {
                val isLevel = abs(rollDegrees) <= 1.5f
                val lineColor = if (isLevel) CameraGold else Color.White.copy(alpha = 0.62f)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val rad = Math.toRadians(rollDegrees.toDouble())
                    val dx = (cos(rad) * 44.dp.toPx()).toFloat()
                    val dy = (sin(rad) * 44.dp.toPx()).toFloat()
                    val gap = 14.dp.toPx()
                    val stroke = if (isLevel) 2.dp.toPx() else 1.25.dp.toPx()

                    // Fixed reference ticks
                    drawLine(
                        Color.White.copy(alpha = 0.35f),
                        Offset(cx - 58.dp.toPx(), cy),
                        Offset(cx - 46.dp.toPx(), cy),
                        1.2.dp.toPx(),
                    )
                    drawLine(
                        Color.White.copy(alpha = 0.35f),
                        Offset(cx + 46.dp.toPx(), cy),
                        Offset(cx + 58.dp.toPx(), cy),
                        1.2.dp.toPx(),
                    )
                    // Tilting live horizon bar
                    if (isLevel) {
                        drawLine(lineColor, Offset(cx - dx, cy), Offset(cx + dx, cy), stroke)
                    } else {
                        val gx = (cos(rad) * gap).toFloat()
                        val gy = (sin(rad) * gap).toFloat()
                        drawLine(lineColor, Offset(cx - dx, cy - dy), Offset(cx - gx, cy - gy), stroke)
                        drawLine(lineColor, Offset(cx + gx, cy + gy), Offset(cx + dx, cy + dy), stroke)
                    }
                }
            }

            // Tap-to-focus yellow iPhone square reticle + vertical EV sun slider + lock icon
            AnimatedVisibility(
                visible = state.focusIndicator.visible,
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(260)),
            ) {
                val reticleSizeDp = 76.dp
                val halfPx = with(density) { (reticleSizeDp / 2).toPx() }
                val tapX = (state.focusIndicator.x - halfPx)
                    .coerceIn(12f, (viewfinderSize.width - halfPx * 2f - 12f).coerceAtLeast(12f))
                val tapY = (state.focusIndicator.y - halfPx)
                    .coerceIn(12f, (viewfinderSize.height - halfPx * 2f - 12f).coerceAtLeast(12f))
                val placeSliderLeft = state.focusIndicator.x > viewfinderSize.width * 0.68f

                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(tapX.roundToInt(), tapY.roundToInt()) }
                            .size(reticleSizeDp)
                            .scale(reticleScale)
                            .border(
                                if (state.focusIndicator.locked) 2.2.dp else 1.5.dp,
                                CameraGold,
                                RoundedCornerShape(2.dp),
                            ),
                    ) {
                        Box(Modifier.align(Alignment.TopCenter).width(1.5.dp).height(6.dp).background(CameraGold))
                        Box(Modifier.align(Alignment.BottomCenter).width(1.5.dp).height(6.dp).background(CameraGold))
                        Box(Modifier.align(Alignment.CenterStart).width(6.dp).height(1.5.dp).background(CameraGold))
                        Box(Modifier.align(Alignment.CenterEnd).width(6.dp).height(1.5.dp).background(CameraGold))
                        if (state.focusIndicator.locked) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Locked",
                                tint = CameraGold,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .offset(y = (-8).dp)
                                    .size(13.dp),
                            )
                        }
                    }

                    val sliderOffsetX = if (placeSliderLeft) {
                        (tapX - with(density) { 42.dp.toPx() }).coerceAtLeast(8f)
                    } else {
                        (tapX + halfPx * 2f + with(density) { 10.dp.toPx() })
                            .coerceAtMost((viewfinderSize.width - with(density) { 36.dp.toPx() }).coerceAtLeast(8f))
                    }
                    val sliderOffsetY = (tapY - with(density) { 26.dp.toPx() })
                        .coerceIn(12f, (viewfinderSize.height - with(density) { 140.dp.toPx() }).coerceAtLeast(12f))

                    Column(
                        modifier = Modifier
                            .offset { IntOffset(sliderOffsetX.roundToInt(), sliderOffsetY.roundToInt()) }
                            .width(34.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WbSunny,
                            contentDescription = "Exposure",
                            tint = CameraGold,
                            modifier = Modifier.size(16.dp),
                        )
                        Box(
                            modifier = Modifier
                                .height(108.dp)
                                .width(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Slider(
                                value = state.exposureIndex.toFloat(),
                                onValueChange = { onExposureChanged(it.roundToInt()) },
                                valueRange = state.exposureMin.toFloat()..state.exposureMax.toFloat(),
                                modifier = Modifier
                                    .width(108.dp)
                                    .graphicsLayer {
                                        rotationZ = -90f
                                        transformOrigin = TransformOrigin.Center
                                    },
                                colors = SliderDefaults.colors(
                                    thumbColor = CameraGold,
                                    activeTrackColor = CameraGold,
                                    inactiveTrackColor = CameraGold.copy(alpha = 0.35f),
                                ),
                            )
                        }
                    }
                }
            }

            // Large translucent timer countdown
            AnimatedVisibility(
                visible = state.countdownRemaining > 0,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(150)),
                modifier = Modifier.align(Alignment.Center),
            ) {
                Text(
                    text = state.countdownRemaining.toString(),
                    color = TextPrimary.copy(alpha = 0.92f),
                    fontSize = 112.sp,
                    fontWeight = FontWeight.Light,
                )
            }

            // Subtle black shutter blink on capture
            val flashAlpha by animateFloatAsState(
                targetValue = if (state.shutterFlashVisible) 0.85f else 0f,
                animationSpec = tween(durationMillis = if (state.shutterFlashVisible) 55 else 110),
                label = "shutter_blink",
            )
            if (flashAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(flashAlpha)
                        .background(ObsidianBlack),
                )
            }
        }
    }
}

private const val THUMB_SIZE = 144

private fun chooseBestFpsRange(
    context: Context,
    isFront: Boolean,
    targetFps: Int,
): Range<Int> {
    return try {
        val mgr = context.getSystemService(CameraManager::class.java) ?: return Range(30, 30)
        val wantedFacing = if (isFront) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
        val camId = mgr.cameraIdList.firstOrNull { id ->
            mgr.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) == wantedFacing
        } ?: return Range(30, 30)

        val chars = mgr.getCameraCharacteristics(camId)
        val ranges = chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES).orEmpty()
        if (ranges.isEmpty()) return Range(30, 30)

        // Exact fixed range match first (e.g., 120-120 or 60-60 or 30-30)
        ranges.firstOrNull { it.lower == targetFps && it.upper == targetFps }?.let { return it }
        // Next: upper matches targetFps
        ranges.filter { it.upper == targetFps }.maxByOrNull { it.lower }?.let { return it }
        // Fallback: highest upper <= targetFps
        ranges.filter { it.upper <= targetFps }.maxWithOrNull(compareBy({ it.upper }, { it.lower }))
            ?.let { return it }
        // Last resort: highest available upper
        ranges.maxWithOrNull(compareBy({ it.upper }, { it.lower })) ?: Range(30, 30)
    } catch (_: Exception) {
        Range(30, 30)
    }
}

private fun degreesToSurfaceRotation(degrees: Int): Int = when ((degrees + 45) / 90 * 90 % 360) {
    90 -> Surface.ROTATION_270
    180 -> Surface.ROTATION_180
    270 -> Surface.ROTATION_90
    else -> Surface.ROTATION_0
}
