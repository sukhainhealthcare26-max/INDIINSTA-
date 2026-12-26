package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Reel
import com.example.ui.theme.InstagramStoryBrush
import java.util.Locale

@Composable
internal fun ReelBottomCreatorOverlay(
    reel: Reel,
    resolvedDurationSec: Int,
    onAuthorClick: () -> Unit,
    onToggleFollow: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isCaptionExpanded by remember(reel.id) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .navigationBarsPadding()
            .fillMaxWidth(0.78f)
            .padding(start = 16.dp, bottom = 24.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            ReelCreatorAvatar(
                avatarUrl = reel.authorAvatarUrl,
                username = reel.authorUsername,
                contentDescription = "${reel.authorUsername} avatar",
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(36.dp)
                    .clip(CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                    .clickable(onClick = onAuthorClick)
            )

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = "@${reel.authorUsername}",
                color = Color.White,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onAuthorClick)
                    .testTag("reel_author_${reel.id}")
            )

            Spacer(modifier = Modifier.width(8.dp))

            if (reel.isFollowing) {
                OutlinedButton(
                    onClick = onToggleFollow,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 34.dp)
                        .testTag("reel_follow_button_${reel.id}"),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f))
                ) {
                    Text(stringResource(R.string.reels_following), color = Color.White, fontSize = 11.sp)
                }
            } else {
                Button(
                    onClick = onToggleFollow,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    border = BorderStroke(1.dp, Color.White),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 34.dp)
                        .testTag("reel_follow_button_${reel.id}")
                ) {
                    Text(
                        text = stringResource(R.string.reels_follow),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = reel.caption,
            color = Color.White,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
            maxLines = if (isCaptionExpanded) 6 else 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clickable { isCaptionExpanded = !isCaptionExpanded }
                .testTag("reel_caption_${reel.id}")
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (reel.audioUrl.isNotBlank()) "${reel.audioTitle} • Synced" else reel.audioTitle,
                    color = Color.White,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("reel_audio_title_${reel.id}")
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("reel_loop_badge_${reel.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Repeat,
                    contentDescription = stringResource(R.string.reels_loop_badge_desc),
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.reels_loop_duration_fmt, resolvedDurationSec),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
internal fun ReelPlaybackScrubber(
    reelId: String,
    playbackProgress: Float,
    durationSeconds: Int = 15,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var isScrubbing by remember(reelId) { mutableStateOf(false) }
    var scrubFraction by remember(reelId) { mutableFloatStateOf(playbackProgress) }
    val displayFraction = (if (isScrubbing) scrubFraction else playbackProgress).coerceIn(0f, 1f)
    val safeDuration = durationSeconds.coerceAtLeast(1)
    val previewSec = (displayFraction * safeDuration).toLong()

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxWidth()
    ) {
        if (isScrubbing) {
            Box(
                modifier = Modifier
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.78f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("reel_scrub_time_preview_$reelId")
            ) {
                Text(
                    text = stringResource(
                        R.string.reels_scrub_time_fmt,
                        ReelPlaybackPolicy.formatDurationSeconds(previewSec),
                        ReelPlaybackPolicy.formatDurationSeconds(safeDuration.toLong())
                    ),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        BoxWithConstraints(
            contentAlignment = Alignment.BottomStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .pointerInput(reelId) {
                    detectTapGestures { offset ->
                        if (size.width > 0) {
                            val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            scrubFraction = frac
                            onSeekFraction(frac)
                        }
                    }
                }
                .pointerInput(reelId) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (size.width > 0) {
                                isScrubbing = true
                                scrubFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            }
                        },
                        onHorizontalDrag = { change, _ ->
                            if (size.width > 0) {
                                change.consume()
                                scrubFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            }
                        },
                        onDragEnd = {
                            if (isScrubbing) {
                                onSeekFraction(scrubFraction)
                                isScrubbing = false
                            }
                        },
                        onDragCancel = {
                            isScrubbing = false
                        }
                    )
                }
                .testTag("reel_playback_scrubber_$reelId")
        ) {
            val trackHeight = if (isScrubbing) 5.dp else 3.dp
            LinearProgressIndicator(
                progress = { displayFraction },
                color = Color.White.copy(alpha = if (isScrubbing) 1f else 0.92f),
                trackColor = Color.White.copy(alpha = 0.25f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .align(Alignment.BottomCenter)
                    .testTag("reel_playback_progress_$reelId")
            )

            if (isScrubbing) {
                val thumbSize = 12.dp
                val xOffset = ((maxWidth - thumbSize) * displayFraction).coerceAtLeast(0.dp)
                Box(
                    modifier = Modifier
                        .padding(start = xOffset)
                        .size(thumbSize)
                        .clip(CircleShape)
                        .background(Color.White)
                        .align(Alignment.BottomStart)
                )
            }
        }
    }
}

@Composable
internal fun ReelCreatorAvatar(
    avatarUrl: String,
    username: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    if (avatarUrl.isNotBlank()) {
        AsyncImage(
            model = avatarUrl,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier.background(Color(0xFF262626))
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.background(InstagramStoryBrush)
        ) {
            Text(
                text = username.firstOrNull()?.uppercaseChar()?.toString() ?: "R",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

internal fun formatReelCount(count: Int): String {
    return when {
        count >= 1_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
        count >= 1_000 -> String.format(Locale.US, "%.1fK", count / 1_000.0)
        else -> "$count"
    }
}

internal fun shareReel(context: Context, reel: Reel) {
    val shareTarget = reel.effectiveVideoUrl().ifBlank { reel.videoThumbnailUrl }
    val sendIntent = Intent().apply {
        action = Intent.ACTION_SEND
        putExtra(
            Intent.EXTRA_TEXT,
            "Watch this reel by ${reel.authorUsername} on InstaIndi:\n\"${reel.caption}\"\n$shareTarget"
        )
        type = "text/plain"
    }
    val shareIntent = Intent.createChooser(sendIntent, "Share Reel").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(shareIntent) }
}
