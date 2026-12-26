package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.filters.FilterCategory
import com.example.filters.PhotoEditConfig
import com.example.filters.PhotoFilter
import com.example.filters.rememberFilteredImageRequest
import com.example.ui.theme.IgBlue
import kotlin.math.abs
import kotlin.math.roundToInt

enum class PostStudioToolTab {
    FILTERS,
    ADJUST
}

fun PhotoEditConfig.hasTonalAdjustments(): Boolean =
    abs(brightness) > 0.01f ||
        abs(contrast - 1f) > 0.01f ||
        abs(saturation - 1f) > 0.01f

fun formatBrightnessLabel(brightness: Float): String {
    val pct = (brightness * 100).roundToInt()
    return when {
        pct > 0 -> "+$pct"
        else -> "$pct"
    }
}

fun formatContrastLabel(contrast: Float): String = "${(contrast * 100).roundToInt()}%"

fun formatSaturationLabel(saturation: Float): String = "${(saturation * 100).roundToInt()}%"

fun formatActiveAdjustmentBadgeText(
    filter: PhotoFilter,
    filterIntensity: Float,
    config: PhotoEditConfig,
    adjustedLabel: String,
    tunedSuffix: String
): String {
    val hasFilter = filter != PhotoFilter.ORIGINAL
    val hasTonal = config.hasTonalAdjustments()
    return when {
        hasFilter && hasTonal ->
            "${filter.badgeEmoji} ${filter.displayName} • ${(filterIntensity * 100).roundToInt()}% • $tunedSuffix"
        hasFilter ->
            "${filter.badgeEmoji} ${filter.displayName} • ${(filterIntensity * 100).roundToInt()}%"
        hasTonal ->
            "🎛️ $adjustedLabel • B ${formatBrightnessLabel(config.brightness)} • C ${formatContrastLabel(config.contrast)}"
        else -> ""
    }
}

