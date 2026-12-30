package com.example.camera

import android.hardware.camera2.CameraMetadata
import android.net.Uri
import android.util.Size
import androidx.camera.core.DynamicRange
import androidx.camera.core.ImageCapture
import androidx.camera.video.Quality

enum class VideoHdrMode(val label: String, val fullName: String) {
    SDR("SDR", "Standard Dynamic Range"),
    DOLBY_VISION("DV", "Dolby Vision HDR");

    fun next(): VideoHdrMode = when (this) {
        SDR -> DOLBY_VISION
        DOLBY_VISION -> SDR
    }
}

enum class CameraMode(val label: String) {
    TIMELAPSE("TIME-LAPSE"),
    SLOMO("SLO-MO"),
    VIDEO("VIDEO"),
    PHOTO("PHOTO"),
    PORTRAIT("PORTRAIT"),
    SQUARE("SQUARE"),
    PRO("PRO");

    val isVideoLike: Boolean
        get() = this == VIDEO || this == SLOMO
}

enum class VideoResolution(val label: String, val quality: Quality, val pixelLabel: String) {
    HD_720P("720p", Quality.HD, "1280×720"),
    FHD_1080P("1080p", Quality.FHD, "1920×1080"),
    UHD_4K("4K", Quality.UHD, "3840×2160");

    fun next(): VideoResolution = when (this) {
        HD_720P -> FHD_1080P
        FHD_1080P -> UHD_4K
        UHD_4K -> HD_720P
    }
}

enum class ProResolution(val label: String, val targetSize: Size?) {
    MAX_12MP("12MP", null),
    UHD_4K("4K", Size(3840, 2160)),
    QHD_2K("2K", Size(2560, 1440)),
    FHD_1080P("1080p", Size(1920, 1080));

    fun next(): ProResolution = when (this) {
        MAX_12MP -> UHD_4K
        UHD_4K -> QHD_2K
        QHD_2K -> FHD_1080P
        FHD_1080P -> MAX_12MP
    }
}

enum class VideoFpsOption(val fps: Int, val label: String) {
    FPS_30(30, "30"),
    FPS_60(60, "60"),
    FPS_120(120, "120");

    fun next(): VideoFpsOption = when (this) {
        FPS_30 -> FPS_60
        FPS_60 -> FPS_120
        FPS_120 -> FPS_30
    }
}

enum class StabilizationMode(val label: String, val fullName: String) {
    EIS_OIS("DUAL", "EIS + OIS"),
    OIS("OIS", "Optical (OIS)"),
    EIS("EIS", "Electronic (EIS)"),
    BYPASS("BYPASS", "Stabilization Off");

    fun next(): StabilizationMode = when (this) {
        EIS_OIS -> OIS
        OIS -> EIS
        EIS -> BYPASS
        BYPASS -> EIS_OIS
    }
}

enum class WhiteBalanceMode(val label: String, val camera2Mode: Int) {
    AUTO("AWB", CameraMetadata.CONTROL_AWB_MODE_AUTO),
    DAYLIGHT("SUN", CameraMetadata.CONTROL_AWB_MODE_DAYLIGHT),
    CLOUDY("CLD", CameraMetadata.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT),
    INCANDESCENT("TNG", CameraMetadata.CONTROL_AWB_MODE_INCANDESCENT),
    FLUORESCENT("FLR", CameraMetadata.CONTROL_AWB_MODE_FLUORESCENT),
    SHADE("SHD", CameraMetadata.CONTROL_AWB_MODE_SHADE),
}

enum class TimelapseInterval(val millis: Long, val label: String) {
    HALF_SEC(500L, "0.5s"),
    ONE_SEC(1000L, "1s"),
    TWO_SEC(2000L, "2s"),
    FIVE_SEC(5000L, "5s");

    fun next(): TimelapseInterval = when (this) {
        HALF_SEC -> ONE_SEC
        ONE_SEC -> TWO_SEC
        TWO_SEC -> FIVE_SEC
        FIVE_SEC -> HALF_SEC
    }
}

enum class CameraAspectRatio(val label: String, val ratioWidth: Int, val ratioHeight: Int) {
    RATIO_4_3("4:3", 4, 3),
    RATIO_16_9("16:9", 16, 9),
    RATIO_1_1("1:1", 1, 1);

    fun landscapeRatio(): Float = ratioWidth.toFloat() / ratioHeight.toFloat()
    fun portraitRatio(): Float = ratioHeight.toFloat() / ratioWidth.toFloat()

    fun next(): CameraAspectRatio = when (this) {
        RATIO_4_3 -> RATIO_16_9
        RATIO_16_9 -> RATIO_1_1
        RATIO_1_1 -> RATIO_4_3
    }
}

enum class FlashOption(val label: String) {
    OFF("Off"),
    AUTO("Auto"),
    ON("On"),
    TORCH("Torch");

    fun next(): FlashOption = when (this) {
        OFF -> AUTO
        AUTO -> ON
        ON -> TORCH
        TORCH -> OFF
    }

