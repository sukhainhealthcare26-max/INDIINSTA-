package com.example.ui.components

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.notification.NotificationHelper
import com.example.notification.NotificationPreferences
import com.example.ui.theme.IgBlue
import com.example.ui.theme.IgHeartRed
import com.example.ui.viewmodel.NotificationSyncState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PushNotificationSettingsSheet(
    onDismiss: () -> Unit,
    preferences: NotificationPreferences = NotificationPreferences(),
    notificationSyncState: NotificationSyncState = NotificationSyncState.LocalOnly,
    isCloudSignedIn: Boolean = false,
    onTogglePreference: ((type: String, enabled: Boolean) -> Unit)? = null,
    onSendTestAlert: ((type: String) -> Unit)? = null,
    onRefreshToken: ((forceRefresh: Boolean) -> Unit)? = null,
    onGoogleAuthSuccess: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val scrollState = rememberScrollState()

    var hasPermission by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }

    var fcmToken by remember {
        mutableStateOf(NotificationHelper.getSavedFcmToken(context) ?: "Loading token...")
    }

    var isTokenRefreshing by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasPermission = isGranted
        if (isGranted) {
            Toast.makeText(context, "Notification permission granted! 🔔", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Notifications disabled. Enable in device settings.", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        NotificationHelper.createNotificationChannels(context)
        NotificationHelper.syncFcmTopicSubscriptions(context)
        NotificationHelper.fetchFcmToken(context) { token ->
            fcmToken = token ?: "No token available"
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = modifier.testTag("push_notification_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(IgBlue.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "Push Notifications",
                            tint = IgBlue,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Push Notifications",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Firebase Cloud Messaging (FCM)",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("close_push_notification_sheet")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 1. Permission Status Banner
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (hasPermission) {
                        Color(0xFFE8F5E9)
                    } else {
                        Color(0xFFFFF3E0)
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (hasPermission) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                            contentDescription = null,
                            tint = if (hasPermission) Color(0xFF2E7D32) else Color(0xFFE65100),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (hasPermission) "Notifications Enabled" else "Permission Required",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = if (hasPermission) Color(0xFF1B5E20) else Color(0xFFBF360C)
                            )
                            Text(
                                text = if (hasPermission) {
                                    "Ready for real-time likes, comments, follows, and DMs"
                                } else {
                                    "Grant permission to receive push alerts"
                                },
                                fontSize = 12.sp,
                                color = if (hasPermission) Color(0xFF2E7D32) else Color(0xFFE65100)
                            )
                        }
                    }

                    if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Button(
                            onClick = {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("enable_notifications_permission_btn")
                        ) {
                            Text("Enable", fontSize = 12.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 1b. Cloud FCM Token Sync Banner
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fcm_cloud_sync_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CloudDone,
                                contentDescription = null,
                                tint = if (isCloudSignedIn) Color(0xFF2E7D32) else IgBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when {
                                    !isCloudSignedIn -> "Cloud Alert Delivery Offline"
                                    notificationSyncState is NotificationSyncState.Synced -> "FCM Token Synced to Cloud"
                                    notificationSyncState is NotificationSyncState.Syncing -> "Syncing FCM Token..."
                                    notificationSyncState is NotificationSyncState.Error -> "Cloud Sync Attention"
                                    else -> "FCM Connected"
                                },
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isCloudSignedIn) {
                                "Real-time Firestore inbox & FCM topics synced across devices"
                            } else {
                                "Sign in with Google to sync your FCM token and receive real-time alerts"
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!isCloudSignedIn) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        onGoogleAuthSuccess()
                                        Toast.makeText(context, "FCM Cloud Sync active!", Toast.LENGTH_SHORT).show()
                                    },
                                    onAuthError = { err ->
                                        Toast.makeText(context, "Sign-in error: $err", Toast.LENGTH_SHORT).show()
                                    },
                                    scope = scope
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("fcm_google_sign_in_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Login,
                                contentDescription = "Sign in with Google",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sign in", fontSize = 12.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 2. FCM Device Token
            Text(
                text = "FCM REGISTRATION TOKEN",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(6.dp))

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = fcmToken,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("fcm_token_text")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        OutlinedButton(
                            onClick = {
                                isTokenRefreshing = true
                                onRefreshToken?.invoke(true)
                                NotificationHelper.fetchFcmToken(context, forceRefresh = true) { token ->
                                    isTokenRefreshing = false
                                    fcmToken = token ?: "No token"
                                    Toast.makeText(context, "FCM Token refreshed", Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = !isTokenRefreshing,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("refresh_fcm_token_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Refresh", fontSize = 12.sp)
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Button(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("FCM Token", fcmToken)
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, "FCM token copied to clipboard! 📋", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("copy_fcm_token_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Token", fontSize = 12.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 3. Notification Channels & Category Preferences
            Text(
                text = "NOTIFICATION CHANNELS & ALERTS",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(6.dp))

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    ChannelRow(
                        icon = Icons.Default.Favorite,
                        iconColor = IgHeartRed,
                        name = "Likes & Reactions",
                        description = "Topic: likes • Alerts when someone likes your posts",
                        checked = preferences.likesEnabled,
                        onCheckedChange = { enabled ->
                            onTogglePreference?.invoke(NotificationHelper.TYPE_LIKE, enabled)
                                ?: NotificationHelper.setPreferenceEnabled(context, NotificationHelper.TYPE_LIKE, enabled)
                        },
                        switchTag = "toggle_pref_likes"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                    ChannelRow(
                        icon = Icons.Default.ChatBubbleOutline,
                        iconColor = Color(0xFF8E24AA),
                        name = "Comments & Mentions",
                        description = "Topic: comments • Alerts for new post comments",
                        checked = preferences.commentsEnabled,
                        onCheckedChange = { enabled ->
                            onTogglePreference?.invoke(NotificationHelper.TYPE_COMMENT, enabled)
                                ?: NotificationHelper.setPreferenceEnabled(context, NotificationHelper.TYPE_COMMENT, enabled)
                        },
                        switchTag = "toggle_pref_comments"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                    ChannelRow(
                        icon = Icons.Default.PersonAdd,
                        iconColor = Color(0xFF2E7D32),
                        name = "New Followers",
                        description = "Topic: follows • Alerts when someone follows you",
                        checked = preferences.followsEnabled,
                        onCheckedChange = { enabled ->
                            onTogglePreference?.invoke(NotificationHelper.TYPE_FOLLOW, enabled)
                                ?: NotificationHelper.setPreferenceEnabled(context, NotificationHelper.TYPE_FOLLOW, enabled)
                        },
                        switchTag = "toggle_pref_follows"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                    ChannelRow(
                        icon = Icons.Default.MailOutline,
                        iconColor = IgBlue,
                        name = "Direct Messages",
                        description = "Topic: messages • Alerts for incoming chats",
                        checked = preferences.messagesEnabled,
                        onCheckedChange = { enabled ->
                            onTogglePreference?.invoke(NotificationHelper.TYPE_MESSAGE, enabled)
                                ?: NotificationHelper.setPreferenceEnabled(context, NotificationHelper.TYPE_MESSAGE, enabled)
                        },
                        switchTag = "toggle_pref_messages"
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 4. Test Notification Simulator
            Text(
                text = "TEST PUSH NOTIFICATION SIMULATOR",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 0.5.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Trigger simulated FCM payloads locally to test banners, unread badges & deep-links:",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Like Test Button
            OutlinedButton(
                onClick = {
                    onSendTestAlert?.invoke(NotificationHelper.TYPE_LIKE) ?: NotificationHelper.showLikeNotification(
                        context = context,
                        author = "alex_adventures",
                        postCaption = "Sunday morning walk along the coastline 🌊",
                        postId = "post-1"
                    )
                    Toast.makeText(context, "Like push notification sent! ❤️", Toast.LENGTH_SHORT).show()
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("test_push_like_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = null,
                    tint = IgHeartRed,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Test Like Push Alert (alex liked your photo)")
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Comment Test Button
            OutlinedButton(
                onClick = {
                    onSendTestAlert?.invoke(NotificationHelper.TYPE_COMMENT) ?: NotificationHelper.showCommentNotification(
                        context = context,
                        author = "sarah_jenkins",
                        commentText = "Incredible photography! Which camera lens was this? 📸✨",
                        postId = "post-1"
                    )
                    Toast.makeText(context, "Comment push notification sent! 💬", Toast.LENGTH_SHORT).show()
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("test_push_comment_button")
            ) {
                Icon(
                    imageVector = Icons.Default.ChatBubbleOutline,
                    contentDescription = null,
                    tint = Color(0xFF8E24AA),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Test Comment Push Alert (sarah commented)")
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Follow Test Button
            OutlinedButton(
                onClick = {
                    onSendTestAlert?.invoke(NotificationHelper.TYPE_FOLLOW) ?: NotificationHelper.showFollowNotification(
                        context = context,
                        followerUsername = "elena.design",
                        displayName = "Elena Vance"
                    )
                    Toast.makeText(context, "Follow push notification sent! 👤", Toast.LENGTH_SHORT).show()
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("test_push_follow_button")
            ) {
                Icon(
                    imageVector = Icons.Default.PersonAdd,
                    contentDescription = null,
                    tint = Color(0xFF2E7D32),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Test Follow Push Alert (elena started following you)")
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Direct Message Test Button
            OutlinedButton(
                onClick = {
                    onSendTestAlert?.invoke(NotificationHelper.TYPE_MESSAGE) ?: NotificationHelper.showMessageNotification(
                        context = context,
                        senderUsername = "sarah",
                        messageText = "Are we still catching sunset at the bay today? 🌅",
                        conversationId = "conv-sarah"
                    )
                    Toast.makeText(context, "Direct message push notification sent! ✉️", Toast.LENGTH_SHORT).show()
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("test_push_message_button")
            ) {
                Icon(
                    imageVector = Icons.Default.MailOutline,
                    contentDescription = null,
                    tint = IgBlue,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Test Direct Message Push Alert (sarah)")
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 5. Firebase Cloud Messaging Console Guide
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "📡 Sending from Firebase Console / Server",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "To send alerts from your backend or the Firebase Console:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "1. Open Firebase Console → Cloud Messaging\n2. Create a notification campaign or POST via FCM HTTP v1 API\n3. Include data payload: { \"type\": \"like\" | \"comment\" | \"follow\" | \"message\", \"targetId\": \"...\", \"sender\": \"...\" }\n4. Target the FCM Registration Token copied above.",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ChannelRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconColor: Color,
    name: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(iconColor.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(switchTag)
        )
    }
}
