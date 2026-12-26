package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.Reel
import com.example.ui.theme.IgHeartRed

@Composable
internal fun ReelsTopOverlayBar(
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onRecordReelClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.reels_title),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp
            ),
            color = Color.White,
            modifier = Modifier.testTag("reels_header_title")
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onToggleMute,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (isMuted) Color.Black.copy(alpha = 0.68f) else Color.Black.copy(alpha = 0.45f)
                    )
                    .border(
                        width = 1.dp,
                        color = if (isMuted) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.25f),
                        shape = CircleShape
                    )
                    .testTag("reel_mute_button")
            ) {
                Icon(
                    imageVector = if (isMuted) {
                        Icons.AutoMirrored.Filled.VolumeOff
                    } else {
                        Icons.AutoMirrored.Filled.VolumeUp
                    },
                    contentDescription = stringResource(
                        if (isMuted) R.string.reels_unmute_audio else R.string.reels_mute_audio
                    ),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(
                onClick = onRecordReelClick,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                    .testTag("record_reel_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Videocam,
                    contentDescription = stringResource(R.string.reels_create_reel),
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
internal fun ReelRightOverlayActions(
    reel: Reel,
    isPlaying: Boolean,
    isSaved: Boolean,
    onToggleLike: () -> Unit,
    onOpenComments: () -> Unit,
    onShare: () -> Unit,
    onToggleSave: () -> Unit,
    onAuthorClick: () -> Unit,
    onBlockUser: () -> Unit,
    onReportReel: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showReelOptionsMenu by remember(reel.id) { mutableStateOf(false) }
    var showBlockConfirmDialog by remember(reel.id) { mutableStateOf(false) }
    var showReportDialog by remember(reel.id) { mutableStateOf(false) }

    val likeScale by animateFloatAsState(
        targetValue = if (reel.isLiked) 1.15f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "reel_like_scale"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "disc_spin")
    val discRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .navigationBarsPadding()
            .padding(end = 12.dp, bottom = 24.dp)
    ) {
        IconButton(
            onClick = onToggleLike,
            modifier = Modifier
                .size(48.dp)
                .testTag("reel_like_button_${reel.id}")
        ) {
            Icon(
                imageVector = if (reel.isLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = stringResource(
                    if (reel.isLiked) R.string.reels_unlike else R.string.reels_like
                ),
                tint = if (reel.isLiked) IgHeartRed else Color.White,
                modifier = Modifier
                    .size(28.dp)
                    .scale(likeScale)
            )
        }
        Text(
            text = formatReelCount(reel.likesCount),
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.testTag("reel_likes_count_${reel.id}")
        )

        Spacer(modifier = Modifier.height(10.dp))

        IconButton(
            onClick = onOpenComments,
            modifier = Modifier
                .size(48.dp)
                .testTag("reel_comment_button_${reel.id}")
        ) {
            Icon(
                imageVector = Icons.Outlined.ChatBubbleOutline,
                contentDescription = stringResource(R.string.reels_comments),
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
        }
        Text(
            text = formatReelCount(reel.commentsCount),
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.testTag("reel_comments_count_${reel.id}")
        )

        Spacer(modifier = Modifier.height(10.dp))

        IconButton(
            onClick = onShare,
            modifier = Modifier
                .size(48.dp)
                .testTag("reel_share_button_${reel.id}")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Send,
                contentDescription = stringResource(R.string.reels_share),
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        IconButton(
            onClick = onToggleSave,
            modifier = Modifier
                .size(48.dp)
                .testTag("reel_save_button_${reel.id}")
        ) {
            Icon(
                imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Outlined.BookmarkBorder,
                contentDescription = stringResource(
                    if (isSaved) R.string.reels_remove_bookmark else R.string.reels_bookmark
                ),
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Box {
            IconButton(
                onClick = { showReelOptionsMenu = true },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("reel_options_button_${reel.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.reels_options),
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            DropdownMenu(
                expanded = showReelOptionsMenu,
                onDismissRequest = { showReelOptionsMenu = false }
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.reels_view_profile_fmt, reel.authorUsername)) },
                    onClick = {
                        showReelOptionsMenu = false
                        onAuthorClick()
                    },
                    modifier = Modifier.testTag("reel_view_profile_menu_item_${reel.id}")
                )
                if (onReportReel != null) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.reels_report_reel),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        },
                        onClick = {
                            showReelOptionsMenu = false
                            showReportDialog = true
                        },
                        modifier = Modifier.testTag("reel_report_menu_item_${reel.id}")
                    )
                }
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.reels_block_user_fmt, reel.authorUsername),
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    onClick = {
                        showReelOptionsMenu = false
                        showBlockConfirmDialog = true
                    },
                    modifier = Modifier.testTag("reel_block_user_menu_item")
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .rotate(if (isPlaying) discRotation else 0f)
                .clip(CircleShape)
                .background(Color(0xFF262626))
                .border(1.5.dp, Color.White, CircleShape)
        ) {
            ReelCreatorAvatar(
                avatarUrl = reel.authorAvatarUrl,
                username = reel.authorUsername,
                contentDescription = stringResource(R.string.reels_audio_cover_desc),
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
            )
        }
    }

    if (showBlockConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showBlockConfirmDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.reels_block_dialog_title_fmt, reel.authorUsername),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.reels_block_dialog_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockConfirmDialog = false
                        onBlockUser()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_block_reel_author_button")
                ) {
                    Text(stringResource(R.string.reels_block_confirm), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showBlockConfirmDialog = false },
                    modifier = Modifier.testTag("cancel_block_reel_author_button")
                ) {
                    Text(stringResource(R.string.reels_cancel), color = MaterialTheme.colorScheme.onSurface)
                }
            },
            modifier = Modifier.testTag("block_reel_author_confirm_dialog")
        )
    }

    if (showReportDialog && onReportReel != null) {
        ReportPostDialog(
            authorName = reel.authorUsername,
            onDismiss = { showReportDialog = false },
            onSubmit = { reason ->
                showReportDialog = false
                onReportReel(reason)
            }
        )
    }
}
