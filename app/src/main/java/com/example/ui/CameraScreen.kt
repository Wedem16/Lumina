package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.view.OrientationEventListener
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.camera.CameraMode
import com.example.camera.CameraViewModel
import com.example.camera.FilterPreset
import com.example.ui.components.CameraBottomDeck
import com.example.ui.components.CameraControllerHandle
import com.example.ui.components.CameraPermissionPrompt
import com.example.ui.components.CameraTopBar
import com.example.ui.components.CameraViewfinder
import com.example.ui.components.HardwareSpecsSheet
import com.example.ui.components.LiveFilterStrip
import com.example.ui.components.PhotoReviewSheet
import com.example.ui.components.ProControlsPanel
import com.example.ui.components.ProTelemetryBar
import com.example.ui.components.QuickControlsDrawer
import com.example.ui.components.ZoomSelectorPill
import com.example.ui.theme.CameraGold
import com.example.ui.theme.DangerRed
import com.example.ui.theme.GlassDark
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

@Composable
fun CameraScreen(
    volumeShutterEvents: Flow<Unit> = emptyFlow(),
    viewModel: CameraViewModel = viewModel(),
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val liveThumbnail by viewModel.liveThumbnail.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDeniedOnce by remember { mutableStateOf(false) }

    val controller = remember { CameraControllerHandle() }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) permissionDeniedOnce = true
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasAudioPermission = granted
        // Immediately start recording even if user denies mic (records silent video)
        controller.toggleRecording(withAudio = granted)
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val triggerShutterAction: () -> Unit = {
        when (state.mode) {
            CameraMode.VIDEO, CameraMode.SLOMO -> {
                if (state.isRecording) {
                    controller.toggleRecording(withAudio = hasAudioPermission)
                } else if (state.micEnabled && !hasAudioPermission) {
                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                } else {
                    controller.toggleRecording(withAudio = hasAudioPermission)
                }
            }
            CameraMode.TIMELAPSE -> {
                viewModel.toggleTimelapse { controller.capture() }
            }
            else -> {
                viewModel.requestCaptureWithTimer {
                    viewModel.beginShutterCapture()
                    controller.capture()
                }
            }
        }
    }

    // Wire hardware volume buttons as shutter/record triggers (classic iPhone Camera feature)
    LaunchedEffect(volumeShutterEvents, hasCameraPermission) {
        if (hasCameraPermission) {
            volumeShutterEvents.collect {
                triggerShutterAction()
            }
        }
    }

    DisposableEffect(context) {
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation != ORIENTATION_UNKNOWN) {
                    val snapped = ((orientation + 45) / 90 * 90) % 360
                    viewModel.updateDeviceRotation(snapped)
                }
            }
        }
        listener.enable()
        onDispose { listener.disable() }
    }

    if (!hasCameraPermission) {
        CameraPermissionPrompt(
            showSettingsButton = permissionDeniedOnce,
            onRequestPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
            onOpenSettings = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
                runCatching { context.startActivity(intent) }
            },
        )
        return
    }

    BackHandler(enabled = state.showControlsDrawer || state.showFilterStrip || state.showProPanel) {
        viewModel.closeOverlays()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CameraTopBar(
                state = state,
                onCycleFlash = viewModel::cycleFlash,
                onCycleAspectRatio = viewModel::cycleAspectRatio,
                onCycleVideoResolution = viewModel::cycleVideoResolution,
                onCycleProResolution = viewModel::cycleProResolution,
                onCycleVideoFps = viewModel::cycleVideoFps,
                onToggleVideoHdr = viewModel::toggleVideoHdr,
                onToggleRawPhoto = viewModel::toggleRawPhoto,
                onToggleRawVideo = viewModel::toggleRawVideo,
                onCycleStabilization = viewModel::cycleStabilization,
                onCycleTimelapseInterval = viewModel::cycleTimelapseInterval,
                onToggleDrawer = viewModel::toggleControlsDrawer,
                onToggleFilters = viewModel::toggleFilterStrip,
                onToggleProPanel = viewModel::toggleProPanel,
                onOpenHardwareSpecs = viewModel::openHardwareSheet,
            )

            QuickControlsDrawer(
                state = state,
                onToggleGrid = viewModel::toggleGrid,
                onToggleLevel = viewModel::toggleLevel,
                onCycleTimer = viewModel::cycleTimer,
                onToggleMirror = viewModel::toggleMirrorFront,
                onCycleStabilization = viewModel::cycleStabilization,
                onExposureChange = viewModel::setExposureIndex,
                onOpenHardwareSpecs = viewModel::openHardwareSheet,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                CameraViewfinder(
                    state = state,
                    controller = controller,
                    onLiveThumbnail = viewModel::updateLiveThumbnail,
                    onZoomRangeReady = viewModel::setZoomRange,
                    onZoomChanged = viewModel::setZoomRatio,
                    onExposureRangeReady = viewModel::setExposureRange,
                    onExposureChanged = viewModel::setExposureIndex,
                    onActiveHardwareFps = viewModel::setActiveHardwareFps,
                    onActiveDynamicRangeLabel = viewModel::setActiveDynamicRangeLabel,
                    onRawPhotoSaved = viewModel::onRawPhotoSaved,
                    onFocusTap = viewModel::showFocusIndicator,
                    onSwipeMode = viewModel::cycleMode,
                    onJpegCaptured = viewModel::onJpegCaptured,
                    onCaptureFailed = viewModel::onCaptureFailed,
                    onRecordingStarted = viewModel::onRecordingStarted,
                    onRecordingPaused = viewModel::onRecordingPaused,
                    onRecordingFinalized = viewModel::onRecordingFinalized,
                    onCameraError = viewModel::setErrorBanner,
                    modifier = Modifier.fillMaxSize(),
                )

                // Unified telemetry / AE-AF LOCK banner
                if (
                    state.aeAfLocked ||
                    state.mode == CameraMode.PRO ||
                    state.mode == CameraMode.PORTRAIT ||
                    state.mode.isVideoLike ||
                    (state.mode == CameraMode.PHOTO && state.rawPhotoEnabled) ||
                    state.selectedFilter != FilterPreset.ORIGINAL
                ) {
                    if (!state.isRecording) {
                        ProTelemetryBar(
                            state = state,
                            onUnlockAeAf = { viewModel.toggleAeAfLock(false) },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp),
                        )
                    }
                }

                state.errorBanner?.let { msg ->
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(GlassDark)
                            .border(0.75.dp, DangerRed.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Text(text = msg, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                }

                ZoomSelectorPill(
                    zoomRatio = state.zoomRatio,
                    minZoomRatio = state.minZoomRatio,
                    maxZoomRatio = state.maxZoomRatio,
                    onSelectZoom = viewModel::selectZoomStop,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp),
                )
            }

            // Live Pro Manual Controls Panel (PRO mode only)
            ProControlsPanel(
                state = state,
                onIsoChange = viewModel::setProIso,
                onShutterChange = viewModel::setProShutterNs,
                onWhiteBalanceChange = viewModel::setProWhiteBalance,
                onFocusChange = viewModel::setProFocusDistance,
                onCycleStabilization = viewModel::cycleStabilization,
                onOpenHardwareSpecs = viewModel::openHardwareSheet,
                onReset = viewModel::resetProControls,
            )

            // Live Filter Carousel + Intensity Slider
            LiveFilterStrip(
                selectedFilter = state.selectedFilter,
                intensity = state.filterIntensity,
                liveThumbnail = liveThumbnail,
                isPortraitMode = state.mode == CameraMode.PORTRAIT,
                visible = state.showFilterStrip,
                onSelectFilter = viewModel::selectFilter,
                onIntensityChange = viewModel::updateFilterIntensity,
            )

            // Bottom Mode Selector + Adaptive Shutter/Video Deck
            CameraBottomDeck(
                state = state,
                onSelectMode = viewModel::selectMode,
                onShutterClick = triggerShutterAction,
                onPauseResumeRecording = { controller.togglePauseRecording() },
                onVideoSnapshot = {
                    viewModel.beginShutterCapture()
                    controller.capture()
                },
                onSwitchCamera = viewModel::toggleCamera,
                onOpenGallery = viewModel::openReviewSheet,
            )
        }

        AnimatedVisibility(
            visible = state.toastMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp),
        ) {
            state.toastMessage?.let { msg ->
                val accent = if (state.toastIsError) DangerRed else SuccessGreen
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(GlassDark)
                        .border(0.75.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(50))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.toastIsError) DangerRed else CameraGold,
                    )
                }
            }
        }

        if (state.showReviewSheet) {
            PhotoReviewSheet(
                photos = state.sessionPhotos,
                fallbackUri = state.lastPhotoUri,
                onDismiss = viewModel::closeReviewSheet,
                onSaveRefilteredCopy = viewModel::refilterAndSave,
                onDeletePhoto = viewModel::deletePhoto,
            )
        }

        if (state.showHardwareSheet) {
            HardwareSpecsSheet(
                specs = state.hardwareSpecs,
                onDismiss = viewModel::closeHardwareSheet,
            )
        }
    }
}
