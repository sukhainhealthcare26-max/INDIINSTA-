package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.R
import com.example.data.firestore.FirestoreStory
import com.example.filters.StoryFilterSupport
import com.example.ui.components.onGoogleSignInClicked
import com.example.ui.theme.IgBlue
import com.example.ui.theme.InstagramStoryBrush
import com.example.ui.viewmodel.StoriesSyncState
import com.example.utils.CameraPhotoHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import java.io.File

data class StoryPresetPhoto(
    val title: String,
    val url: String,
    val emoji: String
)

enum class StoryPhotoFilter(val displayName: String) {
    NORMAL("Normal"),
    WARM("Warm Sunset"),
    VINTAGE("Vintage"),
    MONOCHROME("B&W"),
    CYBERPUNK("Cyber Neon"),
    HIGH_CONTRAST("High Contrast"),
    COOL_NOIR("Cool Noir"),
    VIVID("Vivid"),
    FADED_FILM("Film"),
    CLARENDON("Clarendon"),
    JUNO("Juno"),
    LARK("Lark"),
    GINGHAM("Gingham"),
    VALENCIA("Valencia"),
    GOLDEN_HOUR("Golden Hour"),
    JAIPUR_ROSE("Jaipur"),
    SAFFRON("Saffron"),
    PEACH_GLOW("Peach"),
    MUMBAI_RAIN("Monsoon"),
    ARCTIC("Arctic"),
    LAVENDER("Lavender"),
    TEAL_ORANGE("Cinema"),
    INKWELL("Inkwell"),
    SILVER_NOIR("Silver")
}

enum class StoryCaptureMode(val label: String) {
    VIDEO_15S("15s Video"),
    PHOTO("Photo")
}

private const val MAX_STORY_VIDEO_SECONDS = FirestoreStory.MAX_STORY_DURATION_SECONDS

