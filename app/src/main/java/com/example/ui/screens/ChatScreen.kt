package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.AddReaction
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.Post
import com.example.data.model.SharedPostAttachment
import com.example.ui.components.GoogleSignInCard
import com.example.ui.components.MessageReactionBadgesRow
import com.example.ui.components.MessageReactionPickerDialog
import com.example.ui.components.OutgoingReadReceiptRow
import com.example.ui.components.SharePostInChatDialog
import com.example.ui.components.SharedPostMessageBubbleCard
import com.example.ui.components.SharedPostPreviewDialog
import com.example.ui.theme.IgBlue
import com.example.ui.viewmodel.MessagesSyncState

@Composable
fun ChatScreen(
    conversation: Conversation,
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit,
    isBlocked: Boolean = false,
    onBlockUser: (String) -> Unit = {},
    onUnblockUser: (String) -> Unit = {},
    messagesSyncState: MessagesSyncState = MessagesSyncState.LocalOnly,
    sendError: String? = null,
    onDismissError: () -> Unit = {},
    ownKeyFingerprint: String = "",
    onVerifySafetyKey: (Boolean) -> Unit = {},
    onDeleteMessage: (String) -> Unit = {},
    onRotateEncryptionKey: (() -> Unit)? = null,
    onRefreshSync: () -> Unit = {},
    onGoogleAuthSuccess: () -> Unit = {},
    onBeforeSignOut: () -> Unit = {},
    shareablePosts: List<Post> = emptyList(),
    onSharePostInChat: ((Post, String) -> Unit)? = null,
    onOpenSharedPost: ((SharedPostAttachment) -> Unit)? = null,
    onToggleLike: (String) -> Unit = {},
    onToggleSave: (String) -> Unit = {},
    onOpenComments: (Post) -> Unit = {},
    onForwardPost: (Post) -> Unit = {},
    onAuthorClick: (String) -> Unit = {},
    onToggleReaction: (messageId: String, emoji: String) -> Unit = { _, _ -> },
    currentUserReactionKey: String = "",
    currentUserAvatar: String = "",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var messageInput by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    var showOptionsMenu by remember { mutableStateOf(false) }
    var showBlockConfirmDialog by remember { mutableStateOf(false) }
    var showSafetyDialog by remember { mutableStateOf(false) }
    var showPostPickerDialog by remember { mutableStateOf(false) }
    var selectedSharedPostForPreview by remember { mutableStateOf<SharedPostAttachment?>(null) }
    var selectedMessageForDetail by remember { mutableStateOf<DirectMessage?>(null) }
    var reactionPickerMessageId by remember { mutableStateOf<String?>(null) }
    val latestReadOutgoingId = remember(conversation.messages) {
        conversation.messages.lastOrNull { it.isMe && (it.readStatus || it.isSeen) }?.id
    }

    // Scroll to latest message whenever conversation messages change
    LaunchedEffect(conversation.messages.size) {
        if (conversation.messages.isNotEmpty()) {
            listState.animateScrollToItem(conversation.messages.lastIndex)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .testTag("chat_screen")
        ) {
        // Chat Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("chat_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            // Participant Avatar + Online badge
            Box(contentAlignment = Alignment.BottomEnd) {
                DmUserAvatar(
                    avatarUrl = conversation.participantAvatarUrl,
                    displayName = conversation.participantName.ifBlank { conversation.participantUsername },
                    size = 38.dp
                )
                if (conversation.isOnline && !isBlocked) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(Color(0xFF31A24C), CircleShape)
                            .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = conversation.participantName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (conversation.isEncrypted) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = if (conversation.isKeyVerified) Icons.Default.VerifiedUser else Icons.Default.Lock,
                            contentDescription = if (conversation.isKeyVerified) "Verified end-to-end encrypted chat" else "End-to-end encrypted chat",
                            tint = Color(0xFF2E7D32),
                            modifier = Modifier
                                .size(14.dp)
                                .testTag("chat_header_e2ee_icon")
                        )
                    }
                    if (messagesSyncState is MessagesSyncState.Synced || conversation.syncedToCloud) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Icon(
                            imageVector = Icons.Default.CloudDone,
                            contentDescription = "Real-time cloud sync enabled",
                            tint = Color(0xFF2E7D32),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Text(
                    text = if (isBlocked) "Blocked account"
                    else if (conversation.isOnline) "Active now • @${conversation.participantUsername}"
                    else "@${conversation.participantUsername}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = if (isBlocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(
                    onClick = { showOptionsMenu = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_more_options_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Chat Options",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }

                DropdownMenu(
                    expanded = showOptionsMenu,
                    onDismissRequest = { showOptionsMenu = false }
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (conversation.isKeyVerified) "Encryption Verified ✓" else "Encryption & Safety Number",
                                fontWeight = FontWeight.Medium
                            )
                        },
                        onClick = {
                            showOptionsMenu = false
                            showSafetyDialog = true
                        },
                        modifier = Modifier.testTag("chat_encryption_info_menu_item")
                    )
                    if (isBlocked) {
                        DropdownMenuItem(
                            text = { Text("Unblock @${conversation.participantUsername}") },
                            onClick = {
                                showOptionsMenu = false
                                onUnblockUser(conversation.participantUsername)
                                Toast.makeText(context, "Unblocked @${conversation.participantUsername}", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.testTag("chat_unblock_user_menu_item")
                        )
                    } else {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "Block @${conversation.participantUsername}",
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            onClick = {
                                showOptionsMenu = false
                                showBlockConfirmDialog = true
                            },
                            modifier = Modifier.testTag("chat_block_user_menu_item")
                        )
                    }
                }
            }
        }

        if (isBlocked) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag("chat_blocked_banner")
            ) {
                Icon(
                    imageVector = Icons.Default.Block,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "You blocked @${conversation.participantUsername}. Neither of you can message each other.",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(4.dp))
                TextButton(
                    onClick = {
                        onUnblockUser(conversation.participantUsername)
                        Toast.makeText(context, "Unblocked @${conversation.participantUsername}", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.testTag("chat_unblock_button")
                ) {
                    Text("Unblock", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

        // End-to-End Encrypted security & verification banner
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (conversation.isEncrypted) Color(0xFF2E7D32).copy(alpha = 0.09f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                )
                .clickable(
                    onClickLabel = "Inspect encryption safety number",
                    onClick = { showSafetyDialog = true }
                )
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("chat_privacy_security_banner")
        ) {
            Icon(
                imageVector = if (conversation.isKeyVerified) Icons.Default.VerifiedUser else Icons.Default.Lock,
                contentDescription = "End-to-End Encrypted",
                tint = if (conversation.isEncrypted) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = when {
                    conversation.isKeyVerified -> "End-to-End Encrypted • Verified • Tap for key details"
                    conversation.isEncrypted && messagesSyncState is MessagesSyncState.Synced ->
                        "End-to-End Encrypted • Live Firestore sync • Verify key"
                    conversation.isEncrypted ->
                        "End-to-End Encrypted • AES-256-GCM + ECDH • Tap to verify"
                    else -> "Messages are synchronized with Firestore privacy."
                },
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                color = if (conversation.isEncrypted) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (messagesSyncState is MessagesSyncState.AuthRequired) {
            GoogleSignInCard(
                onAuthSuccess = onGoogleAuthSuccess,
                onSignOut = onRefreshSync,
                onBeforeSignOut = onBeforeSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("chat_auth_required_banner")
            )
        } else if (messagesSyncState is MessagesSyncState.Error && sendError.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chat_sync_error_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = "Real-time sync error",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = messagesSyncState.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onRefreshSync,
                        modifier = Modifier.testTag("chat_sync_retry_button")
                    ) {
                        Text("Retry", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (!sendError.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chat_error_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = "Message error",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = sendError,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismissError,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss error",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Messages List
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("chat_messages_list")
        ) {
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp)
                ) {
                    DmUserAvatar(
                        avatarUrl = conversation.participantAvatarUrl,
                        displayName = conversation.participantName.ifBlank { conversation.participantUsername },
                        size = 70.dp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = conversation.participantName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "@${conversation.participantUsername} • InstaIndi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (conversation.messages.isEmpty()) {
                item(key = "chat_empty_prompt") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 8.dp)
                            .testTag("chat_empty_state_prompt")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Text(
                                text = if (isBlocked) "Messaging is disabled while blocked." else "No messages yet",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (isBlocked) {
                                    "Unblock @${conversation.participantUsername} to resume your conversation."
                                } else {
                                    "Say hi to @${conversation.participantUsername} or tap a quick reaction below to start an encrypted chat."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            items(conversation.messages, key = { it.id }) { message ->
                ChatMessageBubble(
                    message = message,
                    participantAvatar = conversation.participantAvatarUrl,
                    participantUsername = conversation.participantUsername,
                    currentUserReactionKey = currentUserReactionKey,
                    isLatestReadOutgoing = message.id == latestReadOutgoingId,
                    onClick = { selectedMessageForDetail = message },
                    onOpenReactionPicker = { reactionPickerMessageId = message.id },
                    onToggleReaction = { emoji -> onToggleReaction(message.id, emoji) },
                    onOpenSharedPost = { attachment ->
                        if (onOpenSharedPost != null) {
                            onOpenSharedPost(attachment)
                        } else {
                            selectedSharedPostForPreview = attachment
                        }
                    }
                )
            }
        }

        if (isBlocked) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag("chat_blocked_bottom_bar"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp, horizontal = 14.dp)
                ) {
                    Text(
                        text = "You blocked this account.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            onUnblockUser(conversation.participantUsername)
                            Toast.makeText(context, "Unblocked @${conversation.participantUsername}", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("chat_blocked_bar_unblock_btn")
                    ) {
                        Text("Unblock", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            // Quick Emoji Reaction Shortcuts Bar
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                val quickEmojis = listOf("❤️", "🔥", "😂", "👍", "🙌", "✨")
                for (emoji in quickEmojis) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onSendMessage(emoji) }
                    ) {
                        Text(text = emoji, fontSize = 20.sp)
                    }
                }
            }

            // Message Input Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                if (onSharePostInChat != null || shareablePosts.isNotEmpty()) {
                    IconButton(
                        onClick = { showPostPickerDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_share_post_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = stringResource(R.string.dm_share_post_desc),
                            tint = IgBlue,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = messageInput,
                    onValueChange = { if (it.length <= 2000) messageInput = it },
                    placeholder = { Text("Message...", fontSize = 14.sp) },
                    singleLine = false,
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (messageInput.isNotBlank()) {
                                onSendMessage(messageInput)
                                messageInput = ""
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_text_input")
                )

                Spacer(modifier = Modifier.width(6.dp))

                val canSend = messageInput.isNotBlank()
                IconButton(
                    onClick = {
                        if (canSend) {
                            onSendMessage(messageInput)
                            messageInput = ""
                        }
                    },
                    enabled = canSend,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = if (canSend) IgBlue else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.size(24.dp)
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
                    text = "Block @${conversation.participantUsername}?",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "They won't be able to message you, view your profile, or interact with your posts on InstaIndi. InstaIndi won't let them know that you blocked them.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockConfirmDialog = false
                        onBlockUser(conversation.participantUsername)
                        Toast.makeText(context, "Blocked @${conversation.participantUsername}", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_chat_block_button")
                ) {
                    Text("Block", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showBlockConfirmDialog = false },
                    modifier = Modifier.testTag("cancel_chat_block_button")
                ) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurface)
                }
            },
            modifier = Modifier.testTag("chat_block_dialog")
        )
    }

    if (showSafetyDialog) {
        AlertDialog(
            onDismissRequest = { showSafetyDialog = false },
            icon = {
                Icon(
                    imageVector = if (conversation.isKeyVerified) Icons.Default.VerifiedUser else Icons.Default.Lock,
                    contentDescription = "Encryption Safety Verification",
                    tint = Color(0xFF2E7D32),
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "End-to-End Encryption",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Messages between you and @${conversation.participantUsername} are encrypted on your device before sync. Only the two participants can read them.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Safety Number",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = conversation.safetyNumber.ifBlank { "Generating ECDH P-256 verification code..." },
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("chat_safety_number_text")
                            )
                            if (ownKeyFingerprint.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Your key fingerprint: $ownKeyFingerprint",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (onRotateEncryptionKey != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                TextButton(
                                    onClick = {
                                        onRotateEncryptionKey()
                                        Toast.makeText(
                                            context,
                                            "New ECDH P-256 identity key generated",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    modifier = Modifier.testTag("chat_rotate_key_button")
                                ) {
                                    Text(
                                        text = "Rotate Identity Key",
                                        fontWeight = FontWeight.SemiBold,
                                        color = IgBlue
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val nextVerified = !conversation.isKeyVerified
                        onVerifySafetyKey(nextVerified)
                        showSafetyDialog = false
                        Toast.makeText(
                            context,
                            if (nextVerified) "Safety key marked as verified" else "Verification cleared",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                    modifier = Modifier.testTag("chat_confirm_verify_key_button")
                ) {
                    Text(
                        text = if (conversation.isKeyVerified) "Unverify Key" else "Mark Key Verified",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSafetyDialog = false },
                    modifier = Modifier.testTag("chat_close_verify_dialog_button")
                ) {
                    Text("Close")
                }
            },
            modifier = Modifier.testTag("chat_e2ee_verify_dialog")
        )
    }

    selectedMessageForDetail?.let { detailMsg ->
        AlertDialog(
            onDismissRequest = { selectedMessageForDetail = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Message Encryption Details",
                    tint = if (detailMsg.isEncrypted) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = if (detailMsg.isMe) "Your Encrypted Message" else "Message from @${detailMsg.senderUsername}",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = detailMsg.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text(
                                text = if (detailMsg.isEncrypted) {
                                    "Protocol: ${detailMsg.encryptionVersion.ifBlank { "e2ee-v1" }} • ECDH P-256 + AES-256-GCM"
                                } else {
                                    "Standard message"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (detailMsg.isEncrypted) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (detailMsg.isEncrypted && detailMsg.ciphertextPreview.isNotBlank()) {
                                Text(
                                    text = "Ciphertext: ${detailMsg.ciphertextPreview}...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("chat_message_ciphertext_preview")
                                )
                            }
                            Text(
                                text = "Time: ${detailMsg.timestamp}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (detailMsg.isMe) {
                                val isRead = detailMsg.readStatus || detailMsg.isSeen
                                Text(
                                    text = when {
                                        isRead && detailMsg.seenAt.isNotBlank() ->
                                            stringResource(R.string.dm_detail_read_fmt, detailMsg.seenAt)
                                        isRead -> stringResource(R.string.dm_detail_read_simple)
                                        else -> stringResource(R.string.dm_detail_sent_waiting)
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isRead) IgBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("chat_detail_read_status")
                                )
                            }
                            if (detailMsg.reactions.isNotEmpty()) {
                                Text(
                                    text = stringResource(
                                        R.string.dm_detail_reactions_fmt,
                                        detailMsg.reactions.values.joinToString(" ")
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("chat_detail_reactions_summary")
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (detailMsg.isMe) {
                    Button(
                        onClick = {
                            onDeleteMessage(detailMsg.id)
                            selectedMessageForDetail = null
                            Toast.makeText(context, "Message unsent", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("chat_unsend_message_button")
                    ) {
                        Text("Unsend Message", fontWeight = FontWeight.Bold)
                    }
                } else {
                    TextButton(
                        onClick = { selectedMessageForDetail = null },
                        modifier = Modifier.testTag("chat_close_message_detail_button")
                    ) {
                        Text("Close")
                    }
                }
            },
            dismissButton = {
                if (detailMsg.isMe) {
                    TextButton(
                        onClick = { selectedMessageForDetail = null },
                        modifier = Modifier.testTag("chat_close_message_detail_button")
                    ) {
                        Text("Close")
                    }
                }
            },
            modifier = Modifier.testTag("chat_message_detail_dialog")
        )
    }

    reactionPickerMessageId?.let { pickerMsgId ->
        val pickerMsg = conversation.messages.firstOrNull { it.id == pickerMsgId }
        if (pickerMsg != null) {
            MessageReactionPickerDialog(
                message = pickerMsg,
                currentUserReactionKey = currentUserReactionKey,
                onSelectEmoji = { emoji -> onToggleReaction(pickerMsg.id, emoji) },
                onInspectDetails = { selectedMessageForDetail = pickerMsg },
                onUnsendMessage = if (pickerMsg.isMe) {
                    {
                        onDeleteMessage(pickerMsg.id)
                        Toast.makeText(context, "Message unsent", Toast.LENGTH_SHORT).show()
                    }
                } else null,
                onDismiss = { reactionPickerMessageId = null }
            )
        } else {
            reactionPickerMessageId = null
        }
    }

    if (showPostPickerDialog && onSharePostInChat != null) {
        SharePostInChatDialog(
            friendUsername = conversation.participantUsername,
            posts = shareablePosts,
            onSharePost = { post, note -> onSharePostInChat(post, note) },
            onDismiss = { showPostPickerDialog = false }
        )
    }

    selectedSharedPostForPreview?.let { attachment ->
        val matchedLivePost = remember(attachment.postId, shareablePosts) {
            shareablePosts.firstOrNull { it.id == attachment.postId }
        }
        SharedPostPreviewDialog(
            attachment = attachment,
            livePost = matchedLivePost,
            currentUserAvatar = currentUserAvatar,
            onToggleLike = onToggleLike,
            onToggleSave = onToggleSave,
            onOpenComments = { post ->
                selectedSharedPostForPreview = null
                onOpenComments(post)
            },
            onForwardPost = { post ->
                selectedSharedPostForPreview = null
                onForwardPost(post)
            },
            onAuthorClick = { author ->
                selectedSharedPostForPreview = null
                onAuthorClick(author)
            },
            onDismiss = { selectedSharedPostForPreview = null }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatMessageBubble(
    message: DirectMessage,
    participantAvatar: String,
    participantUsername: String,
    currentUserReactionKey: String,
    isLatestReadOutgoing: Boolean,
    onClick: () -> Unit = {},
    onOpenReactionPicker: () -> Unit = {},
    onToggleReaction: (String) -> Unit = {},
    onOpenSharedPost: (SharedPostAttachment) -> Unit = {}
) {
    val sharedAttachment = message.sharedPost
    if (message.isMe) {
        // Outgoing message (Right side, InstaIndi Blue)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.Top
        ) {
            IconButton(
                onClick = onOpenReactionPicker,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("message_react_button_${message.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.AddReaction,
                    contentDescription = stringResource(R.string.dm_react_desc),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                if (sharedAttachment != null) {
                    SharedPostMessageBubbleCard(
                        message = message,
                        sharedPost = sharedAttachment,
                        isMe = true,
                        onOpenSharedPost = onOpenSharedPost,
                        onInspectDetails = onClick
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 264.dp)
                            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomStart = 18.dp, bottomEnd = 18.dp))
                            .background(IgBlue)
                            .combinedClickable(
                                onClickLabel = "Inspect encrypted message details",
                                onLongClickLabel = stringResource(R.string.dm_react_desc),
                                onClick = onClick,
                                onLongClick = onOpenReactionPicker,
                                onDoubleClick = { onToggleReaction("❤️") }
                            )
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                            .testTag("message_bubble_${message.id}")
                    ) {
                        Text(
                            text = message.text,
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp)
                        )
                    }
                }
                MessageReactionBadgesRow(
                    messageId = message.id,
                    reactions = message.reactions,
                    currentUserReactionKey = currentUserReactionKey,
                    isMe = true,
                    onToggleEmoji = onToggleReaction
                )
                Spacer(modifier = Modifier.height(2.dp))
                OutgoingReadReceiptRow(
                    message = message,
                    participantAvatar = participantAvatar,
                    participantUsername = participantUsername,
                    isLatestReadOutgoing = isLatestReadOutgoing
                )
            }
        }
    } else {
        // Incoming message (Left side, Grey)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.Bottom
        ) {
            DmUserAvatar(
                avatarUrl = participantAvatar,
                displayName = message.senderUsername,
                size = 28.dp,
                modifier = Modifier.padding(bottom = 2.dp)
            )

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.Start) {
                if (sharedAttachment != null) {
                    SharedPostMessageBubbleCard(
                        message = message,
                        sharedPost = sharedAttachment,
                        isMe = false,
                        onOpenSharedPost = onOpenSharedPost,
                        onInspectDetails = onClick
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 264.dp)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .combinedClickable(
                                onClickLabel = "Inspect encrypted message details",
                                onLongClickLabel = stringResource(R.string.dm_react_desc),
                                onClick = onClick,
                                onLongClick = onOpenReactionPicker,
                                onDoubleClick = { onToggleReaction("❤️") }
                            )
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                            .testTag("message_bubble_${message.id}")
                    ) {
                        Text(
                            text = message.text,
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp)
                        )
                    }
                }
                MessageReactionBadgesRow(
                    messageId = message.id,
                    reactions = message.reactions,
                    currentUserReactionKey = currentUserReactionKey,
                    isMe = false,
                    onToggleEmoji = onToggleReaction
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 4.dp)
                ) {
                    if (message.isEncrypted) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Encrypted incoming message",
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
                }
            }

            IconButton(
                onClick = onOpenReactionPicker,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("message_react_button_${message.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.AddReaction,
                    contentDescription = stringResource(R.string.dm_react_desc),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
