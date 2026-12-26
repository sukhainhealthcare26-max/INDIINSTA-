package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.model.DirectMessage
import com.example.ui.screens.DmUserAvatar
import com.example.ui.theme.IgBlue

val DM_QUICK_REACTION_EMOJIS = listOf("❤️", "😂", "😮", "😢", "🙏", "👍")

val DM_EXTENDED_REACTION_EMOJIS = listOf(
    "❤️", "🩷", "🔥", "✨", "🎉", "🥳",
    "😂", "🤣", "😍", "🤩", "🥰", "😘",
    "😮", "🤯", "🤔", "😅", "😎", "🥹",
    "😢", "😭", "😤", "😡", "👀", "💯",
    "👍", "👎", "👏", "🙌", "🙏", "🫶",
    "☕", "📸", "🎵", "🌟", "🚀", "✅"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MessageReactionPickerDialog(
    message: DirectMessage,
    currentUserReactionKey: String,
    onSelectEmoji: (String) -> Unit,
    onInspectDetails: () -> Unit,
    onUnsendMessage: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    var showAllEmojis by remember { mutableStateOf(false) }
    val selectedEmoji = if (currentUserReactionKey.isNotBlank()) {
        message.reactions[currentUserReactionKey]
    } else {
        null
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .testTag("dm_reaction_picker_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.dm_reaction_picker_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dm_reaction_picker_close")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.reels_cancel),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Quick Reaction Strip
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag("dm_reaction_quick_strip")
                ) {
                    DM_QUICK_REACTION_EMOJIS.forEach { emoji ->
                        val isSelected = emoji == selectedEmoji
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) IgBlue.copy(alpha = 0.16f) else Color.Transparent,
                            border = if (isSelected) BorderStroke(1.5.dp, IgBlue) else null,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable {
                                    onSelectEmoji(emoji)
                                    onDismiss()
                                }
                                .testTag("dm_reaction_option_$emoji")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = emoji, fontSize = 22.sp)
                            }
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { showAllEmojis = !showAllEmojis }
                            .testTag("dm_reaction_more_emojis_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (showAllEmojis) Icons.Default.Remove else Icons.Default.Add,
                                contentDescription = stringResource(
                                    if (showAllEmojis) R.string.dm_reaction_less_emojis
                                    else R.string.dm_reaction_more_emojis
                                ),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                if (!selectedEmoji.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.dm_reaction_tap_to_remove),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                    )
                }

                // Expandable Full Emoji Grid
                AnimatedVisibility(visible = showAllEmojis) {
                    Column(modifier = Modifier.padding(top = 8.dp)) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dm_reaction_emoji_grid")
                        ) {
                            DM_EXTENDED_REACTION_EMOJIS.forEach { emoji ->
                                val isSelected = emoji == selectedEmoji
                                Surface(
                                    shape = CircleShape,
                                    color = if (isSelected) IgBlue.copy(alpha = 0.16f) else Color.Transparent,
                                    border = if (isSelected) BorderStroke(1.5.dp, IgBlue) else null,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            onSelectEmoji(emoji)
                                            onDismiss()
                                        }
                                        .testTag("dm_reaction_grid_option_$emoji")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(text = emoji, fontSize = 21.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Spacer(modifier = Modifier.height(6.dp))

                // Message Quick Actions (Details / Unsend)
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onInspectDetails()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("dm_reaction_details_action")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.dm_reaction_view_details))
                    }

                    if (onUnsendMessage != null) {
                        TextButton(
                            onClick = {
                                onDismiss()
                                onUnsendMessage()
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dm_reaction_unsend_action")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.dm_reaction_unsend),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MessageReactionBadgesRow(
    messageId: String,
    reactions: Map<String, String>,
    currentUserReactionKey: String,
    isMe: Boolean,
    onToggleEmoji: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (reactions.isEmpty()) return

    val grouped = remember(reactions) {
        reactions.values
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
    }
    if (grouped.isEmpty()) return
    val myEmoji = if (currentUserReactionKey.isNotBlank()) reactions[currentUserReactionKey] else null

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(
            space = 4.dp,
            alignment = if (isMe) Alignment.End else Alignment.Start
        ),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .padding(top = 3.dp)
            .testTag("message_reactions_row_$messageId")
    ) {
        grouped.forEach { (emoji, count) ->
            val reactedByMe = emoji == myEmoji
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (reactedByMe) {
                    IgBlue.copy(alpha = 0.14f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                border = BorderStroke(
                    width = if (reactedByMe) 1.dp else 0.5.dp,
                    color = if (reactedByMe) {
                        IgBlue
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                shadowElevation = 1.dp,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onToggleEmoji(emoji) }
                    .testTag("message_reaction_badge_${messageId}_$emoji")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(text = emoji, fontSize = 13.sp)
                    if (count > 1) {
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (reactedByMe) IgBlue else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun OutgoingReadReceiptRow(
    message: DirectMessage,
    participantAvatar: String,
    participantUsername: String,
    isLatestReadOutgoing: Boolean,
    modifier: Modifier = Modifier
) {
    val isViewed = message.readStatus || message.isSeen
    Column(
        horizontalAlignment = Alignment.End,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
            modifier = Modifier
                .padding(end = 4.dp)
                .testTag("message_status_${message.id}")
        ) {
            if (message.isEncrypted) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Encrypted message",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier
                        .size(11.dp)
                        .testTag("message_e2ee_badge_${message.id}")
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = message.timestamp,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
            Spacer(modifier = Modifier.width(4.dp))
            if (isViewed) {
                Icon(
                    imageVector = Icons.Default.DoneAll,
                    contentDescription = "Message viewed checkmark",
                    tint = IgBlue,
                    modifier = Modifier
                        .size(14.dp)
                        .testTag("message_read_checkmark_${message.id}")
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = stringResource(R.string.dm_status_read),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = IgBlue,
                    modifier = Modifier.testTag("message_seen_indicator_${message.id}")
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Done,
                    contentDescription = "Message sent checkmark",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier
                        .size(13.dp)
                        .testTag("message_sent_checkmark_${message.id}")
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = stringResource(R.string.dm_status_sent),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }

        if (isViewed && isLatestReadOutgoing) {
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
                modifier = Modifier
                    .padding(end = 4.dp)
                    .testTag("chat_seen_avatar_${message.id}")
            ) {
                DmUserAvatar(
                    avatarUrl = participantAvatar,
                    displayName = participantUsername,
                    size = 14.dp
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (message.seenAt.isNotBlank()) {
                        stringResource(R.string.dm_status_seen_fmt, message.seenAt)
                    } else {
                        stringResource(R.string.dm_status_seen_label)
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
