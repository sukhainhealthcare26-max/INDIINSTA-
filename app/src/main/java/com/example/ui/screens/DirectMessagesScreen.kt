package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.firestore.BlockedUserRecord
import com.example.data.firestore.FirestoreUser
import com.example.data.firestore.FirestoreUserService
import com.example.data.model.Conversation
import com.example.data.model.Post
import com.example.ui.components.GoogleSignInCard
import com.example.ui.theme.IgBlue
import com.example.ui.viewmodel.BlockSyncState
import com.example.ui.viewmodel.MessagesSyncState

@Composable
fun DirectMessagesScreen(
    currentUsername: String,
    conversations: List<Conversation>,
    onBack: () -> Unit,
    onConversationClick: (Conversation) -> Unit,
    blockedUsernames: Set<String> = emptySet(),
    onBlockUser: (String) -> Unit = {},
    onUnblockUser: (String) -> Unit = {},
    blockedUserRecords: List<BlockedUserRecord> = emptyList(),
    blockSyncState: BlockSyncState = BlockSyncState.LocalOnly,
    isCloudSignedIn: Boolean = false,
    onNewChatClick: ((String) -> Unit)? = null,
    messagesSyncState: MessagesSyncState = MessagesSyncState.LocalOnly,
    availableUsers: List<FirestoreUser> = FirestoreUserService.SEED_USERS,
    onSearchUsers: (String) -> Unit = {},
    onStartConversationUser: ((FirestoreUser) -> Unit)? = null,
    onRefreshSync: () -> Unit = {},
    onGoogleAuthSuccess: () -> Unit = {},
    onBeforeSignOut: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var showBlockedAccountsDialog by remember { mutableStateOf(false) }
    var showNewChatDialog by remember { mutableStateOf(false) }

    val blockedLower = remember(blockedUsernames) {
        blockedUsernames.map { it.trim().removePrefix("@").lowercase() }
            .filter { it.isNotBlank() }
            .toSet()
    }

    val unblockedConversations = remember(conversations, blockedLower) {
        if (blockedLower.isEmpty()) {
            conversations
        } else {
            conversations.filterNot {
                blockedLower.contains(it.participantUsername.trim().removePrefix("@").lowercase())
            }
        }
    }

    val filteredConversations = remember(unblockedConversations, searchQuery) {
        if (searchQuery.isBlank()) {
            unblockedConversations
        } else {
            val q = searchQuery.trim().lowercase()
            unblockedConversations.filter {
                it.participantName.lowercase().contains(q) ||
                    it.participantUsername.lowercase().contains(q) ||
                    it.lastMessage.lowercase().contains(q)
            }
        }
    }

    val onlineUsers = remember(unblockedConversations) {
        unblockedConversations.filter { it.isOnline }
    }

    val totalUnread = remember(unblockedConversations) {
        unblockedConversations.sumOf { it.unreadCount }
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
                .testTag("direct_messages_screen")
        ) {
        // Top Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("dm_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = currentUsername,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.testTag("dm_e2ee_header_badge")
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "End-to-End Encrypted chats",
                        tint = Color(0xFF2E7D32),
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "End-to-End Encrypted",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = Color(0xFF2E7D32)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { showBlockedAccountsDialog = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dm_blocked_accounts_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Block,
                        contentDescription = "Blocked Accounts",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(
                    onClick = { showNewChatDialog = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dm_new_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "New Message",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search conversations or messages", fontSize = 14.sp) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search conversations",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { searchQuery = "" },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("dm_search_input")
        )

        // Google Sign-In Card when authentication or reconnection is needed for cloud DMs
        if (messagesSyncState is MessagesSyncState.AuthRequired || messagesSyncState is MessagesSyncState.Error) {
            GoogleSignInCard(
                onAuthSuccess = onGoogleAuthSuccess,
                onSignOut = onRefreshSync,
                onBeforeSignOut = onBeforeSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        // Firestore Sync Status Indicator
        MessagesSyncStatusBanner(
            syncState = messagesSyncState,
            onRetry = onRefreshSync
        )

        // Active Now Horizontal Tray
        if (onlineUsers.isNotEmpty() && searchQuery.isBlank()) {
            Text(
                text = "Active Now",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 6.dp)
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            ) {
                items(onlineUsers, key = { it.id }) { conv ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onConversationClick(conv) }
                            .padding(vertical = 4.dp)
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            DmUserAvatar(
                                avatarUrl = conv.participantAvatarUrl,
                                displayName = conv.participantName.ifBlank { conv.participantUsername },
                                size = 52.dp
                            )
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .background(Color(0xFF31A24C), CircleShape)
                                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = conv.participantUsername,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }

        // Messages Section Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Messages",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (totalUnread > 0) "$totalUnread unread" else "${filteredConversations.size} chats",
                style = MaterialTheme.typography.labelMedium.copy(
                    color = if (totalUnread > 0) IgBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                ),
                modifier = Modifier.testTag("dm_summary_label")
            )
        }

        // Conversations List
        if (filteredConversations.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp)
                    .testTag("dm_empty_state")
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.ChatBubbleOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (searchQuery.isNotBlank()) "No matching conversations" else "No conversations yet",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Direct messaging is ready — tap below to start a chat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    androidx.compose.material3.Button(
                        onClick = { showNewChatDialog = true },
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = IgBlue),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("dm_empty_new_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Message", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("conversations_list")
            ) {
                items(filteredConversations, key = { it.id }) { conv ->
                    ConversationItem(
                        conversation = conv,
                        isBlocked = blockedUsernames.any {
                            it.equals(conv.participantUsername, ignoreCase = true)
                        },
                        onClick = { onConversationClick(conv) }
                    )
                }
            }
        }
        }
    }

    if (showBlockedAccountsDialog) {
        BlockedAccountsDialog(
            blockedUsernames = blockedUsernames,
            blockedUserRecords = blockedUserRecords,
            blockSyncState = blockSyncState,
            isCloudSignedIn = isCloudSignedIn,
            onBlockUser = onBlockUser,
            onUnblockUser = onUnblockUser,
            onGoogleAuthSuccess = onGoogleAuthSuccess,
            onDismiss = { showBlockedAccountsDialog = false }
        )
    }

    if (showNewChatDialog) {
        NewChatDialog(
            currentUsername = currentUsername,
            availableUsers = availableUsers,
            blockedUsernames = blockedUsernames,
            onSearchUsers = onSearchUsers,
            onUserSelected = { user ->
                if (onStartConversationUser != null) {
                    onStartConversationUser(user)
                } else {
                    onNewChatClick?.invoke(user.username)
                }
            },
            onDismiss = { showNewChatDialog = false }
        )
    }
}

