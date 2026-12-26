package com.example.ui.components

import android.content.Context
import android.os.Build
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import androidx.media3.ui.compose.modifiers.resizeWithContentScale
import androidx.media3.ui.compose.state.rememberPresentationState
import coil.compose.AsyncImage
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * Pure playback policy helpers for short-form looping Reels playback.
 */
object ReelPlaybackPolicy {
    const val REELS_REPEAT_MODE: Int = Player.REPEAT_MODE_ONE

    fun shouldAutoPlay(
        isActivePage: Boolean,
        isFeedActive: Boolean,
        isPlaying: Boolean,
        isLifecyclePaused: Boolean
    ): Boolean = isActivePage && isFeedActive && isPlaying && !isLifecyclePaused

    fun formatDurationSeconds(seconds: Long): String {
        val safeSec = seconds.coerceAtLeast(0L)
        val mins = safeSec / 60L
        val secs = safeSec % 60L
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }

    @OptIn(UnstableApi::class)
    fun buildLoopingExoPlayer(context: Context, videoUrl: String): ExoPlayer {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 1_500,
                /* maxBufferMs = */ 10_000,
                /* bufferForPlaybackMs = */ 350,
                /* bufferForPlaybackAfterRebufferMs = */ 800
            )
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        return ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .build()
            .apply {
                setAudioAttributes(audioAttributes, true)
                repeatMode = REELS_REPEAT_MODE
                setMediaItem(MediaItem.fromUri(videoUrl))
                prepare()
            }
    }

    @OptIn(UnstableApi::class)
    fun buildLoopingMusicPlayer(
        context: Context,
        musicUrl: String,
        startOffsetMs: Long
    ): ExoPlayer {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        return ExoPlayer.Builder(context)
            .build()
            .apply {
                setAudioAttributes(audioAttributes, false)
                repeatMode = REELS_REPEAT_MODE
                setMediaItem(MediaItem.fromUri(musicUrl))
                prepare()
                if (startOffsetMs > 0L) {
                    seekTo(startOffsetMs)
                }
            }
    }
}

/**
 * Full-screen looping Media3 ExoPlayer surface for short-form Reels clips.
 * Only attaches an ExoPlayer instance for the settled active page in the VerticalPager,
 * configures Player.REPEAT_MODE_ONE for seamless looping, syncs with Activity lifecycle and
 * in-app overlay visibility, supports retry on network/codec error, and falls back
 * gracefully to the clip thumbnail when offline or in Robolectric JVM tests.
 */
