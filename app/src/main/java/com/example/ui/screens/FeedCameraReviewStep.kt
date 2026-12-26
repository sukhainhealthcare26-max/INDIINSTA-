package com.example.ui.screens

import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.R
import com.example.filters.PhotoEditConfig
import com.example.filters.PhotoFilter
import com.example.filters.PhotoFilterProcessor
import com.example.filters.rememberEditedImageRequest
import com.example.ui.components.formatActiveAdjustmentBadgeText
import com.example.ui.components.hasTonalAdjustments
import com.example.ui.theme.IgBlue

@Composable
internal fun FeedCameraReviewStep(
    mediaPreviewUrl: String,
    capturedMediaType: String,
    capturedVideoUrl: String,
    capturedDurationSeconds: Int,
    isRobolectric: Boolean,
    isExporting: Boolean,
    captionText: String,
    locationText: String,
    selectedFilter: PhotoFilter,
    editConfig: PhotoEditConfig,
    onRetake: () -> Unit,
    onPublish: () -> Unit,
    onOpenCropEditor: () -> Unit,
    onOpenFilterEditor: () -> Unit,
    onChangeFromGallery: () -> Unit,
    onSelectFilter: (PhotoFilter) -> Unit,
    onFilterIntensityChange: (Float) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onContrastChange: (Float) -> Unit,
    onSaturationChange: (Float) -> Unit,
    onAutoTone: () -> Unit,
    onResetTone: () -> Unit,
    onResetAllEdits: () -> Unit,
    onCaptionChange: (String) -> Unit,
    onLocationChange: (String) -> Unit
) {
    var compareOriginal by remember(mediaPreviewUrl) { mutableStateOf(false) }
    val hasActivePhotoEdits = capturedMediaType == "photo" &&
        (selectedFilter != PhotoFilter.ORIGINAL || editConfig.hasTonalAdjustments())
    val adjustedLabel = stringResource(R.string.post_adjust_active_badge)
    val tunedSuffix = stringResource(R.string.post_adjust_tuned_suffix)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("feed_camera_review_screen")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            IconButton(
                onClick = { if (!isExporting) onRetake() },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("feed_camera_retake_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.feed_camera_retake_desc),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(
                        if (capturedMediaType == "video") R.string.feed_camera_new_video_post
                        else R.string.feed_camera_new_photo_post
                    ),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.feed_camera_captured_with_camerax),
                    style = MaterialTheme.typography.labelSmall,
                    color = IgBlue
                )
            }

            Button(
                onClick = onPublish,
                enabled = mediaPreviewUrl.isNotBlank() && !isExporting,
                colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("feed_camera_post_button")
            ) {
                if (isExporting) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.feed_camera_post_cta), fontWeight = FontWeight.Bold)
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF141414))
            ) {
                val isLocalPlayableVideo = capturedMediaType == "video" &&
                    !isRobolectric &&
                    (capturedVideoUrl.startsWith("file://") || capturedVideoUrl.startsWith("content://"))

                if (isLocalPlayableVideo) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoURI(Uri.parse(capturedVideoUrl))
                                setOnPreparedListener { mp ->
                                    mp.isLooping = true
                                    mp.start()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val cropOnlyConfig = if (capturedMediaType == "video" || compareOriginal) {
                        PhotoEditConfig()
                    } else {
                        editConfig.copy(
                            filter = PhotoFilter.ORIGINAL,
                            filterIntensity = 1f,
                            brightness = 0f,
                            contrast = 1f,
                            saturation = 1f
                        )
                    }
                    val colorOverlayConfig = if (capturedMediaType == "video" || compareOriginal) {
                        PhotoEditConfig()
                    } else {
                        editConfig.copy(filter = selectedFilter)
                    }
                    val previewColorFilter = remember(
                        colorOverlayConfig.filter,
                        colorOverlayConfig.filterIntensity,
                        colorOverlayConfig.brightness,
                        colorOverlayConfig.contrast,
                        colorOverlayConfig.saturation
                    ) {
                        if (colorOverlayConfig.hasColorAdjustments) {
                            ColorFilter.colorMatrix(
                                PhotoFilterProcessor.createComposeColorMatrix(colorOverlayConfig)
                            )
                        } else {
                            null
                        }
                    }
                    val filteredRequest = rememberEditedImageRequest(
                        imageUrl = mediaPreviewUrl,
                        config = cropOnlyConfig
                    )
                    AsyncImage(
                        model = filteredRequest,
                        contentDescription = if (capturedMediaType == "video") {
                            "Captured video preview"
                        } else {
                            "Captured photo preview"
                        },
                        contentScale = ContentScale.Crop,
                        colorFilter = previewColorFilter,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (capturedMediaType == "video") {
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .testTag("feed_camera_video_badge")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (capturedDurationSeconds > 0) "VIDEO • ${capturedDurationSeconds}s" else "VIDEO",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else {
                    if (hasActivePhotoEdits) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.Black.copy(alpha = 0.68f))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .semantics(mergeDescendants = true) {}
                                .testTag("feed_camera_active_filter_badge")
                        ) {
                            Text(
                                text = if (compareOriginal) {
                                    stringResource(R.string.create_post_comparing_fmt)
                                } else {
                                    formatActiveAdjustmentBadgeText(
                                        filter = selectedFilter,
                                        filterIntensity = editConfig.filterIntensity,
                                        config = editConfig,
                                        adjustedLabel = adjustedLabel,
                                        tunedSuffix = tunedSuffix
                                    )
                                },
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Surface(
                            onClick = { compareOriginal = !compareOriginal },
                            shape = RoundedCornerShape(20.dp),
                            color = if (compareOriginal) IgBlue else Color.Black.copy(alpha = 0.68f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .semantics(mergeDescendants = true) {}
                                .testTag("feed_camera_compare_filter_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Compare,
                                    contentDescription = stringResource(R.string.create_post_compare_desc),
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(
                                        if (compareOriginal) R.string.create_post_compare_filtered
                                        else R.string.create_post_compare_original
                                    ),
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = onOpenCropEditor,
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                            .semantics(mergeDescendants = true) {}
                            .testTag("feed_camera_edit_photo_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Crop,
                                contentDescription = stringResource(R.string.create_post_crop_desc),
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.create_post_crop_edit),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Surface(
                        onClick = onChangeFromGallery,
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                            .semantics(mergeDescendants = true) {}
                            .testTag("feed_camera_review_gallery_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoLibrary,
                                contentDescription = stringResource(R.string.feed_camera_change_gallery),
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.feed_camera_change_gallery),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            FeedCameraReviewControls(
                mediaPreviewUrl = mediaPreviewUrl,
                capturedMediaType = capturedMediaType,
                captionText = captionText,
                locationText = locationText,
                selectedFilter = selectedFilter,
                editConfig = editConfig,
                onOpenFilterEditor = onOpenFilterEditor,
                onSelectFilter = {
                    compareOriginal = false
                    onSelectFilter(it)
                },
                onFilterIntensityChange = {
                    compareOriginal = false
                    onFilterIntensityChange(it)
                },
                onBrightnessChange = {
                    compareOriginal = false
                    onBrightnessChange(it)
                },
                onContrastChange = {
                    compareOriginal = false
                    onContrastChange(it)
                },
                onSaturationChange = {
                    compareOriginal = false
                    onSaturationChange(it)
                },
                onAutoTone = {
                    compareOriginal = false
                    onAutoTone()
                },
                onResetTone = {
                    compareOriginal = false
                    onResetTone()
                },
                onResetAllEdits = {
                    compareOriginal = false
                    onResetAllEdits()
                },
                onCaptionChange = onCaptionChange,
                onLocationChange = onLocationChange,
                onRetake = onRetake
            )
        }
    }
}
