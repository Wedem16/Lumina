package com.example.camera

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class CameraViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = CameraPreferences(application)

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private val _liveThumbnail = MutableStateFlow<Bitmap?>(null)
    val liveThumbnail: StateFlow<Bitmap?> = _liveThumbnail.asStateFlow()

    private var timerJob: Job? = null
    private var recordingTickerJob: Job? = null
    private var timelapseJob: Job? = null
    private var toastJob: Job? = null
    private var focusHideJob: Job? = null

    init {
        val specs = CameraHardwareInspector.inspect(application)
        _uiState.update { it.copy(hardwareSpecs = specs) }

        viewModelScope.launch {
            val saved = prefs.prefsFlow.first()
            val ratio = runCatching { CameraAspectRatio.valueOf(saved.aspectRatioName) }
                .getOrDefault(CameraAspectRatio.RATIO_4_3)
            val vRes = runCatching { VideoResolution.valueOf(saved.videoResolutionName) }
                .getOrDefault(VideoResolution.UHD_4K)
            val pRes = runCatching { ProResolution.valueOf(saved.proResolutionName) }
                .getOrDefault(ProResolution.MAX_12MP)
            val vFps = runCatching { VideoFpsOption.valueOf(saved.videoFpsName) }
                .getOrDefault(VideoFpsOption.FPS_60)
            val vHdr = runCatching { VideoHdrMode.valueOf(saved.videoHdrName) }
                .getOrDefault(VideoHdrMode.SDR)
            val stab = runCatching { StabilizationMode.valueOf(saved.stabilizationName) }
                .getOrDefault(StabilizationMode.EIS_OIS)
            _uiState.update {
                it.copy(
                    selectedFilter = FilterPreset.fromId(saved.filterId),
                    filterIntensity = saved.filterIntensity.coerceIn(0f, 1f),
                    aspectRatio = ratio,
                    videoResolution = vRes,
                    proResolution = pRes,
                    videoFps = vFps,
                    videoHdrMode = vHdr,
                    rawPhotoEnabled = saved.rawPhotoEnabled,
                    rawVideoEnabled = saved.rawVideoEnabled,
                    stabilizationMode = stab,
                    gridEnabled = saved.gridEnabled,
                    levelEnabled = saved.levelEnabled,
                    mirrorFrontCamera = saved.mirrorFrontCamera,
                    micEnabled = saved.micEnabled,
                    lastPhotoUri = saved.lastPhotoUri,
                )
            }
        }
    }

    fun updateLiveThumbnail(bitmap: Bitmap) {
        _liveThumbnail.value = bitmap
    }

    fun selectMode(mode: CameraMode) {
        if (_uiState.value.isRecording) {
            showToast("Stop recording before switching mode", isError = false)
            return
        }
        if (_uiState.value.isTimelapseRunning) {
            stopTimelapse()
        }
        _uiState.update { state ->
            state.copy(
                mode = mode,
                showProPanel = mode == CameraMode.PRO,
                showFilterStrip = if (mode == CameraMode.VIDEO || mode == CameraMode.SLOMO || mode == CameraMode.TIMELAPSE) false else state.showFilterStrip,
                showControlsDrawer = false,
            )
        }
    }

    fun cycleMode(direction: Int) {
        val modes = CameraMode.entries
        val currentIdx = modes.indexOf(_uiState.value.mode)
        val nextIdx = (currentIdx + direction).coerceIn(0, modes.lastIndex)
        if (nextIdx != currentIdx) {
            selectMode(modes[nextIdx])
        }
    }

    fun toggleCamera() {
        if (_uiState.value.isRecording) {
            showToast("Stop recording to switch camera", isError = false)
            return
        }
        _uiState.update {
            it.copy(
                isFrontCamera = !it.isFrontCamera,
                zoomRatio = 1.0f,
                exposureIndex = 0,
                aeAfLocked = false,
                flashOption = if (!it.isFrontCamera) FlashOption.OFF else it.flashOption,
            )
        }
    }

    fun selectFilter(preset: FilterPreset) {
        val intensity = _uiState.value.filterIntensity
        _uiState.update { it.copy(selectedFilter = preset) }
        viewModelScope.launch { prefs.saveFilter(preset, intensity) }
    }

    fun updateFilterIntensity(intensity: Float) {
        val clamped = intensity.coerceIn(0f, 1f)
        val preset = _uiState.value.selectedFilter
        _uiState.update { it.copy(filterIntensity = clamped) }
        viewModelScope.launch { prefs.saveFilter(preset, clamped) }
    }

    fun toggleFilterStrip() {
        _uiState.update {
            it.copy(
                showFilterStrip = !it.showFilterStrip,
                showControlsDrawer = false,
                showProPanel = false,
            )
        }
    }

    fun toggleControlsDrawer() {
        _uiState.update {
            it.copy(
                showControlsDrawer = !it.showControlsDrawer,
                showFilterStrip = false,
            )
        }
    }

    fun toggleProPanel() {
        _uiState.update {
            it.copy(
                showProPanel = !it.showProPanel,
                showFilterStrip = false,
                showControlsDrawer = false,
            )
        }
    }

    fun closeOverlays() {
        _uiState.update {
            it.copy(
                showControlsDrawer = false,
                showFilterStrip = false,
                showProPanel = false,
            )
        }
    }

    fun cycleFlash() {
        _uiState.update { state ->
            val supportsFlash = !state.isFrontCamera && (state.activeLensSpec?.supportsFlash ?: true)
            if (!supportsFlash) {
                showToast("Flash not available on front camera", isError = false)
                state
            } else {
                state.copy(flashOption = state.flashOption.next())
            }
        }
    }

    fun cycleAspectRatio() {
        val next = _uiState.value.aspectRatio.next()
        _uiState.update {
            it.copy(
                aspectRatio = next,
                mode = if (next == CameraAspectRatio.RATIO_1_1) CameraMode.SQUARE
                else if (it.mode == CameraMode.SQUARE) CameraMode.PHOTO else it.mode,
            )
        }
        viewModelScope.launch { prefs.saveAspectRatio(next) }
    }

    fun cycleVideoResolution() {
        if (_uiState.value.isRecording) return
        val next = _uiState.value.videoResolution.next()
        _uiState.update { it.copy(videoResolution = next) }
        viewModelScope.launch { prefs.saveVideoResolution(next) }
        showToast("Video ${next.label} (${next.pixelLabel})", isError = false)
    }

    fun cycleProResolution() {
        val next = _uiState.value.proResolution.next()
        _uiState.update { it.copy(proResolution = next) }
        viewModelScope.launch { prefs.saveProResolution(next) }
        showToast("Pro Photo ${next.label}", isError = false)
    }

    fun cycleVideoFps() {
        if (_uiState.value.isRecording) return
        val next = _uiState.value.videoFps.next()
        _uiState.update { it.copy(videoFps = next) }
        viewModelScope.launch { prefs.saveVideoFps(next) }
        val maxFps = _uiState.value.activeLensSpec?.let { maxOf(it.maxVideoFps, it.highSpeedFpsMax) } ?: 60
        if (next.fps > maxFps) {
            showToast("${next.label} fps requested (sensor max ~${maxFps} fps)", isError = false)
        } else {
            showToast("Video ${next.label} fps", isError = false)
        }
    }

    fun setActiveHardwareFps(fps: Int) {
        _uiState.update { it.copy(activeHardwareFps = fps) }
    }

    fun toggleVideoHdr() {
        if (_uiState.value.isRecording || _uiState.value.mode != CameraMode.VIDEO) return
        val next = _uiState.value.videoHdrMode.next()
        _uiState.update { it.copy(videoHdrMode = next) }
        viewModelScope.launch { prefs.saveVideoHdr(next) }
        if (next == VideoHdrMode.DOLBY_VISION) {
            showToast("Dolby Vision HDR requested", isError = false)
        } else {
            showToast("Video SDR", isError = false)
        }
    }

    fun setActiveDynamicRangeLabel(label: String) {
        _uiState.update { it.copy(activeDynamicRangeLabel = label) }
    }

    fun toggleRawPhoto() {
        val next = !_uiState.value.rawPhotoEnabled
        val supportsRaw = _uiState.value.activeLensSpec?.supportsRaw ?: false
        _uiState.update { it.copy(rawPhotoEnabled = next) }
        viewModelScope.launch { prefs.saveRawPhoto(next) }
        if (next && !supportsRaw) {
            showToast("RAW (DNG) not exposed — will save max JPEG", isError = false)
        } else {
            showToast(if (next) "RAW DNG Photo ON" else "RAW Photo OFF", isError = false)
        }
    }

    fun toggleRawVideo() {
        if (_uiState.value.isRecording) return
        val next = !_uiState.value.rawVideoEnabled
        _uiState.update {
            it.copy(
                rawVideoEnabled = next,
                stabilizationMode = if (next) StabilizationMode.BYPASS else it.stabilizationMode,
            )
        }
        viewModelScope.launch { prefs.saveRawVideo(next) }
        showToast(
            if (next) "RAW Video: Flat High-Bitrate (Bypass)" else "RAW Video OFF",
            isError = false,
        )
    }

    fun onRawPhotoSaved(photo: CapturedPhoto) {
        viewModelScope.launch {
            prefs.saveLastPhotoUri(photo.uri)
            _uiState.update {
                it.copy(
                    isCapturing = false,
                    isSaving = false,
                    lastPhotoUri = photo.uri,
                    sessionPhotos = listOf(photo) + it.sessionPhotos,
                )
            }
            showToast("Saved RAW DNG (${photo.width}×${photo.height})", isError = false)
        }
    }

    fun selectZoomStop(target: Float) {
        val minZ = _uiState.value.minZoomRatio
        val maxZ = _uiState.value.maxZoomRatio
        if (target < minZ - 0.05f) {
            setZoomRatio(minZ)
            showToast(String.format("%.1f× wide locked to %.1f× by device", target, minZ), isError = false)
        } else {
            setZoomRatio(target.coerceIn(minZ, maxZ))
        }
    }

    fun cycleStabilization() {
        val next = _uiState.value.stabilizationMode.next()
        _uiState.update { it.copy(stabilizationMode = next) }
        viewModelScope.launch { prefs.saveStabilization(next) }
        showToast("Stabilization: ${next.fullName}", isError = false)
    }

    fun cycleTimer() {
        _uiState.update { it.copy(timerOption = it.timerOption.next()) }
    }

    fun cycleTimelapseInterval() {
        if (_uiState.value.isTimelapseRunning) return
        val next = _uiState.value.timelapseInterval.next()
        _uiState.update { it.copy(timelapseInterval = next) }
        showToast("Interval: ${next.label}", isError = false)
    }

    fun toggleGrid() {
        val next = !_uiState.value.gridEnabled
        _uiState.update { it.copy(gridEnabled = next) }
        viewModelScope.launch { prefs.saveGridEnabled(next) }
    }

    fun toggleLevel() {
        val next = !_uiState.value.levelEnabled
        _uiState.update { it.copy(levelEnabled = next) }
        viewModelScope.launch { prefs.saveLevelEnabled(next) }
    }

    fun toggleMirrorFront() {
        val next = !_uiState.value.mirrorFrontCamera
        _uiState.update { it.copy(mirrorFrontCamera = next) }
        viewModelScope.launch { prefs.saveMirrorFront(next) }
    }

    fun toggleMic() {
        val next = !_uiState.value.micEnabled
        _uiState.update { it.copy(micEnabled = next) }
        viewModelScope.launch { prefs.saveMicEnabled(next) }
        showToast(if (next) "Microphone on" else "Microphone muted", isError = false)
    }

    fun toggleAeAfLock(locked: Boolean = !_uiState.value.aeAfLocked) {
        _uiState.update {
            it.copy(
                aeAfLocked = locked,
                focusIndicator = it.focusIndicator.copy(locked = locked),
            )
        }
        showToast(if (locked) "AE/AF Locked" else "AE/AF Unlocked", isError = false)
    }

    fun setProIso(iso: Int?) {
        _uiState.update { it.copy(proIso = iso) }
    }

    fun setProShutterNs(ns: Long?) {
        _uiState.update { it.copy(proShutterNs = ns) }
    }

    fun setProWhiteBalance(wb: WhiteBalanceMode) {
        _uiState.update { it.copy(proWhiteBalance = wb) }
    }

    fun setProFocusDistance(dist: Float?) {
        _uiState.update { it.copy(proFocusDistance = dist) }
    }

    fun resetProControls() {
        _uiState.update {
            it.copy(
                proIso = null,
                proShutterNs = null,
                proWhiteBalance = WhiteBalanceMode.AUTO,
                proFocusDistance = null,
                exposureIndex = 0,
            )
        }
        showToast("Pro controls reset to Auto", isError = false)
    }

    fun setZoomRange(minZoom: Float, maxZoom: Float) {
        _uiState.update {
            it.copy(
                minZoomRatio = minZoom.coerceAtLeast(0.5f),
                maxZoomRatio = maxZoom.coerceAtLeast(1.0f),
                zoomRatio = it.zoomRatio.coerceIn(minZoom, maxZoom),
            )
        }
    }

    fun setZoomRatio(zoom: Float) {
        _uiState.update {
            it.copy(zoomRatio = zoom.coerceIn(it.minZoomRatio, it.maxZoomRatio))
        }
    }

    fun setExposureRange(min: Int, max: Int, step: Float) {
        _uiState.update {
            it.copy(
                exposureMin = min,
                exposureMax = max,
                exposureStep = if (step > 0f) step else 1f / 3f,
                exposureIndex = it.exposureIndex.coerceIn(min, max),
            )
        }
    }

    fun setExposureIndex(index: Int) {
        _uiState.update {
            it.copy(exposureIndex = index.coerceIn(it.exposureMin, it.exposureMax))
        }
    }

    fun showFocusIndicator(x: Float, y: Float, locked: Boolean = false) {
        val now = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                aeAfLocked = locked,
                focusIndicator = FocusIndicatorState(
                    x = x,
                    y = y,
                    visible = true,
                    locked = locked,
                    timestampMs = now,
                ),
            )
        }
        focusHideJob?.cancel()
        if (!locked) {
            focusHideJob = viewModelScope.launch {
                delay(2800L)
                _uiState.update {
                    if (it.focusIndicator.timestampMs == now && !it.aeAfLocked) {
                        it.copy(focusIndicator = it.focusIndicator.copy(visible = false))
                    } else it
                }
            }
        }
    }

    fun updateDeviceRotation(degrees: Int) {
        _uiState.update { it.copy(deviceRotationDegrees = degrees) }
    }

    fun requestCaptureWithTimer(onTriggerShutter: () -> Unit) {
        val state = _uiState.value
        if (state.isCapturing || state.isSaving) return

        if (state.countdownRemaining > 0) {
            timerJob?.cancel()
            _uiState.update { it.copy(countdownRemaining = 0) }
            return
        }

        val seconds = state.timerOption.seconds
        if (seconds <= 0) {
            onTriggerShutter()
            return
        }

        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            for (remaining in seconds downTo 1) {
                _uiState.update { it.copy(countdownRemaining = remaining) }
                delay(1000L)
            }
            _uiState.update { it.copy(countdownRemaining = 0) }
            onTriggerShutter()
        }
    }

    fun toggleTimelapse(onTriggerFrame: () -> Unit) {
        if (_uiState.value.isTimelapseRunning) {
            stopTimelapse()
            return
        }
        _uiState.update { it.copy(isTimelapseRunning = true, timelapseCount = 0) }
        timelapseJob?.cancel()
        timelapseJob = viewModelScope.launch {
            while (isActive && _uiState.value.isTimelapseRunning) {
                if (!_uiState.value.isCapturing && !_uiState.value.isSaving) {
                    beginShutterCapture()
                    onTriggerFrame()
                    _uiState.update { it.copy(timelapseCount = it.timelapseCount + 1) }
                }
                delay(_uiState.value.timelapseInterval.millis)
            }
        }
    }

    private fun stopTimelapse() {
        timelapseJob?.cancel()
        val count = _uiState.value.timelapseCount
        _uiState.update { it.copy(isTimelapseRunning = false) }
        if (count > 0) {
            showToast("Time-Lapse saved $count frames", isError = false)
        }
    }

    fun onRecordingStarted() {
        _uiState.update {
            it.copy(
                isRecording = true,
                isRecordingPaused = false,
                recordingDurationMs = 0L,
            )
        }
        startRecordingTicker()
    }

    fun onRecordingPaused(paused: Boolean) {
        _uiState.update { it.copy(isRecordingPaused = paused) }
    }

    fun onRecordingFinalized(uri: Uri?, durationMs: Long, errorMessage: String?) {
        recordingTickerJob?.cancel()
        val state = _uiState.value
        _uiState.update {
            it.copy(
                isRecording = false,
                isRecordingPaused = false,
                recordingDurationMs = 0L,
            )
        }
        if (errorMessage != null) {
            showToast(errorMessage, isError = true)
            return
        }
        if (uri != null) {
            val resLabel = state.videoResolution.label
            val fps = state.activeHardwareFps
            val videoItem = CapturedPhoto(
                uri = uri,
                displayName = "LUMINA_${resLabel}_${fps}fps.mp4",
                timestampMs = System.currentTimeMillis(),
                filterName = buildString {
                    if (state.rawVideoEnabled) append("RAW ")
                    else if (state.mode == CameraMode.VIDEO && state.activeDynamicRangeLabel != "SDR") {
                        append("${state.activeDynamicRangeLabel} ")
                    }
                    append("$resLabel · ${fps}fps")
                },
                width = if (state.videoResolution == VideoResolution.UHD_4K) 3840
                else if (state.videoResolution == VideoResolution.FHD_1080P) 1920 else 1280,
                height = if (state.videoResolution == VideoResolution.UHD_4K) 2160
                else if (state.videoResolution == VideoResolution.FHD_1080P) 1080 else 720,
                sizeBytes = 0L,
                lensSummary = "${if (state.isFrontCamera) "Front" else "Main"} · ${state.stabilizationMode.label} · ${state.activeDynamicRangeLabel} · ${fps}fps",
                isVideo = true,
                durationMs = durationMs,
                fps = fps,
            )
            viewModelScope.launch { prefs.saveLastPhotoUri(uri) }
            _uiState.update {
                it.copy(
                    lastPhotoUri = uri,
                    sessionPhotos = listOf(videoItem) + it.sessionPhotos,
                )
            }
            showToast("Video saved ($resLabel · ${fps}fps)", isError = false)
        }
    }

    private fun startRecordingTicker() {
        recordingTickerJob?.cancel()
        recordingTickerJob = viewModelScope.launch {
            while (isActive && _uiState.value.isRecording) {
                delay(250L)
                if (!_uiState.value.isRecordingPaused) {
                    _uiState.update { it.copy(recordingDurationMs = it.recordingDurationMs + 250L) }
                }
            }
        }
    }

    fun beginShutterCapture() {
        _uiState.update { it.copy(isCapturing = true, shutterFlashVisible = true) }
        viewModelScope.launch {
            delay(110L)
            _uiState.update { it.copy(shutterFlashVisible = false) }
        }
    }

    fun onJpegCaptured(jpegBytes: ByteArray) {
        val state = _uiState.value
        _uiState.update { it.copy(isCapturing = false, isSaving = true) }

        val lensSummary = buildString {
            append(if (state.isFrontCamera) "Front" else "Main")
            state.activeLensSpec?.let { spec ->
                append(" · ")
                append(spec.badgeLabel)
            }
            if (state.mode == CameraMode.PRO) {
                append(" · ")
                append(state.proResolution.label)
            }
        }

        viewModelScope.launch {
            val result = GallerySaver.processAndSaveJpeg(
                context = getApplication(),
                jpegBytes = jpegBytes,
                preset = state.selectedFilter,
                intensity = state.filterIntensity,
                aspectRatio = state.effectiveAspectRatio,
                isPortraitMode = state.mode == CameraMode.PORTRAIT,
                isFrontCamera = state.isFrontCamera,
                mirrorFrontCamera = state.mirrorFrontCamera,
                lensSummary = lensSummary,
            )
            result.onSuccess { photo ->
                prefs.saveLastPhotoUri(photo.uri)
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        lastPhotoUri = photo.uri,
                        sessionPhotos = listOf(photo) + it.sessionPhotos,
                    )
                }
                if (!state.isTimelapseRunning) {
                    val filterTag = if (photo.filterName == FilterPreset.ORIGINAL.displayName) {
                        "Saved to Gallery"
                    } else {
                        "Saved (${photo.filterName})"
                    }
                    showToast(filterTag, isError = false)
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isSaving = false) }
                showToast(err.message ?: "Could not save photo", isError = true)
            }
        }
    }

    fun onCaptureFailed(message: String) {
        _uiState.update { it.copy(isCapturing = false, isSaving = false) }
        showToast(message, isError = true)
    }

    fun refilterAndSave(photo: CapturedPhoto, preset: FilterPreset, intensity: Float) {
        if (photo.isVideo || photo.isRaw) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val result = GallerySaver.refilterAndSaveCopy(
                context = getApplication(),
                sourceUri = photo.uri,
                preset = preset,
                intensity = intensity,
                lensSummary = photo.lensSummary,
            )
            result.onSuccess { newPhoto ->
                prefs.saveLastPhotoUri(newPhoto.uri)
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        lastPhotoUri = newPhoto.uri,
                        sessionPhotos = listOf(newPhoto) + it.sessionPhotos,
                    )
                }
                showToast("Saved ${preset.displayName} copy", isError = false)
            }.onFailure { err ->
                _uiState.update { it.copy(isSaving = false) }
                showToast(err.message ?: "Could not save copy", isError = true)
            }
        }
    }

    fun deletePhoto(photo: CapturedPhoto) {
        viewModelScope.launch {
            val ok = GallerySaver.deletePhoto(getApplication(), photo.uri)
            if (ok) {
                val updated = _uiState.value.sessionPhotos.filterNot { it.uri == photo.uri }
                val newLast: Uri? = updated.firstOrNull()?.uri
                prefs.saveLastPhotoUri(newLast)
                _uiState.update {
                    it.copy(
                        sessionPhotos = updated,
                        lastPhotoUri = newLast,
                        showReviewSheet = if (updated.isEmpty()) false else it.showReviewSheet,
                    )
                }
                showToast("Deleted", isError = false)
            } else {
                showToast("Could not delete item", isError = true)
            }
        }
    }

    fun openReviewSheet() {
        if (_uiState.value.lastPhotoUri != null || _uiState.value.sessionPhotos.isNotEmpty()) {
            _uiState.update { it.copy(showReviewSheet = true) }
        }
    }

    fun closeReviewSheet() {
        _uiState.update { it.copy(showReviewSheet = false) }
    }

    fun openHardwareSheet() {
        _uiState.update { it.copy(showHardwareSheet = true, showControlsDrawer = false) }
    }

    fun closeHardwareSheet() {
        _uiState.update { it.copy(showHardwareSheet = false) }
    }

    fun setErrorBanner(message: String?) {
        _uiState.update { it.copy(errorBanner = message) }
    }

    fun showToast(message: String, isError: Boolean) {
        _uiState.update { it.copy(toastMessage = message, toastIsError = isError) }
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            delay(2100L)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        recordingTickerJob?.cancel()
        timelapseJob?.cancel()
        toastJob?.cancel()
        focusHideJob?.cancel()
        super.onCleared()
    }
}