@OptIn(UnstableApi::class)
@Composable
fun ReelVideoPlayer(
    videoUrl: String,
    thumbnailUrl: String,
    contentDescription: String,
    isActive: Boolean,
    isPlaying: Boolean,
    isMuted: Boolean,
    onProgressChanged: (Float) -> Unit,
    modifier: Modifier = Modifier,
    reelId: String = "",
    isFeedActive: Boolean = true,
    seekFractionRequest: Pair<Int, Float>? = null,
    onDurationResolved: (Int) -> Unit = {},
    onLoopCompleted: () -> Unit = {},
    musicAudioUrl: String = "",
    musicStartOffsetMs: Long = 0L,
    originalAudioVolume: Float = 1f,
    musicVolume: Float = 1f
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isRobolectric = remember { Build.FINGERPRINT.equals("robolectric", ignoreCase = true) }

    var lifecyclePaused by remember { mutableStateOf(false) }
    var hasPlaybackError by remember(videoUrl) { mutableStateOf(false) }
    var isBuffering by remember(videoUrl) { mutableStateOf(false) }
    var retryToken by remember(videoUrl) { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> lifecyclePaused = true
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> lifecyclePaused = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val shouldUsePlayer = isActive && videoUrl.isNotBlank() && !isRobolectric && !hasPlaybackError

    val exoPlayer = remember(videoUrl, shouldUsePlayer, retryToken) {
        if (!shouldUsePlayer) {
            null
        } else {
            runCatching {
                ReelPlaybackPolicy.buildLoopingExoPlayer(context, videoUrl)
            }.getOrNull()
        }
    }

    val shouldUseMusicPlayer = isActive && musicAudioUrl.isNotBlank() && !isRobolectric

    val musicExoPlayer = remember(musicAudioUrl, shouldUseMusicPlayer, retryToken) {
        if (!shouldUseMusicPlayer) {
            null
        } else {
            runCatching {
                ReelPlaybackPolicy.buildLoopingMusicPlayer(
                    context = context,
                    musicUrl = musicAudioUrl,
                    startOffsetMs = musicStartOffsetMs
                )
            }.getOrNull()
        }
    }

    DisposableEffect(musicExoPlayer) {
        val player = musicExoPlayer
        if (player == null) {
            onDispose { }
        } else {
            onDispose {
                player.release()
            }
        }
    }

    val latestOnDurationResolved by rememberUpdatedState(onDurationResolved)
    val latestOnLoopCompleted by rememberUpdatedState(onLoopCompleted)
    val latestOnProgressChanged by rememberUpdatedState(onProgressChanged)
    val latestMusicOffsetMs by rememberUpdatedState(musicStartOffsetMs)
    val latestMusicPlayer by rememberUpdatedState(musicExoPlayer)

    DisposableEffect(exoPlayer) {
        val player = exoPlayer
        if (player == null) {
            isBuffering = false
            onDispose { }
        } else {
            val listener = object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    isBuffering = playbackState == Player.STATE_BUFFERING
                    if (playbackState == Player.STATE_READY && player.duration > 0L) {
                        val seconds = (player.duration / 1000L).toInt().coerceAtLeast(1)
                        latestOnDurationResolved(seconds)
                    }
                }

                override fun onPositionDiscontinuity(
                    oldPosition: Player.PositionInfo,
                    newPosition: Player.PositionInfo,
                    reason: Int
                ) {
                    if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) {
                        latestMusicPlayer?.seekTo(latestMusicOffsetMs.coerceAtLeast(0L))
                        latestOnProgressChanged(0f)
                        latestOnLoopCompleted()
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    isBuffering = false
                    hasPlaybackError = true
                }
            }
            player.addListener(listener)
            onDispose {
                player.removeListener(listener)
                player.release()
            }
        }
    }

    LaunchedEffect(exoPlayer, musicExoPlayer, isActive, isFeedActive, isPlaying, lifecyclePaused) {
        val shouldPlay = ReelPlaybackPolicy.shouldAutoPlay(
            isActivePage = isActive,
            isFeedActive = isFeedActive,
            isPlaying = isPlaying,
            isLifecyclePaused = lifecyclePaused
        )
        exoPlayer?.playWhenReady = shouldPlay
        musicExoPlayer?.playWhenReady = shouldPlay
    }

    LaunchedEffect(exoPlayer, musicExoPlayer, isMuted, originalAudioVolume, musicVolume) {
        exoPlayer?.volume = if (isMuted) 0f else originalAudioVolume.coerceIn(0f, 1f)
        musicExoPlayer?.volume = if (isMuted) 0f else musicVolume.coerceIn(0f, 1f)
    }

    LaunchedEffect(musicExoPlayer, musicStartOffsetMs) {
        if (musicStartOffsetMs > 0L) {
            musicExoPlayer?.seekTo(musicStartOffsetMs)
        }
    }

    LaunchedEffect(exoPlayer, musicExoPlayer, seekFractionRequest, musicStartOffsetMs) {
        val request = seekFractionRequest ?: return@LaunchedEffect
        val player = exoPlayer ?: return@LaunchedEffect
        val duration = player.duration
        if (duration > 0L) {
            val fraction = request.second.coerceIn(0f, 1f)
            val targetMs = (duration * fraction).toLong()
            player.seekTo(targetMs)
            musicExoPlayer?.let { music ->
                val musicPos = musicStartOffsetMs.coerceAtLeast(0L) + targetMs
                val musicDur = music.duration
                music.seekTo(if (musicDur > 0L) musicPos % musicDur else musicPos)
            }
            onProgressChanged(fraction)
        }
    }

    LaunchedEffect(exoPlayer, isActive, isFeedActive, isPlaying, lifecyclePaused) {
        val player = exoPlayer
        if (player == null) {
            if (!isActive) onProgressChanged(0f)
            return@LaunchedEffect
        }
        while (this.isActive && isActive && isFeedActive && isPlaying && !lifecyclePaused) {
            val duration = player.duration
            val position = player.currentPosition
            if (duration > 0L) {
                onProgressChanged((position.toFloat() / duration.toFloat()).coerceIn(0f, 1f))
            }
            delay(65L)
        }
    }

    val playerTag = if (reelId.isNotBlank()) "reel_video_player_$reelId" else "reel_video_player"

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag(playerTag)
    ) {
        if (exoPlayer != null && !hasPlaybackError) {
            val presentationState = rememberPresentationState(exoPlayer)
            PlayerSurface(
                player = exoPlayer,
                surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
                modifier = Modifier
                    .fillMaxSize()
                    .resizeWithContentScale(ContentScale.Crop, presentationState.videoSizeDp)
                    .testTag("reel_video_surface")
            )

            if (presentationState.coverSurface) {
                AsyncImage(
                    model = thumbnailUrl,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF141414))
                )
            }

            if (isBuffering && isPlaying && isFeedActive) {
                CircularProgressIndicator(
                    color = Color.White.copy(alpha = 0.85f),
                    strokeWidth = 2.5.dp,
                    modifier = Modifier
                        .size(36.dp)
                        .align(Alignment.Center)
                        .testTag(if (reelId.isNotBlank()) "reel_buffering_$reelId" else "reel_buffering")
                )
            }
        } else {
            AsyncImage(
                model = thumbnailUrl.ifBlank { videoUrl },
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF141414))
                    .testTag("reel_fallback_cover")
            )

            if (hasPlaybackError && !isRobolectric) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayCircleOutline,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.reels_video_load_error),
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = Color.Black.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable {
                                hasPlaybackError = false
                                retryToken += 1
                            }
                            .testTag(if (reelId.isNotBlank()) "reel_retry_button_$reelId" else "reel_retry_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.reels_video_retry_desc),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.reels_video_retry),
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
