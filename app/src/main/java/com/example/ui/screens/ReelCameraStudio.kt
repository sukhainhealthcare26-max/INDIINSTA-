package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.R
import com.example.camera.CameraFilterSurfaceProcessor
import com.example.camera.CameraXColorFilterEffect
import com.example.camera.CameraXPreviewFilterRenderer
import com.example.data.model.AudioSourceType
import com.example.data.model.AudioTrack
import com.example.data.model.ReelAudioSelection
import com.example.data.repository.InstagramRepository
import com.example.filters.FilterCategory
import com.example.filters.PhotoFilter
import com.example.filters.PhotoFilterProcessor
import com.example.ui.components.FilterCategoryChipBar
import com.example.ui.components.ReelActiveFilterBadge
import com.example.ui.components.ReelAudioPickerSheet
import com.example.ui.components.ReelFilterCarousel
import com.example.ui.components.ReelRecordingProgressBar
import com.example.ui.components.ReelVideoPlayer
import com.example.ui.theme.IgBlue
import com.example.ui.theme.IgHeartRed
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
fun ReelCameraStudio(
    onDismiss: () -> Unit,
    onPostReel: (videoUrl: String, caption: String) -> Unit,
    modifier: Modifier = Modifier,
    trendingTracks: List<AudioTrack> = InstagramRepository.DEFAULT_TRENDING_AUDIO_TRACKS,
    localTracks: List<AudioTrack> = InstagramRepository.DEFAULT_LOCAL_AUDIO_TRACKS,
    selectedAudio: ReelAudioSelection? = null,
    onSelectAudio: (ReelAudioSelection) -> Unit = {},
    onClearAudio: () -> Unit = {},
    onImportLocalAudio: (title: String, artist: String, durationSeconds: Int, uriString: String) -> AudioTrack = { title, artist, duration, uri ->
        AudioTrack(
            id = "local-${uri.hashCode()}",
            title = title,
            artist = artist,
            durationSeconds = duration,
            audioUrl = uri,
            sourceType = AudioSourceType.LOCAL
        )
    },
    onPostReelWithAudio: ((videoUrl: String, caption: String, audioSelection: ReelAudioSelection?) -> Unit)? = null,
    maxDurationSeconds: Int = 15,
    initialFilter: PhotoFilter = PhotoFilter.ORIGINAL,
    onFilterChanged: (PhotoFilter) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isRobolectric = remember { Build.FINGERPRINT.equals("robolectric", ignoreCase = true) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasCameraPermission = permissions[Manifest.permission.CAMERA] == true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            )
        }
    }

    val safeMaxDurationSeconds = maxDurationSeconds.coerceAtLeast(1)
    val maxDurationMs = safeMaxDurationSeconds * 1000L
    var isRecording by remember { mutableStateOf(false) }
    var recordingElapsedMs by remember { mutableLongStateOf(0L) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var isFlashOn by remember { mutableStateOf(false) }
    var isMicOn by remember { mutableStateOf(true) }
    var recordedVideoResult by remember { mutableStateOf<String?>(null) }
    var reelCaption by remember { mutableStateOf("") }
    var showAudioPicker by remember { mutableStateOf(false) }
    var activeAudioSelection by remember(selectedAudio) { mutableStateOf(selectedAudio) }
    var localTrackList by remember(localTracks) { mutableStateOf(localTracks) }

    // Real-time CameraX Color Filter state & SurfaceProcessor
    var selectedFilter by remember(initialFilter) { mutableStateOf(initialFilter) }
    var showFilterCarousel by remember { mutableStateOf(true) }
    var useCameraXGlEffect by remember(isRobolectric) { mutableStateOf(!isRobolectric) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    val cameraFilterProcessor = remember(isRobolectric) {
        if (isRobolectric) null else runCatching { CameraFilterSurfaceProcessor() }.getOrNull()
    }
    val cameraXFilterEffect = remember(cameraFilterProcessor) {
        cameraFilterProcessor?.let { processor ->
            CameraXColorFilterEffect(
                executor = processor.executor,
                filterProcessor = processor,
                errorListener = { _ ->
                    useCameraXGlEffect = false
                }
            )
        }
    }

    DisposableEffect(cameraFilterProcessor) {
        onDispose {
            cameraFilterProcessor?.release()
        }
    }

    LaunchedEffect(selectedFilter, cameraFilterProcessor) {
        cameraFilterProcessor?.updateFilter(selectedFilter)
    }

    LaunchedEffect(previewViewRef, selectedFilter, useCameraXGlEffect) {
        val pv = previewViewRef ?: return@LaunchedEffect
        CameraXPreviewFilterRenderer.applyPreviewViewFilter(
            previewView = pv,
            filter = selectedFilter,
            glEffectActive = useCameraXGlEffect && cameraXFilterEffect != null
        )
    }

    LaunchedEffect(boundCamera, isFlashOn, useFrontCamera) {
        runCatching {
            boundCamera?.cameraControl?.enableTorch(isFlashOn && !useFrontCamera)
        }
    }

    // Play background music in sync while recording on real device
    val recordingSyncPlayer = remember(isRobolectric) {
        if (isRobolectric) {
            null
        } else {
            runCatching {
                val attrs = AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build()
                ExoPlayer.Builder(context).build().apply {
                    setAudioAttributes(attrs, false)
                    repeatMode = Player.REPEAT_MODE_ONE
                }
            }.getOrNull()
        }
    }

    DisposableEffect(recordingSyncPlayer) {
        onDispose {
            runCatching { recordingSyncPlayer?.release() }
        }
    }

    LaunchedEffect(isRecording, activeAudioSelection, recordedVideoResult) {
        val player = recordingSyncPlayer ?: return@LaunchedEffect
        val selection = activeAudioSelection
        if (isRecording && recordedVideoResult == null && selection != null && selection.track.audioUrl.isNotBlank()) {
            runCatching {
                player.setMediaItem(MediaItem.fromUri(selection.track.audioUrl))
                player.prepare()
                player.seekTo(selection.startOffsetMs)
                player.volume = selection.musicVolume
                player.playWhenReady = true
            }
        } else {
            runCatching { player.pause() }
        }
    }

    // Recording duration timer (auto-stops at maxDurationSeconds)
    LaunchedEffect(isRecording, maxDurationMs) {
        if (isRecording) {
            recordingElapsedMs = 0L
            recordingSeconds = 0
            while (isRecording && recordingElapsedMs < maxDurationMs) {
                delay(100L)
                recordingElapsedMs = (recordingElapsedMs + 100L).coerceAtMost(maxDurationMs)
                recordingSeconds = (recordingElapsedMs / 1000L).toInt()
            }
            if (isRecording) {
                isRecording = false
                recordedVideoResult = "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4"
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("reel_camera_studio")
    ) {
        if (recordedVideoResult != null) {
            // Review & Publish Screen with synced audio preview
            ReelReviewScreen(
                thumbnailUrl = recordedVideoResult!!,
                caption = reelCaption,
                selectedAudio = activeAudioSelection,
                selectedFilter = selectedFilter,
                onCaptionChange = { reelCaption = it },
                onOpenAudioPicker = { showAudioPicker = true },
                onRetake = {
                    recordedVideoResult = null
                    recordingElapsedMs = 0L
                    recordingSeconds = 0
                },
                onPublish = {
                    if (onPostReelWithAudio != null) {
                        onPostReelWithAudio(recordedVideoResult!!, reelCaption, activeAudioSelection)
                    } else {
                        onPostReel(recordedVideoResult!!, reelCaption)
                    }
                    Toast.makeText(context, "Reel posted to your profile and Reels tab! 🎬", Toast.LENGTH_SHORT).show()
                }
            )
        } else {
            // Bind / re-bind CameraX UseCaseGroup with real-time CameraXColorFilterEffect
            LaunchedEffect(previewViewRef, hasCameraPermission, useFrontCamera, useCameraXGlEffect, isRobolectric) {
                val previewView = previewViewRef ?: return@LaunchedEffect
                if (isRobolectric || !hasCameraPermission) return@LaunchedEffect

                runCatching {
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                    cameraProviderFuture.addListener({
                        runCatching {
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                            val cameraSelector = if (useFrontCamera) {
                                CameraSelector.DEFAULT_FRONT_CAMERA
                            } else {
                                CameraSelector.DEFAULT_BACK_CAMERA
                            }

                            cameraProvider.unbindAll()
                            val effect = if (useCameraXGlEffect) cameraXFilterEffect else null
                            boundCamera = if (effect != null) {
                                val useCaseGroup = UseCaseGroup.Builder()
                                    .addUseCase(preview)
                                    .addEffect(effect)
                                    .build()
                                cameraProvider.bindToLifecycle(lifecycleOwner, cameraSelector, useCaseGroup)
                            } else {
                                cameraProvider.bindToLifecycle(lifecycleOwner, cameraSelector, preview)
                            }
                        }.onFailure {
                            if (useCameraXGlEffect) {
                                useCameraXGlEffect = false
                            }
                        }
                    }, ContextCompat.getMainExecutor(context))
                }
            }

            // Live CameraX Preview or Fallback View
            Box(modifier = Modifier.fillMaxSize()) {
                if (hasCameraPermission) {
                    AndroidView(
                        factory = { ctx ->
                            PreviewView(ctx).apply {
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                            }.also { pv ->
                                previewViewRef = pv
                            }
                        },
                        update = { pv ->
                            if (previewViewRef !== pv) {
                                previewViewRef = pv
                            }
                            CameraXPreviewFilterRenderer.applyPreviewViewFilter(
                                previewView = pv,
                                filter = selectedFilter,
                                glEffectActive = useCameraXGlEffect && cameraXFilterEffect != null
                            )
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("camerax_preview_view")
                    )
                } else {
                    // Permission not granted fallback with graded ambient studio backdrop
                    val fallbackColors = remember(selectedFilter) {
                        val m = PhotoFilterProcessor.createMatrixValues(selectedFilter, 1f)
                        listOf(
                            Color(PhotoFilterProcessor.applyMatrixToArgbPixel(0xFF232533.toInt(), m)),
                            Color(PhotoFilterProcessor.applyMatrixToArgbPixel(0xFF1A1C24.toInt(), m))
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(fallbackColors))
                            .testTag("camerax_fallback_filter_backdrop")
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                            Icon(imageVector = Icons.Default.Movie, contentDescription = null, tint = Color.White, modifier = Modifier.size(56.dp))
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Camera & Microphone access needed", color = Color.White, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    permissionLauncher.launch(
                                        arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = IgBlue)
                            ) {
                                Text("Grant Permission")
                            }
                        }
                    }
                }

                // Top Recording Progress Bar + Controls Bar
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    ReelRecordingProgressBar(
                        elapsedMs = recordingElapsedMs,
                        maxDurationSeconds = safeMaxDurationSeconds,
                        isRecording = isRecording
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("close_camera_studio_btn")
                        ) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(28.dp))
                        }

                        // Music Picker Pill in Camera Header
                        Surface(
                            color = if (activeAudioSelection != null) IgBlue.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .padding(horizontal = 8.dp)
                                .heightIn(min = 48.dp)
                                .clickable(enabled = !isRecording) { showAudioPicker = true }
                                .testTag("reel_camera_music_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MusicNote,
                                    contentDescription = "Select music for Reel",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = activeAudioSelection?.track?.title ?: "Add Music",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = { showFilterCarousel = !showFilterCarousel },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("toggle_filter_carousel_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoFixHigh,
                                contentDescription = stringResource(R.string.reel_filters_toggle_desc),
                                tint = if (showFilterCarousel || selectedFilter != PhotoFilter.ORIGINAL) IgBlue else Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Box(modifier = Modifier.fillMaxWidth()) {
                        ReelActiveFilterBadge(
                            selectedFilter = selectedFilter,
                            onResetFilter = {
                                selectedFilter = PhotoFilter.ORIGINAL
                                onFilterChanged(PhotoFilter.ORIGINAL)
                            },
                            modifier = Modifier.align(Alignment.TopCenter)
                        )

                        // Vertical Camera Controls Rail (Flash, Mic, Flip)
                        Surface(
                            color = Color.Black.copy(alpha = 0.38f),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.align(Alignment.TopEnd)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                IconButton(
                                    onClick = { isFlashOn = !isFlashOn },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isFlashOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                        contentDescription = "Toggle Flash",
                                        tint = if (isFlashOn) IgBlue else Color.White
                                    )
                                }
                                IconButton(
                                    onClick = { isMicOn = !isMicOn },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isMicOn) Icons.Default.Mic else Icons.Default.MicOff,
                                        contentDescription = "Toggle Audio",
                                        tint = Color.White
                                    )
                                }
                                IconButton(
                                    onClick = { useFrontCamera = !useFrontCamera },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FlipCameraAndroid,
                                        contentDescription = "Flip Camera",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Color Filter Carousel + Capture Controls
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = 24.dp)
                ) {
                    AnimatedVisibility(
                        visible = showFilterCarousel,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 }
                    ) {
                        var selectedFilterCategory by remember { mutableStateOf(FilterCategory.ALL) }
                        val carouselFilters = remember(selectedFilterCategory) {
                            PhotoFilter.forCategory(selectedFilterCategory)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FilterCategoryChipBar(
                                selectedCategory = selectedFilterCategory,
                                onSelectCategory = { selectedFilterCategory = it },
                                darkSurface = true,
                                tagPrefix = "reel_filter_category_",
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            ReelFilterCarousel(
                                filters = carouselFilters,
                                selectedFilter = selectedFilter,
                                onSelectFilter = { filter ->
                                    selectedFilter = filter
                                    onFilterChanged(filter)
                                }
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                        }
                    }

                    val infiniteTransition = rememberInfiniteTransition()
                    val pulseScale by infiniteTransition.animateFloat(
                        initialValue = 1f,
                        targetValue = 1.15f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(600),
                            repeatMode = RepeatMode.Reverse
                        )
                    )

                    // Big Record Button
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .border(4.dp, Color.White, CircleShape)
                            .padding(6.dp)
                            .clickable {
                                if (!isRecording) {
                                    isRecording = true
                                } else {
                                    isRecording = false
                                    recordedVideoResult = "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4"
                                }
                            }
                            .testTag("record_reel_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (isRecording) Modifier.scale(pulseScale) else Modifier)
                                .clip(if (isRecording) RoundedCornerShape(8.dp) else CircleShape)
                                .background(if (isRecording) IgHeartRed else Color.White)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = if (isRecording) "Recording... Tap to stop" else "Tap to record ${safeMaxDurationSeconds}s Reel",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (showAudioPicker) {
            ReelAudioPickerSheet(
                trendingTracks = trendingTracks,
                localTracks = localTrackList,
                currentSelection = activeAudioSelection,
                reelDurationSeconds = recordingSeconds.takeIf { it > 0 } ?: safeMaxDurationSeconds,
                onImportLocalTrack = { title, artist, duration, uri ->
                    val added = onImportLocalAudio(title, artist, duration, uri)
                    if (localTrackList.none { it.id == added.id }) {
                        localTrackList = listOf(added) + localTrackList
                    }
                    added
                },
                onSelectAudio = { selection ->
                    activeAudioSelection = selection
                    onSelectAudio(selection)
                },
                onClearAudio = {
                    activeAudioSelection = null
                    onClearAudio()
                },
                onDismiss = { showAudioPicker = false }
            )
        }
    }
}

@Composable
private fun ReelReviewScreen(
    thumbnailUrl: String,
    caption: String,
    selectedAudio: ReelAudioSelection?,
    selectedFilter: PhotoFilter = PhotoFilter.ORIGINAL,
    onCaptionChange: (String) -> Unit,
    onOpenAudioPicker: () -> Unit,
    onRetake: () -> Unit,
    onPublish: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("reel_review_screen")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = onRetake,
                colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray)
            ) {
                Text("Retake")
            }

            Text("New Reel", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)

            Button(
                onClick = onPublish,
                colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                modifier = Modifier.testTag("post_reel_button")
            ) {
                Text("Share Reel", fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Looping Video Preview synced with selected Background Music using Media3 ExoPlayer
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .clip(RoundedCornerShape(14.dp))
        ) {
            ReelVideoPlayer(
                videoUrl = thumbnailUrl,
                thumbnailUrl = thumbnailUrl,
                contentDescription = "Recorded reel preview",
                isActive = true,
                isPlaying = true,
                isMuted = false,
                onProgressChanged = {},
                reelId = "review_preview",
                musicAudioUrl = selectedAudio?.track?.audioUrl.orEmpty(),
                musicStartOffsetMs = selectedAudio?.startOffsetMs ?: 0L,
                originalAudioVolume = selectedAudio?.originalAudioVolume ?: 1f,
                musicVolume = selectedAudio?.musicVolume ?: 1f,
                modifier = Modifier.fillMaxSize()
            )
            if (selectedFilter != PhotoFilter.ORIGINAL) {
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .semantics(mergeDescendants = true) {}
                        .testTag("reel_review_filter_badge")
                ) {
                    Text(
                        text = "${selectedFilter.badgeEmoji} ${selectedFilter.displayName}",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Synced Audio Picker Card on Review Screen
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E24)),
            border = BorderStroke(
                width = 1.dp,
                color = if (selectedAudio != null) IgBlue else Color(0xFF33333C)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenAudioPicker)
                .testTag("reel_review_music_button")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (selectedAudio != null) IgBlue.copy(alpha = 0.2f) else Color(0xFF2C2C34))
                    ) {
                        Icon(
                            imageVector = if (selectedAudio != null) Icons.Default.GraphicEq else Icons.Default.MusicNote,
                            contentDescription = "Reel background music",
                            tint = if (selectedAudio != null) IgBlue else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = selectedAudio?.track?.formattedTitle ?: "Add Background Music",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("reel_review_selected_audio_title")
                        )
                        val sub = if (selectedAudio != null) {
                            val startSec = (selectedAudio.startOffsetMs / 1000L).toInt()
                            val musicPct = (selectedAudio.musicVolume * 100).roundToInt()
                            "Synced from ${startSec}s • Music ${musicPct}%"
                        } else {
                            "Choose from trending tracks or local library"
                        }
                        Text(
                            text = sub,
                            color = Color(0xFFB0B3B8),
                            fontSize = 11.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (selectedAudio != null) "Change" else "Browse",
                    color = IgBlue,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = caption,
            onValueChange = onCaptionChange,
            placeholder = { Text("Write a caption for your reel... #reels #explore", color = Color.Gray) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedContainerColor = Color(0xFF1E1E1E),
                unfocusedContainerColor = Color(0xFF1E1E1E),
                focusedBorderColor = IgBlue,
                unfocusedBorderColor = Color.Transparent
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("reel_caption_input")
        )
    }
}

