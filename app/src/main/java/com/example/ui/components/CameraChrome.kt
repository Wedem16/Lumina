package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.camera.CameraMode
import com.example.camera.CameraUiState
import com.example.camera.FilterMath
import com.example.camera.FilterPreset
import com.example.camera.FlashOption
import com.example.camera.StabilizationMode
import com.example.camera.VideoHdrMode
import com.example.camera.WhiteBalanceMode
import com.example.ui.theme.CameraGold
import com.example.ui.theme.CameraGoldDim
import com.example.ui.theme.ControlCircleBg
import com.example.ui.theme.DangerRed
import com.example.ui.theme.GlassDark
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PillSurface
import com.example.ui.theme.ShutterRing
import com.example.ui.theme.ShutterWhite
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Top iPhone-inspired control bar.
 * Resolution selector appears strictly in VIDEO and PRO modes.
 * Dolby Vision HDR pill appears strictly in VIDEO mode.
 */
@Composable
fun CameraTopBar(
    state: CameraUiState,
    onCycleFlash: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onCycleVideoResolution: () -> Unit,
    onCycleProResolution: () -> Unit,
    onCycleVideoFps: () -> Unit,
    onToggleVideoHdr: () -> Unit,
    onToggleRawPhoto: () -> Unit,
    onToggleRawVideo: () -> Unit,
    onCycleStabilization: () -> Unit,
    onCycleTimelapseInterval: () -> Unit,
    onToggleDrawer: () -> Unit,
    onToggleFilters: () -> Unit,
    onToggleProPanel: () -> Unit,
    onOpenHardwareSpecs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Active Recording Header (classic iPhone red timer badge)
    if (state.isRecording || state.isTimelapseRunning) {
        val pulse by rememberInfiniteTransition(label = "rec_pulse").animateFloat(
            initialValue = 1f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
            label = "rec_alpha",
        )
        val totalSec = (state.recordingDurationMs / 1000L).toInt()
        val mins = totalSec / 60
        val secs = totalSec % 60
        val badgeText = if (state.isTimelapseRunning) {
            "TIME-LAPSE · ${state.timelapseCount}F"
        } else {
            String.format("%02d:%02d", mins, secs)
        }

        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(DangerRed)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .alpha(if (state.isRecordingPaused) 1f else pulse)
                        .clip(CircleShape)
                        .background(Color.White),
                )
                Text(
                    text = if (state.isRecordingPaused) "PAUSED · $badgeText" else badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (state.isRecording) {
                val recExtra = buildString {
                    append("  ${state.videoResolution.label} · ${state.activeHardwareFps}fps")
                    if (state.rawVideoEnabled) {
                        append(" · RAW")
                    } else if (state.mode == CameraMode.VIDEO && state.activeDynamicRangeLabel != "SDR") {
                        append(" · ${state.activeDynamicRangeLabel}")
                    }
                    append(" · ${state.stabilizationMode.label}")
                }
                Text(
                    text = recExtra,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        return
    }

    val flashActive = state.flashOption != FlashOption.OFF && !state.isFrontCamera
    val flashIcon = when (state.flashOption) {
        FlashOption.OFF -> Icons.Rounded.FlashOff
        FlashOption.AUTO -> Icons.Rounded.FlashAuto
        FlashOption.ON -> Icons.Rounded.FlashOn
        FlashOption.TORCH -> Icons.Rounded.Highlight
    }
    val hasActiveFilter = state.selectedFilter != FilterPreset.ORIGINAL

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Flash / Torch button
            TopCircleIconButton(
                icon = flashIcon,
                contentDescription = stringResource(R.string.cd_flash),
                active = flashActive,
                onClick = onCycleFlash,
                testTag = "flash_button",
            )

            when (state.mode) {
                CameraMode.VIDEO -> {
                    // Resolution pill (ONLY shown in VIDEO & PRO modes)
                    TopCompactPill(
                        text = state.videoResolution.label,
                        active = true,
                        onClick = onCycleVideoResolution,
                        testTag = "video_resolution_button",
                    )
                    // 30 / 60 / 120 FPS pill
                    TopCompactPill(
                        text = "${state.videoFps.label}fps",
                        active = state.videoFps.fps >= 60,
                        onClick = onCycleVideoFps,
                        testTag = "video_fps_button",
                    )
                    // Dolby Vision HDR pill (STRICTLY ONLY in VIDEO mode)
                    val dvActive = state.videoHdrMode == VideoHdrMode.DOLBY_VISION
                    val dvText = if (dvActive && state.activeDynamicRangeLabel != "SDR") {
                        state.activeDynamicRangeLabel
                    } else {
                        "DV"
                    }
                    TopCompactPill(
                        text = dvText,
                        active = dvActive,
                        onClick = onToggleVideoHdr,
                        testTag = "video_dolby_vision_button",
                    )
                    // EIS / OIS / DUAL / BYPASS pill
                    TopCompactPill(
                        text = state.stabilizationMode.label,
                        active = state.stabilizationMode != StabilizationMode.BYPASS,
                        warnBypass = state.stabilizationMode == StabilizationMode.BYPASS,
                        onClick = onCycleStabilization,
                        testTag = "stabilization_button",
                    )
                }

                CameraMode.SLOMO -> {
                    TopCompactPill(
                        text = "${state.activeHardwareFps}fps",
                        active = true,
                        onClick = onCycleVideoFps,
                        testTag = "slomo_fps_pill",
                    )
                    TopCompactPill(
                        text = state.stabilizationMode.label,
                        active = state.stabilizationMode != StabilizationMode.BYPASS,
                        warnBypass = state.stabilizationMode == StabilizationMode.BYPASS,
                        onClick = onCycleStabilization,
                        testTag = "slomo_stab_button",
                    )
                    TopCircleIconButton(
                        icon = Icons.Outlined.Info,
                        contentDescription = stringResource(R.string.cd_hardware_info),
                        active = state.showHardwareSheet,
                        onClick = onOpenHardwareSpecs,
                        testTag = "hardware_info_button",
                    )
                }

                CameraMode.PRO -> {
                    // Resolution pill (ONLY shown in VIDEO & PRO modes)
                    TopCompactPill(
                        text = state.proResolution.label,
                        active = true,
                        onClick = onCycleProResolution,
                        testTag = "pro_resolution_button",
                    )
                    TopCompactPill(
                        text = "RAW",
                        active = state.rawPhotoEnabled,
                        onClick = onToggleRawPhoto,
                        testTag = "raw_photo_button",
                    )
                    TopCircleIconButton(
                        icon = Icons.Rounded.Tune,
                        contentDescription = "Pro Controls",
                        active = state.showProPanel,
                        onClick = onToggleProPanel,
                        testTag = "pro_panel_toggle_button",
                    )
                    TopCircleIconButton(
                        icon = Icons.Rounded.FilterVintage,
                        contentDescription = stringResource(R.string.cd_filters),
                        active = state.showFilterStrip || hasActiveFilter,
                        onClick = onToggleFilters,
                        testTag = "filters_toggle_button",
                    )
                }

                CameraMode.TIMELAPSE -> {
                    TopCompactPill(
                        text = state.timelapseInterval.label,
                        active = true,
                        onClick = onCycleTimelapseInterval,
                        testTag = "timelapse_interval_button",
                    )
                    TopCircleIconButton(
                        icon = if (state.showControlsDrawer) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.cd_drawer_toggle),
                        active = state.showControlsDrawer,
                        onClick = onToggleDrawer,
                        testTag = "drawer_toggle_button",
                    )
                    TopCircleIconButton(
                        icon = Icons.Rounded.FilterVintage,
                        contentDescription = stringResource(R.string.cd_filters),
                        active = state.showFilterStrip || hasActiveFilter,
                        onClick = onToggleFilters,
                        testTag = "filters_toggle_button",
                    )
                    TopCircleIconButton(
                        icon = Icons.Outlined.Info,
                        contentDescription = stringResource(R.string.cd_hardware_info),
                        active = state.showHardwareSheet,
                        onClick = onOpenHardwareSpecs,
                        testTag = "hardware_info_button",
                    )
                }

                CameraMode.PHOTO -> {
                    // No resolution option here — aspect ratio & RAW DNG toggle only
                    TopCompactPill(
                        text = state.effectiveAspectRatio.label,
                        active = state.effectiveAspectRatio.label != "4:3",
                        onClick = onCycleAspectRatio,
                        testTag = "aspect_ratio_button",
                    )
                    TopCompactPill(
                        text = "RAW",
                        active = state.rawPhotoEnabled,
                        onClick = onToggleRawPhoto,
                        testTag = "raw_photo_button",
                    )
                    TopCircleIconButton(
                        icon = if (state.showControlsDrawer) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.cd_drawer_toggle),
                        active = state.showControlsDrawer,
                        onClick = onToggleDrawer,
                        testTag = "drawer_toggle_button",
                    )
                    TopCircleIconButton(
                        icon = Icons.Rounded.FilterVintage,
                        contentDescription = stringResource(R.string.cd_filters),
                        active = state.showFilterStrip || hasActiveFilter,
                        onClick = onToggleFilters,
                        testTag = "filters_toggle_button",
                    )
                }

                CameraMode.PORTRAIT, CameraMode.SQUARE -> {
                    // No resolution option here — aspect ratio only per user request
                    TopCompactPill(
                        text = state.effectiveAspectRatio.label,
                        active = state.effectiveAspectRatio.label != "4:3",
                        onClick = onCycleAspectRatio,
                        testTag = "aspect_ratio_button",
                    )
                    TopCircleIconButton(
                        icon = if (state.showControlsDrawer) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.cd_drawer_toggle),
                        active = state.showControlsDrawer,
                        onClick = onToggleDrawer,
                        testTag = "drawer_toggle_button",
                    )
                    TopCircleIconButton(
                        icon = Icons.Rounded.FilterVintage,
                        contentDescription = stringResource(R.string.cd_filters),
                        active = state.showFilterStrip || hasActiveFilter,
                        onClick = onToggleFilters,
                        testTag = "filters_toggle_button",
                    )
                    TopCircleIconButton(
                        icon = Icons.Outlined.Info,
                        contentDescription = stringResource(R.string.cd_hardware_info),
                        active = state.showHardwareSheet,
                        onClick = onOpenHardwareSpecs,
                        testTag = "hardware_info_button",
                    )
                }
            }
        }

        // Secondary compact strip in VIDEO mode for RAW Video and Hardware Optics
        if (state.mode == CameraMode.VIDEO) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TopCompactPill(
                    text = if (state.rawVideoEnabled) "RAW VID ON" else "RAW VID",
                    active = state.rawVideoEnabled,
                    onClick = onToggleRawVideo,
                    testTag = "raw_video_button",
                )
                TopCircleIconButton(
                    icon = Icons.Outlined.Info,
                    contentDescription = stringResource(R.string.cd_hardware_info),
                    active = state.showHardwareSheet,
                    onClick = onOpenHardwareSpecs,
                    testTag = "hardware_info_button",
                )
            }
        }
    }
}