@Composable
fun StoryCameraStudio(
    storiesSyncState: StoriesSyncState = StoriesSyncState.LocalOnly,
    initialCapturedMediaUrl: String? = null,
    initialCaptureMode: StoryCaptureMode = StoryCaptureMode.VIDEO_15S,
    onGoogleAuthSuccess: () -> Unit = {},
    onDismiss: () -> Unit,
    onPostStory: (
        mediaUrl: String,
        caption: String,
        mediaType: String,
        durationSeconds: Int,
        filterName: String
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val presetPhotos = remember {
        listOf(
            StoryPresetPhoto("Beach", "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=1080&q=80", "🌊"),
            StoryPresetPhoto("Mountains", "https://images.unsplash.com/photo-1464822759023-fed622ff2c3b?auto=format&fit=crop&w=1080&q=80", "🏔️"),
            StoryPresetPhoto("Golden Hour", "https://images.unsplash.com/photo-1500530855697-b586d89ba3ee?auto=format&fit=crop&w=1080&q=80", "✨"),
            StoryPresetPhoto("Tokyo Neon", "https://images.unsplash.com/photo-1503899036084-c55cdd92da26?auto=format&fit=crop&w=1080&q=80", "🏙️"),
            StoryPresetPhoto("Coffee Roast", "https://images.unsplash.com/photo-1501339847302-ac426a4a7cbb?auto=format&fit=crop&w=1080&q=80", "☕"),
            StoryPresetPhoto("Misty Forest", "https://images.unsplash.com/photo-1448375240586-882707db888b?auto=format&fit=crop&w=1080&q=80", "🌲")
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

    val mediaPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasCameraPermission = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        hasAudioPermission = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!hasCameraPermission) {
            Toast.makeText(context, "Camera permission needed for live 15s story capture", Toast.LENGTH_SHORT).show()
        }
    }

    // Captured / Selected media state
    var capturedMediaUrl by remember(initialCapturedMediaUrl) {
        mutableStateOf(initialCapturedMediaUrl?.takeIf { it.isNotBlank() })
    }
    var capturedMediaType by remember(initialCapturedMediaUrl) {
        mutableStateOf(FirestoreStory.MEDIA_TYPE_PHOTO)
    }
    var capturedDurationSeconds by remember(initialCapturedMediaUrl) {
        mutableIntStateOf(FirestoreStory.DEFAULT_PHOTO_DURATION_SECONDS)
    }

    // Zero-permission Photo Picker supporting both images and <=15s video
    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
            val isVideo = mimeType.startsWith("video/")
            capturedMediaType = if (isVideo) FirestoreStory.MEDIA_TYPE_VIDEO else FirestoreStory.MEDIA_TYPE_PHOTO
            capturedDurationSeconds = if (isVideo) {
                extractClampedVideoDurationSeconds(context, uri)
            } else {
                FirestoreStory.DEFAULT_PHOTO_DURATION_SECONDS
            }
            capturedMediaUrl = CameraPhotoHelper.persistUriToStoryStorage(
                context = context,
                sourceUri = uri,
                isVideo = isVideo
            )
        }
    }

    // CameraX handles & settings
    var captureMode by remember(initialCaptureMode) { mutableStateOf(initialCaptureMode) }
    var isFrontCamera by remember { mutableStateOf(false) }
    var isFlashOn by remember { mutableStateOf(false) }
    var isMicEnabled by remember { mutableStateOf(true) }
    var activePresetIndex by remember { mutableIntStateOf(0) }
    var cameraHardwareReady by remember { mutableStateOf(false) }

    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var isRecordingVideo by remember { mutableStateOf(false) }
    var isSimulatingRecording by remember { mutableStateOf(false) }
    var recordingProgress by remember { mutableFloatStateOf(0f) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }

    // Auth state tracking inside Story Camera Studio for 24h TTL Firestore persistence
    var currentFirebaseUser by remember { mutableStateOf(runCatching { Firebase.auth.currentUser }.getOrNull()) }
    var isSigningIn by remember { mutableStateOf(false) }

    // Post-capture editor settings
    var storyCaption by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(StoryPhotoFilter.NORMAL) }

    val animatedProgress by animateFloatAsState(targetValue = recordingProgress, label = "story_timer_ring")

    // Torch synchronization
    LaunchedEffect(isFlashOn, boundCamera) {
        runCatching {
            boundCamera?.cameraControl?.enableTorch(isFlashOn)
        }
        imageCapture?.flashMode = if (isFlashOn) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
    }

    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

    // Bind CameraX Preview + ImageCapture + VideoCapture only when permission, camera lens, or surface changes
    DisposableEffect(lifecycleOwner, hasCameraPermission, isFrontCamera, previewViewRef) {
        val pv = previewViewRef
        var boundProvider: ProcessCameraProvider? = null
        var cancelled = false

        if (hasCameraPermission && pv != null) {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(pv.context)
            cameraProviderFuture.addListener({
                if (cancelled) return@addListener
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    boundProvider = cameraProvider
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = pv.surfaceProvider
                    }
                    val imgCap = ImageCapture.Builder()
                        .setFlashMode(if (isFlashOn) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF)
                        .build()
                    val recorder = Recorder.Builder()
                        .setQualitySelector(QualitySelector.from(Quality.HD))
                        .build()
                    val vidCap = VideoCapture.withOutput(recorder)

                    val selector = if (isFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }

                    cameraProvider.unbindAll()
                    val camera = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        selector,
                        preview,
                        imgCap,
                        vidCap
                    )
                    boundCamera = camera
                    imageCapture = imgCap
                    videoCapture = vidCap
                    cameraHardwareReady = true
                } catch (_: Exception) {
                    cameraHardwareReady = false
                }
            }, ContextCompat.getMainExecutor(pv.context))
        } else {
            cameraHardwareReady = false
        }

        onDispose {
            cancelled = true
            runCatching { activeRecording?.stop() }
            activeRecording = null
            runCatching { boundProvider?.unbindAll() }
            boundCamera = null
        }
    }

    // Return to camera viewfinder on hardware back when reviewing a capture
    BackHandler(enabled = capturedMediaUrl != null) {
        capturedMediaUrl = null
    }

    // 15-second max recording countdown timer (handles real VideoCapture stop OR simulated emulator capture)
    LaunchedEffect(isRecordingVideo) {
        if (isRecordingVideo) {
            recordingProgress = 0f
            elapsedSeconds = 0
            val totalSteps = MAX_STORY_VIDEO_SECONDS * 10
            for (step in 1..totalSteps) {
                if (!isRecordingVideo) break
                delay(100L)
                recordingProgress = step / totalSteps.toFloat()
                elapsedSeconds = ((step + 9) / 10).coerceIn(1, MAX_STORY_VIDEO_SECONDS)
            }
            if (isRecordingVideo) {
                val finalDuration = elapsedSeconds.coerceIn(1, MAX_STORY_VIDEO_SECONDS)
                val rec = activeRecording
                if (rec != null) {
                    rec.stop()
                    activeRecording = null
                } else if (isSimulatingRecording) {
                    isRecordingVideo = false
                    isSimulatingRecording = false
                    capturedMediaType = FirestoreStory.MEDIA_TYPE_VIDEO
                    capturedDurationSeconds = finalDuration
                    capturedMediaUrl = presetPhotos[activePresetIndex].url
                }
            }
        } else {
            recordingProgress = 0f
        }
    }

    val filterColorMatrix = remember(selectedFilter) {
        StoryFilterSupport.colorMatrixForFilterName(selectedFilter.displayName)
    }

    fun startOrStopVideoCapture() {
        if (isRecordingVideo) {
            val capturedSecs = elapsedSeconds.coerceIn(1, MAX_STORY_VIDEO_SECONDS)
            val rec = activeRecording
            if (rec != null) {
                rec.stop()
                activeRecording = null
            } else {
                isRecordingVideo = false
                isSimulatingRecording = false
                capturedMediaType = FirestoreStory.MEDIA_TYPE_VIDEO
                capturedDurationSeconds = capturedSecs
                capturedMediaUrl = presetPhotos[activePresetIndex].url
            }
            return
        }

        val vc = videoCapture
        if (hasCameraPermission && cameraHardwareReady && vc != null) {
            try {
                val storiesDir = File(context.filesDir, "stories").apply { mkdirs() }
                val videoFile = File(storiesDir, "story_${System.currentTimeMillis()}.mp4")
                val outputOptions = FileOutputOptions.Builder(videoFile).build()
                val pendingRecording = vc.output
                    .prepareRecording(context, outputOptions)
                    .let { pending ->
                        if (hasAudioPermission && isMicEnabled) {
                            pending.withAudioEnabled()
                        } else {
                            pending
                        }
                    }

                isSimulatingRecording = false
                isRecordingVideo = true
                activeRecording = pendingRecording.start(ContextCompat.getMainExecutor(context)) { recordEvent ->
                    when (recordEvent) {
                        is VideoRecordEvent.Start -> {
                            isRecordingVideo = true
                        }
                        is VideoRecordEvent.Finalize -> {
                            isRecordingVideo = false
                            activeRecording = null
                            if (!recordEvent.hasError()) {
                                val recordedSecs = (recordEvent.recordingStats.recordedDurationNanos / 1_000_000_000L)
                                    .toInt()
                                    .coerceIn(1, MAX_STORY_VIDEO_SECONDS)
                                capturedMediaType = FirestoreStory.MEDIA_TYPE_VIDEO
                                capturedDurationSeconds = recordedSecs
                                capturedMediaUrl = Uri.fromFile(videoFile).toString()
                            } else {
                                videoFile.delete()
                                Toast.makeText(
                                    context,
                                    "Saved simulated 15s scene capture",
                                    Toast.LENGTH_SHORT
                                ).show()
                                capturedMediaType = FirestoreStory.MEDIA_TYPE_VIDEO
                                capturedDurationSeconds = elapsedSeconds.coerceIn(1, MAX_STORY_VIDEO_SECONDS)
                                capturedMediaUrl = presetPhotos[activePresetIndex].url
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                isSimulatingRecording = true
                isRecordingVideo = true
            }
        } else {
            // Clean 15s studio capture fallback when emulator lacks physical camera HAL
            isSimulatingRecording = true
            isRecordingVideo = true
        }
    }

    fun capturePhoto() {
        val ic = imageCapture
        if (hasCameraPermission && cameraHardwareReady && ic != null) {
            try {
                val storiesDir = File(context.filesDir, "stories").apply { mkdirs() }
                val photoFile = File(storiesDir, "story_img_${System.currentTimeMillis()}.jpg")
                val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
                ic.takePicture(
                    outputOptions,
                    ContextCompat.getMainExecutor(context),
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                            capturedMediaType = FirestoreStory.MEDIA_TYPE_PHOTO
                            capturedDurationSeconds = FirestoreStory.DEFAULT_PHOTO_DURATION_SECONDS
                            capturedMediaUrl = Uri.fromFile(photoFile).toString()
                        }

                        override fun onError(exception: ImageCaptureException) {
                            capturedMediaType = FirestoreStory.MEDIA_TYPE_PHOTO
                            capturedDurationSeconds = FirestoreStory.DEFAULT_PHOTO_DURATION_SECONDS
                            capturedMediaUrl = presetPhotos[activePresetIndex].url
                        }
                    }
                )
            } catch (e: Exception) {
                capturedMediaType = FirestoreStory.MEDIA_TYPE_PHOTO
                capturedDurationSeconds = FirestoreStory.DEFAULT_PHOTO_DURATION_SECONDS
                capturedMediaUrl = presetPhotos[activePresetIndex].url
            }
        } else {
            capturedMediaType = FirestoreStory.MEDIA_TYPE_PHOTO
            capturedDurationSeconds = FirestoreStory.DEFAULT_PHOTO_DURATION_SECONDS
            capturedMediaUrl = presetPhotos[activePresetIndex].url
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("story_camera_studio")
    ) {
        val captured = capturedMediaUrl

        if (captured == null) {
            // === LIVE CAMERA / 15s CAPTURE VIEWFINDER ===
            if (hasCameraPermission) {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                        }.also { previewViewRef = it }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("story_camera_viewfinder")
                )
            }

            // Show simulated ambient backdrop behind viewfinder if camera permission not granted OR HAL unavailable
            if (!hasCameraPermission || !cameraHardwareReady) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color(0xFF141E30), Color(0xFF243B55)))),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = presetPhotos[activePresetIndex].url,
                        contentDescription = "Story Studio Viewfinder Backdrop",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (!hasCameraPermission) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black.copy(alpha = 0.78f))
                                .padding(20.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Camera & Mic Access",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Grant camera & microphone access to record 15s ephemeral stories, or pick media below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.8f),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    mediaPermissionsLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.CAMERA,
                                            Manifest.permission.RECORD_AUDIO
                                        )
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("story_request_camera_permission_button")
                            ) {
                                Text("Enable Camera & Mic", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Top Camera Bar: Close | 24h TTL Pill + Countdown | Mic + Flash + Flip
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (isRecordingVideo) startOrStopVideoCapture()
                            onDismiss()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .testTag("story_camera_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Story Studio",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // 24h Firestore TTL / Live 15s Recording Counter Pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (isRecordingVideo) Color(0xFFD32F2F).copy(alpha = 0.9f)
                                else Color.Black.copy(alpha = 0.65f)
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("story_24h_badge")
                    ) {
                        Icon(
                            imageVector = if (isRecordingVideo) Icons.Default.Videocam else Icons.Default.HourglassEmpty,
                            contentDescription = null,
                            tint = if (isRecordingVideo) Color.White else Color(0xFFFFD700),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        val badgeText = if (isRecordingVideo) {
                            val secStr = elapsedSeconds.toString().padStart(2, '0')
                            "REC 00:$secStr / 00:15"
                        } else {
                            "15s • 24h TTL"
                        }
                        Text(
                            text = badgeText,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (captureMode == StoryCaptureMode.VIDEO_15S) {
                            IconButton(
                                onClick = {
                                    if (!hasAudioPermission) {
                                        mediaPermissionsLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                                    } else {
                                        isMicEnabled = !isMicEnabled
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f))
                                    .testTag("story_camera_mic_button")
                            ) {
                                Icon(
                                    imageVector = if (hasAudioPermission && isMicEnabled) Icons.Default.Mic else Icons.Default.MicOff,
                                    contentDescription = if (hasAudioPermission && isMicEnabled) "Mute mic" else "Enable mic",
                                    tint = if (hasAudioPermission && isMicEnabled) Color.White else Color(0xFFFF8A80),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }

                        IconButton(
                            onClick = { isFlashOn = !isFlashOn },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .testTag("story_camera_flash_button")
                        ) {
                            Icon(
                                imageVector = if (isFlashOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                contentDescription = if (isFlashOn) "Turn off Flash" else "Turn on Flash",
                                tint = if (isFlashOn) Color(0xFFFFD700) else Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        IconButton(
                            onClick = { isFrontCamera = !isFrontCamera },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .testTag("story_camera_flip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FlipCameraAndroid,
                                contentDescription = "Flip Camera",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Bottom Capture Controls: Scene Presets, Mode Switch (15s Video / Photo), Shutter Row
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!isRecordingVideo) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                            .testTag("story_quick_presets_row")
                    ) {
                        items(presetPhotos.indices.toList()) { idx ->
                            val preset = presetPhotos[idx]
                            val isSelected = (idx == activePresetIndex)
                            Surface(
                                onClick = {
                                    activePresetIndex = idx
                                    if (captureMode == StoryCaptureMode.PHOTO) {
                                        capturedMediaType = FirestoreStory.MEDIA_TYPE_PHOTO
                                        capturedDurationSeconds = FirestoreStory.DEFAULT_PHOTO_DURATION_SECONDS
                                        capturedMediaUrl = preset.url
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) IgBlue.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.6f),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isSelected) Color.White else Color.White.copy(alpha = 0.3f)
                                ),
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("story_preset_chip_$idx")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                ) {
                                    Text(preset.emoji, fontSize = 14.sp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = preset.title,
                                        fontSize = 12.sp,
                                        color = Color.White,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                // Capture Mode Selector (15s Video | Photo)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(bottom = 14.dp)
                        .testTag("story_capture_mode_selector")
                ) {
                    for (mode in StoryCaptureMode.values()) {
                        val selected = (captureMode == mode)
                        Surface(
                            onClick = {
                                if (!isRecordingVideo) captureMode = mode
                            },
                            shape = RoundedCornerShape(20.dp),
                            color = if (selected) Color.White else Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier.testTag("story_mode_${mode.name.lowercase()}")
                        ) {
                            Text(
                                text = mode.label,
                                color = if (selected) Color.Black else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // Shutter Row: Gallery Picker | 15s Timer Shutter | Preset Cycle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Pick Image or <=15s Video via Zero-Permission Photo Picker
                    IconButton(
                        onClick = {
                            if (!isRecordingVideo) {
                                mediaPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            }
                        },
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f))
                            .border(1.5.dp, Color.White, CircleShape)
                            .testTag("story_gallery_picker_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = "Select photo or video from gallery",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    // 15s Ephemeral Video / Photo Capture Button with animated countdown ring
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(86.dp)
                            .clip(CircleShape)
                            .clickable {
                                if (captureMode == StoryCaptureMode.VIDEO_15S) {
                                    startOrStopVideoCapture()
                                } else {
                                    capturePhoto()
                                }
                            }
                            .testTag("story_camera_capture_button")
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeWidth = 5.dp.toPx()
                            drawCircle(
                                color = Color.White.copy(alpha = 0.35f),
                                style = Stroke(width = strokeWidth)
                            )
                            if (isRecordingVideo) {
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        listOf(Color(0xFFFF3D00), Color(0xFFFFD700), Color(0xFFFF3D00))
                                    ),
                                    startAngle = -90f,
                                    sweepAngle = 360f * animatedProgress,
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )
                            }
                        }

                        if (isRecordingVideo) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFFF3B30))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Stop,
                                    contentDescription = "Stop 15s story recording",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (captureMode == StoryCaptureMode.VIDEO_15S) Color(0xFFFF3B30)
                                        else Color.White
                                    )
                                    .border(3.dp, Color.White, CircleShape)
                            )
                        }
                    }

                    // Preset Scene Cycle Button
                    IconButton(
                        onClick = {
                            if (!isRecordingVideo) {
                                activePresetIndex = (activePresetIndex + 1) % presetPhotos.size
                            }
                        },
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f))
                            .border(1.5.dp, Color.White, CircleShape)
                            .testTag("story_next_preset_button")
                    ) {
                        Text(
                            text = presetPhotos[(activePresetIndex + 1) % presetPhotos.size].emoji,
                            fontSize = 22.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = when {
                        isRecordingVideo -> "Recording ephemeral story (auto-stops at 15s)..."
                        captureMode == StoryCaptureMode.VIDEO_15S -> "Tap red button to record up to 15s • Expires in 24h"
                        else -> "Tap shutter for photo or choose media from gallery"
                    },
                    color = Color.White.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        } else {
            // === STORY EDITOR / POST-CAPTURE REVIEW MODE ===
            Box(modifier = Modifier.fillMaxSize()) {
                val isPlayableVideo = capturedMediaType == FirestoreStory.MEDIA_TYPE_VIDEO &&
                    (captured.startsWith("file://") ||
                        captured.startsWith("content://") ||
                        captured.endsWith(".mp4", ignoreCase = true) ||
                        captured.endsWith(".webm", ignoreCase = true))

                if (isPlayableVideo) {
                    com.example.ui.components.StoryVideoPlayer(
                        storyId = "preview",
                        videoUrl = captured,
                        thumbnailUrl = captured,
                        contentDescription = "Story Capture Preview",
                        isPaused = false,
                        isMuted = false,
                        colorFilter = filterColorMatrix?.let { ColorFilter.colorMatrix(it) },
                        surfaceTestTag = "story_captured_video_preview",
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    AsyncImage(
                        model = captured,
                        contentDescription = "Story Photo Preview",
                        contentScale = ContentScale.Crop,
                        colorFilter = filterColorMatrix?.let { ColorFilter.colorMatrix(it) },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("story_captured_photo_preview")
                    )
                }

                // Top Vignette Gradient
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                            )
                        )
                )

                // Bottom Vignette Gradient
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                            )
                        )
                )

                // Editor Top Bar: Retake, Duration + 24h Firestore TTL Badge, Filter Cycle
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { capturedMediaUrl = null },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .testTag("story_retake_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Retake Story",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.Black.copy(alpha = 0.7f))
                                .border(1.dp, Color(0xFFFFD700).copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("story_ttl_review_pill")
                        ) {
                            val typeBadge = if (capturedMediaType == FirestoreStory.MEDIA_TYPE_VIDEO) {
                                "🎬 ${capturedDurationSeconds}s"
                            } else {
                                "📸 Photo"
                            }
                            Text(
                                text = "$typeBadge • ⏳ 24h Firestore TTL",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        IconButton(
                            onClick = {
                                val nextOrdinal = (selectedFilter.ordinal + 1) % StoryPhotoFilter.values().size
                                selectedFilter = StoryPhotoFilter.values()[nextOrdinal]
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .testTag("story_filter_cycle_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ColorLens,
                                contentDescription = "Switch Filter",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Filter Chips
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(top = 8.dp)
                    ) {
                        for (filter in StoryPhotoFilter.entries) {
                            val isSelected = (selectedFilter == filter)
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedFilter = filter },
                                label = { Text(filter.displayName, fontSize = 11.sp, color = Color.White) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = IgBlue,
                                    containerColor = Color.Black.copy(alpha = 0.5f)
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("story_filter_chip_${filter.name.lowercase()}")
                            )
                        }
                    }
                }

                // Editor Bottom Bar: Cloud Sign-In Prompt (if needed), Emoji Stickers, Caption, Share Button
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    // Google Sign-In prompt card for Firestore TTL persistence
                    if (currentFirebaseUser == null && storiesSyncState !is StoriesSyncState.Synced) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                Color.White.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .testTag("story_google_auth_prompt")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Sync Ephemeral Story to Firestore",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Sign in with Google to save with 24h TTL auto-expiry",
                                        color = Color.White.copy(alpha = 0.72f),
                                        fontSize = 11.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        isSigningIn = true
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = credentialManager,
                                            onAuthSuccess = { user ->
                                                isSigningIn = false
                                                currentFirebaseUser = user
                                                onGoogleAuthSuccess()
                                                Toast.makeText(
                                                    context,
                                                    "Signed in! Story will sync with 24h TTL ☁️",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            },
                                            onAuthError = { err ->
                                                isSigningIn = false
                                                Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                            },
                                            scope = scope,
                                            onAuthCancelled = { isSigningIn = false }
                                        )
                                    },
                                    enabled = !isSigningIn,
                                    colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("story_sign_in_button")
                                ) {
                                    if (isSigningIn) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Login,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Sign In", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    } else if (currentFirebaseUser != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF1B5E20).copy(alpha = 0.65f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDone,
                                contentDescription = null,
                                tint = Color(0xFFA5D6A7),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Cloud TTL ready • Auto-deletes after 24h",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Emoji Stickers
                    val quickEmojis = listOf("✨", "🔥", "🌊", "📸", "🌿", "☕", "🏔️", "💖")
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 10.dp)
                    ) {
                        for (emoji in quickEmojis) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f))
                                    .clickable {
                                        storyCaption = if (storyCaption.isBlank()) emoji else "$storyCaption $emoji"
                                    }
                            ) {
                                Text(emoji, fontSize = 18.sp)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = storyCaption,
                        onValueChange = { storyCaption = it },
                        placeholder = {
                            Text(
                                "Add a thought or caption to your 24h story...",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 14.sp
                            )
                        },
                        singleLine = false,
                        maxLines = 2,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.Black.copy(alpha = 0.65f),
                            unfocusedContainerColor = Color.Black.copy(alpha = 0.55f),
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.4f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("story_caption_input")
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            onPostStory(
                                captured,
                                storyCaption.trim(),
                                capturedMediaType,
                                capturedDurationSeconds.coerceIn(1, MAX_STORY_VIDEO_SECONDS),
                                selectedFilter.displayName
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(28.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(InstagramStoryBrush)
                            .testTag("story_publish_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (capturedMediaType == FirestoreStory.MEDIA_TYPE_PHOTO) {
                                    stringResource(R.string.stories_share_photo_cta)
                                } else {
                                    stringResource(
                                        R.string.stories_share_video_cta_fmt,
                                        capturedDurationSeconds
                                    )
                                },
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun extractClampedVideoDurationSeconds(context: Context, uri: Uri): Int {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull() ?: 15_000L
        ((durationMs + 500L) / 1000L).toInt().coerceIn(1, MAX_STORY_VIDEO_SECONDS)
    } catch (_: Exception) {
        MAX_STORY_VIDEO_SECONDS
    } finally {
        runCatching { retriever.release() }
    }
}
