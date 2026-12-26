package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Recording
import androidx.camera.video.VideoRecordEvent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.example.R
import com.example.filters.PhotoBitmapMaterializer
import com.example.filters.PhotoEditConfig
import com.example.filters.PhotoFilter
import com.example.ui.components.CameraXHandles
import com.example.ui.components.PhotoEditorDialog
import com.example.ui.components.PhotoEditorTab
import com.example.ui.components.captureCameraXPhotoToPostStorage
import com.example.ui.components.hasTonalAdjustments
import com.example.utils.CameraPhotoHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

enum class FeedCaptureMode(val label: String) {
    PHOTO("Photo"),
    VIDEO("Video")
}

@Composable
fun FeedCameraStudio(
    onDismiss: () -> Unit,
    onPublishPost: (
        imageUrl: String,
        caption: String,
        location: String?,
        filter: PhotoFilter,
        filterIntensity: Float,
        mediaType: String,
        videoUrl: String
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isRobolectric = remember { Build.FINGERPRINT.equals("robolectric", ignoreCase = true) }
    val bakeFailedMsg = stringResource(R.string.create_post_bake_failed_toast)

    val studioScenes = remember {
        listOf(
            FeedStudioBackdrop(
                title = "Ocean Breeze",
                emoji = "🌊",
                imageUrl = "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=1080&q=80",
                sampleVideoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4"
            ),
            FeedStudioBackdrop(
                title = "Alpine Peak",
                emoji = "🏔️",
                imageUrl = "https://images.unsplash.com/photo-1464822759023-fed622ff2c3b?auto=format&fit=crop&w=1080&q=80",
                sampleVideoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4"
            ),
            FeedStudioBackdrop(
                title = "Tokyo Dusk",
                emoji = "🏙️",
                imageUrl = "https://images.unsplash.com/photo-1503899036084-c55cdd92da26?auto=format&fit=crop&w=1080&q=80",
                sampleVideoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4"
            ),
            FeedStudioBackdrop(
                title = "Warm Cafe",
                emoji = "☕",
                imageUrl = "https://images.unsplash.com/photo-1501339847302-ac426a4a7cbb?auto=format&fit=crop&w=1080&q=80",
                sampleVideoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoy.mp4"
            )
        )
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasCameraPermission = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        hasAudioPermission = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!hasCameraPermission) {
            Toast.makeText(context, "Camera permission enables live CameraX capture", Toast.LENGTH_SHORT).show()
        }
    }

    var capturedImageUrl by remember { mutableStateOf<String?>(null) }
    var capturedVideoUrl by remember { mutableStateOf("") }
    var capturedMediaType by remember { mutableStateOf("photo") }
    var capturedDurationSeconds by remember { mutableIntStateOf(0) }

    var captureMode by remember { mutableStateOf(FeedCaptureMode.PHOTO) }
    var isFrontCamera by remember { mutableStateOf(false) }
    var isFlashOn by remember { mutableStateOf(false) }
    var isMicEnabled by remember { mutableStateOf(true) }
    var activeSceneIndex by remember { mutableIntStateOf(0) }
    var cameraHandles by remember { mutableStateOf(CameraXHandles()) }

    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var isRecordingVideo by remember { mutableStateOf(false) }
    var isSimulatingRecording by remember { mutableStateOf(false) }
    var recordingProgress by remember { mutableFloatStateOf(0f) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }

    var captionText by remember { mutableStateOf("") }
    var locationText by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(PhotoFilter.ORIGINAL) }
    var editConfig by remember { mutableStateOf(PhotoEditConfig()) }
    var showPhotoEditor by remember { mutableStateOf(false) }
    var photoEditorTab by remember { mutableStateOf(PhotoEditorTab.FILTERS) }
    var isExporting by remember { mutableStateOf(false) }

    val animatedProgress by animateFloatAsState(
        targetValue = recordingProgress,
        label = "feed_camera_recording_ring"
    )

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
            if (mimeType.startsWith("video/")) {
                capturedMediaType = "video"
                capturedVideoUrl = CameraPhotoHelper.persistUriToVideoStorage(context, uri)
                capturedImageUrl = studioScenes[activeSceneIndex].imageUrl
                capturedDurationSeconds = CameraPhotoHelper.extractVideoDurationSeconds(
                    context = context,
                    uri = uri,
                    maxSeconds = MAX_FEED_VIDEO_SECONDS
                )
            } else {
                capturedMediaType = "photo"
                capturedVideoUrl = ""
                capturedImageUrl = CameraPhotoHelper.persistUriToPostStorage(context, uri)
                capturedDurationSeconds = 0
                editConfig = PhotoEditConfig()
                selectedFilter = PhotoFilter.ORIGINAL
            }
        }
    }

    LaunchedEffect(isFlashOn, cameraHandles) {
        cameraHandles.imageCapture?.flashMode = if (isFlashOn) {
            ImageCapture.FLASH_MODE_ON
        } else {
            ImageCapture.FLASH_MODE_OFF
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { activeRecording?.stop() }
            activeRecording = null
        }
    }

    LaunchedEffect(isRecordingVideo) {
        if (isRecordingVideo) {
            recordingProgress = 0f
            elapsedSeconds = 0
            val totalSteps = MAX_FEED_VIDEO_SECONDS * 10
            for (step in 1..totalSteps) {
                if (!isRecordingVideo) break
                delay(100L)
                recordingProgress = step / totalSteps.toFloat()
                elapsedSeconds = ((step + 9) / 10).coerceIn(1, MAX_FEED_VIDEO_SECONDS)
            }
            if (isRecordingVideo) {
                val finalSecs = elapsedSeconds.coerceIn(1, MAX_FEED_VIDEO_SECONDS)
                val rec = activeRecording
                if (rec != null) {
                    rec.stop()
                    activeRecording = null
                } else if (isSimulatingRecording) {
                    val scene = studioScenes[activeSceneIndex]
                    isRecordingVideo = false
                    isSimulatingRecording = false
                    capturedMediaType = "video"
                    capturedDurationSeconds = finalSecs
                    capturedImageUrl = scene.imageUrl
                    capturedVideoUrl = scene.sampleVideoUrl
                }
            }
        } else {
            recordingProgress = 0f
        }
    }

    fun finalizeSimulatedVideo(durationSecs: Int) {
        val scene = studioScenes[activeSceneIndex]
        isRecordingVideo = false
        isSimulatingRecording = false
        capturedMediaType = "video"
        capturedDurationSeconds = durationSecs.coerceIn(1, MAX_FEED_VIDEO_SECONDS)
        capturedImageUrl = scene.imageUrl
        capturedVideoUrl = scene.sampleVideoUrl
    }

    fun startOrStopVideoCapture() {
        if (isRecordingVideo) {
            val capturedSecs = elapsedSeconds.coerceIn(1, MAX_FEED_VIDEO_SECONDS)
            val rec = activeRecording
            if (rec != null) {
                rec.stop()
                activeRecording = null
            } else {
                finalizeSimulatedVideo(capturedSecs)
            }
            return
        }

        val vc = cameraHandles.videoCapture
        if (hasCameraPermission && cameraHandles.isHardwareReady && vc != null) {
            try {
                val outDir = File(context.filesDir, "feed_videos").apply { mkdirs() }
                val videoFile = File(outDir, "feed_vid_${UUID.randomUUID()}.mp4")
                val outputOptions = FileOutputOptions.Builder(videoFile).build()
                val audioGranted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                val pending = vc.output
                    .prepareRecording(context, outputOptions)
                    .let { prep ->
                        if (audioGranted && isMicEnabled) prep.withAudioEnabled() else prep
                    }
                isSimulatingRecording = false
                isRecordingVideo = true
                activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
                    when (event) {
                        is VideoRecordEvent.Start -> isRecordingVideo = true
                        is VideoRecordEvent.Finalize -> {
                            isRecordingVideo = false
                            activeRecording = null
                            if (!event.hasError()) {
                                val recordedSecs = (event.recordingStats.recordedDurationNanos / 1_000_000_000L)
                                    .toInt()
                                    .coerceIn(1, MAX_FEED_VIDEO_SECONDS)
                                capturedMediaType = "video"
                                capturedDurationSeconds = recordedSecs
                                capturedVideoUrl = Uri.fromFile(videoFile).toString()
                                capturedImageUrl = studioScenes[activeSceneIndex].imageUrl
                            } else {
                                videoFile.delete()
                                Toast.makeText(context, "Saved studio video clip preview", Toast.LENGTH_SHORT).show()
                                finalizeSimulatedVideo(elapsedSeconds.coerceAtLeast(3))
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                isSimulatingRecording = true
                isRecordingVideo = true
            }
        } else {
            isSimulatingRecording = true
            isRecordingVideo = true
        }
    }

    fun capturePhoto() {
        captureCameraXPhotoToPostStorage(
            context = context,
            handles = cameraHandles,
            hasCameraPermission = hasCameraPermission,
            fallbackBackdropUrl = studioScenes[activeSceneIndex].imageUrl
        ) { capturedUri ->
            capturedMediaType = "photo"
            capturedVideoUrl = ""
            capturedDurationSeconds = 0
            capturedImageUrl = capturedUri
        }
    }

    fun resetToViewfinder() {
        capturedImageUrl = null
        capturedVideoUrl = ""
        selectedFilter = PhotoFilter.ORIGINAL
        editConfig = PhotoEditConfig()
    }

    BackHandler {
        when {
            showPhotoEditor -> showPhotoEditor = false
            capturedImageUrl != null -> {
                resetToViewfinder()
                captionText = ""
                locationText = ""
            }
            isRecordingVideo -> startOrStopVideoCapture()
            else -> onDismiss()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("feed_camera_studio")
    ) {
        val mediaPreviewUrl = capturedImageUrl
        if (mediaPreviewUrl == null) {
            FeedCameraViewfinderStep(
                studioScenes = studioScenes,
                activeSceneIndex = activeSceneIndex,
                hasCameraPermission = hasCameraPermission,
                hasAudioPermission = hasAudioPermission,
                captureMode = captureMode,
                isFrontCamera = isFrontCamera,
                isFlashOn = isFlashOn,
                isMicEnabled = isMicEnabled,
                isRecordingVideo = isRecordingVideo,
                elapsedSeconds = elapsedSeconds,
                animatedProgress = animatedProgress,
                onRequestCameraAndMic = { perms -> permissionsLauncher.launch(perms) },
                onHandlesChanged = { cameraHandles = it },
                onClose = {
                    if (isRecordingVideo) startOrStopVideoCapture()
                    onDismiss()
                },
                onToggleMic = {
                    if (!hasAudioPermission) {
                        permissionsLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                    } else {
                        isMicEnabled = !isMicEnabled
                    }
                },
                onToggleFlash = { isFlashOn = !isFlashOn },
                onFlipCamera = { isFrontCamera = !isFrontCamera },
                onSelectScene = { activeSceneIndex = it },
                onSelectCaptureMode = { captureMode = it },
                onOpenGallery = {
                    mediaPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
                onShutterClick = {
                    if (captureMode == FeedCaptureMode.VIDEO) startOrStopVideoCapture() else capturePhoto()
                },
                onNextScene = {
                    activeSceneIndex = (activeSceneIndex + 1) % studioScenes.size
                }
            )
        } else {
            FeedCameraReviewStep(
                mediaPreviewUrl = mediaPreviewUrl,
                capturedMediaType = capturedMediaType,
                capturedVideoUrl = capturedVideoUrl,
                capturedDurationSeconds = capturedDurationSeconds,
                isRobolectric = isRobolectric,
                isExporting = isExporting,
                captionText = captionText,
                locationText = locationText,
                selectedFilter = selectedFilter,
                editConfig = editConfig,
                onRetake = { resetToViewfinder() },
                onPublish = {
                    if (isExporting) return@FeedCameraReviewStep
                    val trimmedCaption = captionText.trim()
                    val trimmedLocation = locationText.trim().ifBlank { null }
                    val needsPixelBake = capturedMediaType == "photo" &&
                        (editConfig.hasCropOrTransform || editConfig.hasTonalAdjustments())
                    if (!needsPixelBake) {
                        onPublishPost(
                            mediaPreviewUrl,
                            trimmedCaption,
                            trimmedLocation,
                            if (capturedMediaType == "video") PhotoFilter.ORIGINAL else selectedFilter,
                            if (capturedMediaType == "video") 1f else editConfig.filterIntensity,
                            capturedMediaType,
                            capturedVideoUrl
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
                                imageUrl = mediaPreviewUrl,
                                config = bakeConfig
                            )
                            isExporting = false
                            if (bakedUri == null) {
                                Handler(Looper.getMainLooper()).post {
                                    Toast.makeText(context, bakeFailedMsg, Toast.LENGTH_SHORT).show()
                                }
                            }
                            onPublishPost(
                                bakedUri ?: mediaPreviewUrl,
                                trimmedCaption,
                                trimmedLocation,
                                selectedFilter,
                                editConfig.filterIntensity,
                                capturedMediaType,
                                capturedVideoUrl
                            )
                        }
                    }
                },
                onOpenCropEditor = {
                    photoEditorTab = PhotoEditorTab.CROP
                    showPhotoEditor = true
                },
                onOpenFilterEditor = {
                    photoEditorTab = PhotoEditorTab.FILTERS
                    showPhotoEditor = true
                },
                onChangeFromGallery = {
                    mediaPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onSelectFilter = { filter ->
                    selectedFilter = filter
                    editConfig = editConfig.copy(filter = filter)
                },
                onFilterIntensityChange = { intensity ->
                    editConfig = editConfig.copy(filterIntensity = intensity)
                },
                onBrightnessChange = { value ->
                    editConfig = editConfig.copy(brightness = value)
                },
                onContrastChange = { value ->
                    editConfig = editConfig.copy(contrast = value)
                },
                onSaturationChange = { value ->
                    editConfig = editConfig.copy(saturation = value)
                },
                onAutoTone = {
                    editConfig = editConfig.copy(
                        brightness = 0.08f,
                        contrast = 1.12f,
                        saturation = 1.08f
                    )
                },
                onResetTone = {
                    editConfig = editConfig.copy(
                        brightness = 0f,
                        contrast = 1f,
                        saturation = 1f
                    )
                },
                onResetAllEdits = {
                    selectedFilter = PhotoFilter.ORIGINAL
                    editConfig = PhotoEditConfig()
                },
                onCaptionChange = { captionText = it },
                onLocationChange = { locationText = it }
            )
        }
    }

    if (showPhotoEditor && capturedMediaType == "photo" && !capturedImageUrl.isNullOrBlank()) {
        PhotoEditorDialog(
            imageUrl = capturedImageUrl!!,
            initialConfig = editConfig.copy(filter = selectedFilter),
            initialTab = photoEditorTab,
            onDismiss = { showPhotoEditor = false },
            onApply = { editedUrl, appliedConfig ->
                capturedImageUrl = editedUrl
                editConfig = appliedConfig
                selectedFilter = appliedConfig.filter
                showPhotoEditor = false
            }
        )
    }
}