@Composable
private fun TopCompactPill(
    text: String,
    active: Boolean,
    warnBypass: Boolean = false,
    onClick: () -> Unit,
    testTag: String,
) {
    val bg = when {
        warnBypass -> DangerRed.copy(alpha = 0.22f)
        active -> CameraGoldDim
        else -> PillSurface
    }
    val border = when {
        warnBypass -> DangerRed.copy(alpha = 0.7f)
        active -> CameraGold.copy(alpha = 0.7f)
        else -> HairlineBorder
    }
    val fg = when {
        warnBypass -> DangerRed
        active -> CameraGold
        else -> TextPrimary
    }

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(0.75.dp, border, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun TopCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val bg by animateColorAsState(
        targetValue = if (active) CameraGoldDim else ControlCircleBg,
        label = "top_btn_bg",
    )
    val tint by animateColorAsState(
        targetValue = if (active) CameraGold else TextPrimary,
        label = "top_btn_tint",
    )
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(testTag),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(bg)
                .border(
                    width = 0.75.dp,
                    color = if (active) CameraGold.copy(alpha = 0.7f) else HairlineBorder,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/**
 * Expandable frosted quick controls drawer (Grid, Horizon Level, Timer, Mirror, EIS/OIS/BYPASS, EV).
 */
@Composable
fun QuickControlsDrawer(
    state: CameraUiState,
    onToggleGrid: () -> Unit,
    onToggleLevel: () -> Unit,
    onCycleTimer: () -> Unit,
    onToggleMirror: () -> Unit,
    onCycleStabilization: () -> Unit,
    onExposureChange: (Int) -> Unit,
    onOpenHardwareSpecs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = state.showControlsDrawer,
        enter = expandVertically(tween(220)) + fadeIn(tween(180)),
        exit = shrinkVertically(tween(180)) + fadeOut(tween(140)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(GlassDark)
                .border(0.75.dp, HairlineBorder, RoundedCornerShape(22.dp))
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                DrawerActionTile(
                    icon = Icons.Outlined.GridOn,
                    label = if (state.gridEnabled) "Grid" else "No Grid",
                    active = state.gridEnabled,
                    onClick = onToggleGrid,
                    testTag = "grid_toggle_button",
                )
                DrawerActionTile(
                    icon = Icons.Outlined.ScreenRotation,
                    label = if (state.levelEnabled) "Level" else "No Lvl",
                    active = state.levelEnabled,
                    onClick = onToggleLevel,
                    testTag = "level_toggle_button",
                )
                DrawerActionTile(
                    icon = Icons.Outlined.Timer,
                    label = state.timerOption.label,
                    active = state.timerOption.seconds > 0,
                    onClick = onCycleTimer,
                    testTag = "timer_toggle_button",
                )
                DrawerActionTile(
                    icon = Icons.Outlined.Flip,
                    label = if (state.mirrorFrontCamera) "Mirror" else "Normal",
                    active = state.mirrorFrontCamera,
                    onClick = onToggleMirror,
                    testTag = "mirror_toggle_button",
                )
                DrawerActionTile(
                    icon = Icons.Rounded.Videocam,
                    label = state.stabilizationMode.label,
                    active = state.stabilizationMode != StabilizationMode.BYPASS,
                    onClick = onCycleStabilization,
                    testTag = "drawer_stab_button",
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val evVal = state.exposureIndex * state.exposureStep
                val evText = if (state.exposureIndex == 0) "EV 0.0"
                else String.format("EV %+.1f", evVal)
                Text(
                    text = evText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.exposureIndex != 0) CameraGold else TextSecondary,
                    modifier = Modifier.width(60.dp),
                )
                Slider(
                    value = state.exposureIndex.toFloat(),
                    onValueChange = { onExposureChange(it.roundToInt()) },
                    valueRange = state.exposureMin.toFloat()..state.exposureMax.toFloat(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("exposure_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = CameraGold,
                        activeTrackColor = CameraGold,
                        inactiveTrackColor = HairlineBorder,
                    ),
                )
                TopCircleIconButton(
                    icon = Icons.Outlined.Info,
                    contentDescription = stringResource(R.string.cd_hardware_info),
                    active = state.showHardwareSheet,
                    onClick = onOpenHardwareSpecs,
                    testTag = "drawer_hardware_info_button",
                )
            }
        }
    }
}

@Composable
private fun DrawerActionTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (active) CameraGoldDim else PillSurface)
                .border(
                    0.75.dp,
                    if (active) CameraGold.copy(alpha = 0.7f) else HairlineBorder,
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) CameraGold else TextPrimary,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) CameraGold else TextSecondary,
            fontSize = 10.sp,
            maxLines = 1,
        )
    }
}

