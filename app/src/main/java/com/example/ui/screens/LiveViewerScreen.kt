package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddReaction
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.firestore.LiveConnectionState
import com.example.data.firestore.LiveViewerPresence
import com.example.data.model.FloatingReactionParticle
import com.example.data.model.LiveComment
import com.example.data.model.LiveGiftEvent
import com.example.data.model.LiveReactionPalette
import com.example.data.model.LiveStream
import com.example.data.model.LiveVirtualGift
import com.example.ui.components.LiveCommentsStream
import com.example.ui.components.LiveConnectionPill
import com.example.ui.components.LiveFloatingReactionsOverlay
import com.example.ui.components.LiveGiftBannerToast
import com.example.ui.components.LiveGiftSheet
import com.example.ui.components.LivePinnedCommentBanner
import com.example.ui.components.LiveReactionPickerBar
import com.example.ui.components.LiveRedBadgeColor
import com.example.ui.components.LiveScrimChipColor
import com.example.ui.components.LiveTopGiftersPill
import com.example.ui.components.LiveTopGiftersSheet
import com.example.ui.components.LiveVideoSurface
import com.example.ui.components.LiveViewerCountPill
import com.example.ui.components.LiveViewersSheet
import com.example.ui.components.PulsingLiveBadge
import kotlinx.coroutines.delay
import org.webrtc.SurfaceViewRenderer

