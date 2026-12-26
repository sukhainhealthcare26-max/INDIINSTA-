package com.example.ui.screens

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.filters.PhotoBitmapMaterializer
import com.example.filters.PhotoEditConfig
import com.example.filters.PhotoFilter
import com.example.filters.PhotoFilterProcessor
import com.example.filters.rememberEditedImageRequest
import com.example.ui.components.CameraXPhotoCaptureModal
import com.example.ui.components.PhotoEditorDialog
import com.example.ui.components.PhotoEditorTab
import com.example.ui.components.hasTonalAdjustments
import com.example.utils.CameraPhotoHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePostSheet(
    onDismiss: () -> Unit,
    onPostCreated: (
        imageUrl: String,
        caption: String,
        location: String?,
        filter: PhotoFilter,
        filterIntensity: Float
    ) -> Unit,
    initialImageUrl: String? = null,
    onOpenCameraXStudio: (() -> Unit)? = null,
    onOpenStoryCamera: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val presets = remember {
        listOf(
            PresetPhoto("Golden Hour", "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=1080&q=80", "Malibu, California"),
            PresetPhoto("Mountain Peak", "https://images.unsplash.com/photo-1464822759023-fed622ff2c3b?auto=format&fit=crop&w=1080&q=80", "Swiss Alps"),
            PresetPhoto("Cozy Coffee", "https://images.unsplash.com/photo-1501339847302-ac426a4a7cbb?auto=format&fit=crop&w=1080&q=80", "Tokyo Café"),
            PresetPhoto("Architecture", "https://images.unsplash.com/photo-1513694203232-719a280e022f?auto=format&fit=crop&w=1080&q=80", "Barcelona"),
            PresetPhoto("Emerald Forest", "https://images.unsplash.com/photo-1448375240586-882707db888b?auto=format&fit=crop&w=1080&q=80", "Black Forest, Germany")
        )
    }

    var selectedImageUrl by remember {
        mutableStateOf(initialImageUrl?.takeIf { it.isNotBlank() } ?: presets.first().url)
    }
    var captionText by remember { mutableStateOf("") }
    var locationText by remember {
        mutableStateOf(if (initialImageUrl.isNullOrBlank()) presets.first().location else "")
    }
    var urlInputMode by remember { mutableStateOf(false) }
    var customUrlInput by remember { mutableStateOf("") }
    var urlError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialImageUrl) {
        if (!initialImageUrl.isNullOrBlank()) {
            selectedImageUrl = initialImageUrl
            locationText = ""
        }
    }

    var selectedFilter by remember { mutableStateOf(PhotoFilter.ORIGINAL) }
    var filterIntensity by remember { mutableFloatStateOf(1f) }
    var editConfig by remember { mutableStateOf(PhotoEditConfig()) }
    var compareOriginal by remember { mutableStateOf(false) }
    var showPhotoEditor by remember { mutableStateOf(false) }
    var photoEditorTab by remember { mutableStateOf(PhotoEditorTab.FILTERS) }
    var showInlineCameraX by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }

    val invalidUrlMsg = stringResource(R.string.create_post_url_invalid)
    val bakeFailedMsg = stringResource(R.string.create_post_bake_failed_toast)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let { pickedUri ->
            val wasPresetLocation = presets.any { it.url == selectedImageUrl && it.location == locationText }
            selectedImageUrl = CameraPhotoHelper.persistUriToPostStorage(context, pickedUri)
            if (wasPresetLocation) locationText = ""
            editConfig = PhotoEditConfig()
            selectedFilter = PhotoFilter.ORIGINAL
            filterIntensity = 1f
            compareOriginal = false
        }
    }

    val cropOnlyConfig = if (compareOriginal) {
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
    val previewRequest = rememberEditedImageRequest(
        imageUrl = selectedImageUrl,
        config = cropOnlyConfig
    )
    val effectiveColorConfig = if (compareOriginal) {
        PhotoEditConfig()
    } else {
        editConfig.copy(
            filter = selectedFilter,
            filterIntensity = filterIntensity
        )
    }
    val previewColorFilter = remember(
        effectiveColorConfig.filter,
        effectiveColorConfig.filterIntensity,
        effectiveColorConfig.brightness,
        effectiveColorConfig.contrast,
        effectiveColorConfig.saturation
    ) {
        if (effectiveColorConfig.hasColorAdjustments) {
            ColorFilter.colorMatrix(PhotoFilterProcessor.createComposeColorMatrix(effectiveColorConfig))
        } else {
            null
        }
    }

    BackHandler(enabled = !isExporting) {
        when {
            showInlineCameraX -> showInlineCameraX = false
            showPhotoEditor -> showPhotoEditor = false
            urlInputMode -> {
                urlInputMode = false
                urlError = null
            }
            else -> onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isExporting) onDismiss() },
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = modifier.imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .testTag("create_post_sheet")
        ) {
            CreatePostHeaderBar(
                canShare = selectedImageUrl.isNotBlank(),
                isExporting = isExporting,
                onDismiss = onDismiss,
                onShare = {
                    if (selectedImageUrl.isBlank() || isExporting) return@CreatePostHeaderBar
                    val trimmedCaption = captionText.trim()
                    val trimmedLocation = locationText.trim().ifBlank { null }
                    val needsPixelBake = editConfig.hasCropOrTransform || editConfig.hasTonalAdjustments()
                    if (!needsPixelBake) {
                        onPostCreated(
                            selectedImageUrl,
                            trimmedCaption,
                            trimmedLocation,
                            selectedFilter,
                            filterIntensity
                        )
                    } else {
                        isExporting = true
                        scope.launch {
                            val bakeConfig = editConfig.copy(
                                filter = PhotoFilter.ORIGINAL,
                                filterIntensity = 1f
                            )
                            val bakedUri = PhotoBitmapMaterializer.materializeEditedBitmap(
                                context = context,
                                imageUrl = selectedImageUrl,
                                config = bakeConfig
                            )
                            isExporting = false
                            if (bakedUri == null) {
                                Handler(Looper.getMainLooper()).post {
                                    Toast.makeText(context, bakeFailedMsg, Toast.LENGTH_SHORT).show()
                                }
                            }
                            onPostCreated(
                                bakedUri ?: selectedImageUrl,
                                trimmedCaption,
                                trimmedLocation,
                                selectedFilter,
                                filterIntensity
                            )
                        }
                    }
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                CreatePostPreviewCard(
                    selectedImageUrl = selectedImageUrl,
                    previewRequest = previewRequest,
                    selectedFilter = selectedFilter,
                    filterIntensity = filterIntensity,
                    editConfig = editConfig,
                    previewColorFilter = previewColorFilter,
                    compareOriginal = compareOriginal,
                    onToggleCompare = { compareOriginal = !compareOriginal },
                    onPickFromGallery = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onOpenCropEditor = {
                        photoEditorTab = PhotoEditorTab.CROP
                        showPhotoEditor = true
                    }
                )

                CreatePostFilterStudioSection(
                    selectedImageUrl = selectedImageUrl,
                    selectedFilter = selectedFilter,
                    filterIntensity = filterIntensity,
                    editConfig = editConfig,
                    onSelectFilter = { filter ->
                        selectedFilter = filter
                        editConfig = editConfig.copy(filter = filter)
                        compareOriginal = false
                    },
                    onIntensityChanged = { value ->
                        filterIntensity = value
                        editConfig = editConfig.copy(filterIntensity = value)
                        compareOriginal = false
                    },
                    onBrightnessChanged = { value ->
                        editConfig = editConfig.copy(brightness = value)
                        compareOriginal = false
                    },
                    onContrastChanged = { value ->
                        editConfig = editConfig.copy(contrast = value)
                        compareOriginal = false
                    },
                    onSaturationChanged = { value ->
                        editConfig = editConfig.copy(saturation = value)
                        compareOriginal = false
                    },
                    onAutoTone = {
                        editConfig = editConfig.copy(
                            brightness = 0.08f,
                            contrast = 1.12f,
                            saturation = 1.08f
                        )
                        compareOriginal = false
                    },
                    onResetTone = {
                        editConfig = editConfig.copy(
                            brightness = 0f,
                            contrast = 1f,
                            saturation = 1f
                        )
                        compareOriginal = false
                    },
                    onReset = {
                        selectedFilter = PhotoFilter.ORIGINAL
                        filterIntensity = 1f
                        editConfig = PhotoEditConfig()
                        compareOriginal = false
                    },
                    onOpenEditor = {
                        photoEditorTab = PhotoEditorTab.FILTERS
                        showPhotoEditor = true
                    }
                )

                CreatePostMediaSourceSection(
                    presets = presets,
                    selectedImageUrl = selectedImageUrl,
                    urlInputMode = urlInputMode,
                    customUrlInput = customUrlInput,
                    urlError = urlError,
                    onOpenCameraXStudio = onOpenCameraXStudio,
                    onOpenStoryCamera = onOpenStoryCamera,
                    onCapturePhotoClick = { showInlineCameraX = true },
                    onChooseGalleryClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onToggleUrlInput = {
                        urlInputMode = !urlInputMode
                        urlError = null
                    },
                    onCustomUrlChange = {
                        customUrlInput = it
                        urlError = null
                    },
                    onApplyCustomUrl = {
                        val candidate = customUrlInput.trim()
                        val isSupportedUri = candidate.startsWith("https://", ignoreCase = true) ||
                            candidate.startsWith("http://", ignoreCase = true) ||
                            candidate.startsWith("file://", ignoreCase = true) ||
                            candidate.startsWith("content://", ignoreCase = true)
                        if (isSupportedUri) {
                            selectedImageUrl = candidate
                            editConfig = PhotoEditConfig()
                            selectedFilter = PhotoFilter.ORIGINAL
                            filterIntensity = 1f
                            compareOriginal = false
                            urlInputMode = false
                            urlError = null
                        } else {
                            urlError = invalidUrlMsg
                        }
                    },
                    onSelectPreset = { preset ->
                        selectedImageUrl = preset.url
                        locationText = preset.location
                        editConfig = PhotoEditConfig()
                        selectedFilter = PhotoFilter.ORIGINAL
                        filterIntensity = 1f
                        compareOriginal = false
                    }
                )

                CreatePostCaptionAndLocationSection(
                    captionText = captionText,
                    locationText = locationText,
                    onCaptionChange = { captionText = it },
                    onLocationChange = { locationText = it }
                )
            }
        }
    }

    if (showInlineCameraX) {
        CameraXPhotoCaptureModal(
            onDismiss = { showInlineCameraX = false },
            onPhotoCaptured = { capturedUri ->
                val wasPresetLocation = presets.any { it.url == selectedImageUrl && it.location == locationText }
                selectedImageUrl = capturedUri
                if (wasPresetLocation) locationText = ""
                editConfig = PhotoEditConfig()
                selectedFilter = PhotoFilter.ORIGINAL
                filterIntensity = 1f
                compareOriginal = false
                showInlineCameraX = false
            }
        )
    }

    if (showPhotoEditor && selectedImageUrl.isNotBlank()) {
        PhotoEditorDialog(
            imageUrl = selectedImageUrl,
            initialConfig = editConfig.copy(
                filter = selectedFilter,
                filterIntensity = filterIntensity
            ),
            initialTab = photoEditorTab,
            onDismiss = { showPhotoEditor = false },
            onApply = { editedUrl, appliedConfig ->
                selectedImageUrl = editedUrl
                editConfig = appliedConfig
                selectedFilter = appliedConfig.filter
                filterIntensity = appliedConfig.filterIntensity
                compareOriginal = false
                showPhotoEditor = false
            }
        )
    }
}