private enum class ProTab(val label: String) {
    ISO("ISO"),
    SHUTTER("SHUTTER"),
    WB("WB"),
    FOCUS("FOCUS"),
    STAB("EIS/OIS"),
}

/**
 * Interactive manual Pro Controls panel (ISO, Shutter Speed, White Balance, Manual Focus, Stabilization Bypass).
 */
@Composable
fun ProControlsPanel(
    state: CameraUiState,
    onIsoChange: (Int?) -> Unit,
    onShutterChange: (Long?) -> Unit,
    onWhiteBalanceChange: (WhiteBalanceMode) -> Unit,
    onFocusChange: (Float?) -> Unit,
    onCycleStabilization: () -> Unit,
    onOpenHardwareSpecs: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeTab by remember { mutableStateOf(ProTab.ISO) }
    val spec = state.activeLensSpec
    val isoMin = spec?.isoMin ?: 100
    val isoMax = (spec?.isoMax ?: 3200).coerceAtLeast(isoMin + 100)
    val minShutter = (spec?.exposureTimeMinNs ?: 250_000L).toFloat()
    val maxShutter = (spec?.exposureTimeMaxNs ?: 250_000_000L).coerceAtLeast(1_000_000L).toFloat()
    val maxFocusDist = spec?.minFocusDistance ?: 0f

    AnimatedVisibility(
        visible = state.mode == CameraMode.PRO && state.showProPanel,
        enter = expandVertically(tween(200)) + fadeIn(tween(150)),
        exit = shrinkVertically(tween(160)) + fadeOut(tween(120)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, ObsidianBlack.copy(alpha = 0.90f), ObsidianBlack)
                    )
                )
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Parameter tabs + Reset
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ProTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) CameraGoldDim else PillSurface)
                                .border(
                                    0.75.dp,
                                    if (selected) CameraGold else HairlineBorder,
                                    RoundedCornerShape(50),
                                )
                                .clickable { activeTab = tab }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) CameraGold else TextSecondary,
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenHardwareSpecs,
                        modifier = Modifier.testTag("pro_hardware_info_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = stringResource(R.string.cd_hardware_info),
                            tint = if (state.showHardwareSheet) CameraGold else TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onReset,
                        modifier = Modifier.testTag("pro_reset_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reset Pro Controls",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Active parameter control row
            when (activeTab) {
                ProTab.ISO -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = state.proIso?.let { "ISO $it" } ?: "AUTO",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.proIso != null) CameraGold else TextPrimary,
                            modifier = Modifier.width(68.dp),
                        )
                        Slider(
                            value = (state.proIso ?: isoMin).toFloat(),
                            onValueChange = { onIsoChange(it.roundToInt()) },
                            valueRange = isoMin.toFloat()..isoMax.toFloat(),
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = CameraGold,
                                activeTrackColor = CameraGold,
                                inactiveTrackColor = HairlineBorder,
                            ),
                        )
                    }
                }

                ProTab.SHUTTER -> {
                    val shutterLabel = state.proShutterNs?.let { ns ->
                        if (ns >= 1_000_000_000L) String.format("%.1fs", ns / 1e9)
                        else "1/${(1_000_000_000.0 / ns.coerceAtLeast(1L)).roundToInt()}"
                    } ?: "AUTO"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = shutterLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.proShutterNs != null) CameraGold else TextPrimary,
                            modifier = Modifier.width(68.dp),
                        )
                        Slider(
                            value = (state.proShutterNs?.toFloat() ?: minShutter).coerceIn(minShutter, maxShutter),
                            onValueChange = { onShutterChange(it.toLong()) },
                            valueRange = minShutter..maxShutter,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = CameraGold,
                                activeTrackColor = CameraGold,
                                inactiveTrackColor = HairlineBorder,
                            ),
                        )
                    }
                }

                ProTab.WB -> {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(WhiteBalanceMode.entries) { wb ->
                            val selected = wb == state.proWhiteBalance
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) CameraGoldDim else PillSurface)
                                    .border(0.75.dp, if (selected) CameraGold else HairlineBorder, RoundedCornerShape(50))
                                    .clickable { onWhiteBalanceChange(wb) }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = wb.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) CameraGold else TextPrimary,
                                )
                            }
                        }
                    }
                }

                ProTab.FOCUS -> {
                    if (maxFocusDist > 0f) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = state.proFocusDistance?.let { String.format("%.1fD", it) } ?: "AF",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.proFocusDistance != null) CameraGold else TextPrimary,
                                modifier = Modifier.width(68.dp),
                            )
                            Slider(
                                value = (state.proFocusDistance ?: 0f).coerceIn(0f, maxFocusDist),
                                onValueChange = { onFocusChange(it) },
                                valueRange = 0f..maxFocusDist,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = CameraGold,
                                    activeTrackColor = CameraGold,
                                    inactiveTrackColor = HairlineBorder,
                                ),
                            )
                        }
                    } else {
                        Text(
                            text = "Fixed-focus / AF-only lens reported by device",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                }

                ProTab.STAB -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = state.stabilizationMode.fullName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.stabilizationMode == StabilizationMode.BYPASS) DangerRed else CameraGold,
                        )
                        TopCompactPill(
                            text = "Cycle Mode",
                            active = state.stabilizationMode != StabilizationMode.BYPASS,
                            warnBypass = state.stabilizationMode == StabilizationMode.BYPASS,
                            onClick = onCycleStabilization,
                            testTag = "pro_stab_cycle_button",
                        )
                    }
                }
            }
        }
    }
}