    fun toImageCaptureFlashMode(): Int = when (this) {
        OFF -> ImageCapture.FLASH_MODE_OFF
        AUTO -> ImageCapture.FLASH_MODE_AUTO
        ON -> ImageCapture.FLASH_MODE_ON
        TORCH -> ImageCapture.FLASH_MODE_OFF
    }
}

enum class TimerOption(val seconds: Int, val label: String) {
    OFF(0, "Off"),
    SEC_3(3, "3s"),
    SEC_10(10, "10s");

    fun next(): TimerOption = when (this) {
        OFF -> SEC_3
        SEC_3 -> SEC_10
        SEC_10 -> OFF
    }
}

data class CapturedPhoto(
    val uri: Uri,
    val displayName: String,
    val timestampMs: Long,
    val filterName: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val lensSummary: String,
    val isVideo: Boolean = false,
    val isRaw: Boolean = false,
    val durationMs: Long = 0L,
    val fps: Int = 0,
)

data class FocusIndicatorState(
    val x: Float,
    val y: Float,
    val visible: Boolean = false,
    val locked: Boolean = false,
    val timestampMs: Long = 0L,
)

data class CameraUiState(
    val mode: CameraMode = CameraMode.PHOTO,
    val isFrontCamera: Boolean = false,
    val selectedFilter: FilterPreset = FilterPreset.ORIGINAL,
    val filterIntensity: Float = 0.85f,
    val showFilterStrip: Boolean = false,
    val showControlsDrawer: Boolean = false,
    val showProPanel: Boolean = false,
    val showHardwareSheet: Boolean = false,
    val showReviewSheet: Boolean = false,
    val aspectRatio: CameraAspectRatio = CameraAspectRatio.RATIO_4_3,
    val videoResolution: VideoResolution = VideoResolution.UHD_4K,
    val proResolution: ProResolution = ProResolution.MAX_12MP,
    val videoFps: VideoFpsOption = VideoFpsOption.FPS_60,
    val activeHardwareFps: Int = 60,
    val videoHdrMode: VideoHdrMode = VideoHdrMode.SDR,
    val activeDynamicRangeLabel: String = "SDR",
    val rawPhotoEnabled: Boolean = false,
    val rawVideoEnabled: Boolean = false,
    val stabilizationMode: StabilizationMode = StabilizationMode.EIS_OIS,
    val flashOption: FlashOption = FlashOption.OFF,
    val timerOption: TimerOption = TimerOption.OFF,
    val timelapseInterval: TimelapseInterval = TimelapseInterval.ONE_SEC,
    val gridEnabled: Boolean = true,
    val levelEnabled: Boolean = true,
    val mirrorFrontCamera: Boolean = true,
    val micEnabled: Boolean = true,
    val aeAfLocked: Boolean = false,
    val zoomRatio: Float = 1.0f,
    val minZoomRatio: Float = 1.0f,
    val maxZoomRatio: Float = 8.0f,
    val exposureIndex: Int = 0,
    val exposureMin: Int = -6,
    val exposureMax: Int = 6,
    val exposureStep: Float = 1f / 3f,
    // Manual Pro controls (null = Auto)
    val proIso: Int? = null,
    val proShutterNs: Long? = null,
    val proWhiteBalance: WhiteBalanceMode = WhiteBalanceMode.AUTO,
    val proFocusDistance: Float? = null,
    // Capture / Recording status
    val isCapturing: Boolean = false,
    val isSaving: Boolean = false,
    val isRecording: Boolean = false,
    val isRecordingPaused: Boolean = false,
    val recordingDurationMs: Long = 0L,
    val isTimelapseRunning: Boolean = false,
    val timelapseCount: Int = 0,
    val shutterFlashVisible: Boolean = false,
    val countdownRemaining: Int = 0,
    val focusIndicator: FocusIndicatorState = FocusIndicatorState(0f, 0f, false),
    val sessionPhotos: List<CapturedPhoto> = emptyList(),
    val lastPhotoUri: Uri? = null,
    val deviceRotationDegrees: Int = 0,
    val hardwareSpecs: CameraDeviceSpecs = CameraDeviceSpecs(),
    val toastMessage: String? = null,
    val toastIsError: Boolean = false,
    val errorBanner: String? = null,
) {
    val effectiveAspectRatio: CameraAspectRatio
        get() = when (mode) {
            CameraMode.SQUARE -> CameraAspectRatio.RATIO_1_1
            CameraMode.VIDEO, CameraMode.SLOMO -> CameraAspectRatio.RATIO_16_9
            else -> aspectRatio
        }

    // Resolution option appears strictly in Video mode and Pro mode per user requirement
    val showResolutionControl: Boolean
        get() = mode == CameraMode.VIDEO || mode == CameraMode.PRO

    // Dolby Vision HDR appears strictly in Video mode per user requirement
    val showDolbyVisionControl: Boolean
        get() = mode == CameraMode.VIDEO

    val effectiveFpsTarget: Int
        get() = if (mode == CameraMode.SLOMO) 120 else videoFps.fps

    val activeLensSpec: LensHardwareSpec?
        get() = if (isFrontCamera) hardwareSpecs.frontLens else hardwareSpecs.backMainLens
}
