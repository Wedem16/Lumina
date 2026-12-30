package com.example.camera

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.os.Build
import kotlin.math.atan
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class LensHardwareSpec(
    val cameraId: String,
    val facing: String,
    val hardwareLevel: String,
    val focalLengthMm: Float,
    val aperture: Float,
    val sensorWidthMm: Float,
    val sensorHeightMm: Float,
    val angleOfViewDeg: Int,
    val maxJpegWidth: Int,
    val maxJpegHeight: Int,
    val supportsFlash: Boolean,
    val aeModes: List<Int>,
    val supportsRaw: Boolean,
    val supportsEis: Boolean = false,
    val supportsOis: Boolean = false,
    val maxVideoFps: Int = 30,
    val supportedFpsRanges: List<String> = emptyList(),
    val highSpeedFpsMax: Int = 0,
    val isoMin: Int = 100,
    val isoMax: Int = 3200,
    val exposureTimeMinNs: Long = 1_000_000L / 4L,
    val exposureTimeMaxNs: Long = 250_000_000L,
    val minFocusDistance: Float = 0f,
    val supportsManualSensor: Boolean = false,
) {
    val resolutionLabel: String
        get() = "${maxJpegWidth}×${maxJpegHeight}"

    val megapixelLabel: String
        get() {
            val mp = (maxJpegWidth.toLong() * maxJpegHeight.toLong()) / 1_000_000.0
            return if (mp >= 0.1) String.format("%.1f MP", mp) else "—"
        }

    val badgeLabel: String
        get() = String.format("f/%.1f · %.2fmm", aperture, focalLengthMm)

    val supports60Fps: Boolean
        get() = maxVideoFps >= 60 || highSpeedFpsMax >= 60

    val supports120Fps: Boolean
        get() = maxVideoFps >= 120 || highSpeedFpsMax >= 120
}

data class CameraDeviceSpecs(
    val manufacturer: String = Build.MANUFACTURER.orEmpty(),
    val model: String = Build.MODEL.orEmpty(),
    val androidVersion: String = "Android ${Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT}",
    val visibleCameraIds: List<String> = emptyList(),
    val backMainLens: LensHardwareSpec? = null,
    val frontLens: LensHardwareSpec? = null,
    val extraBackLenses: List<LensHardwareSpec> = emptyList(),
)

object CameraHardwareInspector {

    fun inspect(context: Context): CameraDeviceSpecs {
        return try {
            val manager = context.getSystemService(CameraManager::class.java)
                ?: return CameraDeviceSpecs()
            val ids = manager.cameraIdList.toList()
            var backMain: LensHardwareSpec? = null
            var front: LensHardwareSpec? = null
            val extras = mutableListOf<LensHardwareSpec>()

            for (id in ids) {
                val chars = manager.getCameraCharacteristics(id)
                val facingInt = chars.get(CameraCharacteristics.LENS_FACING) ?: continue
                val facingLabel = when (facingInt) {
                    CameraCharacteristics.LENS_FACING_BACK -> "BACK"
                    CameraCharacteristics.LENS_FACING_FRONT -> "FRONT"
                    else -> "EXTERNAL"
                }

                val hwLevelInt = chars.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)
                val hwLevel = when (hwLevelInt) {
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL3"
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
                    else -> "UNKNOWN"
                }

                val focal = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                    ?.firstOrNull() ?: 0f
                val aperture = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
                    ?.firstOrNull() ?: 0f
                val sensorSize = chars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
                val sensorW = sensorSize?.width ?: 0f
                val sensorH = sensorSize?.height ?: 0f
                val aov = if (focal > 0f && sensorW > 0f && sensorH > 0f) {
                    val diag = sqrt(sensorW * sensorW + sensorH * sensorH)
                    Math.toDegrees(2.0 * atan((diag / (2.0 * focal)))).roundToInt()
                } else {
                    0
                }

                val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                val jpegSizes = map?.getOutputSizes(ImageFormat.JPEG).orEmpty()
                val maxJpeg = jpegSizes.maxByOrNull { it.width.toLong() * it.height.toLong() }
                val caps = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
                val supportsRaw = caps?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW) == true
                val supportsManualSensor = caps?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR) == true
                val flash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val aeModes = chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_MODES)
                    ?.toList().orEmpty()

                val eisModes = chars.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)
                val supportsEis = eisModes?.any {
                    it == CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON ||
                        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            it == CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_PREVIEW_STABILIZATION)
                } == true

                val oisModes = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
                val supportsOis = oisModes?.contains(
                    CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON
                ) == true

                val fpsRanges = chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
                    .orEmpty()
                val maxNormalFps = fpsRanges.maxOfOrNull { it.upper } ?: 30
                val hsRanges = runCatching { map?.highSpeedVideoFpsRanges.orEmpty() }.getOrDefault(emptyArray())
                val hsMax = hsRanges.maxOfOrNull { it.upper } ?: 0

                val isoRange = chars.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
                val expRange = chars.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
                val minFocusDist = chars.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f

                val spec = LensHardwareSpec(
                    cameraId = id,
                    facing = facingLabel,
                    hardwareLevel = hwLevel,
                    focalLengthMm = focal,
                    aperture = aperture,
                    sensorWidthMm = sensorW,
                    sensorHeightMm = sensorH,
                    angleOfViewDeg = aov,
                    maxJpegWidth = maxJpeg?.width ?: 0,
                    maxJpegHeight = maxJpeg?.height ?: 0,
                    supportsFlash = flash,
                    aeModes = aeModes,
                    supportsRaw = supportsRaw,
                    supportsEis = supportsEis,
                    supportsOis = supportsOis,
                    maxVideoFps = maxNormalFps,
                    supportedFpsRanges = fpsRanges.map { "${it.lower}-${it.upper}" }.distinct(),
                    highSpeedFpsMax = hsMax,
                    isoMin = isoRange?.lower ?: 100,
                    isoMax = isoRange?.upper ?: 3200,
                    exposureTimeMinNs = expRange?.lower ?: 250_000L,
                    exposureTimeMaxNs = expRange?.upper?.coerceAtMost(1_000_000_000L) ?: 250_000_000L,
                    minFocusDistance = minFocusDist,
                    supportsManualSensor = supportsManualSensor,
                )

                when (facingInt) {
                    CameraCharacteristics.LENS_FACING_BACK -> {
                        if (backMain == null) backMain = spec else extras.add(spec)
                    }
                    CameraCharacteristics.LENS_FACING_FRONT -> {
                        if (front == null) front = spec
                    }
                }
            }

            CameraDeviceSpecs(
                manufacturer = Build.MANUFACTURER.orEmpty(),
                model = Build.MODEL.orEmpty(),
                androidVersion = "Android ${Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT}",
                visibleCameraIds = ids,
                backMainLens = backMain,
                frontLens = front,
                extraBackLenses = extras,
            )
        } catch (_: Exception) {
            CameraDeviceSpecs()
        }
    }
}