@Composable
fun PostPhotoAdjustmentsSection(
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
    onResetAll: () -> Unit,
    onOpenEditor: () -> Unit,
    modifier: Modifier = Modifier,
    useThumbnailStrip: Boolean = true,
    showBottomDivider: Boolean = true,
    openEditorButtonTag: String = "create_post_open_photo_editor_button",
    intensitySliderTag: String = "post_filter_intensity_slider",
    filterItemTagPrefix: String = "post_filter_option_"
) {
    var activeTab by remember { mutableStateOf(PostStudioToolTab.FILTERS) }
    var selectedCategory by remember { mutableStateOf(FilterCategory.ALL) }
    val visibleFilters = remember(selectedCategory) { PhotoFilter.forCategory(selectedCategory) }
    val hasTonal = editConfig.hasTonalAdjustments()
    val hasAnyEdits = selectedFilter != PhotoFilter.ORIGINAL || editConfig.isModified

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(vertical = 10.dp)
            .testTag("post_filter_studio_section")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (activeTab == PostStudioToolTab.FILTERS) {
                        Icons.Default.AutoFixHigh
                    } else {
                        Icons.Default.Tune
                    },
                    contentDescription = null,
                    tint = IgBlue,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(
                        if (activeTab == PostStudioToolTab.FILTERS) R.string.create_post_filters_title
                        else R.string.post_studio_tab_adjust
                    ),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (activeTab == PostStudioToolTab.FILTERS && selectedFilter != PhotoFilter.ORIGINAL) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "• ${selectedFilter.description}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (hasAnyEdits) {
                    TextButton(
                        onClick = onResetAll,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("post_filter_reset_button")
                    ) {
                        Text(
                            text = stringResource(R.string.create_post_reset),
                            color = IgBlue,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (selectedImageUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = onOpenEditor,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag(openEditorButtonTag)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = stringResource(R.string.create_post_open_editor_desc),
                            tint = IgBlue,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.create_post_edit_crop),
                            color = IgBlue,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            StudioModePillTab(
                label = stringResource(R.string.post_studio_tab_filters),
                icon = Icons.Default.AutoFixHigh,
                selected = activeTab == PostStudioToolTab.FILTERS,
                hasActiveBadge = selectedFilter != PhotoFilter.ORIGINAL,
                onClick = { activeTab = PostStudioToolTab.FILTERS },
                modifier = Modifier
                    .weight(1f)
                    .testTag("post_studio_tab_filters")
            )
            StudioModePillTab(
                label = stringResource(R.string.post_studio_tab_adjust),
                icon = Icons.Default.Tune,
                selected = activeTab == PostStudioToolTab.ADJUST,
                hasActiveBadge = hasTonal,
                onClick = { activeTab = PostStudioToolTab.ADJUST },
                modifier = Modifier
                    .weight(1f)
                    .testTag("post_studio_tab_adjust")
            )
        }

        if (activeTab == PostStudioToolTab.FILTERS) {
            FilterCategoryChipBar(
                selectedCategory = selectedCategory,
                onSelectCategory = { selectedCategory = it },
                tagPrefix = "post_filter_category_",
                modifier = Modifier.padding(bottom = 6.dp)
            )
            if (useThumbnailStrip) {
                FilterThumbnailStrip(
                    filters = visibleFilters,
                    selectedImageUrl = selectedImageUrl,
                    selectedFilter = selectedFilter,
                    onSelectFilter = onSelectFilter,
                    itemTagPrefix = filterItemTagPrefix
                )
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("post_filter_strip")
                ) {
                    items(visibleFilters, key = { it.id }) { filter ->
                        val selected = selectedFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectFilter(filter) },
                            label = {
                                Text("${filter.badgeEmoji} ${filter.displayName}", fontSize = 12.sp)
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = IgBlue,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("$filterItemTagPrefix${filter.id}")
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = selectedFilter != PhotoFilter.ORIGINAL,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.create_post_intensity),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${(filterIntensity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = IgBlue
                        )
                    }
                    Slider(
                        value = filterIntensity,
                        onValueChange = onIntensityChanged,
                        valueRange = 0.1f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = IgBlue,
                            activeTrackColor = IgBlue
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(intensitySliderTag)
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("post_adjustments_panel")
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                ) {
                    Surface(
                        onClick = onAutoTone,
                        shape = RoundedCornerShape(10.dp),
                        color = IgBlue.copy(alpha = 0.12f),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("post_adjust_auto_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoFixHigh,
                                contentDescription = null,
                                tint = IgBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.post_adjust_auto_enhance),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = IgBlue
                            )
                        }
                    }

                    if (hasTonal) {
                        Surface(
                            onClick = onResetTone,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("post_adjust_reset_tone_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.post_adjust_reset_tone),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                PostTonalSliderRow(
                    label = stringResource(R.string.post_adjust_brightness),
                    valueText = formatBrightnessLabel(editConfig.brightness),
                    icon = Icons.Default.Brightness6,
                    value = editConfig.brightness,
                    valueRange = -0.6f..0.6f,
                    sliderTestTag = "post_brightness_slider",
                    valueTestTag = "post_brightness_value",
                    onValueChange = onBrightnessChanged
                )

                PostTonalSliderRow(
                    label = stringResource(R.string.post_adjust_contrast),
                    valueText = formatContrastLabel(editConfig.contrast),
                    icon = Icons.Default.Contrast,
                    value = editConfig.contrast,
                    valueRange = 0.6f..1.6f,
                    sliderTestTag = "post_contrast_slider",
                    valueTestTag = "post_contrast_value",
                    onValueChange = onContrastChanged
                )

                PostTonalSliderRow(
                    label = stringResource(R.string.post_adjust_saturation),
                    valueText = formatSaturationLabel(editConfig.saturation),
                    icon = Icons.Default.Palette,
                    value = editConfig.saturation,
                    valueRange = 0f..1.8f,
                    sliderTestTag = "post_saturation_slider",
                    valueTestTag = "post_saturation_value",
                    onValueChange = onSaturationChanged
                )
            }
        }
    }
    if (showBottomDivider) {
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun StudioModePillTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    hasActiveBadge: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) IgBlue else MaterialTheme.colorScheme.surface,
        tonalElevation = if (selected) 0.dp else 1.dp,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
            )
            if (hasActiveBadge) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (selected) Color.White else IgBlue)
                )
            }
        }
    }
}

@Composable
private fun FilterThumbnailStrip(
    filters: List<PhotoFilter>,
    selectedImageUrl: String,
    selectedFilter: PhotoFilter,
    onSelectFilter: (PhotoFilter) -> Unit,
    itemTagPrefix: String
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("post_filter_strip")
    ) {
        items(filters, key = { it.id }) { filter ->
            val isSelected = selectedFilter == filter
            val borderColor by animateColorAsState(
                targetValue = if (isSelected) IgBlue else Color.Transparent,
                label = "filter_border_anim"
            )
            val thumbRequest = rememberFilteredImageRequest(
                imageUrl = selectedImageUrl,
                filter = filter,
                intensity = 1f
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(72.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectFilter(filter) }
                    .padding(vertical = 2.dp)
                    .testTag("$itemTagPrefix${filter.id}")
            ) {
                Box(
                    contentAlignment = Alignment.BottomEnd,
                    modifier = Modifier
                        .size(66.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) borderColor else MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(10.dp)
                        )
                ) {
                    AsyncImage(
                        model = thumbRequest,
                        contentDescription = "${filter.displayName} filter preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .padding(3.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(text = filter.badgeEmoji, fontSize = 10.sp)
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = filter.displayName,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSelected) IgBlue else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PostTonalSliderRow(
    label: String,
    valueText: String,
    icon: ImageVector,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    sliderTestTag: String,
    valueTestTag: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = IgBlue,
                modifier = Modifier.testTag(valueTestTag)
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = IgBlue,
                activeTrackColor = IgBlue
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(sliderTestTag)
        )
    }
}
