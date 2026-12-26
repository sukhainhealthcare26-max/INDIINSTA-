package com.example.ui.screens

import android.Manifest
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.CameraXHandles
import com.example.ui.components.CameraXPreviewSurface
import com.example.ui.theme.IgBlue

internal data class FeedStudioBackdrop(
    val title: String,
    val emoji: String,
    val imageUrl: String,
    val sampleVideoUrl: String
)

internal const val MAX_FEED_VIDEO_SECONDS = 30

@Composable
internal fun FeedCameraViewfinderStep(
    studioScenes: List<FeedStudioBackdrop>,
    activeSceneIndex: Int,
    hasCameraPermission: Boolean,
    hasAudioPermission: Boolean,
    captureMode: FeedCaptureMode,
    isFrontCamera: Boolean,
    isFlashOn: Boolean,
    isMicEnabled: Boolean,
    isRecordingVideo: Boolean,
    elapsedSeconds: Int,
    animatedProgress: Float,
    onRequestCameraAndMic: (Array<String>) -> Unit,
    onHandlesChanged: (CameraXHandles) -> Unit,
    onClose: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleFlash: () -> Unit,
    onFlipCamera: () -> Unit,
    onSelectScene: (Int) -> Unit,
    onSelectCaptureMode: (FeedCaptureMode) -> Unit,
    onOpenGallery: () -> Unit,
    onShutterClick: () -> Unit,
    onNextScene: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        CameraXPreviewSurface(
            hasCameraPermission = hasCameraPermission,
            isFrontCamera = isFrontCamera,
            isFlashOn = isFlashOn,
            fallbackBackdropUrl = studioScenes[activeSceneIndex].imageUrl,
            fallbackContentDescription = "CameraX studio viewfinder scene",
            enableVideoCapture = true,
            onHandlesChanged = onHandlesChanged,
            modifier = Modifier.fillMaxSize()
        )

        if (!hasCameraPermission) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .clip(RoundedCornerShape(18.dp))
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
                    text = stringResource(R.string.feed_camera_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.feed_camera_permission_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        onRequestCameraAndMic(
                            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("feed_camera_permission_button")
                ) {
                    Text(stringResource(R.string.feed_camera_enable_camera_mic), fontWeight = FontWeight.Bold)
                }
            }
        }

        // Top Controls Bar
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .testTag("feed_camera_close_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.feed_camera_close_desc),
                    tint = Color.White
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .semantics(mergeDescendants = true) {}
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (isRecordingVideo) Color(0xFFD32F2F).copy(alpha = 0.92f)
                        else Color.Black.copy(alpha = 0.62f)
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("feed_camera_status_badge")
            ) {
                Icon(
                    imageVector = if (captureMode == FeedCaptureMode.VIDEO) Icons.Default.Videocam else Icons.Default.PhotoCamera,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isRecordingVideo) {
                        "REC 00:${elapsedSeconds.toString().padStart(2, '0')} / 00:$MAX_FEED_VIDEO_SECONDS"
                    } else if (captureMode == FeedCaptureMode.VIDEO) {
                        "CameraX Video"
                    } else {
                        "CameraX Photo"
                    },
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (captureMode == FeedCaptureMode.VIDEO) {
                    IconButton(
                        onClick = onToggleMic,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .testTag("feed_camera_mic_button")
                    ) {
                        Icon(
                            imageVector = if (hasAudioPermission && isMicEnabled) Icons.Default.Mic else Icons.Default.MicOff,
                            contentDescription = stringResource(
                                if (hasAudioPermission && isMicEnabled) R.string.feed_camera_mute_mic
                                else R.string.feed_camera_enable_mic
                            ),
                            tint = if (hasAudioPermission && isMicEnabled) Color.White else Color(0xFFFF8A80)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }

                IconButton(
                    onClick = onToggleFlash,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .testTag("feed_camera_flash_button")
                ) {
                    Icon(
                        imageVector = if (isFlashOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                        contentDescription = stringResource(
                            if (isFlashOn) R.string.feed_camera_disable_flash
                            else R.string.feed_camera_enable_flash
                        ),
                        tint = if (isFlashOn) Color(0xFFFFD700) else Color.White
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = onFlipCamera,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .testTag("feed_camera_flip_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.FlipCameraAndroid,
                        contentDescription = stringResource(R.string.feed_camera_flip_desc),
                        tint = Color.White
                    )
                }
            }
        }

        // Bottom Capture Controls
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
        ) {
            if (!isRecordingVideo) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                ) {
                    items(studioScenes.indices.toList()) { idx ->
                        val scene = studioScenes[idx]
                        val selected = idx == activeSceneIndex
                        Surface(
                            onClick = { onSelectScene(idx) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) IgBlue.copy(alpha = 0.9f) else Color.Black.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, if (selected) Color.White else Color.White.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .testTag("feed_camera_scene_$idx")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(scene.emoji, fontSize = 14.sp)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = scene.title,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(bottom = 14.dp)
                    .testTag("feed_camera_mode_selector")
            ) {
                for (mode in FeedCaptureMode.values()) {
                    val selected = captureMode == mode
                    Surface(
                        onClick = { if (!isRecordingVideo) onSelectCaptureMode(mode) },
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) Color.White else Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("feed_camera_mode_${mode.name.lowercase()}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = mode.label,
                                color = if (selected) Color.Black else Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp)
            ) {
                IconButton(
                    onClick = { if (!isRecordingVideo) onOpenGallery() },
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f))
                        .border(1.5.dp, Color.White, CircleShape)
                        .testTag("feed_camera_gallery_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = stringResource(R.string.feed_camera_gallery_desc),
                        tint = Color.White
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = if (captureMode == FeedCaptureMode.VIDEO) {
                                if (isRecordingVideo) "Stop video recording" else "Start video recording"
                            } else {
                                "Capture photo"
                            },
                            onClick = onShutterClick
                        )
                        .testTag("feed_camera_shutter_button")
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 5.dp.toPx()
                        drawCircle(
                            color = Color.White.copy(alpha = 0.35f),
                            style = Stroke(width = stroke)
                        )
                        if (isRecordingVideo) {
                            drawArc(
                                brush = Brush.sweepGradient(
                                    listOf(Color(0xFFFF3D00), Color(0xFFFFD700), Color(0xFFFF3D00))
                                ),
                                startAngle = -90f,
                                sweepAngle = 360f * animatedProgress,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                    }
                    if (isRecordingVideo) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFFF3B30))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = stringResource(R.string.feed_camera_stop_video_desc),
                                tint = Color.White
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(
                                    if (captureMode == FeedCaptureMode.VIDEO) Color(0xFFFF3B30) else Color.White
                                )
                                .border(3.dp, Color.White, CircleShape)
                        )
                    }
                }

                IconButton(
                    onClick = { if (!isRecordingVideo) onNextScene() },
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f))
                        .border(1.5.dp, Color.White, CircleShape)
                        .testTag("feed_camera_next_scene_button")
                ) {
                    Text(
                        text = studioScenes[(activeSceneIndex + 1) % studioScenes.size].emoji,
                        fontSize = 22.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = when {
                    isRecordingVideo -> "Recording video for your feed • Tap stop when ready"
                    captureMode == FeedCaptureMode.VIDEO -> "Tap red button to record a video clip (up to ${MAX_FEED_VIDEO_SECONDS}s)"
                    else -> "Tap shutter to capture photo, or switch to Video"
                },
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
