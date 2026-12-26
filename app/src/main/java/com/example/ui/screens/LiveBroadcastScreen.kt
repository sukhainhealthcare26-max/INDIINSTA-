package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.firestore.LiveBroadcastSummary
import com.example.data.firestore.LiveConnectionState
import com.example.data.firestore.LivePresenceUtils
import com.example.data.firestore.LiveViewerPresence
import com.example.data.model.FloatingReactionParticle
import com.example.data.model.LiveComment
import com.example.data.model.LiveGiftEvent
import com.example.data.model.LiveReactionPalette
import com.example.data.model.LiveStream
import com.example.ui.components.LiveCommentModerationSheet
import com.example.ui.components.LiveCommentsStream
import com.example.ui.components.LiveConnectionPill
import com.example.ui.components.LiveFloatingReactionsOverlay
import com.example.ui.components.LiveGiftBannerToast
import com.example.ui.components.LivePinnedCommentBanner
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
import androidx.compose.runtime.mutableIntStateOf

@Composable
fun LiveBroadcastScreen(
    activeStream: LiveStream?,
    comments: List<LiveComment>,
    viewers: List<LiveViewerPresence>,
    viewerCount: Int,
    connectionState: LiveConnectionState,
    summary: LiveBroadcastSummary?,
    isCloudSignedIn: Boolean,
    isMicMuted: Boolean,
    isCameraEnabled: Boolean,
    isFrontCamera: Boolean,
    errorMessage: String?,
    onStartPreview: () -> Unit,
    onAttachLocalRenderer: (SurfaceViewRenderer?) -> Unit,
    onStartBroadcast: (String) -> Unit,
    onEndBroadcast: () -> Unit,
    onSendComment: (String) -> Unit,
    onToggleMic: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onDismissError: () -> Unit,
    onClose: () -> Unit,
    activeGiftBanner: LiveGiftEvent? = null,
    gifts: List<LiveGiftEvent> = emptyList(),
    mutedUserIds: Set<String> = emptySet(),
    onPinComment: ((LiveComment) -> Unit)? = null,
    onUnpinComment: (() -> Unit)? = null,
    onDeleteComment: ((String) -> Unit)? = null,
    onToggleMuteViewer: ((viewerUid: String, username: String) -> Unit)? = null,
    onBlockViewer: ((viewerUid: String, username: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val defaultLiveTitle = stringResource(R.string.live_default_title)
    var hasCameraAndMic by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var titleInput by remember { mutableStateOf("") }
    var commentDraft by remember { mutableStateOf("") }
    var showEndDialog by remember { mutableStateOf(false) }
    var showViewersSheet by remember { mutableStateOf(false) }
    var showTopGiftersSheet by remember { mutableStateOf(false) }
    var commentToModerate by remember { mutableStateOf<LiveComment?>(null) }
    var elapsedSeconds by remember(activeStream?.id) { mutableLongStateOf(0L) }
    var floatingParticles by remember { mutableStateOf<List<FloatingReactionParticle>>(emptyList()) }
    var reactionSeed by remember { mutableIntStateOf(1) }
    var lastSeenCommentId by remember { mutableStateOf<String?>(null) }
    var lastSeenBannerId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(comments.lastOrNull()?.id) {
        val newest = comments.lastOrNull() ?: return@LaunchedEffect
        if (newest.id != lastSeenCommentId) {
            val isInitial = lastSeenCommentId == null
            lastSeenCommentId = newest.id
            if (!isInitial && newest.isReaction && newest.text.length <= 8) {
                val burst = LiveReactionPalette.createBurst(
                    emoji = newest.text,
                    count = 3,
                    seedBase = reactionSeed++
                )
                floatingParticles = LiveReactionPalette.appendWithCap(floatingParticles, burst)
            }
        }
    }

    LaunchedEffect(activeGiftBanner?.id) {
        val gift = activeGiftBanner ?: return@LaunchedEffect
        if (gift.id != lastSeenBannerId) {
            lastSeenBannerId = gift.id
            val burst = LiveReactionPalette.createBurst(
                emoji = gift.giftEmoji,
                count = (gift.quantity + 4).coerceAtMost(8),
                seedBase = reactionSeed++,
                isHeartBurst = false
            )
            floatingParticles = LiveReactionPalette.appendWithCap(floatingParticles, burst)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = (grants[Manifest.permission.CAMERA] == true) &&
            (grants[Manifest.permission.RECORD_AUDIO] == true)
        hasCameraAndMic = granted
        if (granted) onStartPreview()
    }

    LaunchedEffect(hasCameraAndMic) {
        if (hasCameraAndMic) onStartPreview()
    }

    LaunchedEffect(activeStream?.id) {
        if (activeStream != null) {
            val started = activeStream.startedAt
            while (true) {
                elapsedSeconds = ((System.currentTimeMillis() - started) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        }
    }

    BackHandler {
        when {
            summary != null -> onClose()
            activeStream != null -> showEndDialog = true
            else -> onClose()
        }
    }

    if (summary != null) {
        LiveSummaryScreen(summary = summary, onDone = onClose, modifier = modifier)
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("live_broadcast_screen")
    ) {
        if (hasCameraAndMic) {
            LiveVideoSurface(
                isLocal = true,
                isCameraEnabled = isCameraEnabled,
                isFrontCamera = isFrontCamera,
                onAttachRenderer = onAttachLocalRenderer,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF1A1025), Color(0xFF0D0D12), Color(0xFF1A1025))
                        )
                    )
            )
        }

        // Top & bottom subtle gradient scrims for crisp readability over camera feed
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Top bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (activeStream != null) {
                    PulsingLiveBadge()
                    Spacer(modifier = Modifier.width(8.dp))
                    LiveViewerCountPill(
                        viewerCount = viewerCount,
                        onClick = { showViewersSheet = true }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = LiveScrimChipColor
                    ) {
                        Text(
                            text = LivePresenceUtils.formatDuration(elapsedSeconds),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = Color.White,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("live_duration_timer")
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Button(
                        onClick = { showEndDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LiveRedBadgeColor,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("live_end_button")
                    ) {
                        Text(
                            text = stringResource(R.string.live_end_button),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.live_setup_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("live_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.live_close_desc),
                            tint = Color.White
                        )
                    }
                }
            }

            if (activeStream != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiveConnectionPill(state = connectionState)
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
                                text = activeStream.likesCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                    LiveTopGiftersPill(
                        totalCoins = gifts.sumOf { it.coinValue },
                        onClick = { showTopGiftersSheet = true }
                    )
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissError) {
                            Text(stringResource(R.string.live_ok))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            if (activeStream == null) {
                // Pre-live setup card
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.Black.copy(alpha = 0.72f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = stringResource(R.string.live_setup_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedTextField(
                            value = titleInput,
                            onValueChange = { titleInput = it.take(120) },
                            label = { Text(stringResource(R.string.live_title_label)) },
                            placeholder = { Text(stringResource(R.string.live_title_placeholder)) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = LiveRedBadgeColor,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                                focusedLabelColor = Color.White,
                                unfocusedLabelColor = Color.White.copy(alpha = 0.7f),
                                focusedPlaceholderColor = Color.White.copy(alpha = 0.5f),
                                unfocusedPlaceholderColor = Color.White.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("live_title_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.live_turn_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.65f)
                            )
                        }
                        if (!isCloudSignedIn) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.9f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("live_sign_in_banner")
                            ) {
                                Text(
                                    text = stringResource(R.string.live_sign_in_required),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        if (!hasCameraAndMic) {
                            Text(
                                text = stringResource(R.string.live_permissions_required),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                            OutlinedButton(
                                onClick = {
                                    permissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.CAMERA,
                                            Manifest.permission.RECORD_AUDIO
                                        )
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("live_grant_permissions_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.live_grant_permissions),
                                    color = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        val isStarting = connectionState == LiveConnectionState.STARTING
                        Button(
                            onClick = { onStartBroadcast(titleInput.ifBlank { defaultLiveTitle }) },
                            enabled = !isStarting && isCloudSignedIn,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LiveRedBadgeColor,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("live_go_live_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Podcasts,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(
                                    if (isStarting) R.string.live_starting_button else R.string.live_start_button
                                ),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            } else {
                // Live studio controls + comments
                LiveGiftBannerToast(
                    giftEvent = activeGiftBanner,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                if (activeStream.pinnedCommentText.isNotBlank()) {
                    LivePinnedCommentBanner(
                        authorUsername = activeStream.pinnedCommentAuthor,
                        text = activeStream.pinnedCommentText,
                        isHost = true,
                        onUnpin = { onUnpinComment?.invoke() },
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        if (comments.isNotEmpty() && onPinComment != null) {
                            Text(
                                text = stringResource(R.string.live_viewer_tap_to_moderate),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                        LiveCommentsStream(
                            comments = comments,
                            pinnedCommentId = activeStream.pinnedCommentId,
                            onCommentClick = if (onPinComment != null || onDeleteComment != null || onToggleMuteViewer != null) {
                                { selected -> commentToModerate = selected }
                            } else null
                        )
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
                                    .testTag("live_host_comment_input")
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
                                modifier = Modifier
                                    .background(LiveScrimChipColor, CircleShape)
                                    .testTag("live_host_send_comment_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = stringResource(R.string.live_send_comment_desc),
                                    tint = Color.White
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    // Vertical studio action rail
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        IconButton(
                            onClick = onSwitchCamera,
                            modifier = Modifier
                                .background(LiveScrimChipColor, CircleShape)
                                .testTag("live_switch_camera_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Cameraswitch,
                                contentDescription = stringResource(R.string.live_switch_camera_desc),
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = onToggleMic,
                            modifier = Modifier
                                .background(
                                    if (isMicMuted) LiveRedBadgeColor else LiveScrimChipColor,
                                    CircleShape
                                )
                                .testTag("live_toggle_mic_button")
                        ) {
                            Icon(
                                imageVector = if (isMicMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                contentDescription = stringResource(R.string.live_mute_mic_desc),
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = onToggleCamera,
                            modifier = Modifier
                                .background(
                                    if (!isCameraEnabled) LiveRedBadgeColor else LiveScrimChipColor,
                                    CircleShape
                                )
                                .testTag("live_toggle_camera_button")
                        ) {
                            Icon(
                                imageVector = if (isCameraEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                contentDescription = stringResource(R.string.live_toggle_camera_desc),
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }

        if (activeStream != null && floatingParticles.isNotEmpty()) {
            LiveFloatingReactionsOverlay(
                particles = floatingParticles,
                onParticleFinished = { id ->
                    floatingParticles = floatingParticles.filterNot { it.id == id }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 210.dp)
                    .height(320.dp)
            )
        }
    }

    if (showEndDialog) {
        AlertDialog(
            onDismissRequest = { showEndDialog = false },
            title = { Text(stringResource(R.string.live_end_dialog_title)) },
            text = { Text(stringResource(R.string.live_end_dialog_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showEndDialog = false
                        onEndBroadcast()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LiveRedBadgeColor),
                    modifier = Modifier.testTag("live_end_confirm_button")
                ) {
                    Text(stringResource(R.string.live_end_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showEndDialog = false },
                    modifier = Modifier.testTag("live_end_cancel_button")
                ) {
                    Text(stringResource(R.string.live_end_cancel))
                }
            }
        )
    }

    if (showViewersSheet) {
        LiveViewersSheet(
            viewers = viewers,
            isHost = activeStream != null,
            hostUserId = activeStream?.hostUserId.orEmpty(),
            mutedUserIds = mutedUserIds,
            onToggleMuteViewer = onToggleMuteViewer,
            onBlockViewer = onBlockViewer,
            onDismiss = { showViewersSheet = false }
        )
    }

    if (showTopGiftersSheet) {
        LiveTopGiftersSheet(
            gifts = gifts,
            onDismiss = { showTopGiftersSheet = false }
        )
    }

    val modComment = commentToModerate
    if (modComment != null && activeStream != null) {
        val isPinned = activeStream.pinnedCommentId == modComment.id
        val isMuted = modComment.senderId.isNotBlank() && modComment.senderId in mutedUserIds
        val isOwn = modComment.senderId == activeStream.hostUserId
        LiveCommentModerationSheet(
            comment = modComment,
            isPinned = isPinned,
            isViewerMuted = isMuted,
            isOwnComment = isOwn,
            onPinToggle = {
                if (isPinned) onUnpinComment?.invoke() else onPinComment?.invoke(modComment)
            },
            onDelete = { onDeleteComment?.invoke(modComment.id) },
            onMuteToggle = { onToggleMuteViewer?.invoke(modComment.senderId, modComment.senderUsername) },
            onBlock = { onBlockViewer?.invoke(modComment.senderId, modComment.senderUsername) },
            onDismiss = { commentToModerate = null }
        )
    }
}

@Composable
private fun LiveSummaryScreen(
    summary: LiveBroadcastSummary,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("live_summary_screen")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Podcasts,
                contentDescription = null,
                tint = LiveRedBadgeColor,
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.live_summary_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = summary.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp, horizontal = 12.dp)
                ) {
                    SummaryMetric(
                        label = stringResource(R.string.live_summary_duration),
                        value = LivePresenceUtils.formatDuration(summary.durationSeconds)
                    )
                    SummaryMetric(
                        label = stringResource(R.string.live_summary_peak_viewers),
                        value = summary.peakViewers.toString()
                    )
                    SummaryMetric(
                        label = stringResource(R.string.live_summary_likes),
                        value = summary.likesCount.toString()
                    )
                    SummaryMetric(
                        label = stringResource(R.string.live_summary_comments),
                        value = summary.commentsCount.toString()
                    )
                    if (summary.giftsCount > 0) {
                        SummaryMetric(
                            label = stringResource(R.string.live_summary_gifts),
                            value = summary.giftsCount.toString()
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(28.dp))
            Button(
                onClick = onDone,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("live_summary_done_button")
            ) {
                Text(stringResource(R.string.live_done_button))
            }
        }
    }
}

@Composable
private fun SummaryMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
