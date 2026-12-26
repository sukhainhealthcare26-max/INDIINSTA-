package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.UserProfile
import com.example.notification.NotificationPreferences
import com.example.ui.theme.IgBlue
import com.example.ui.theme.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSettingsSheet(
    userProfile: UserProfile,
    ownKeyFingerprint: String,
    blockedCount: Int,
    archivedStoriesCount: Int,
    unreadMessagesCount: Int,
    themeMode: ThemeMode,
    useDynamicColor: Boolean,
    notificationPreferences: NotificationPreferences,
    onDismiss: () -> Unit,
    onOpenEditProfile: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenBlockedAccounts: () -> Unit,
    onOpenPushNotifications: () -> Unit,
    onOpenThemeSettings: () -> Unit,
    onOpenTimeSpent: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenDiscoverPeople: () -> Unit,
    onOpenProfileAnalytics: () -> Unit = {},
    onOpenCreatorRewards: () -> Unit = {},
    onOpenAdminPanel: () -> Unit = {},
    onOpenPrivacyPolicy: () -> Unit = {},
    languageCode: String = "en",
    onToggleLanguage: (() -> Unit)? = null,
    isDeletingAccount: Boolean = false,
    accountDeletionError: String? = null,
    onDismissDeletionError: () -> Unit = {},
    onDeleteAccount: (() -> Unit)? = null,
    onGoogleAuthSuccess: () -> Unit = {},
    onGoogleSignOut: () -> Unit = {},
    onLogOutClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    val themeLabel = when (themeMode) {
        ThemeMode.LIGHT -> stringResource(R.string.account_settings_theme_light)
        ThemeMode.DARK -> stringResource(R.string.account_settings_theme_dark)
        ThemeMode.SYSTEM -> stringResource(R.string.account_settings_theme_system)
    }
    val enabledNotifCount = listOf(
        notificationPreferences.likesEnabled,
        notificationPreferences.commentsEnabled,
        notificationPreferences.followsEnabled,
        notificationPreferences.messagesEnabled
    ).count { it }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = modifier.testTag("account_settings_sheet")
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(IgBlue.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = null,
                                tint = IgBlue,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.account_settings_title),
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "@${userProfile.username.trim().removePrefix("@")}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("account_settings_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.action_close_account_settings),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Section 1: Account & Cloud Sync
                SettingsSectionHeader(title = stringResource(R.string.settings_section_account))
                Spacer(modifier = Modifier.height(8.dp))

                GoogleSignInCard(
                    onAuthSuccess = onGoogleAuthSuccess,
                    onSignOut = onGoogleSignOut
                )

                Spacer(modifier = Modifier.height(10.dp))

                SettingsSectionCard {
                    AccountSettingRow(
                        icon = Icons.Default.Person,
                        iconTint = IgBlue,
                        title = stringResource(R.string.account_settings_edit_profile),
                        subtitle = stringResource(R.string.account_settings_edit_profile_sub_fmt, userProfile.displayName),
                        onClick = {
                            onDismiss()
                            onOpenEditProfile()
                        },
                        testTag = "account_settings_edit_profile_row"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    AccountSettingRow(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = stringResource(R.string.account_settings_dm),
                        subtitle = stringResource(R.string.account_settings_dm_sub),
                        badgeCount = unreadMessagesCount,
                        onClick = {
                            onDismiss()
                            onOpenMessages()
                        },
                        testTag = "account_settings_messages_row"
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Section 2: Privacy & Security
                SettingsSectionHeader(title = stringResource(R.string.settings_section_privacy))
                Spacer(modifier = Modifier.height(8.dp))

                // E2EE Key Fingerprint Card
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_settings_e2ee_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF2E7D32).copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = "Encryption Active",
                                tint = Color(0xFF2E7D32),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Chat Encryption Key (ECDH P-256)",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = ownKeyFingerprint,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("account_settings_e2ee_fingerprint")
                            )
                        }
                        IconButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText("E2EE Key Fingerprint", ownKeyFingerprint))
                                Toast.makeText(context, "Key fingerprint copied", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("account_settings_copy_fingerprint_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy encryption key fingerprint",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                SettingsSectionCard {
                    AccountSettingRow(
                        icon = Icons.Default.Block,
                        iconTint = MaterialTheme.colorScheme.error,
                        title = stringResource(R.string.account_settings_blocked),
                        subtitle = when (blockedCount) {
                            0 -> stringResource(R.string.account_settings_blocked_none)
                            1 -> stringResource(R.string.account_settings_blocked_one)
                            else -> stringResource(R.string.account_settings_blocked_many_fmt, blockedCount)
                        },
                        onClick = {
                            onDismiss()
                            onOpenBlockedAccounts()
                        },
                        testTag = "account_settings_blocked_row"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    AccountSettingRow(
                        icon = Icons.Default.Policy,
                        iconTint = IgBlue,
                        title = stringResource(R.string.privacy_policy_title),
                        subtitle = stringResource(R.string.privacy_policy_settings_subtitle),
                        onClick = {
                            onDismiss()
                            onOpenPrivacyPolicy()
                        },
                        testTag = "account_settings_privacy_policy_row"
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Section 3: Notifications & Appearance
                SettingsSectionHeader(title = stringResource(R.string.settings_section_notifications))
                Spacer(modifier = Modifier.height(8.dp))

                SettingsSectionCard {
                    AccountSettingRow(
                        icon = Icons.Outlined.Notifications,
                        iconTint = IgBlue,
                        title = stringResource(R.string.account_settings_notifications),
                        subtitle = stringResource(R.string.account_settings_notifications_sub_fmt, enabledNotifCount),
                        onClick = {
                            onDismiss()
                            onOpenPushNotifications()
                        },
                        testTag = "account_settings_notifications_row"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    AccountSettingRow(
                        icon = Icons.Default.Palette,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        title = stringResource(R.string.account_settings_theme),
                        subtitle = if (useDynamicColor) {
                            "$themeLabel • ${stringResource(R.string.account_settings_dynamic_color_suffix)}"
                        } else {
                            themeLabel
                        },
                        onClick = {
                            onDismiss()
                            onOpenThemeSettings()
                        },
                        testTag = "account_settings_theme_row"
                    )
                    if (onToggleLanguage != null) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                        AccountSettingRow(
                            icon = Icons.Default.Language,
                            iconTint = IgBlue,
                            title = stringResource(R.string.settings_language_title),
                            subtitle = stringResource(
                                if (languageCode == "hi") R.string.settings_language_subtitle_hi
                                else R.string.settings_language_subtitle_en
                            ),
                            onClick = onToggleLanguage,
                            testTag = "account_settings_language_row"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Section 4: Activity & Discovery
                SettingsSectionHeader(title = stringResource(R.string.settings_section_activity))
                Spacer(modifier = Modifier.height(8.dp))

                SettingsSectionCard {
                    AccountSettingRow(
                        icon = Icons.Default.AccessTime,
                        iconTint = MaterialTheme.colorScheme.tertiary,
                        title = stringResource(R.string.account_settings_time_spent),
                        subtitle = stringResource(R.string.account_settings_time_spent_sub),
                        onClick = {
                            onDismiss()
                            onOpenTimeSpent()
                        },
                        testTag = "account_settings_time_spent_row"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    AccountSettingRow(
                        icon = Icons.Outlined.History,
                        iconTint = IgBlue,
                        title = stringResource(R.string.account_settings_archive),
                        subtitle = if (archivedStoriesCount == 1) {
                            stringResource(R.string.account_settings_archive_one)
                        } else {
                            stringResource(R.string.account_settings_archive_many_fmt, archivedStoriesCount)
                        },
                        onClick = {
                            onDismiss()
                            onOpenArchive()
                        },
                        testTag = "account_settings_archive_row"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    AccountSettingRow(
                        icon = Icons.Default.PersonAdd,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = stringResource(R.string.account_settings_discover),
                        subtitle = stringResource(R.string.account_settings_discover_sub),
                        onClick = {
                            onDismiss()
                            onOpenDiscoverPeople()
                        },
                        testTag = "account_settings_discover_row"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    AccountSettingRow(
                        icon = Icons.Default.Insights,
                        iconTint = IgBlue,
                        title = stringResource(R.string.analytics_title),
                        subtitle = stringResource(R.string.analytics_entry_subtitle),
                        onClick = {
                            onDismiss()
                            onOpenProfileAnalytics()
                        },
                        testTag = "account_settings_creator_insights_row"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    AccountSettingRow(
                        icon = Icons.Default.EmojiEvents,
                        iconTint = Color(0xFFF59E0B),
                        title = stringResource(R.string.creator_rewards_title),
                        subtitle = stringResource(R.string.creator_rewards_subtitle),
                        onClick = {
                            onDismiss()
                            onOpenCreatorRewards()
                        },
                        testTag = "account_settings_creator_rewards_row"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    AccountSettingRow(
                        icon = Icons.Default.AdminPanelSettings,
                        iconTint = IgBlue,
                        title = stringResource(R.string.admin_panel_title),
                        subtitle = stringResource(R.string.admin_panel_entry_subtitle),
                        onClick = {
                            onDismiss()
                            onOpenAdminPanel()
                        },
                        testTag = "account_settings_admin_panel_row"
                    )
                }

                if (onLogOutClick != null || onDeleteAccount != null) {
                    Spacer(modifier = Modifier.height(18.dp))
                    SettingsSectionCard {
                        if (onLogOutClick != null) {
                            AccountSettingRow(
                                icon = Icons.AutoMirrored.Filled.Logout,
                                iconTint = MaterialTheme.colorScheme.error,
                                title = stringResource(R.string.account_settings_logout),
                                subtitle = stringResource(R.string.account_settings_logout_sub),
                                onClick = {
                                    onDismiss()
                                    onLogOutClick()
                                },
                                testTag = "account_settings_logout_button"
                            )
                        }
                        if (onLogOutClick != null && onDeleteAccount != null) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        }
                        if (onDeleteAccount != null) {
                            AccountSettingRow(
                                icon = Icons.Default.DeleteForever,
                                iconTint = MaterialTheme.colorScheme.error,
                                title = stringResource(R.string.delete_account_title),
                                subtitle = stringResource(R.string.delete_account_subtitle),
                                onClick = {
                                    onDismissDeletionError()
                                    showDeleteConfirmDialog = true
                                },
                                testTag = "account_settings_delete_account_row"
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    if (showDeleteConfirmDialog && onDeleteAccount != null) {
        var confirmText by remember { mutableStateOf("") }
        val isConfirmed = confirmText.trim().equals("DELETE", ignoreCase = true)
        AlertDialog(
            onDismissRequest = { if (!isDeletingAccount) showDeleteConfirmDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.delete_account_dialog_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.delete_account_dialog_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = confirmText,
                        onValueChange = { confirmText = it },
                        label = { Text(stringResource(R.string.delete_account_confirm_hint)) },
                        singleLine = true,
                        enabled = !isDeletingAccount,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_account_confirm_input")
                    )
                    if (!accountDeletionError.isNullOrBlank()) {
                        Text(
                            text = accountDeletionError,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("delete_account_error_text")
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onDeleteAccount,
                    enabled = isConfirmed && !isDeletingAccount,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("delete_account_confirm_button")
                ) {
                    if (isDeletingAccount) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(stringResource(R.string.delete_account_confirm_cta))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirmDialog = false },
                    enabled = !isDeletingAccount
                ) {
                    Text(stringResource(R.string.reels_cancel))
                }
            },
            modifier = Modifier.testTag("delete_account_dialog")
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 0.6.sp,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun SettingsSectionCard(
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun AccountSettingRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
    badgeCount: Int = 0
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(iconTint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(19.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (badgeCount > 0) {
            Badge(
                containerColor = IgBlue,
                contentColor = Color.White,
                modifier = Modifier.padding(end = 6.dp)
            ) {
                Text(
                    text = if (badgeCount > 99) "99+" else "$badgeCount",
                    fontSize = 10.sp
                )
            }
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}
