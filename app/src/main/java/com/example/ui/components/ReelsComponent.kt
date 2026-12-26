package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.Reel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Full-screen vertical Reels video feed backed by Jetpack Compose VerticalPager
 * and Media3 ExoPlayer with automatic active-page playback, seamless single-clip
 * looping (Player.REPEAT_MODE_ONE), tap-to-pause/resume, double-tap like,
 * and adaptive tablet theater framing.
 */
@Composable
fun ReelsComponent(
    reels: List<Reel>,
    onToggleLike: (String) -> Unit,
    onDoubleTapLike: (String) -> Unit,
    onToggleFollow: (String) -> Unit,
    onOpenComments: (Reel) -> Unit,
    onRecordReelClick: () -> Unit = {},
    isFeedActive: Boolean = true,
    onAuthorClick: (String) -> Unit = {},
    onBlockUser: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    onToggleSave: ((String) -> Unit)? = null,
    onShareReel: ((Reel) -> Unit)? = null,
    onReportReel: ((Reel, String) -> Unit)? = null
) {
    val context = LocalContext.current
    val pagerState = rememberPagerState(pageCount = { reels.size })
    var isMuted by rememberSaveable { mutableStateOf(false) }
    var soundFeedbackToken by remember { mutableIntStateOf(0) }
    var showSoundFeedback by remember { mutableStateOf(false) }

    LaunchedEffect(soundFeedbackToken) {
        if (soundFeedbackToken > 0) {
            showSoundFeedback = true
            delay(850L)
            showSoundFeedback = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("reels_component")
    ) {
        if (reels.isEmpty()) {
            ReelsEmptyState(onRecordReelClick = onRecordReelClick)
        } else {
            VerticalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                key = { index -> reels[index].id },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("reels_vertical_pager")
            ) { page ->
                val reel = reels[page]
                val isActivePage =
                    isFeedActive && pagerState.currentPage == page && !pagerState.isScrollInProgress
                ReelVideoItem(
                    reel = reel,
                    isActivePage = isActivePage,
                    isFeedActive = isFeedActive,
                    isMuted = isMuted,
                    onToggleLike = { onToggleLike(reel.id) },
                    onDoubleTapLike = { onDoubleTapLike(reel.id) },
                    onToggleFollow = { onToggleFollow(reel.id) },
                    onOpenComments = { onOpenComments(reel) },
                    onShare = {
                        if (onShareReel != null) {
                            onShareReel(reel)
                        } else {
                            shareReel(context, reel)
                        }
                    },
                    onAuthorClick = { onAuthorClick(reel.authorUsername) },
                    onBlockUser = { onBlockUser(reel.authorUsername) },
                    onReportReel = onReportReel?.let { handler -> { reason -> handler(reel, reason) } },
                    onToggleSave = onToggleSave?.let { callback -> { callback(reel.id) } }
                )
            }
        }

        AnimatedVisibility(
            visible = showSoundFeedback,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 84.dp)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("reel_sound_feedback_pill")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = if (isMuted) {
                            Icons.AutoMirrored.Filled.VolumeOff
                        } else {
                            Icons.AutoMirrored.Filled.VolumeUp
                        },
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (isMuted) R.string.reels_sound_muted else R.string.reels_sound_on
                        ),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        ReelsTopOverlayBar(
            isMuted = isMuted,
            onToggleMute = {
                isMuted = !isMuted
                soundFeedbackToken += 1
            },
            onRecordReelClick = onRecordReelClick
        )
    }
}