/**
 * Iconic iPhone Zoom Selector pill (`0.5×` if supported, `0.7×`, `1×`, `2×`, `3×`).
 */
@Composable
fun ZoomSelectorPill(
    zoomRatio: Float,
    minZoomRatio: Float,
    maxZoomRatio: Float,
    onSelectZoom: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val stops = remember(minZoomRatio, maxZoomRatio) {
        buildList {
            if (minZoomRatio <= 0.6f) add(0.5f)
            add(0.7f)
            add(1.0f)
            if (maxZoomRatio >= 2.0f) add(2.0f)
            if (maxZoomRatio >= 3.0f) add(3.0f)
        }
    }
    val closestStop = remember(zoomRatio, stops) {
        if (zoomRatio > stops.last()) stops.last()
        else stops.minByOrNull { abs(it - zoomRatio) } ?: 1.0f
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x99161618))
            .border(0.75.dp, HairlineBorder, RoundedCornerShape(50))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        stops.forEach { target ->
            val selected = abs(target - closestStop) < 0.01f
            val label = when {
                selected -> {
                    val formatted = if (abs(zoomRatio - zoomRatio.roundToInt()) < 0.08f) {
                        "${zoomRatio.roundToInt()}"
                    } else {
                        String.format("%.1f", zoomRatio)
                    }
                    "${formatted}×"
                }
                abs(target - 0.5f) < 0.05f -> ".5"
                abs(target - 0.7f) < 0.05f -> ".7"
                else -> target.roundToInt().toString()
            }

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable { onSelectZoom(target) }
                    .testTag("zoom_${target}_button")
                    .padding(4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(if (selected) 36.dp else 30.dp)
                        .clip(CircleShape)
                        .background(if (selected) Color(0xCC2C2C2E) else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) CameraGold else TextPrimary,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.sp,
                    )
                }
            }
        }
    }
}

