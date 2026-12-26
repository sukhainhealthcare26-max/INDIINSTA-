package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.data.model.ActivityItem
import com.example.data.model.ActivityType
import com.example.ui.components.formatMentionedText
import com.example.ui.components.onGoogleSignInClicked
import com.example.ui.theme.IgBlue
import com.example.ui.theme.IgHeartRed
import com.example.ui.viewmodel.NotificationSyncState

enum class ActivityFilter {
    ALL,
    LIKES,
    COMMENTS,
    FOLLOWS,
    MENTIONS
}

private val SECTION_ORDER = listOf("Today", "Yesterday", "This week", "Earlier")

fun computeActivityFilterCounts(activities: List<ActivityItem>): Map<ActivityFilter, Int> = mapOf(
    ActivityFilter.ALL to activities.size,
    ActivityFilter.LIKES to activities.count { it.type == ActivityType.LIKE },
    ActivityFilter.COMMENTS to activities.count { it.type == ActivityType.COMMENT },
    ActivityFilter.FOLLOWS to activities.count { it.type == ActivityType.FOLLOW },
    ActivityFilter.MENTIONS to activities.count { it.type == ActivityType.MENTION }
)

fun filterAndGroupActivities(
    activities: List<ActivityItem>,
    selectedFilter: ActivityFilter
): List<Pair<String, List<ActivityItem>>> {
    val base = when (selectedFilter) {
        ActivityFilter.ALL -> activities
        ActivityFilter.LIKES -> activities.filter { it.type == ActivityType.LIKE }
        ActivityFilter.COMMENTS -> activities.filter { it.type == ActivityType.COMMENT }
        ActivityFilter.FOLLOWS -> activities.filter { it.type == ActivityType.FOLLOW }
        ActivityFilter.MENTIONS -> activities.filter { it.type == ActivityType.MENTION }
    }
    val sorted = base.sortedByDescending { it.timestampMillis }
    val grouped = sorted.groupBy { item ->
        SECTION_ORDER.firstOrNull { it.equals(item.section, ignoreCase = true) } ?: item.section
    }
    val knownSections = SECTION_ORDER.mapNotNull { sectionName ->
        val items = grouped[sectionName]?.sortedByDescending { it.timestampMillis }
        if (!items.isNullOrEmpty()) sectionName to items else null
    }
    val extraSections = grouped
        .filterKeys { key -> SECTION_ORDER.none { it.equals(key, ignoreCase = true) } }
        .entries
        .sortedByDescending { entry -> entry.value.maxOfOrNull { it.timestampMillis } ?: 0L }
        .map { entry -> entry.key to entry.value.sortedByDescending { it.timestampMillis } }
    return knownSections + extraSections
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(
    activities: List<ActivityItem>,
    onToggleFollow: (String) -> Unit,
    onOpenPushNotificationSettings: () -> Unit = {},
    unreadCount: Int = 0,
    notificationSyncState: NotificationSyncState = NotificationSyncState.LocalOnly,
    onMarkAllRead: () -> Unit = {},
    onActivityClick: (ActivityItem) -> Unit = {},
    onRefresh: (() -> Unit)? = null,
    onGoogleAuthSuccess: () -> Unit = {},
    isRefreshing: Boolean = false,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(ActivityFilter.ALL) }

    val filterCounts = remember(activities) {
        computeActivityFilterCounts(activities)
    }

    // Group chronologically: Today, Yesterday, This week, Earlier (and preserve any custom section names)
    val sections = remember(activities, selectedFilter) {
        filterAndGroupActivities(activities, selectedFilter)
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { onRefresh?.invoke() },
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .testTag("activity_refresh_container")
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("activity_screen")
        ) {
            // Screen Header
            item(key = "activity_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Activity",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        if (unreadCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = IgHeartRed,
                                modifier = Modifier.testTag("activity_unread_badge")
                            ) {
                                Text(
                                    text = "$unreadCount new",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (unreadCount > 0) {
                            TextButton(
                                onClick = onMarkAllRead,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("activity_mark_all_read")
                            ) {
                                Text("Mark read", fontSize = 12.sp, color = IgBlue, maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenPushNotificationSettings,
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("activity_push_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = "Push Alerts",
                                tint = IgBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Push Alerts", fontSize = 12.sp, color = IgBlue, maxLines = 1)
                        }
                    }
                }
            }

            // Live Cloud Sync Status / Auth Prompt
            if (notificationSyncState !is NotificationSyncState.LocalOnly) {
                item(key = "activity_sync_banner") {
                    ActivitySyncStatusBanner(
                        syncState = notificationSyncState,
                        onRetry = { onRefresh?.invoke() },
                        onGoogleAuthSuccess = onGoogleAuthSuccess
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            // Filter Chips Row
            item(key = "activity_filters") {
                ActivityFilterChipsRow(
                    selectedFilter = selectedFilter,
                    filterCounts = filterCounts,
                    onFilterSelected = { selectedFilter = it }
                )
            }

            if (sections.isEmpty()) {
                item(key = "activity_empty") {
                    ActivityEmptyState(selectedFilter = selectedFilter)
                }
            } else {
                sections.forEach { (sectionName, items) ->
                    item(key = "section_$sectionName") {
                        ActivitySectionHeader(
                            sectionName = sectionName,
                            count = items.size
                        )
                    }

                    items(items, key = { it.id }) { activity ->
                        ActivityRowItem(
                            activity = activity,
                            onToggleFollow = { onToggleFollow(activity.id) },
                            onClick = { onActivityClick(activity) }
                        )
                    }
                }
            }

            item(key = "activity_footer_spacer") {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun ActivityFilterChipsRow(
    selectedFilter: ActivityFilter,
    filterCounts: Map<ActivityFilter, Int>,
    onFilterSelected: (ActivityFilter) -> Unit,
    testTagPrefix: String = "activity_filter_"
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            items(ActivityFilter.entries) { filter ->
                val isSelected = selectedFilter == filter
                val count = filterCounts[filter] ?: 0
                val baseLabel = when (filter) {
                    ActivityFilter.ALL -> "All"
                    ActivityFilter.LIKES -> "Likes"
                    ActivityFilter.COMMENTS -> "Comments"
                    ActivityFilter.FOLLOWS -> "Follows"
                    ActivityFilter.MENTIONS -> "Mentions"
                }
                val label = if (filter == ActivityFilter.ALL || count == 0) {
                    baseLabel
                } else {
                    "$baseLabel ($count)"
                }
                FilterChip(
                    selected = isSelected,
                    onClick = { onFilterSelected(filter) },
                    label = {
                        Text(
                            text = label,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${testTagPrefix}${filter.name.lowercase()}")
                )
            }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            modifier = Modifier.padding(bottom = 8.dp)
        )
    }
}

@Composable
fun ActivitySectionHeader(
    sectionName: String,
    count: Int,
    testTagPrefix: String = "activity_section_"
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 6.dp)
            .testTag("${testTagPrefix}${sectionName.lowercase().replace(" ", "_")}")
    ) {
        Text(
            text = sectionName,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ActivityEmptyState(
    selectedFilter: ActivityFilter,
    testTag: String = "activity_empty_state"
) {
    val emptyMessage = when (selectedFilter) {
        ActivityFilter.ALL -> "No recent activity yet."
        ActivityFilter.LIKES -> "No likes yet."
        ActivityFilter.COMMENTS -> "No comments yet."
        ActivityFilter.FOLLOWS -> "No new followers yet."
        ActivityFilter.MENTIONS -> "No mentions yet."
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = Icons.Default.NotificationsNone,
            contentDescription = "No notifications",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(40.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = emptyMessage,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Likes, comments, mentions, and new followers will appear here in chronological order.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ActivitySyncStatusBanner(
    syncState: NotificationSyncState,
    onRetry: () -> Unit,
    onGoogleAuthSuccess: () -> Unit
) {
    when (syncState) {
        NotificationSyncState.LocalOnly -> Unit
        NotificationSyncState.Syncing -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("activity_sync_banner_syncing")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Syncing real-time activity feed...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        NotificationSyncState.Synced -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF2E7D32).copy(alpha = 0.10f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("activity_sync_banner_synced")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CloudDone,
                            contentDescription = "FCM Synced",
                            tint = Color(0xFF2E7D32),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "FCM Live • Chronological cloud activity active",
                            color = Color(0xFF2E7D32),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        NotificationSyncState.AuthRequired -> {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val credentialManager = remember(context) {
                runCatching { CredentialManager.create(context) }.getOrNull()
            }
            var isSigningIn by remember { mutableStateOf(false) }

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("activity_sync_banner_auth")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Real-Time Activity Sync",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Sign in with Google to stream live likes, comments & followers",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = {
                            val cm = credentialManager ?: run {
                                Toast.makeText(context, "Google Sign-In unavailable", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            isSigningIn = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = cm,
                                onAuthSuccess = {
                                    isSigningIn = false
                                    onGoogleAuthSuccess()
                                },
                                onAuthError = { err ->
                                    isSigningIn = false
                                    Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                },
                                scope = scope,
                                onAuthCancelled = { isSigningIn = false }
                            )
                        },
                        enabled = !isSigningIn,
                        colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("activity_google_signin_button")
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Login,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sign In", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        is NotificationSyncState.Error -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("activity_sync_banner_error")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = "Sync error",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = syncState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("activity_sync_retry_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Retry", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun ActivityRowItem(
    activity: ActivityItem,
    onToggleFollow: () -> Unit,
    onClick: () -> Unit,
    testTagPrefix: String = "activity_"
) {
    val (typeIcon, badgeColor) = when (activity.type) {
        ActivityType.LIKE -> Icons.Default.Favorite to IgHeartRed
        ActivityType.COMMENT -> Icons.Default.ChatBubble to IgBlue
        ActivityType.MENTION -> Icons.Default.AlternateEmail to Color(0xFF8A3AB9)
        ActivityType.FOLLOW -> Icons.Default.PersonAdd to Color(0xFF4CAF50)
    }

    val rowBackground = if (!activity.isRead) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
    } else {
        Color.Transparent
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(rowBackground)
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 8.dp)
            .testTag("${testTagPrefix}item_${activity.id}")
    ) {
        if (!activity.isRead) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(IgBlue)
                    .testTag("${testTagPrefix}unread_dot_${activity.id}")
            )
            Spacer(modifier = Modifier.width(6.dp))
        }

        // Avatar with Type Icon Badge
        Box {
            AsyncImage(
                model = activity.userAvatarUrl,
                contentDescription = activity.username,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
            )

            // Badge overlay icon
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(18.dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(badgeColor)
            ) {
                Icon(
                    imageVector = typeIcon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(11.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Activity Description Text
        Column(modifier = Modifier.weight(1f)) {
            val styledText = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                    append(activity.username)
                    append(" ")
                }
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface)) {
                    append(activity.actionText)
                    append(" ")
                }
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f), fontSize = 12.sp)) {
                    append(activity.timeAgo)
                }
            }

            Text(
                text = styledText,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                lineHeight = 18.sp
            )

            if (!activity.commentSnippet.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = formatMentionedText(activity.commentSnippet),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Action End: Post Thumbnail or Follow Button
        if (activity.targetPostImageUrl != null) {
            AsyncImage(
                model = activity.targetPostImageUrl,
                contentDescription = "Post thumbnail",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(6.dp))
            )
        } else if (activity.type == ActivityType.FOLLOW) {
            if (activity.isFollowing) {
                OutlinedButton(
                    onClick = onToggleFollow,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${testTagPrefix}follow_button_${activity.id}")
                ) {
                    Text("Following", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Button(
                    onClick = onToggleFollow,
                    colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${testTagPrefix}follow_button_${activity.id}")
                ) {
                    Text("Follow", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