@Composable
private fun MessagesSyncStatusBanner(
    syncState: MessagesSyncState,
    onRetry: () -> Unit
) {
    when (syncState) {
        is MessagesSyncState.Syncing -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("dm_sync_status_banner")
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = IgBlue
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Syncing real-time conversations with Firestore...",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        is MessagesSyncState.Synced -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("dm_sync_status_banner")
            ) {
                Icon(
                    imageVector = Icons.Default.CloudDone,
                    contentDescription = "Firestore synced",
                    tint = Color(0xFF2E7D32),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Live • Real-time Firestore messaging active",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF2E7D32),
                    fontWeight = FontWeight.Medium
                )
            }
        }
        is MessagesSyncState.AuthRequired -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("dm_sync_status_banner")
            ) {
                Icon(
                    imageVector = Icons.Default.CloudOff,
                    contentDescription = "Google Sign-In required for cloud DMs",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Direct Messaging Enabled • Connect Google to sync via Firestore",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        is MessagesSyncState.Error -> {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("dm_sync_status_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = "Sync error",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = syncState.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onRetry,
                        modifier = Modifier.testTag("dm_sync_retry_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Retry sync",
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Retry", fontSize = 11.sp)
                    }
                }
            }
        }
        is MessagesSyncState.LocalOnly -> Unit
    }
}