@Composable
fun LiveViewerScreen(
    stream: LiveStream,
    comments: List<LiveComment>,
    viewers: List<LiveViewerPresence>,
    viewerCount: Int,
    connectionState: LiveConnectionState,
    errorMessage: String?,
    onAttachRemoteRenderer: (SurfaceViewRenderer?) -> Unit,
    onSendComment: (String) -> Unit,
    onSendHeart: () -> Unit,
    onClose: () -> Unit,
    activeGiftBanner: LiveGiftEvent? = null,
    gifts: List<LiveGiftEvent> = emptyList(),
    isCurrentUserMuted: Boolean = false,
    onSendEmojiReaction: ((String) -> Unit)? = null,
    onSendGift: ((gift: LiveVirtualGift, quantity: Int, note: String, resolvedName: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var commentDraft by remember { mutableStateOf("") }
    var showViewersSheet by remember { mutableStateOf(false) }
    var showGiftSheet by remember { mutableStateOf(false) }
    var showTopGiftersSheet by remember { mutableStateOf(false) }
    var showReactionPicker by remember { mutableStateOf(false) }
    var floatingParticles by remember { mutableStateOf<List<FloatingReactionParticle>>(emptyList()) }
    var reactionSeed by remember { mutableIntStateOf(1) }
    var heartPulseTick by remember { mutableIntStateOf(0) }
    var heartPressed by remember { mutableStateOf(false) }
    var lastSeenCommentId by remember { mutableStateOf<String?>(null) }
    var lastSeenBannerId by remember { mutableStateOf<String?>(null) }
    var doubleTapBurstVisible by remember { mutableStateOf(false) }

    val heartScale by animateFloatAsState(
        targetValue = if (heartPressed) 1.28f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "live_heart_scale"
    )

    fun spawnBurst(emoji: String, count: Int, isHeartBurst: Boolean = emoji == "❤️") {
        val burst = LiveReactionPalette.createBurst(
            emoji = emoji,
            count = count,
            seedBase = reactionSeed++,
            isHeartBurst = isHeartBurst
        )
        floatingParticles = LiveReactionPalette.appendWithCap(floatingParticles, burst)
    }

    LaunchedEffect(heartPulseTick) {
        if (heartPulseTick > 0) {
            heartPressed = true
            delay(140L)
            heartPressed = false
        }
    }

    LaunchedEffect(doubleTapBurstVisible) {
        if (doubleTapBurstVisible) {
            delay(520L)
            doubleTapBurstVisible = false
        }
    }

    LaunchedEffect(comments.lastOrNull()?.id) {
        val newest = comments.lastOrNull() ?: return@LaunchedEffect
        if (newest.id != lastSeenCommentId) {
            val isInitial = lastSeenCommentId == null
            lastSeenCommentId = newest.id
            if (!isInitial && newest.isReaction && newest.text.length <= 8) {
                spawnBurst(newest.text, count = 2)
            }
        }
    }

    LaunchedEffect(activeGiftBanner?.id) {
        val gift = activeGiftBanner ?: return@LaunchedEffect
        if (gift.id != lastSeenBannerId) {
            lastSeenBannerId = gift.id
            spawnBurst(
                emoji = gift.giftEmoji,
                count = (gift.quantity + 4).coerceAtMost(8),
                isHeartBurst = false
            )
        }
    }

    BackHandler {
        when {
            showGiftSheet -> showGiftSheet = false
            showReactionPicker -> showReactionPicker = false
            else -> onClose()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(stream.isLive) {
                detectTapGestures(
                    onDoubleTap = {
                        if (stream.isLive) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            spawnBurst("❤️", count = 6, isHeartBurst = true)
                            heartPulseTick++
                            doubleTapBurstVisible = true
                            onSendHeart()
                        }
                    },
                    onTap = {
                        if (showReactionPicker) showReactionPicker = false
                    }
                )
            }
            .testTag("live_viewer_screen")
    ) {
        LiveVideoSurface(
            isLocal = false,
            isCameraEnabled = stream.isLive && connectionState != LiveConnectionState.ENDED,
            isFrontCamera = false,
            onAttachRenderer = onAttachRemoteRenderer,
            placeholderText = if (!stream.isLive || connectionState == LiveConnectionState.ENDED) {
                stringResource(R.string.live_stream_ended_banner)
            } else {
                stringResource(R.string.live_state_connecting)
            },
            modifier = Modifier.fillMaxSize()
        )

        // Subtle center pop heart on video double-tap
        AnimatedVisibility(
            visible = doubleTapBurstVisible,
            enter = scaleIn(
                initialScale = 0.4f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
            ) + fadeIn(),
            exit = scaleOut(targetScale = 1.5f) + fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Text(
                text = "❤️",
                fontSize = 84.sp
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(290.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.84f))
                    )
                )
        )

        // Floating heart & gift emoji stream rising above the heart button
        LiveFloatingReactionsOverlay(
            particles = floatingParticles,
            onParticleFinished = { id ->
                floatingParticles = floatingParticles.filterNot { it.id == id }
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 6.dp, bottom = 78.dp)
                .height(340.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            // Top bar: Host + LIVE badge + viewer count + close
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                AsyncImage(
                    model = stream.hostAvatarUrl.ifBlank { "https://i.pravatar.cc/120?u=${stream.hostUsername}" },
                    contentDescription = stream.hostUsername,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "@${stream.hostUsername}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stream.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                if (stream.isLive) {
                    PulsingLiveBadge()
                    Spacer(modifier = Modifier.width(6.dp))
                }
                LiveViewerCountPill(
                    viewerCount = viewerCount,
                    onClick = { showViewersSheet = true }
                )
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("live_viewer_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.live_close_desc),
                        tint = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiveConnectionPill(
                    state = if (stream.isLive) connectionState else LiveConnectionState.ENDED
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = LiveScrimChipColor
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = stringResource(R.string.live_summary_likes),
                            tint = LiveRedBadgeColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stream.likesCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.testTag("live_viewer_likes_count")
                        )
                    }
                }
                LiveTopGiftersPill(
                    totalCoins = gifts.sumOf { it.coinValue },
                    onClick = { showTopGiftersSheet = true }
                )
            }

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (!stream.isLive) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = LiveScrimChipColor,
                    modifier = Modifier.testTag("live_ended_banner")
                ) {
                    Text(
                        text = stringResource(R.string.live_stream_ended_banner),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            LiveGiftBannerToast(
                giftEvent = activeGiftBanner,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            if (stream.pinnedCommentText.isNotBlank()) {
                LivePinnedCommentBanner(
                    authorUsername = stream.pinnedCommentAuthor,
                    text = stream.pinnedCommentText,
                    isHost = false,
                    onUnpin = {},
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            LiveCommentsStream(
                comments = comments,
                pinnedCommentId = stream.pinnedCommentId,
                modifier = Modifier.padding(end = 56.dp)
            )

            if (isCurrentUserMuted && stream.isLive) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("live_viewer_muted_banner")
                ) {
                    Text(
                        text = stringResource(R.string.live_you_are_muted_banner),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = showReactionPicker && stream.isLive,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f),
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(top = 6.dp)
            ) {
                LiveReactionPickerBar(
                    onEmojiSelected = { emoji ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        spawnBurst(emoji, count = 4, isHeartBurst = emoji == "❤️")
                        if (emoji == "❤️" || emoji == "💖") {
                            heartPulseTick++
                        }
                        if (onSendEmojiReaction != null) {
                            onSendEmojiReaction(emoji)
                        } else {
                            onSendHeart()
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = commentDraft,
                    onValueChange = { commentDraft = it.take(300) },
                    placeholder = { Text(stringResource(R.string.live_comments_placeholder)) },
                    singleLine = true,
                    enabled = stream.isLive && !isCurrentUserMuted,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = Color.Black.copy(alpha = 0.5f),
                        unfocusedContainerColor = Color.Black.copy(alpha = 0.4f),
                        focusedBorderColor = Color.White.copy(alpha = 0.7f),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                        focusedPlaceholderColor = Color.White.copy(alpha = 0.6f),
                        unfocusedPlaceholderColor = Color.White.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("live_viewer_comment_input")
                )
                Spacer(modifier = Modifier.width(6.dp))
                IconButton(
                    onClick = {
                        val text = commentDraft.trim()
                        if (text.isNotEmpty()) {
                            onSendComment(text)
                            commentDraft = ""
                        }
                    },
                    enabled = stream.isLive && !isCurrentUserMuted,
                    modifier = Modifier
                        .background(LiveScrimChipColor, CircleShape)
                        .testTag("live_viewer_send_comment_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.live_send_comment_desc),
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = { showReactionPicker = !showReactionPicker },
                    enabled = stream.isLive,
                    modifier = Modifier
                        .background(
                            if (showReactionPicker) Color.White.copy(alpha = 0.28f) else LiveScrimChipColor,
                            CircleShape
                        )
                        .testTag("live_reaction_picker_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddReaction,
                        contentDescription = stringResource(R.string.live_reactions_toggle_desc),
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = { showGiftSheet = true },
                    enabled = stream.isLive,
                    modifier = Modifier
                        .background(Color(0xFFD97706).copy(alpha = 0.92f), CircleShape)
                        .testTag("live_gift_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CardGiftcard,
                        contentDescription = stringResource(R.string.live_send_gift_desc),
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        spawnBurst("❤️", count = 4, isHeartBurst = true)
                        heartPulseTick++
                        onSendHeart()
                    },
                    enabled = stream.isLive,
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = heartScale
                            scaleY = heartScale
                        }
                        .background(LiveRedBadgeColor.copy(alpha = 0.92f), CircleShape)
                        .testTag("live_viewer_heart_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = stringResource(R.string.live_send_heart_desc),
                        tint = Color.White
                    )
                }
            }
        }
    }

    if (showGiftSheet) {
        LiveGiftSheet(
            hostUsername = stream.hostUsername,
            isStreamLive = stream.isLive,
            onSendGift = { gift, quantity, note, resolvedName ->
                spawnBurst(
                    emoji = gift.emoji,
                    count = (gift.burstCount + quantity).coerceAtMost(9),
                    isHeartBurst = false
                )
                onSendGift?.invoke(gift, quantity, note, resolvedName)
            },
            onDismiss = { showGiftSheet = false }
        )
    }

    if (showViewersSheet) {
        LiveViewersSheet(
            viewers = viewers,
            onDismiss = { showViewersSheet = false }
        )
    }

    if (showTopGiftersSheet) {
        LiveTopGiftersSheet(
            gifts = gifts,
            onDismiss = { showTopGiftersSheet = false }
        )
    }
}