/**
 * Live iPhone-style horizontal filter carousel + intensity slider.
 */
@Composable
fun LiveFilterStrip(
    selectedFilter: FilterPreset,
    intensity: Float,
    liveThumbnail: Bitmap?,
    isPortraitMode: Boolean,
    visible: Boolean,
    onSelectFilter: (FilterPreset) -> Unit,
    onIntensityChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current

    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(220)) + fadeIn(tween(180)),
        exit = shrinkVertically(tween(180)) + fadeOut(tween(140)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, ObsidianBlack.copy(alpha = 0.85f), ObsidianBlack)
                    )
                )
                .padding(top = 6.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (selectedFilter != FilterPreset.ORIGINAL) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = CameraGold,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = selectedFilter.displayName.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = CameraGold,
                        modifier = Modifier.width(88.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Slider(
                        value = intensity,
                        onValueChange = onIntensityChange,
                        valueRange = 0f..1f,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("filter_intensity_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = CameraGold,
                            activeTrackColor = CameraGold,
                            inactiveTrackColor = HairlineBorder,
                        ),
                    )
                    Text(
                        text = "${(intensity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        modifier = Modifier.width(38.dp),
                    )
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(FilterPreset.entries, key = { it.id }) { preset ->
                    val selected = preset == selectedFilter
                    FilterThumbCard(
                        preset = preset,
                        selected = selected,
                        liveThumbnail = liveThumbnail,
                        intensity = if (selected) intensity else 0.9f,
                        isPortraitMode = isPortraitMode,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectFilter(preset)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterThumbCard(
    preset: FilterPreset,
    selected: Boolean,
    liveThumbnail: Bitmap?,
    intensity: Float,
    isPortraitMode: Boolean,
    onClick: () -> Unit,
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) CameraGold else HairlineBorder,
        label = "thumb_border",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 2.2.dp else 0.75.dp,
        label = "thumb_width",
    )
    val colorFilter = remember(preset, intensity, isPortraitMode) {
        if (preset == FilterPreset.ORIGINAL && !isPortraitMode) null
        else ColorFilter.colorMatrix(
            ColorMatrix(FilterMath.buildColorMatrix(preset, intensity, isPortraitMode))
        )
    }

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("filter_${preset.id}_item")
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(preset.swatchStart, preset.swatchEnd)))
                .border(borderWidth, borderColor, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (liveThumbnail != null) {
                Image(
                    bitmap = liveThumbnail.asImageBitmap(),
                    contentDescription = preset.displayName,
                    contentScale = ContentScale.Crop,
                    colorFilter = colorFilter,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = preset.shortName.take(2).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary.copy(alpha = 0.9f),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Text(
            text = preset.shortName,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) CameraGold else TextSecondary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

/**
 * Bottom iPhone Camera Deck with full mode strip + adaptive Photo / Video / Slo-Mo / Time-Lapse controls.
 */
@Composable
fun CameraBottomDeck(
    state: CameraUiState,
    onSelectMode: (CameraMode) -> Unit,
    onShutterClick: () -> Unit,
    onPauseResumeRecording: () -> Unit,
    onVideoSnapshot: () -> Unit,
    onSwitchCamera: () -> Unit,
    onOpenGallery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val flipRotation by animateFloatAsState(
        targetValue = if (state.isFrontCamera) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "camera_flip_rot",
    )

    // Auto-scroll mode strip so active mode stays centered in view
    LaunchedEffect(state.mode) {
        val idx = CameraMode.entries.indexOf(state.mode)
        if (idx >= 0) {
            listState.animateScrollToItem((idx - 1).coerceAtLeast(0))
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ObsidianBlack)
            .padding(top = 6.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Horizontal scrollable iPhone mode strip
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(CameraMode.entries) { mode ->
                val selected = mode == state.mode
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable(enabled = !state.isRecording) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectMode(mode)
                        }
                        .testTag("mode_${mode.name.lowercase()}_button")
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontSize = 12.sp,
                        letterSpacing = 0.9.sp,
                        color = when {
                            selected -> CameraGold
                            state.isRecording -> TextMuted.copy(alpha = 0.35f)
                            else -> TextMuted
                        },
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }

        // Main shutter row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.isRecording) {
                // Left: Pause / Resume recording button
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPauseResumeRecording()
                    },
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("pause_resume_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(ControlCircleBg)
                            .border(0.75.dp, HairlineBorder, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (state.isRecordingPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = stringResource(R.string.cd_pause_resume),
                            tint = CameraGold,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            } else {
                // Left: Gallery Last Media Thumbnail
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ControlCircleBg)
                        .border(1.2.dp, HairlineBorder, RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenGallery)
                        .testTag("gallery_thumbnail_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    val latestIsRaw = state.sessionPhotos.firstOrNull()?.let {
                        it.isRaw && it.uri == state.lastPhotoUri
                    } == true
                    if (latestIsRaw) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = "RAW",
                                style = MaterialTheme.typography.labelSmall,
                                color = CameraGold,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "DNG",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                fontSize = 9.sp,
                            )
                        }
                    } else if (state.lastPhotoUri != null) {
                        AsyncImage(
                            model = state.lastPhotoUri,
                            contentDescription = stringResource(R.string.cd_gallery),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = stringResource(R.string.cd_gallery),
                            tint = TextSecondary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    if (state.isSaving) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(ObsidianBlack.copy(alpha = 0.5f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                color = CameraGold,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            // Center: Adaptive iPhone Shutter / Video Record Button
            ShutterButton(
                mode = state.mode,
                isRecording = state.isRecording,
                isTimelapseRunning = state.isTimelapseRunning,
                isCountingDown = state.countdownRemaining > 0,
                isCapturing = state.isCapturing,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onShutterClick()
                },
            )

            if (state.isRecording) {
                // Right: Live Photo Snapshot while recording video (iconic iPhone feature!)
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onVideoSnapshot()
                    },
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("video_snapshot_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(ShutterWhite)
                            .border(2.dp, ControlCircleBg, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = stringResource(R.string.cd_video_snapshot),
                            tint = ObsidianBlack,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            } else {
                // Right: Flip Camera button
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSwitchCamera()
                    },
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("switch_camera_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(ControlCircleBg)
                            .border(0.75.dp, HairlineBorder, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cameraswitch,
                            contentDescription = stringResource(R.string.cd_switch_camera),
                            tint = TextPrimary,
                            modifier = Modifier
                                .size(26.dp)
                                .rotate(flipRotation),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShutterButton(
    mode: CameraMode,
    isRecording: Boolean,
    isTimelapseRunning: Boolean,
    isCountingDown: Boolean,
    isCapturing: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val innerScale by animateFloatAsState(
        targetValue = when {
            isRecording || isTimelapseRunning -> 0.56f
            pressed -> 0.86f
            isCapturing -> 0.88f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "shutter_scale",
    )

    val isVideoButton = mode.isVideoLike || mode == CameraMode.TIMELAPSE
    val ringColor = when {
        mode == CameraMode.PRO || isCountingDown -> CameraGold
        else -> ShutterRing
    }
    val innerColor = when {
        isCountingDown -> CameraGold
        isVideoButton -> DangerRed
        else -> ShutterWhite
    }
    val innerCorner = if (isRecording || isTimelapseRunning || isCountingDown) 10.dp else 40.dp

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = Color.Transparent,
        modifier = Modifier
            .size(78.dp)
            .testTag("shutter_button"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(3.5.dp, ringColor, CircleShape)
                .padding(6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .scale(innerScale)
                    .clip(RoundedCornerShape(innerCorner))
                    .background(innerColor),
                contentAlignment = Alignment.Center,
            ) {
                if (isCountingDown) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = "Cancel timer",
                        tint = ObsidianBlack,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
    }
}

/**
 * Compact unified HUD pill displaying AE/AF LOCK, lens optics, active FPS/stabilization, or filter.
 */
@Composable
fun ProTelemetryBar(
    state: CameraUiState,
    onUnlockAeAf: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = state.activeLensSpec
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (state.aeAfLocked) CameraGold else Color(0x99161618))
            .border(
                0.75.dp,
                if (state.aeAfLocked) CameraGold else HairlineBorder,
                RoundedCornerShape(50),
            )
            .clickable(enabled = state.aeAfLocked, onClick = onUnlockAeAf)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.aeAfLocked) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = ObsidianBlack,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = "AE/AF LOCK",
                style = MaterialTheme.typography.labelSmall,
                color = ObsidianBlack,
                fontWeight = FontWeight.Bold,
            )
            return@Row
        }
        if (state.mode == CameraMode.PORTRAIT) {
            Text(text = "PORTRAIT ·", style = MaterialTheme.typography.labelSmall, color = CameraGold)
        }
        if (state.mode.isVideoLike) {
            Text(
                text = "${state.activeHardwareFps} FPS",
                style = MaterialTheme.typography.labelSmall,
                color = CameraGold,
            )
            if (state.mode == CameraMode.VIDEO && state.activeDynamicRangeLabel != "SDR") {
                Text(
                    text = "· ${state.activeDynamicRangeLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CameraGold,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (state.mode == CameraMode.VIDEO && state.rawVideoEnabled) {
                Text(
                    text = "· RAW",
                    style = MaterialTheme.typography.labelSmall,
                    color = CameraGold,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = "· ${state.stabilizationMode.fullName}",
                style = MaterialTheme.typography.labelSmall,
                color = if (state.stabilizationMode == StabilizationMode.BYPASS) DangerRed else TextPrimary,
            )
        } else if (spec != null) {
            Text(
                text = String.format("f/%.1f", spec.aperture),
                style = MaterialTheme.typography.labelSmall,
                color = CameraGold,
            )
            Text(
                text = String.format("%.2fmm", spec.focalLengthMm),
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
            )
            Text(
                text = spec.hardwareLevel,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
        }
        if ((state.mode == CameraMode.PHOTO || state.mode == CameraMode.PRO) && state.rawPhotoEnabled) {
            Text(
                text = "· RAW DNG",
                style = MaterialTheme.typography.labelSmall,
                color = if (state.activeLensSpec?.supportsRaw == true) CameraGold else TextMuted,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (state.selectedFilter != FilterPreset.ORIGINAL) {
            Text(
                text = "· ${state.selectedFilter.shortName}",
                style = MaterialTheme.typography.labelSmall,
                color = CameraGold,
            )
        }
    }
}
