package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.filters.PhotoEditConfig
import com.example.filters.PhotoFilter
import com.example.ui.components.PostPhotoAdjustmentsSection
import com.example.ui.components.formatActiveAdjustmentBadgeText
import com.example.ui.components.hasTonalAdjustments
import com.example.ui.theme.IgBlue

@Composable
internal fun CreatePostHeaderBar(
    canShare: Boolean,
    isExporting: Boolean = false,
    onDismiss: () -> Unit,
    onShare: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        IconButton(
            onClick = { if (!isExporting) onDismiss() },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("create_post_close_button")
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(R.string.create_post_close_desc)
            )
        }

        Text(
            text = stringResource(R.string.create_post_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )

        Button(
            onClick = onShare,
            enabled = canShare && !isExporting,
            colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("submit_create_post_button")
        ) {
            if (isExporting) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Text(stringResource(R.string.create_post_share), fontWeight = FontWeight.Bold)
            }
        }
    }
    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
internal fun CreatePostPreviewCard(
    selectedImageUrl: String,
    previewRequest: ImageRequest,
    selectedFilter: PhotoFilter,
    filterIntensity: Float,
    editConfig: PhotoEditConfig = PhotoEditConfig(),
    previewColorFilter: ColorFilter? = null,
    compareOriginal: Boolean,
    onToggleCompare: () -> Unit,
    onPickFromGallery: () -> Unit,
    onOpenCropEditor: () -> Unit
) {
    val hasActiveVisualEdits = selectedFilter != PhotoFilter.ORIGINAL || editConfig.hasTonalAdjustments()
    val adjustedLabel = stringResource(R.string.post_adjust_active_badge)
    val tunedSuffix = stringResource(R.string.post_adjust_tuned_suffix)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.2f)
            .background(Color(0xFF181818))
            .clickable(onClick = onPickFromGallery)
            .testTag("create_post_preview_image")
    ) {
        if (selectedImageUrl.isNotBlank()) {
            AsyncImage(
                model = previewRequest,
                contentDescription = if (selectedFilter != PhotoFilter.ORIGINAL) {
                    "Selected post image with ${selectedFilter.displayName} filter"
                } else {
                    "Selected post image"
                },
                contentScale = ContentScale.Crop,
                colorFilter = previewColorFilter,
                modifier = Modifier.fillMaxSize()
            )

            if (hasActiveVisualEdits) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black.copy(alpha = 0.68f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .semantics(mergeDescendants = true) {}
                        .testTag("create_post_active_filter_badge")
                ) {
                    Text(
                        text = if (compareOriginal) {
                            stringResource(R.string.create_post_comparing_fmt)
                        } else {
                            formatActiveAdjustmentBadgeText(
                                filter = selectedFilter,
                                filterIntensity = filterIntensity,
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
                    onClick = onToggleCompare,
                    shape = RoundedCornerShape(20.dp),
                    color = if (compareOriginal) IgBlue else Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .semantics(mergeDescendants = true) {}
                        .testTag("create_post_compare_filter_button")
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
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .semantics(mergeDescendants = true) {}
                    .testTag("create_post_crop_shortcut_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Crop,
                        contentDescription = stringResource(R.string.create_post_crop_desc),
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.create_post_crop_edit),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AddPhotoAlternate,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.create_post_change_photo),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AddPhotoAlternate,
                    contentDescription = null,
                    tint = Color.Gray,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.create_post_empty_photo_hint),
                    color = Color.Gray,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
internal fun CreatePostFilterStudioSection(
    selectedImageUrl: String,
    selectedFilter: PhotoFilter,
    filterIntensity: Float,
    editConfig: PhotoEditConfig,
    onSelectFilter: (PhotoFilter) -> Unit,
    onIntensityChanged: (Float) -> Unit,
    onBrightnessChanged: (Float) -> Unit,
    onContrastChanged: (Float) -> Unit,
    onSaturationChanged: (Float) -> Unit,
    onAutoTone: () -> Unit,
    onResetTone: () -> Unit,
    onReset: () -> Unit,
    onOpenEditor: () -> Unit
) {
    PostPhotoAdjustmentsSection(
        selectedImageUrl = selectedImageUrl,
        selectedFilter = selectedFilter,
        filterIntensity = filterIntensity,
        editConfig = editConfig,
        onSelectFilter = onSelectFilter,
        onIntensityChanged = onIntensityChanged,
        onBrightnessChanged = onBrightnessChanged,
        onContrastChanged = onContrastChanged,
        onSaturationChanged = onSaturationChanged,
        onAutoTone = onAutoTone,
        onResetTone = onResetTone,
        onResetAll = onReset,
        onOpenEditor = onOpenEditor,
        useThumbnailStrip = true,
        showBottomDivider = true,
        openEditorButtonTag = "create_post_open_photo_editor_button",
        intensitySliderTag = "post_filter_intensity_slider",
        filterItemTagPrefix = "post_filter_option_"
    )
}