@Composable
private fun ReelsEmptyState(
    onRecordReelClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp)
            .testTag("reels_empty_state")
    ) {
        Icon(
            imageVector = Icons.Default.Videocam,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.7f),
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.reels_empty_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.reels_empty_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.75f)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onRecordReelClick,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("reels_empty_record_button")
        ) {
            Text(stringResource(R.string.reels_record_cta), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ReelVideoItem(
    reel: Reel,
    isActivePage: Boolean = true,
    isFeedActive: Boolean = true,
    isMuted: Boolean = false,
    onToggleLike: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onToggleFollow: () -> Unit,
    onOpenComments: () -> Unit,
    onShare: () -> Unit,
    onAuthorClick: () -> Unit = {},
    onBlockUser: () -> Unit = {},
    onReportReel: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    onToggleSave: (() -> Unit)? = null
) {
    val coroutineScope = rememberCoroutineScope()
    var isManuallyPaused by remember(reel.id, isActivePage) { mutableStateOf(false) }
    var showResumeFlash by remember(reel.id) { mutableStateOf(false) }
    var localSaved by remember(reel.id) { mutableStateOf(reel.isSaved) }
    val isSaved = if (onToggleSave != null) reel.isSaved else localSaved
    var playbackProgress by remember(reel.id) { mutableFloatStateOf(0f) }
    var resolvedDurationSec by remember(reel.id) { mutableIntStateOf(reel.durationSeconds.coerceAtLeast(1)) }
    var seekRequest by remember(reel.id) { mutableStateOf<Pair<Int, Float>?>(null) }
    var seekNonce by remember(reel.id) { mutableIntStateOf(0) }

    val isPlaying = isActivePage && isFeedActive && !isManuallyPaused

    val heartScale = remember { Animatable(0f) }
    var showHeartAnimation by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("reel_video_item_${reel.id}")
    ) {
        val isWideViewport = maxWidth > 620.dp

        Box(
            modifier = Modifier
                .then(
                    if (isWideViewport) {
                        Modifier
                            .widthIn(max = 520.dp)
                            .fillMaxHeight()
                            .align(Alignment.Center)
                            .padding(vertical = 8.dp)
                            .clip(RoundedCornerShape(16.dp))
                    } else {
                        Modifier.fillMaxSize()
                    }
                )
                .pointerInput(reel.id) {
                    detectTapGestures(
                        onDoubleTap = {
                            onDoubleTapLike()
                            coroutineScope.launch {
                                showHeartAnimation = true
                                heartScale.snapTo(0.2f)
                                heartScale.animateTo(
                                    targetValue = 1.3f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessLow
                                    )
                                )
                                delay(400)
                                heartScale.animateTo(0f, animationSpec = tween(200, easing = LinearEasing))
                                showHeartAnimation = false
                            }
                        },
                        onTap = {
                            val nextPaused = !isManuallyPaused
                            isManuallyPaused = nextPaused
                            if (!nextPaused) {
                                coroutineScope.launch {
                                    showResumeFlash = true
                                    delay(500)
                                    showResumeFlash = false
                                }
                            } else {
                                showResumeFlash = false
                            }
                        }
                    )
                }
        ) {
            ReelVideoPlayer(
                videoUrl = reel.effectiveVideoUrl(),
                thumbnailUrl = reel.videoThumbnailUrl,
                contentDescription = reel.caption,
                isActive = isActivePage,
                isPlaying = !isManuallyPaused,
                isMuted = isMuted,
                isFeedActive = isFeedActive,
                reelId = reel.id,
                seekFractionRequest = seekRequest,
                onDurationResolved = { secs -> resolvedDurationSec = secs },
                onProgressChanged = { playbackProgress = it },
                musicAudioUrl = reel.audioUrl,
                musicStartOffsetMs = reel.audioStartOffsetMs,
                originalAudioVolume = if (reel.audioUrl.isNotBlank()) reel.originalAudioVolume else 1f,
                musicVolume = reel.musicVolume,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.52f),
                                Color.Transparent,
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.88f)
                            ),
                            startY = 0f,
                            endY = Float.POSITIVE_INFINITY
                        )
                    )
            )

            AnimatedVisibility(
                visible = isManuallyPaused || showResumeFlash,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .testTag(
                            if (isManuallyPaused) "reel_paused_overlay_${reel.id}"
                            else "reel_playing_flash_${reel.id}"
                        )
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = stringResource(
                            if (isManuallyPaused) R.string.reels_paused_desc else R.string.reels_playing_desc
                        ),
                        tint = Color.White,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }

            if (showHeartAnimation) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.95f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(110.dp)
                        .scale(heartScale.value)
                )
            }

            ReelRightOverlayActions(
                reel = reel,
                isPlaying = isPlaying,
                isSaved = isSaved,
                onToggleLike = onToggleLike,
                onOpenComments = onOpenComments,
                onShare = onShare,
                onToggleSave = {
                    if (onToggleSave != null) {
                        onToggleSave()
                    } else {
                        localSaved = !localSaved
                    }
                },
                onAuthorClick = onAuthorClick,
                onBlockUser = onBlockUser,
                onReportReel = onReportReel,
                modifier = Modifier.align(Alignment.BottomEnd)
            )

            ReelBottomCreatorOverlay(
                reel = reel,
                resolvedDurationSec = resolvedDurationSec,
                onAuthorClick = onAuthorClick,
                onToggleFollow = onToggleFollow,
                modifier = Modifier.align(Alignment.BottomStart)
            )

            ReelPlaybackScrubber(
                reelId = reel.id,
                playbackProgress = playbackProgress,
                durationSeconds = resolvedDurationSec,
                onSeekFraction = { fraction ->
                    seekNonce += 1
                    seekRequest = seekNonce to fraction
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
