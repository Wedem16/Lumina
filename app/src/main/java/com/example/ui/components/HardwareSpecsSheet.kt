package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.camera.CameraDeviceSpecs
import com.example.camera.LensHardwareSpec
import com.example.ui.theme.CameraGold
import com.example.ui.theme.CameraGoldDim
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.GlassElevated
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun HardwareSpecsSheet(
    specs: CameraDeviceSpecs,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDismiss)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack.copy(alpha = 0.94f))
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Camera Optics",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    Text(
                        text = "${specs.manufacturer.uppercase()} ${specs.model} · ${specs.androidVersion}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CameraGold,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_specs_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(GlassElevated)
                            .border(0.75.dp, HairlineBorder, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = TextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(CarbonSurface)
                        .border(0.75.dp, HairlineBorder, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "VISIBLE CAMERA IDS",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                    Text(
                        text = if (specs.visibleCameraIds.isNotEmpty()) {
                            specs.visibleCameraIds.joinToString(", ", prefix = "[", postfix = "]")
                        } else {
                            "Waiting for camera access"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = "Live 120Hz display mode requested. EIS, OIS, and raw stabilization bypass talk directly to Camera2. Video mode negotiates Dolby Vision/10-bit HDR when supported, and supports flat high-bitrate RAW video. Photo & Pro modes capture native Adobe DNG RAW files on lenses exposing RAW_SENSOR.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }

                specs.backMainLens?.let { LensSpecCard(title = "Main Back Camera", spec = it) }
                specs.frontLens?.let { LensSpecCard(title = "Front Camera", spec = it) }
                specs.extraBackLenses.forEachIndexed { idx, extra ->
                    LensSpecCard(title = "Auxiliary Back Lens ${idx + 1}", spec = extra)
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun LensSpecCard(title: String, spec: LensHardwareSpec) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(CarbonSurface)
            .border(0.75.dp, HairlineBorder, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(CameraGoldDim),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        tint = CameraGold,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${spec.facing} ID[${spec.cameraId}]",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(CameraGoldDim)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = spec.hardwareLevel,
                    style = MaterialTheme.typography.labelSmall,
                    color = CameraGold,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        SpecRow("Aperture / Focal", spec.badgeLabel)
        SpecRow("Max JPEG Output", "${spec.resolutionLabel} (${spec.megapixelLabel})")
        if (spec.sensorWidthMm > 0f && spec.sensorHeightMm > 0f) {
            SpecRow("Sensor Size", String.format("%.2f × %.2f mm", spec.sensorWidthMm, spec.sensorHeightMm))
        }
        if (spec.angleOfViewDeg > 0) {
            SpecRow("Diagonal AoV", "${spec.angleOfViewDeg}°")
        }
        SpecRow(
            "EIS / OIS",
            "EIS: ${if (spec.supportsEis) "Yes" else "No"} · OIS: ${if (spec.supportsOis) "Yes" else "No"}",
        )
        SpecRow(
            "Video FPS Max",
            "${spec.maxVideoFps} fps" + if (spec.highSpeedFpsMax > 0) " (HS ${spec.highSpeedFpsMax})" else "",
        )
        if (spec.supportedFpsRanges.isNotEmpty()) {
            SpecRow("AE FPS Ranges", spec.supportedFpsRanges.joinToString(", "))
        }
        SpecRow("ISO Range", "${spec.isoMin} – ${spec.isoMax}")
        SpecRow(
            "Pro Manual",
            "${if (spec.supportsManualSensor) "Full ISO/Shutter" else "AE Comp"} · ${if (spec.supportsRaw) "RAW" else "JPEG"}",
        )
        SpecRow("Flash", if (spec.supportsFlash) "Supported" else "None")
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
        )
    }
}
