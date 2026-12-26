package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.filters.CropAspectRatio
import com.example.filters.FilterCategory
import com.example.filters.PhotoBitmapMaterializer
import com.example.filters.PhotoEditConfig
import com.example.filters.PhotoFilter
import com.example.filters.PhotoFilterProcessor
import com.example.ui.theme.IgBlue
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class PhotoEditorTab(val label: String) {
    FILTERS("Filters"),
    CROP("Crop")
}

private val EditorDarkBg = Color(0xFF0E0F13)
private val EditorPanelBg = Color(0xFF171920)
private val EditorBorderColor = Color(0xFF2B2F3A)

/**
 * Full-screen darkroom photo editor allowing users to apply color filters,
 * tonal adjustments (intensity, brightness, contrast, saturation), and
 * aspect-ratio cropping / zoom / pan / 90° rotation before posting to the feed.
 */
@Composable
fun PhotoEditorDialog(
    imageUrl: String,
    initialConfig: PhotoEditConfig = PhotoEditConfig(),
    initialTab: PhotoEditorTab = PhotoEditorTab.FILTERS,
    onDismiss: () -> Unit,
    onApply: (editedImageUrl: String, appliedConfig: PhotoEditConfig) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var config by remember(imageUrl, initialConfig) { mutableStateOf(initialConfig) }
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var compareOriginal by remember { mutableStateOf(false) }
    var isApplying by remember { mutableStateOf(false) }
    var naturalAspectRatio by remember { mutableFloatStateOf(1f) }
    var previewFrameSize by remember { mutableStateOf(IntSize.Zero) }

    BackHandler(enabled = !isApplying) {
        onDismiss()
    }

    val effectiveConfig = if (compareOriginal) PhotoEditConfig() else config
    val colorMatrix = remember(
        effectiveConfig.filter,
        effectiveConfig.filterIntensity,
        effectiveConfig.brightness,
        effectiveConfig.contrast,
        effectiveConfig.saturation
    ) {
        if (effectiveConfig.hasColorAdjustments) {
            PhotoFilterProcessor.createComposeColorMatrix(effectiveConfig)
        } else {
            null
        }
    }

    val effectiveNaturalRatio = remember(naturalAspectRatio, effectiveConfig.rotationDegrees) {
        val rot = ((effectiveConfig.rotationDegrees % 360) + 360) % 360
        if (rot == 90 || rot == 270) {
            (1f / naturalAspectRatio.coerceIn(0.25f, 4f))
        } else {
            naturalAspectRatio.coerceIn(0.25f, 4f)
        }
    }
    val frameAspectRatio = effectiveConfig.aspectRatio.ratio ?: effectiveNaturalRatio

    Dialog(
        onDismissRequest = { if (!isApplying) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(EditorDarkBg)
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("photo_editor_dialog")
        ) {
            // === Top Darkroom Toolbar ===
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                IconButton(
                    onClick = { if (!isApplying) onDismiss() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("photo_editor_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close photo editor",
                        tint = Color.White
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Edit Photo",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1
                    )
                    if (config.isModified) {
                        val summaryParts = buildList {
                            if (config.aspectRatio != CropAspectRatio.ORIGINAL) {
                                add(config.aspectRatio.label)
                            }
                            if (config.filter != PhotoFilter.ORIGINAL) {
                                add(config.filter.displayName)
                            }
                            val rot = ((config.rotationDegrees % 360) + 360) % 360
                            if (rot != 0) add("${rot}°")
                        }
                        if (summaryParts.isNotEmpty()) {
                            Text(
                                text = summaryParts.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = IgBlue,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (config.isModified && !isApplying) {
                        TextButton(
                            onClick = {
                                config = PhotoEditConfig()
                                compareOriginal = false
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("photo_editor_reset_button")
                        ) {
                            Text(
                                text = "Reset",
                                color = Color.White.copy(alpha = 0.8f),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Button(
                        enabled = !isApplying,
                        onClick = {
                            val needsPixelBake = config.hasCropOrTransform ||
                                abs(config.brightness) > 0.01f ||
                                abs(config.contrast - 1f) > 0.01f ||
                                abs(config.saturation - 1f) > 0.01f
                            if (!needsPixelBake) {
                                onApply(imageUrl, config)
                                return@Button
                            }
                            isApplying = true
                            scope.launch {
                                val bakedUri = PhotoBitmapMaterializer.materializeEditedBitmap(
                                    context = context,
                                    imageUrl = imageUrl,
                                    config = config
                                )
                                isApplying = false
                                if (bakedUri != null) {
                                    onApply(bakedUri, PhotoEditConfig())
                                } else {
                                    onApply(imageUrl, config)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IgBlue,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("photo_editor_apply_button")
                    ) {
                        if (isApplying) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Apply", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // === Live Interactive Crop + Color Preview Canvas ===
            BoxWithConstraints(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                val maxW = maxWidth
                val maxH = maxHeight
                val containerRatio = if (maxH.value > 0f) maxW.value / maxH.value else 1f
                val viewportModifier = if (frameAspectRatio > containerRatio) {
                    Modifier.fillMaxWidth().aspectRatio(frameAspectRatio)
                } else {
                    Modifier.fillMaxSize().aspectRatio(frameAspectRatio, matchHeightConstraintsFirst = true)
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = viewportModifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black)
                        .border(1.5.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                        .onSizeChanged { previewFrameSize = it }
                        .pointerInput(activeTab) {
                            detectTransformGestures { _, pan, zoomChange, _ ->
                                val w = previewFrameSize.width.coerceAtLeast(1).toFloat()
                                val h = previewFrameSize.height.coerceAtLeast(1).toFloat()
                                val nextZoom = (config.zoom * zoomChange).coerceIn(1f, 3f)
                                val nextPanX = (config.panX + (pan.x / (w * 0.4f))).coerceIn(-1f, 1f)
                                val nextPanY = (config.panY + (pan.y / (h * 0.4f))).coerceIn(-1f, 1f)
                                config = config.copy(
                                    zoom = nextZoom,
                                    panX = nextPanX,
                                    panY = nextPanY
                                )
                            }
                        }
                        .pointerInput(activeTab) {
                            detectTapGestures(
                                onDoubleTap = {
                                    config = config.copy(zoom = 1f, panX = 0f, panY = 0f)
                                }
                            )
                        }
                        .testTag("photo_editor_preview_stage")
                ) {
                    val maxTransX = (previewFrameSize.width * (effectiveConfig.zoom - 1f) * 0.35f) +
                        (previewFrameSize.width * 0.14f)
                    val maxTransY = (previewFrameSize.height * (effectiveConfig.zoom - 1f) * 0.35f) +
                        (previewFrameSize.height * 0.14f)

                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(imageUrl)
                            .allowHardware(false)
                            .crossfade(false)
                            .build(),
                        contentDescription = "Photo editor preview",
                        contentScale = ContentScale.Crop,
                        colorFilter = colorMatrix?.let { ColorFilter.colorMatrix(it) },
                        onSuccess = { result ->
                            val drawable = result.result.drawable
                            val w = drawable.intrinsicWidth
                            val h = drawable.intrinsicHeight
                            if (w > 0 && h > 0) {
                                naturalAspectRatio = w.toFloat() / h.toFloat()
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = effectiveConfig.zoom
                                scaleY = effectiveConfig.zoom
                                rotationZ = effectiveConfig.rotationDegrees.toFloat()
                                translationX = effectiveConfig.panX * maxTransX
                                translationY = effectiveConfig.panY * maxTransY
                            }
                    )

                    // Rule-of-thirds crop grid overlay
                    if (activeTab == PhotoEditorTab.CROP || config.hasCropOrTransform) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val gridColor = Color.White.copy(alpha = 0.45f)
                            val strokeW = 1.dp.toPx()
                            val thirdW = size.width / 3f
                            val thirdH = size.height / 3f

                            drawLine(gridColor, Offset(thirdW, 0f), Offset(thirdW, size.height), strokeW)
                            drawLine(gridColor, Offset(thirdW * 2f, 0f), Offset(thirdW * 2f, size.height), strokeW)
                            drawLine(gridColor, Offset(0f, thirdH), Offset(size.width, thirdH), strokeW)
                            drawLine(gridColor, Offset(0f, thirdH * 2f), Offset(size.width, thirdH * 2f), strokeW)

                            // Crisp corner handles
                            val bracket = 18.dp.toPx()
                            val bracketStroke = 2.5.dp.toPx()
                            val c = Color.White
                            // Top-left
                            drawLine(c, Offset(0f, 0f), Offset(bracket, 0f), bracketStroke)
                            drawLine(c, Offset(0f, 0f), Offset(0f, bracket), bracketStroke)
                            // Top-right
                            drawLine(c, Offset(size.width - bracket, 0f), Offset(size.width, 0f), bracketStroke)
                            drawLine(c, Offset(size.width, 0f), Offset(size.width, bracket), bracketStroke)
                            // Bottom-left
                            drawLine(c, Offset(0f, size.height), Offset(bracket, size.height), bracketStroke)
                            drawLine(c, Offset(0f, size.height - bracket), Offset(0f, size.height), bracketStroke)
                            // Bottom-right
                            drawLine(c, Offset(size.width - bracket, size.height), Offset(size.width, size.height), bracketStroke)
                            drawLine(c, Offset(size.width, size.height - bracket), Offset(size.width, size.height), bracketStroke)
                        }
                    }

                    // Before/After Compare Button (top-right inside stage)
                    if (config.isModified) {
                        Surface(
                            onClick = { compareOriginal = !compareOriginal },
                            shape = RoundedCornerShape(20.dp),
                            color = if (compareOriginal) IgBlue else Color.Black.copy(alpha = 0.72f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .heightIn(min = 48.dp)
                                .testTag("photo_editor_compare_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Compare,
                                    contentDescription = "Compare original",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (compareOriginal) "Original" else "Compare",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    // Crop gesture hint pill when Crop tab is active
                    if (activeTab == PhotoEditorTab.CROP) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black.copy(alpha = 0.65f))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "Pinch or drag to frame",
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // === Bottom Editor Controls Panel ===
            Surface(
                color = EditorPanelBg,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                border = BorderStroke(1.dp, EditorBorderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxWidth()
                ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .padding(top = 10.dp, bottom = 14.dp)
                ) {
                    // Mode Tabs: Filters vs Crop
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        EditorModeTabButton(
                            selected = activeTab == PhotoEditorTab.FILTERS,
                            icon = Icons.Default.AutoFixHigh,
                            label = "Filters & Tone",
                            testTag = "photo_editor_tab_filters",
                            onClick = { activeTab = PhotoEditorTab.FILTERS },
                            modifier = Modifier.weight(1f)
                        )
                        EditorModeTabButton(
                            selected = activeTab == PhotoEditorTab.CROP,
                            icon = Icons.Default.Crop,
                            label = "Crop & Rotate",
                            testTag = "photo_editor_tab_crop",
                            onClick = { activeTab = PhotoEditorTab.CROP },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = EditorBorderColor)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(top = 10.dp)
                    ) {
                        when (activeTab) {
                            PhotoEditorTab.FILTERS -> {
                                FiltersAndAdjustmentsPanel(
                                    imageUrl = imageUrl,
                                    config = config,
                                    onConfigChange = {
                                        config = it
                                        compareOriginal = false
                                    }
                                )
                            }
                            PhotoEditorTab.CROP -> {
                                CropAndTransformPanel(
                                    config = config,
                                    onConfigChange = {
                                        config = it
                                        compareOriginal = false
                                    }
                                )
                            }
                        }
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun EditorModeTabButton(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) IgBlue.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) IgBlue else Color.White.copy(alpha = 0.14f)
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) IgBlue else Color.White.copy(alpha = 0.8f),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (selected) Color.White else Color.White.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FiltersAndAdjustmentsPanel(
    imageUrl: String,
    config: PhotoEditConfig,
    onConfigChange: (PhotoEditConfig) -> Unit
) {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf(FilterCategory.ALL) }
    val visibleFilters = remember(selectedCategory) { PhotoFilter.forCategory(selectedCategory) }

    Column(modifier = Modifier.fillMaxWidth()) {
        FilterCategoryChipBar(
            selectedCategory = selectedCategory,
            onSelectCategory = { selectedCategory = it },
            darkSurface = true,
            tagPrefix = "photo_editor_category_",
            modifier = Modifier.padding(bottom = 8.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("photo_editor_filter_strip")
        ) {
            items(visibleFilters, key = { it.id }) { filter ->
                val isSelected = config.filter == filter
                val previewMatrix = remember(filter) {
                    if (filter == PhotoFilter.ORIGINAL) null
                    else PhotoFilterProcessor.createComposeColorMatrix(filter, 1f)
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(72.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            onConfigChange(config.copy(filter = filter))
                        }
                        .padding(vertical = 2.dp)
                        .testTag("photo_editor_filter_${filter.id}")
                ) {
                    Box(
                        contentAlignment = Alignment.BottomEnd,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) IgBlue else EditorBorderColor,
                                shape = RoundedCornerShape(10.dp)
                            )
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(imageUrl)
                                .allowHardware(false)
                                .build(),
                            contentDescription = "${filter.displayName} filter",
                            contentScale = ContentScale.Crop,
                            colorFilter = previewMatrix?.let { ColorFilter.colorMatrix(it) },
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .padding(3.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.6f))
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
                        color = if (isSelected) IgBlue else Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            if (config.filter != PhotoFilter.ORIGINAL) {
                AdjustmentSliderRow(
                    label = "Filter Strength",
                    valueText = "${(config.filterIntensity * 100).roundToInt()}%",
                    value = config.filterIntensity,
                    valueRange = 0.1f..1f,
                    testTag = "photo_editor_intensity_slider",
                    onValueChange = { onConfigChange(config.copy(filterIntensity = it)) }
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    tint = IgBlue,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Color Adjustments",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White.copy(alpha = 0.9f)
                )
            }

            AdjustmentSliderRow(
                label = "Brightness",
                valueText = "${(config.brightness * 100).roundToInt()}",
                value = config.brightness,
                valueRange = -0.6f..0.6f,
                testTag = "photo_editor_brightness_slider",
                onValueChange = { onConfigChange(config.copy(brightness = it)) }
            )
            AdjustmentSliderRow(
                label = "Contrast",
                valueText = "${(config.contrast * 100).roundToInt()}%",
                value = config.contrast,
                valueRange = 0.6f..1.6f,
                testTag = "photo_editor_contrast_slider",
                onValueChange = { onConfigChange(config.copy(contrast = it)) }
            )
            AdjustmentSliderRow(
                label = "Saturation",
                valueText = "${(config.saturation * 100).roundToInt()}%",
                value = config.saturation,
                valueRange = 0f..1.8f,
                testTag = "photo_editor_saturation_slider",
                onValueChange = { onConfigChange(config.copy(saturation = it)) }
            )
        }
    }
}

@Composable
private fun CropAndTransformPanel(
    config: PhotoEditConfig,
    onConfigChange: (PhotoEditConfig) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = "Aspect Ratio",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White.copy(alpha = 0.9f)
        )
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(CropAspectRatio.entries, key = { it.id }) { ratio ->
                val selected = config.aspectRatio == ratio
                FilterChip(
                    selected = selected,
                    onClick = { onConfigChange(config.copy(aspectRatio = ratio)) },
                    label = {
                        Text(
                            text = ratio.label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = IgBlue,
                        selectedLabelColor = Color.White,
                        containerColor = Color.White.copy(alpha = 0.08f),
                        labelColor = Color.White.copy(alpha = 0.85f)
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("photo_editor_aspect_${ratio.id}")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        AdjustmentSliderRow(
            label = "Crop Zoom",
            valueText = String.format("%.1fx", config.zoom),
            value = config.zoom,
            valueRange = 1f..3f,
            testTag = "photo_editor_zoom_slider",
            onValueChange = { onConfigChange(config.copy(zoom = it)) }
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = {
                    val nextDeg = (config.rotationDegrees + 90) % 360
                    onConfigChange(config.copy(rotationDegrees = nextDeg))
                },
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("photo_editor_rotate_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.RotateRight,
                    contentDescription = "Rotate 90 degrees",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Rotate 90°", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = {
                    onConfigChange(
                        config.copy(
                            aspectRatio = CropAspectRatio.ORIGINAL,
                            zoom = 1f,
                            panX = 0f,
                            panY = 0f,
                            rotationDegrees = 0
                        )
                    )
                },
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("photo_editor_center_crop_button")
            ) {
                Icon(
                    imageVector = Icons.Default.CenterFocusStrong,
                    contentDescription = "Center crop",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Reset Crop", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun AdjustmentSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.8f)
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = IgBlue
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = IgBlue,
                activeTrackColor = IgBlue,
                inactiveTrackColor = Color.White.copy(alpha = 0.2f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}
