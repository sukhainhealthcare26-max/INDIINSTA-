package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Comment
import com.example.ui.theme.IgBlue
import com.example.ui.theme.IgHeartRed

@Composable
internal fun ReelCommentRow(
    comment: Comment,
    currentUsername: String = "your_username",
    currentAuthUserId: String? = null,
    onToggleLike: () -> Unit = {},
    onReply: (String) -> Unit = {},
    onReact: (String) -> Unit = {},
    onDelete: () -> Unit = {},
    onBlockUser: (String) -> Unit = {},
    onAuthorClick: (String) -> Unit = {}
) {
    var showReactionPopup by remember(comment.id) { mutableStateOf(false) }
    var showCommentMenu by remember(comment.id) { mutableStateOf(false) }
    var showBlockConfirmDialog by remember(comment.id) { mutableStateOf(false) }

    val isOwnComment = comment.authorName.equals(currentUsername, ignoreCase = true) ||
        (currentAuthUserId != null && comment.userId.isNotBlank() && comment.userId == currentAuthUserId)

    val likeScale by animateFloatAsState(
        targetValue = if (comment.isLiked) 1.18f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "reel_comment_like_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reel_comment_item_${comment.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .pointerInput(comment.id) {
                    detectTapGestures(
                        onLongPress = {
                            showReactionPopup = true
                        }
                    )
                }
        ) {
            ReelCommentAvatar(
                avatarUrl = comment.authorAvatarUrl,
                username = comment.authorName,
                contentDescription = comment.authorName,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable { onAuthorClick(comment.authorName) }
            )

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = comment.authorName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.clickable { onAuthorClick(comment.authorName) }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = comment.timeAgo,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (comment.syncedToCloud) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Icon(
                            imageVector = Icons.Default.CloudDone,
                            contentDescription = stringResource(R.string.reel_comments_persisted_desc),
                            tint = Color(0xFF2E7D32),
                            modifier = Modifier.size(12.dp)
                        )
                    } else if (comment.userId.isNotBlank()) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Icon(
                            imageVector = Icons.Default.CloudQueue,
                            contentDescription = stringResource(R.string.reel_comments_saving_desc),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }

                Text(
                    text = formatMentionedText(comment.text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (comment.likesCount > 0) {
                        Text(
                            text = if (comment.likesCount == 1) {
                                stringResource(R.string.reel_comments_one_like)
                            } else {
                                stringResource(R.string.reel_comments_likes_fmt, comment.likesCount)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("reel_comment_likes_count_${comment.id}")
                        )
                    }
                    Text(
                        text = stringResource(R.string.reel_comments_reply),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clickable { onReply("@${comment.authorName} ") }
                            .padding(vertical = 4.dp)
                            .testTag("reel_comment_reply_btn_${comment.id}")
                    )
                    Text(
                        text = stringResource(R.string.reel_comments_react),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = IgBlue,
                        modifier = Modifier
                            .clickable { showReactionPopup = true }
                            .padding(vertical = 4.dp)
                            .testTag("reel_comment_react_btn_${comment.id}")
                    )
                }

                val allReactions = (comment.reactions + listOfNotNull(comment.userReaction)).distinct()
                if (allReactions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .testTag("reel_comment_reactions_badge_${comment.id}")
                    ) {
                        Text(
                            text = allReactions.joinToString(" "),
                            fontSize = 12.sp
                        )
                    }
                }
            }

            Box {
                IconButton(
                    onClick = { showCommentMenu = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("reel_comment_options_btn_${comment.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.reel_comments_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }

                DropdownMenu(
                    expanded = showCommentMenu,
                    onDismissRequest = { showCommentMenu = false }
                ) {
                    if (isOwnComment) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.reel_comments_delete),
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                showCommentMenu = false
                                onDelete()
                            },
                            modifier = Modifier.testTag("reel_comment_delete_${comment.id}")
                        )
                    } else {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.reel_comments_block_user_fmt, comment.authorName),
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            onClick = {
                                showCommentMenu = false
                                showBlockConfirmDialog = true
                            },
                            modifier = Modifier.testTag("reel_comment_block_user_${comment.authorName}")
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleLike,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("reel_comment_like_btn_${comment.id}")
            ) {
                Icon(
                    imageVector = if (comment.isLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(
                        if (comment.isLiked) R.string.reel_comments_unlike else R.string.reel_comments_like
                    ),
                    tint = if (comment.isLiked) IgHeartRed else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(16.dp)
                        .scale(likeScale)
                )
            }
        }

        if (showReactionPopup) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(bottom = 8.dp)
                    .testTag("reel_comment_emoji_reaction_bar_${comment.id}")
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    val quickEmojis = listOf("❤️", "🔥", "😂", "😮", "😢", "👏")
                    for (emoji in quickEmojis) {
                        Text(
                            text = emoji,
                            fontSize = 22.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    onReact(emoji)
                                    showReactionPopup = false
                                }
                                .padding(4.dp)
                                .testTag("reel_reaction_emoji_$emoji")
                        )
                    }
                }
            }
        }
    }

    if (showBlockConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showBlockConfirmDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.reel_comments_block_dialog_title_fmt, comment.authorName),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.reel_comments_block_dialog_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockConfirmDialog = false
                        onBlockUser(comment.authorName)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_block_reel_commenter_button")
                ) {
                    Text(stringResource(R.string.reels_block_confirm), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showBlockConfirmDialog = false },
                    modifier = Modifier.testTag("cancel_block_reel_commenter_button")
                ) {
                    Text(stringResource(R.string.reels_cancel), color = MaterialTheme.colorScheme.onSurface)
                }
            },
            modifier = Modifier.testTag("block_reel_commenter_dialog")
        )
    }
}

@Composable
internal fun ReelCommentAvatar(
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
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant)
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.background(MaterialTheme.colorScheme.primaryContainer)
        ) {
            Text(
                text = username.firstOrNull()?.uppercaseChar()?.toString() ?: "U",
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
