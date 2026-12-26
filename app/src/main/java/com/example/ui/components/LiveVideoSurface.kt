package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.webrtc.LiveWebRtcManager
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer

@Composable
fun LiveVideoSurface(
    isLocal: Boolean,
    isCameraEnabled: Boolean,
    isFrontCamera: Boolean,
    onAttachRenderer: (SurfaceViewRenderer?) -> Unit,
    placeholderText: String = stringResource(R.string.live_preview_placeholder),
    modifier: Modifier = Modifier
) {
    val isRobolectric = remember { LiveWebRtcManager.isRobolectric() }

    if (isRobolectric || !isCameraEnabled) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF1A1025),
                            Color(0xFF0E0E14),
                            Color(0xFF1B1226)
                        )
                    )
                )
                .testTag(if (isLocal) "live_local_surface_placeholder" else "live_remote_surface_placeholder")
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(24.dp)
            ) {
                Icon(
                    imageVector = if (isCameraEnabled) Icons.Outlined.Videocam else Icons.Outlined.VideocamOff,
                    contentDescription = placeholderText,
                    tint = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (isCameraEnabled) placeholderText else stringResource(R.string.live_camera_off_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val context = LocalContext.current
    val renderer = remember(context, isLocal) {
        SurfaceViewRenderer(context).apply {
            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
            setEnableHardwareScaler(true)
            setMirror(isLocal && isFrontCamera)
        }
    }

    DisposableEffect(renderer) {
        onAttachRenderer(renderer)
        onDispose {
            onAttachRenderer(null)
            runCatching { renderer.release() }
        }
    }

    AndroidView(
        factory = { renderer },
        update = { view ->
            runCatching { view.setMirror(isLocal && isFrontCamera) }
        },
        modifier = modifier
            .fillMaxSize()
            .testTag(if (isLocal) "live_local_surface" else "live_remote_surface")
    )
}