@Composable
private fun ConversationItem(
    conversation: Conversation,
    isBlocked: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("conversation_item_${conversation.participantUsername}")
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            DmUserAvatar(
                avatarUrl = conversation.participantAvatarUrl,
                displayName = conversation.participantName.ifBlank { conversation.participantUsername },
                size = 54.dp
            )
            if (conversation.isOnline && !isBlocked) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .background(Color(0xFF31A24C), CircleShape)
                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = conversation.participantName,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = if (conversation.unreadCount > 0) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (conversation.isEncrypted) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "End-to-end encrypted conversation",
                        tint = Color(0xFF2E7D32),
                        modifier = Modifier
                            .size(13.dp)
                            .testTag("conversation_e2ee_badge_${conversation.participantUsername}")
                    )
                }
                if (conversation.syncedToCloud) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.CloudDone,
                        contentDescription = "Cloud synced conversation",
                        tint = Color(0xFF2E7D32),
                        modifier = Modifier.size(14.dp)
                    )
                }
                if (isBlocked) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.15f))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                            .testTag("conversation_blocked_badge_${conversation.participantUsername}")
                    ) {
                        Text(
                            text = "Blocked",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val preview = when {
                    isBlocked -> "Account blocked"
                    conversation.lastMessage.isBlank() -> "Tap to send a message"
                    else -> conversation.lastMessage.replace("\n", " • ")
                }
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = if (conversation.unreadCount > 0) FontWeight.Bold else FontWeight.Normal,
                        color = if (isBlocked) MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                        else if (conversation.unreadCount > 0) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = " • ${conversation.lastMessageTime}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        if (conversation.unreadCount > 0) {
            Surface(
                shape = CircleShape,
                color = IgBlue,
                contentColor = Color.White,
                modifier = Modifier
                    .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                    .testTag("conversation_unread_badge_${conversation.participantUsername}")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = conversation.unreadCount.toString(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun NewChatDialog(
    currentUsername: String,
    availableUsers: List<FirestoreUser> = FirestoreUserService.SEED_USERS,
    blockedUsernames: Set<String> = emptySet(),
    onSearchUsers: (String) -> Unit = {},
    onUserSelected: (FirestoreUser) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(searchQuery) {
        onSearchUsers(searchQuery)
    }

    val candidateUsers = remember(searchQuery, currentUsername, availableUsers, blockedUsernames) {
        val blockedLower = blockedUsernames.map { it.lowercase() }.toSet()
        val combined = (availableUsers + FirestoreUserService.SEED_USERS)
            .distinctBy { it.username.lowercase() }
            .filter {
                !it.username.equals(currentUsername, ignoreCase = true) &&
                    !blockedLower.contains(it.username.lowercase())
            }
        if (searchQuery.isBlank()) {
            combined
        } else {
            val q = searchQuery.trim().lowercase().removePrefix("@")
            combined.filter {
                it.username.lowercase().contains(q) ||
                    it.displayName.lowercase().contains(q)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .testTag("dm_new_chat_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "New Message",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.size(48.dp))
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search people to message...", fontSize = 14.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search users",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dm_new_chat_search_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = if (searchQuery.isBlank()) "People on InstaIndi" else "Search Results",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                ) {
                    val cleanHandle = searchQuery.trim().removePrefix("@")
                    val hasExactMatch = cleanHandle.isNotBlank() && candidateUsers.any {
                        it.username.equals(cleanHandle, ignoreCase = true)
                    }
                    val isSelfOrBlocked = cleanHandle.isBlank() ||
                        cleanHandle.equals(currentUsername, ignoreCase = true) ||
                        blockedUsernames.any { it.equals(cleanHandle, ignoreCase = true) }

                    if (cleanHandle.isNotBlank() && !hasExactMatch && !isSelfOrBlocked) {
                        item(key = "custom_handle_start_chat") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onUserSelected(
                                            FirestoreUser(
                                                id = FirestoreUserService.canonicalTargetUserId("", cleanHandle),
                                                username = cleanHandle,
                                                displayName = cleanHandle
                                            )
                                        )
                                        onDismiss()
                                    }
                                    .padding(vertical = 10.dp, horizontal = 6.dp)
                                    .testTag("dm_start_custom_chat_button")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(IgBlue.copy(alpha = 0.14f))
                                ) {
                                    Text(
                                        text = cleanHandle.first().uppercase(),
                                        color = IgBlue,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Message @$cleanHandle",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = IgBlue
                                    )
                                    Text(
                                        text = "Start a new end-to-end encrypted chat",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (candidateUsers.isEmpty() && (cleanHandle.isBlank() || isSelfOrBlocked)) {
                        item {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp)
                            ) {
                                Text(
                                    text = "No users found matching \"$searchQuery\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(candidateUsers, key = { it.username }) { user ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onUserSelected(user)
                                        onDismiss()
                                    }
                                    .padding(vertical = 8.dp, horizontal = 6.dp)
                                    .testTag("dm_select_user_${user.username}")
                            ) {
                                DmUserAvatar(
                                    avatarUrl = user.avatarUrl,
                                    displayName = user.displayName.ifBlank { user.username },
                                    size = 44.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = user.username,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = user.displayName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

@Composable
fun SendPostToDmDialog(
    post: Post,
    currentUsername: String,
    availableUsers: List<FirestoreUser> = FirestoreUserService.SEED_USERS,
    blockedUsernames: Set<String> = emptySet(),
    onSearchUsers: (String) -> Unit = {},
    onSendToUser: (FirestoreUser, String) -> Unit,
    onShareExternally: (Post) -> Unit = {},
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var optionalNote by remember { mutableStateOf("") }

    LaunchedEffect(searchQuery) {
        onSearchUsers(searchQuery)
    }

    val candidateUsers = remember(searchQuery, currentUsername, availableUsers, blockedUsernames) {
        val blockedLower = blockedUsernames.map { it.lowercase() }.toSet()
        val combined = (availableUsers + FirestoreUserService.SEED_USERS)
            .distinctBy { it.username.lowercase() }
            .filter {
                !it.username.equals(currentUsername, ignoreCase = true) &&
                    !blockedLower.contains(it.username.lowercase())
            }
        if (searchQuery.isBlank()) {
            combined
        } else {
            val q = searchQuery.trim().lowercase().removePrefix("@")
            combined.filter {
                it.username.lowercase().contains(q) ||
                    it.displayName.lowercase().contains(q)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .testTag("send_post_dm_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Send via Direct Message",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.size(48.dp))
                }

                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(10.dp)
                    ) {
                        AsyncImage(
                            model = post.imageUrl,
                            contentDescription = "Post preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "@${post.authorName}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = post.caption.ifBlank { "Photo post" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = optionalNote,
                    onValueChange = { if (it.length <= 200) optionalNote = it },
                    placeholder = { Text("Write a message...", fontSize = 14.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("send_post_dm_note_input")
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search recipients...", fontSize = 14.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search recipients",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("send_post_dm_search_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    val cleanHandle = searchQuery.trim().removePrefix("@")
                    val hasExact = cleanHandle.isNotBlank() && candidateUsers.any {
                        it.username.equals(cleanHandle, ignoreCase = true)
                    }
                    val invalidHandle = cleanHandle.isBlank() ||
                        cleanHandle.equals(currentUsername, ignoreCase = true) ||
                        blockedUsernames.any { it.equals(cleanHandle, ignoreCase = true) }

                    if (cleanHandle.isNotBlank() && !hasExact && !invalidHandle) {
                        item(key = "custom_dm_recipient") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "@$cleanHandle",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Send via encrypted Direct Message",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                androidx.compose.material3.Button(
                                    onClick = {
                                        onSendToUser(
                                            FirestoreUser(
                                                id = FirestoreUserService.canonicalTargetUserId("", cleanHandle),
                                                username = cleanHandle,
                                                displayName = cleanHandle
                                            ),
                                            optionalNote
                                        )
                                        onDismiss()
                                    },
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = IgBlue),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("send_post_dm_custom_button")
                                ) {
                                    Text("Send", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    items(candidateUsers, key = { it.username }) { user ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                        ) {
                            DmUserAvatar(
                                avatarUrl = user.avatarUrl,
                                displayName = user.displayName.ifBlank { user.username },
                                size = 40.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user.username,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = user.displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            androidx.compose.material3.Button(
                                onClick = {
                                    onSendToUser(user, optionalNote)
                                    onDismiss()
                                },
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = IgBlue),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("send_post_dm_user_${user.username}")
                            ) {
                                Text("Send", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(
                    onClick = {
                        onShareExternally(post)
                        onDismiss()
                    },
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("send_post_external_share_button")
                ) {
                    Text("Share to other apps...", color = IgBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun DmUserAvatar(
    avatarUrl: String,
    displayName: String,
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    val cleanName = displayName.trim().removePrefix("@")
    val initial = cleanName.firstOrNull()?.uppercase() ?: "U"
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
    ) {
        Text(
            text = initial,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.42f).sp
        )
        if (avatarUrl.isNotBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = displayName.ifBlank { "User avatar" },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
