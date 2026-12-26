package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.firestore.LiveConnectionState
import com.example.data.firestore.LivePresenceUtils
import com.example.data.firestore.LiveViewerPresence
import com.example.data.model.LiveComment

internal val LiveRedBadgeColor = Color(0xFFE53935)
internal val LiveScrimChipColor = Color.Black.copy(alpha = 0.56f)

@Composable
internal fun PulsingLiveBadge(
    label: String = stringResource(R.string.live_badge),
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "live_badge_pulse")
    val dotAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.4f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
        label = "live_badge_alpha"
    )
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = LiveRedBadgeColor,
        modifier = modifier.testTag("live_badge")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .alpha(dotAlpha)
                    .background(Color.White, CircleShape)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun LiveViewerCountPill(
    viewerCount: Int,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val clickModifier = if (onClick != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    } else {
        Modifier
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = LiveScrimChipColor,
        modifier = modifier
            .then(clickModifier)
            .testTag("live_viewer_count_pill")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Visibility,
                contentDescription = stringResource(R.string.live_viewer_count_desc),
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = viewerCount.coerceAtLeast(0).toString(),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun LiveConnectionPill(
    state: LiveConnectionState,
    modifier: Modifier = Modifier
) {
    val (labelRes, dotColor) = when (state) {
        LiveConnectionState.CONNECTING,
        LiveConnectionState.STARTING -> R.string.live_state_connecting to Color(0xFFFFB300)
        LiveConnectionState.LIVE -> R.string.live_state_live to Color(0xFF4CAF50)
        LiveConnectionState.RECONNECTING -> R.string.live_state_reconnecting to Color(0xFFFF9800)
        LiveConnectionState.ENDED -> R.string.live_state_ended to Color(0xFFB0BEC5)
        LiveConnectionState.ERROR -> R.string.live_state_error to LiveRedBadgeColor
        else -> return
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = LiveScrimChipColor,
        modifier = modifier.testTag("live_connection_state_pill")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(dotColor, CircleShape)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun LiveCommentsStream(
    comments: List<LiveComment>,
    pinnedCommentId: String = "",
    onCommentClick: ((LiveComment) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    LaunchedEffect(comments.size) {
        if (comments.isNotEmpty()) {
            listState.animateScrollToItem(comments.lastIndex)
        }
    }
    LazyColumn(
        state = listState,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 220.dp)
            .testTag("live_comments_list")
    ) {
        items(comments, key = { it.id }) { comment ->
            val isPinned = pinnedCommentId.isNotBlank() && comment.id == pinnedCommentId
            val rowModifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(
                    when {
                        isPinned -> Color(0xFF4A3700).copy(alpha = 0.72f)
                        comment.isReaction -> Color.Black.copy(alpha = 0.30f)
                        else -> Color.Black.copy(alpha = 0.45f)
                    }
                )
                .then(
                    if (onCommentClick != null) {
                        Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onCommentClick(comment) }
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("live_comment_item_${comment.id}")

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = rowModifier
            ) {
                if (isPinned) {
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = stringResource(R.string.live_pinned_label),
                        tint = Color(0xFFFFC107),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                }
                if (comment.senderAvatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = comment.senderAvatarUrl,
                        contentDescription = comment.senderUsername,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = "@${comment.senderUsername} ",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1
                )
                Text(
                    text = comment.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.94f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LiveViewersSheet(
    viewers: List<LiveViewerPresence>,
    onDismiss: () -> Unit,
    isHost: Boolean = false,
    hostUserId: String = "",
    mutedUserIds: Set<String> = emptySet(),
    onToggleMuteViewer: ((viewerUid: String, username: String) -> Unit)? = null,
    onBlockViewer: ((viewerUid: String, username: String) -> Unit)? = null
) {
    val active = LivePresenceUtils.filterActiveViewers(viewers, System.currentTimeMillis())
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("live_viewers_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = stringResource(R.string.live_viewers_sheet_title, active.size),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            if (active.isEmpty()) {
                Text(
                    text = stringResource(R.string.live_viewers_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .heightIn(max = 320.dp)
                ) {
                    items(active, key = { it.userId }) { viewer ->
                        val isMuted = viewer.userId in mutedUserIds
                        val canModerate = isHost && viewer.userId != hostUserId
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("live_viewer_row_${viewer.userId}")
                        ) {
                            AsyncImage(
                                model = viewer.avatarUrl.ifBlank { "https://i.pravatar.cc/100?u=${viewer.username}" },
                                contentDescription = viewer.username,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "@${viewer.username}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    if (isMuted) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.errorContainer
                                        ) {
                                            Text(
                                                text = stringResource(R.string.live_viewer_muted_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = viewer.state.replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (canModerate) {
                                IconButton(
                                    onClick = { onToggleMuteViewer?.invoke(viewer.userId, viewer.username) },
                                    modifier = Modifier.testTag("live_viewer_mute_${viewer.userId}")
                                ) {
                                    Icon(
                                        imageVector = if (isMuted) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                                        contentDescription = stringResource(R.string.live_viewer_mute_desc),
                                        tint = if (isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onBlockViewer?.invoke(viewer.userId, viewer.username) },
                                    modifier = Modifier.testTag("live_viewer_block_${viewer.userId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Block,
                                        contentDescription = stringResource(R.string.live_viewer_block_desc),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
