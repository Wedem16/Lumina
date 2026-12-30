package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RawOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.R
import com.example.camera.CapturedPhoto
import com.example.camera.FilterMath
import com.example.camera.FilterPreset
import com.example.ui.theme.CameraGold
import com.example.ui.theme.CameraGoldDim
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.DangerRed
import com.example.ui.theme.GlassElevated
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun PhotoReviewSheet(
    photos: List<CapturedPhoto>,
    fallbackUri: Uri?,
    onDismiss: () -> Unit,
    onSaveRefilteredCopy: (CapturedPhoto, FilterPreset, Float) -> Unit,
    onDeletePhoto: (CapturedPhoto) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDismiss)
    val context = LocalContext.current

    val pageCount = if (photos.isNotEmpty()) photos.size else if (fallbackUri != null) 1 else 0
    if (pageCount == 0) {
        onDismiss()
        return
    }

    val pagerState = rememberPagerState(pageCount = { pageCount })
    val currentPhoto = photos.getOrNull(pagerState.currentPage)
    val currentUri = currentPhoto?.uri ?: fallbackUri ?: return
    val isCurrentVideo = currentPhoto?.isVideo == true ||
        currentUri.toString().contains("video")
    val isCurrentRaw = currentPhoto?.isRaw == true
    val currentMimeType = when {
        isCurrentVideo -> "video/mp4"
        isCurrentRaw -> "image/x-adobe-dng"
        else -> "image/jpeg"
    }

    var showEditStrip by remember { mutableStateOf(false) }
    var previewFilter by remember { mutableStateOf(FilterPreset.ORIGINAL) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val editColorFilter = remember(showEditStrip, previewFilter, isCurrentVideo, isCurrentRaw) {
        if (isCurrentVideo || isCurrentRaw || !showEditStrip || previewFilter == FilterPreset.ORIGINAL) null
        else ColorFilter.colorMatrix(ColorMatrix(FilterMath.buildColorMatrix(previewFilter, 0.9f)))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val item = photos.getOrNull(page)
            val itemUri = item?.uri ?: fallbackUri ?: return@HorizontalPager
            val isVid = item?.isVideo == true || itemUri.toString().contains("video")
            val isRawItem = item?.isRaw == true

            if (isVid) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                setVideoURI(itemUri)
                                setOnPreparedListener { mp ->
                                    mp.isLooping = true
                                    start()
                                }
                            }
                        },
                    )
                }
            } else if (isRawItem) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(CameraGoldDim)
                                .border(1.dp, CameraGold.copy(alpha = 0.7f), RoundedCornerShape(24.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RawOn,
                                contentDescription = "RAW DNG photo",
                                tint = CameraGold,
                                modifier = Modifier.size(54.dp),
                            )
                        }
                        Text(
                            text = "Uncompressed Adobe DNG",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = item.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = CameraGold,
                        )
                        Text(
                            text = "Open in a RAW-capable editor (e.g. Lightroom or Snapseed) for full 16-bit grading.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            } else {
                var scale by remember(page) { mutableFloatStateOf(1f) }
                var offset by remember(page) { mutableStateOf(Offset.Zero) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(page) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 4f)
                                scale = newScale
                                offset = if (newScale > 1f) offset + pan else Offset.Zero
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    AsyncImage(
                        model = itemUri,
                        contentDescription = item?.displayName ?: "Captured photo",
                        contentScale = ContentScale.Fit,
                        colorFilter = if (page == pagerState.currentPage) editColorFilter else null,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            },
                    )
                }
            }
        }

        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(listOf(ObsidianBlack.copy(alpha = 0.85f), ObsidianBlack.copy(alpha = 0f)))
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("review_close_button"),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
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

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = currentPhoto?.filterName ?: if (isCurrentVideo) "Video" else "Gallery Photo",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                if (currentPhoto != null) {
                    val subtitle = when {
                        currentPhoto.isVideo -> {
                            val sec = (currentPhoto.durationMs / 1000L).toInt()
                            "${currentPhoto.width}×${currentPhoto.height} · ${currentPhoto.fps}fps · ${String.format("%02d:%02d", sec / 60, sec % 60)}"
                        }
                        currentPhoto.isRaw -> {
                            val mb = currentPhoto.sizeBytes / (1024.0 * 1024.0)
                            "RAW DNG · ${currentPhoto.width}×${currentPhoto.height} · ${String.format("%.1f MB", mb)}"
                        }
                        else -> {
                            val mb = currentPhoto.sizeBytes / (1024.0 * 1024.0)
                            "${currentPhoto.width}×${currentPhoto.height} · ${String.format("%.1f MB", mb)}"
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = CameraGold,
                    )
                }
            }

            IconButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(currentUri, currentMimeType)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching { context.startActivity(intent) }
                },
                modifier = Modifier.testTag("review_open_gallery_button"),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(GlassElevated)
                        .border(0.75.dp, HairlineBorder, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInNew,
                        contentDescription = stringResource(R.string.cd_open_gallery),
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Bottom Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(listOf(ObsidianBlack.copy(alpha = 0f), ObsidianBlack.copy(alpha = 0.92f), ObsidianBlack))
                )
                .padding(top = 12.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnimatedVisibility(
                visible = !isCurrentVideo && !isCurrentRaw && showEditStrip && currentPhoto != null,
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(FilterPreset.entries, key = { it.id }) { preset ->
                            val selected = preset == previewFilter
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) CameraGoldDim else GlassElevated)
                                    .border(1.dp, if (selected) CameraGold else HairlineBorder, RoundedCornerShape(50))
                                    .clickable { previewFilter = preset }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = preset.shortName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) CameraGold else TextPrimary,
                                )
                            }
                        }
                    }

                    if (previewFilter != FilterPreset.ORIGINAL && currentPhoto != null) {
                        Button(
                            onClick = {
                                onSaveRefilteredCopy(currentPhoto, previewFilter, 0.9f)
                                showEditStrip = false
                                previewFilter = FilterPreset.ORIGINAL
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CameraGold,
                                contentColor = ObsidianBlack,
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                                .testTag("save_refiltered_copy_button"),
                        ) {
                            Icon(imageVector = Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = "  Save ${previewFilter.displayName} Copy",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = currentMimeType
                            putExtra(Intent.EXTRA_STREAM, currentUri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(shareIntent, "Share"))
                        }
                    },
                    modifier = Modifier.testTag("review_share_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = stringResource(R.string.cd_share),
                        tint = TextPrimary,
                        modifier = Modifier.size(24.dp),
                    )
                }

                if (!isCurrentVideo && !isCurrentRaw && currentPhoto != null) {
                    IconButton(
                        onClick = { showEditStrip = !showEditStrip },
                        modifier = Modifier.testTag("review_filter_copy_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = stringResource(R.string.cd_save_copy),
                            tint = if (showEditStrip) CameraGold else TextPrimary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }

                if (currentPhoto != null) {
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("review_delete_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.cd_delete),
                            tint = DangerRed,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            if (currentPhoto != null) {
                Text(
                    text = currentPhoto.lensSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 2.dp),
                )
            }
        }
    }

    if (showDeleteConfirm && currentPhoto != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = CarbonSurface,
            title = { Text(if (isCurrentVideo) "Delete Video?" else "Delete Photo?", color = TextPrimary) },
            text = { Text("This removes the item from your device gallery.", color = TextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeletePhoto(currentPhoto)
                    },
                ) {
                    Text("Delete", color = DangerRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = TextPrimary)
                }
            },
        )
    }
}
