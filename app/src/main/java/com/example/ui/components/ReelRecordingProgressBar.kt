package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.IgBlue
import com.example.ui.theme.IgHeartRed

fun formatReelDurationSeconds(totalSeconds: Int): String {
    val safeSeconds = totalSeconds.coerceAtLeast(0)
    val mins = safeSeconds / 60
    val secs = safeSeconds % 60
    return "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
}

@Composable
fun ReelRecordingProgressBar(
    elapsedMs: Long,
    maxDurationSeconds: Int,
    isRecording: Boolean,
    modifier: Modifier = Modifier
) {
    val safeMaxSeconds = maxDurationSeconds.coerceAtLeast(1)
    val maxDurationMs = safeMaxSeconds * 1000L
    val clampedElapsedMs = elapsedMs.coerceIn(0L, maxDurationMs)
    val currentSeconds = (clampedElapsedMs / 1000L).toInt().coerceIn(0, safeMaxSeconds)

    val rawProgress = (clampedElapsedMs.toFloat() / maxDurationMs.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 90),
        label = "reel_recording_progress_fraction"
    )

    val currentFormatted = formatReelDurationSeconds(currentSeconds)
    val maxFormatted = formatReelDurationSeconds(safeMaxSeconds)
    val progressDescription = stringResource(
        R.string.reel_recording_progress_desc,
        currentFormatted,
        maxFormatted
    )

    val infiniteTransition = rememberInfiniteTransition(label = "reel_rec_dot_pulse")
    val recDotAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "reel_rec_dot_alpha"
    )

    val pillContainerColor by animateColorAsState(
        targetValue = if (isRecording) {
            IgHeartRed.copy(alpha = 0.88f)
        } else {
            Color.Black.copy(alpha = 0.56f)
        },
        animationSpec = tween(durationMillis = 200),
        label = "reel_duration_pill_bg"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("reel_recording_progress_container")
    ) {
        // Segmented / Gradient Visual Progress Track
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = rawProgress,
                        range = 0f..1f
                    )
                    contentDescription = progressDescription
                }
                .testTag("reel_recording_progress_bar")
        ) {
            val trackHeight = 6.dp.toPx().coerceAtMost(size.height)
            val topOffset = (size.height - trackHeight) / 2f
            val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

            // Unfilled Track
            drawRoundRect(
                color = Color.White.copy(alpha = 0.28f),
                topLeft = Offset(0f, topOffset),
                size = Size(size.width, trackHeight),
                cornerRadius = corner
            )

            // Active Progress Fill
            val fillWidth = (size.width * animatedProgress).coerceIn(0f, size.width)
            if (fillWidth > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(IgHeartRed, IgBlue)
                    ),
                    topLeft = Offset(0f, topOffset),
                    size = Size(fillWidth, trackHeight),
                    cornerRadius = corner
                )
            }

            // 5-second interval markers across the max duration track
            val markerIntervalSec = 5
            var tickSec = markerIntervalSec
            while (tickSec < safeMaxSeconds) {
                val x = (tickSec.toFloat() / safeMaxSeconds.toFloat()) * size.width
                drawLine(
                    color = Color.Black.copy(alpha = 0.45f),
                    start = Offset(x, topOffset),
                    end = Offset(x, topOffset + trackHeight),
                    strokeWidth = 1.5.dp.toPx()
                )
                tickSec += markerIntervalSec
            }

            // Active recording head dot
            if (isRecording && fillWidth > 0f) {
                val headX = fillWidth.coerceIn(4.dp.toPx(), size.width - 4.dp.toPx())
                val centerY = size.height / 2f
                drawCircle(
                    color = Color.White,
                    radius = 4.dp.toPx(),
                    center = Offset(headX, centerY)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Duration Readout Row: Current Duration on left, Maximum Allowed Time on right
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                color = pillContainerColor,
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .alpha(if (isRecording) recDotAlpha else 0.7f)
                            .clip(CircleShape)
                            .background(if (isRecording) Color.White else IgHeartRed)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (isRecording) R.string.reel_recording_badge_live else R.string.reel_recording_badge_ready
                        ),
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = currentFormatted,
                        color = Color.White,
                        style = TextStyle(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        modifier = Modifier.testTag("reel_recording_duration_text")
                    )
                }
            }

            Surface(
                color = Color.Black.copy(alpha = 0.56f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.reel_max_time_prefix),
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = maxFormatted,
                        color = Color.White,
                        style = TextStyle(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        modifier = Modifier.testTag("reel_max_duration_text")
                    )
                }
            }
        }
    }
}
