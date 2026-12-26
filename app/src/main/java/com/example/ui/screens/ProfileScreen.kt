package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonPin
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PersonPin
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.data.firestore.BlockedUserRecord
import com.example.data.firestore.FirestoreUser
import com.example.data.model.ActivityItem
import com.example.data.model.ArchivedStory
import com.example.data.model.Post
import com.example.data.model.StoryHighlight
import com.example.data.model.UserProfile
import com.example.filters.PhotoFilter
import com.example.filters.rememberFilteredImageRequest
import com.example.ui.components.CreateHighlightDialog
import com.example.ui.components.PostCard
import com.example.ui.components.StoryHighlightsTray
import com.example.ui.components.onGoogleSignInClicked
import com.example.ui.theme.IgBlue
import com.example.ui.theme.IgHeartRed
import com.example.ui.theme.InstagramStoryBrush
import com.example.ui.viewmodel.BlockSyncState
import com.example.ui.viewmodel.FollowSyncState
import com.example.ui.viewmodel.NotificationSyncState
import com.example.ui.viewmodel.ProfileSyncState
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    userProfile: UserProfile,
    allPosts: List<Post>,
    savedPosts: List<Post>,
    onToggleLike: (String) -> Unit,
    onDoubleTapLike: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onAddComment: (String, String) -> Unit,
    onOpenComments: (Post) -> Unit,
    onEditProfileClick: () -> Unit = {},
    isDarkTheme: Boolean = false,
    onToggleTheme: () -> Unit = {},
    onOpenArchive: () -> Unit = {},
    blockedUsernames: Set<String> = emptySet(),
    blockedUserRecords: List<BlockedUserRecord> = emptyList(),
    blockSyncState: BlockSyncState = BlockSyncState.LocalOnly,
    onBlockUser: (String) -> Unit = {},
    onUnblockUser: (String) -> Unit = {},
    highlights: List<StoryHighlight> = userProfile.highlights,
    archivedStories: List<ArchivedStory> = emptyList(),
    onHighlightClick: (StoryHighlight) -> Unit = {},
    onCreateHighlight: (String, String, List<ArchivedStory>) -> Unit = { _, _, _ -> },
    onDeleteHighlight: (String) -> Unit = {},
    onOpenPushNotificationSettings: () -> Unit = {},
    onOpenTimeSpent: () -> Unit = {},
    onOpenDiscoverPeople: () -> Unit = {},
    followingUsers: List<FirestoreUser> = emptyList(),
    followSyncState: FollowSyncState = FollowSyncState.LocalOnly,
    isCloudSignedIn: Boolean = false,
    onToggleFollowUser: (FirestoreUser) -> Unit = {},
    onUserClick: (String) -> Unit = {},
    onGoogleAuthSuccess: () -> Unit = {},
    unreadMessagesCount: Int = 0,
    onOpenMessages: (() -> Unit)? = null,
    onOpenAccountSettings: () -> Unit = {},
    onOpenBlockedAccounts: (() -> Unit)? = null,
    onSendPostToDm: ((Post) -> Unit)? = null,
    firestoreUserPosts: List<Post>? = null,
    profileSyncState: ProfileSyncState = ProfileSyncState.LocalOnly,
    onRefreshProfile: (() -> Unit)? = null,
    isRefreshingProfile: Boolean = false,
    isLoadingPosts: Boolean = false,
    onCreatePost: (() -> Unit)? = null,
    activities: List<ActivityItem> = emptyList(),
    unreadActivityCount: Int = 0,
    notificationSyncState: NotificationSyncState = NotificationSyncState.LocalOnly,
    onToggleActivityFollow: (String) -> Unit = {},
    onMarkAllActivitiesRead: () -> Unit = {},
    onActivityClick: (ActivityItem) -> Unit = {},
    onRefreshActivities: (() -> Unit)? = null,
    onOpenPostInsights: ((Post) -> Unit)? = null,
    onOpenProfileAnalytics: () -> Unit = {},
    onOpenCreatorRewards: () -> Unit = {},
    onReportPost: ((Post, String) -> Unit)? = null,
    initialTabIndex: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTabIndex by remember { mutableIntStateOf(initialTabIndex.coerceIn(0, 3)) }
    var selectedActivityFilter by remember { mutableStateOf(ActivityFilter.ALL) }
    var selectedPostIdForDetail by remember { mutableStateOf<String?>(null) }
    var showBlockedDialog by remember { mutableStateOf(false) }
    var showCreateHighlightDialog by remember { mutableStateOf(false) }
    var showFollowingSheet by remember { mutableStateOf(false) }
    var showAvatarPreviewDialog by remember { mutableStateOf(false) }

    // User's own previously posted photos (live Firestore /users/{uid}/posts merged with local posts)
    val myPosts = remember(allPosts, firestoreUserPosts, userProfile.username) {
        val localOwn = allPosts.filter { it.authorName.equals(userProfile.username, ignoreCase = true) }
        val remote = firestoreUserPosts.orEmpty()
        if (remote.isEmpty()) {
            localOwn
        } else {
            val remoteIds = remote.map { it.id }.toSet()
            remote + localOwn.filterNot { remoteIds.contains(it.id) }
        }
    }
    val formattedFollowers = remember(userProfile.followersCount) {
        NumberFormat.getNumberInstance(Locale.US).format(userProfile.followersCount)
    }
    val formattedFollowing = remember(userProfile.followingCount) {
        NumberFormat.getNumberInstance(Locale.US).format(userProfile.followingCount)
    }
    val userHandle = remember(userProfile.username) {
        "@${userProfile.username.trim().removePrefix("@")}"
    }
    val avatarInitials = remember(userProfile.displayName, userProfile.username) {
        (userProfile.displayName.ifBlank { userProfile.username })
            .trim()
            .removePrefix("@")
            .firstOrNull()
            ?.uppercaseChar()
            ?.toString()
            ?: "U"
    }

    val activityFilterCounts = remember(activities) {
        computeActivityFilterCounts(activities)
    }
    val activitySections = remember(activities, selectedActivityFilter) {
        filterAndGroupActivities(activities, selectedActivityFilter)
    }

    PullToRefreshBox(
        isRefreshing = isRefreshingProfile || notificationSyncState is NotificationSyncState.Syncing,
        onRefresh = {
            onRefreshProfile?.invoke()
            onRefreshActivities?.invoke()
        },
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .testTag("profile_pull_refresh")
    ) {
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
        ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .background(MaterialTheme.colorScheme.surface)
                .testTag("profile_screen")
        ) {
        // 1. Profile Header
        item(span = { GridItemSpan(3) }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("profile_header")
            ) {
                // Handle Bar + Direct Messages quick entry
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = userHandle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("profile_header_handle")
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onCreatePost != null) {
                            IconButton(
                                onClick = onCreatePost,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("profile_create_post_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AddBox,
                                    contentDescription = "Create new post",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (onOpenMessages != null) {
                            IconButton(
                                onClick = onOpenMessages,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("profile_messages_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (unreadMessagesCount > 0) {
                                            Badge {
                                                Text(
                                                    text = if (unreadMessagesCount > 99) "99+" else "$unreadMessagesCount",
                                                    fontSize = 9.sp
                                                )
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ChatBubbleOutline,
                                        contentDescription = "Direct Messages",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { selectedTabIndex = 3 },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("profile_activity_shortcut_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadActivityCount > 0) {
                                        Badge {
                                            Text(
                                                text = if (unreadActivityCount > 99) "99+" else "$unreadActivityCount",
                                                fontSize = 9.sp
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (selectedTabIndex == 3) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = "Profile Activity Feed",
                                    tint = if (selectedTabIndex == 3) IgHeartRed else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        IconButton(
                            onClick = onOpenAccountSettings,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("profile_account_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = stringResource(R.string.action_account_settings),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (profileSyncState !is ProfileSyncState.LocalOnly) {
                    Spacer(modifier = Modifier.height(6.dp))
                    ProfileSyncStatusBanner(
                        syncState = profileSyncState,
                        remotePostsCount = firestoreUserPosts?.size ?: myPosts.size,
                        onRetry = { onRefreshProfile?.invoke() },
                        onGoogleAuthSuccess = onGoogleAuthSuccess
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Top row: Avatar & Stats
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Profile Avatar with Gradient Ring & Monogram Fallback
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(86.dp)
                            .clip(CircleShape)
                            .background(InstagramStoryBrush)
                            .padding(2.5.dp)
                            .background(MaterialTheme.colorScheme.surface, CircleShape)
                            .padding(2.dp)
                            .clickable(onClickLabel = "View profile picture") {
                                showAvatarPreviewDialog = true
                            }
                            .testTag("profile_header_avatar")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Text(
                                text = avatarInitials,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            if (userProfile.avatarUrl.isNotBlank()) {
                                AsyncImage(
                                    model = userProfile.avatarUrl,
                                    contentDescription = "${userProfile.displayName} avatar",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    // Stats: Posts, Followers, Following
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier.weight(1f)
                    ) {
                        ProfileStat(
                            count = "${myPosts.size}",
                            label = "Posts",
                            countTestTag = "profile_header_posts_count"
                        )
                        ProfileStat(
                            count = formattedFollowers,
                            label = "Followers",
                            countTestTag = "profile_header_followers_count"
                        )
                        ProfileStat(
                            count = formattedFollowing,
                            label = "Following",
                            countTestTag = "profile_header_following_count",
                            containerTestTag = "profile_header_following_stat",
                            onClick = { showFollowingSheet = true }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Name & Bio
                Text(
                    text = userProfile.displayName.ifBlank { userProfile.username },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("profile_header_display_name")
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (userProfile.bio.isNotBlank()) {
                    Text(
                        text = userProfile.bio,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("profile_header_bio")
                    )
                } else {
                    Text(
                        text = "Add a bio to tell people about yourself",
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onEditProfileClick)
                            .padding(vertical = 2.dp)
                            .testTag("profile_header_bio")
                    )
                }
                if (userProfile.website.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = userProfile.website,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = IgBlue
                        ),
                        modifier = Modifier.clickable { }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Primary Action Buttons: Edit Profile & Share Profile (full 48dp accessible touch targets)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onEditProfileClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("edit_profile_button")
                    ) {
                        Text("Edit profile", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Check out ${userProfile.displayName} ($userHandle) on InstaIndi!"
                                )
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Profile"))
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("share_profile_button")
                    ) {
                        Text("Share profile", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Quick Profile Tools Row (uncluttered with 48dp touch targets)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_quick_tools_row")
                ) {
                    item {
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .testTag("profile_theme_toggle_btn")
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = if (isDarkTheme) "Switch to Light Mode" else "Switch to Dark Mode",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    item {
                        IconButton(
                            onClick = onOpenArchive,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .testTag("profile_archive_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = "Stories Archive",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                    item {
                        IconButton(
                            onClick = {
                                if (onOpenBlockedAccounts != null) {
                                    onOpenBlockedAccounts()
                                } else {
                                    showBlockedDialog = true
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .testTag("profile_blocked_accounts_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = "Blocked Accounts",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    item {
                        IconButton(
                            onClick = onOpenPushNotificationSettings,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .testTag("profile_notification_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "Push Notification Settings",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                    item {
                        IconButton(
                            onClick = onOpenTimeSpent,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .testTag("profile_time_spent_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccessTime,
                                contentDescription = "Time Spent Dashboard",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    item {
                        IconButton(
                            onClick = onOpenDiscoverPeople,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .testTag("profile_discover_people_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PersonAdd,
                                contentDescription = "Discover People Recommendations",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    item {
                        IconButton(
                            onClick = onOpenProfileAnalytics,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .testTag("profile_analytics_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Insights,
                                contentDescription = stringResource(R.string.analytics_title),
                                tint = IgBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    item {
                        IconButton(
                            onClick = onOpenCreatorRewards,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .testTag("profile_creator_rewards_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = stringResource(R.string.creator_rewards_title),
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Story Highlights Tray (New button + Pinned Highlights)
                StoryHighlightsTray(
                    highlights = highlights,
                    onNewHighlightClick = { showCreateHighlightDialog = true },
                    onHighlightClick = onHighlightClick,
                    onDeleteHighlight = onDeleteHighlight
                )

                Spacer(modifier = Modifier.height(10.dp))
            }
        }

        // 2. Tabs Row: Grid, Saved, Tagged, Activity
        item(span = { GridItemSpan(3) }) {
            TabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                        color = MaterialTheme.colorScheme.onSurface,
                        height = 1.5.dp
                    )
                },
                divider = {
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }
            ) {
                Tab(
                    selected = selectedTabIndex == 0,
                    onClick = { selectedTabIndex = 0 },
                    modifier = Modifier.testTag("profile_tab_posts"),
                    icon = {
                        Icon(
                            imageVector = if (selectedTabIndex == 0) Icons.Filled.GridOn else Icons.Outlined.GridOn,
                            contentDescription = "Posts grid",
                            tint = if (selectedTabIndex == 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )

                Tab(
                    selected = selectedTabIndex == 1,
                    onClick = { selectedTabIndex = 1 },
                    modifier = Modifier.testTag("profile_tab_saved"),
                    icon = {
                        Icon(
                            imageVector = if (selectedTabIndex == 1) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Saved posts",
                            tint = if (selectedTabIndex == 1) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )

                Tab(
                    selected = selectedTabIndex == 2,
                    onClick = { selectedTabIndex = 2 },
                    modifier = Modifier.testTag("profile_tab_tagged"),
                    icon = {
                        Icon(
                            imageVector = if (selectedTabIndex == 2) Icons.Filled.PersonPin else Icons.Outlined.PersonPin,
                            contentDescription = "Tagged",
                            tint = if (selectedTabIndex == 2) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )

                Tab(
                    selected = selectedTabIndex == 3,
                    onClick = { selectedTabIndex = 3 },
                    modifier = Modifier.testTag("profile_tab_activity"),
                    icon = {
                        BadgedBox(
                            badge = {
                                if (unreadActivityCount > 0) {
                                    Badge {
                                        Text(
                                            text = if (unreadActivityCount > 99) "99+" else "$unreadActivityCount",
                                            fontSize = 9.sp
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (selectedTabIndex == 3) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Activity feed",
                                tint = if (selectedTabIndex == 3) IgHeartRed else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            }
        }

        // 3. Grid Content according to selected tab
        when (selectedTabIndex) {
            0 -> {
                // Previously Posted Photos Grid
                val isSyncingInitialPosts = (profileSyncState is ProfileSyncState.Syncing || isLoadingPosts) && myPosts.isEmpty()
                if (isSyncingInitialPosts) {
                    items(6) { idx ->
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .padding(1.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                .then(
                                    if (idx == 0) Modifier.testTag("profile_posts_loading_grid") else Modifier
                                )
                        )
                    }
                } else if (myPosts.isEmpty()) {
                    item(span = { GridItemSpan(3) }) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp, vertical = 48.dp)
                                .testTag("profile_posts_empty_state")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(54.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No posts yet",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Photos you capture or upload will appear in your profile grid.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (onCreatePost != null) {
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = onCreatePost,
                                    colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("profile_empty_share_photo_button")
                                ) {
                                    Text("Share your first photo", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                } else {
                    items(myPosts, key = { it.id }) { post ->
                        val filteredRequest = rememberFilteredImageRequest(
                            imageUrl = post.imageUrl,
                            filter = post.photoFilter,
                            intensity = post.filterIntensity
                        )
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .padding(1.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                .clickable { selectedPostIdForDetail = post.id }
                                .testTag("profile_post_grid_item_${post.id}")
                        ) {
                            AsyncImage(
                                model = filteredRequest,
                                contentDescription = post.caption.ifBlank { "Posted photo" },
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (post.isVideoPost()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .padding(4.dp)
                                        .testTag("profile_post_video_badge_${post.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Video post",
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            } else if (post.photoFilter != PhotoFilter.ORIGINAL) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.55f))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                ) {
                                    Text(text = post.photoFilter.badgeEmoji, fontSize = 10.sp)
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.Black.copy(alpha = 0.52f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Favorite,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "${post.likesCount}",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
            1 -> {
                // Saved Posts Grid
                if (savedPosts.isEmpty()) {
                    item(span = { GridItemSpan(3) }) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BookmarkBorder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(54.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Save posts to your collection",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tap the bookmark icon on any post in the feed to save it here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(savedPosts, key = { it.id }) { post ->
                        val filteredRequest = rememberFilteredImageRequest(
                            imageUrl = post.imageUrl,
                            filter = post.photoFilter,
                            intensity = post.filterIntensity
                        )
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .padding(1.dp)
                                .clickable { selectedPostIdForDetail = post.id }
                                .testTag("profile_saved_grid_item_${post.id}")
                        ) {
                            AsyncImage(
                                model = filteredRequest,
                                contentDescription = post.caption,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
            2 -> {
                // Tagged Photos Empty State
                item(span = { GridItemSpan(3) }) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PersonPin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Photos of you",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "When people tag you in photos and reels, they'll appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            3 -> {
                // User Activity Feed within Profile section
                item(span = { GridItemSpan(3) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("profile_activity_section")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Recent Activity",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                if (unreadActivityCount > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = IgHeartRed,
                                        modifier = Modifier.testTag("profile_activity_unread_badge")
                                    ) {
                                        Text(
                                            text = "$unreadActivityCount new",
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
                                if (unreadActivityCount > 0) {
                                    TextButton(
                                        onClick = onMarkAllActivitiesRead,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("profile_activity_mark_read_button")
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
                                        .testTag("profile_activity_push_settings_button")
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

                        if (notificationSyncState !is NotificationSyncState.LocalOnly) {
                            Spacer(modifier = Modifier.height(8.dp))
                            ActivitySyncStatusBanner(
                                syncState = notificationSyncState,
                                onRetry = { onRefreshActivities?.invoke() },
                                onGoogleAuthSuccess = onGoogleAuthSuccess
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        ActivityFilterChipsRow(
                            selectedFilter = selectedActivityFilter,
                            filterCounts = activityFilterCounts,
                            onFilterSelected = { selectedActivityFilter = it },
                            testTagPrefix = "profile_activity_filter_"
                        )
                    }
                }

                if (activitySections.isEmpty()) {
                    item(span = { GridItemSpan(3) }) {
                        ActivityEmptyState(
                            selectedFilter = selectedActivityFilter,
                            testTag = "profile_activity_empty_state"
                        )
                    }
                } else {
                    activitySections.forEach { (sectionName, sectionItems) ->
                        item(span = { GridItemSpan(3) }, key = "profile_activity_sec_$sectionName") {
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                ActivitySectionHeader(
                                    sectionName = sectionName,
                                    count = sectionItems.size,
                                    testTagPrefix = "profile_activity_section_"
                                )
                            }
                        }

                        items(
                            items = sectionItems,
                            span = { GridItemSpan(3) },
                            key = { "profile_act_${it.id}" }
                        ) { activity ->
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                ActivityRowItem(
                                    activity = activity,
                                    onToggleFollow = { onToggleActivityFollow(activity.id) },
                                    onClick = { onActivityClick(activity) },
                                    testTagPrefix = "profile_activity_"
                                )
                            }
                        }
                    }
                }

                item(span = { GridItemSpan(3) }) {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
        }
        }
    }

    // Post Detail Dialog (live-linked to myPosts/allPosts/savedPosts so likes/comments/bookmarks update immediately)
    val selectedPostForDetail = remember(selectedPostIdForDetail, myPosts, allPosts, savedPosts) {
        selectedPostIdForDetail?.let { targetId ->
            myPosts.firstOrNull { it.id == targetId }
                ?: allPosts.firstOrNull { it.id == targetId }
                ?: savedPosts.firstOrNull { it.id == targetId }
        }
    }
    selectedPostForDetail?.let { post ->
        Dialog(
            onDismissRequest = { selectedPostIdForDetail = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .padding(horizontal = 16.dp, vertical = 24.dp)
                    .verticalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .testTag("profile_post_detail_dialog")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 4.dp, top = 4.dp)
                ) {
                    Text(
                        text = "Post",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onOpenPostInsights != null) {
                            TextButton(
                                onClick = { onOpenPostInsights(post) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_post_detail_insights_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BarChart,
                                    contentDescription = null,
                                    tint = IgBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "View Insights",
                                    color = IgBlue,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        IconButton(
                            onClick = { selectedPostIdForDetail = null },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("profile_post_detail_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close post detail",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                PostCard(
                    post = post,
                    currentUserAvatar = userProfile.avatarUrl,
                    onToggleLike = onToggleLike,
                    onDoubleTapLike = onDoubleTapLike,
                    onToggleSave = onToggleSave,
                    onAddComment = onAddComment,
                    onOpenComments = onOpenComments,
                    onBlockUser = { username ->
                        selectedPostIdForDetail = null
                        onBlockUser(username)
                    },
                    onSendPostToDm = onSendPostToDm,
                    onOpenInsights = onOpenPostInsights,
                    onReportPost = onReportPost
                )
            }
        }
    }

    if (showAvatarPreviewDialog) {
        Dialog(
            onDismissRequest = { showAvatarPreviewDialog = false }
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_avatar_preview_dialog")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(164.dp)
                            .clip(CircleShape)
                            .background(InstagramStoryBrush)
                            .padding(3.dp)
                            .background(MaterialTheme.colorScheme.surface, CircleShape)
                            .padding(3.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Text(
                                text = avatarInitials,
                                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            if (userProfile.avatarUrl.isNotBlank()) {
                                AsyncImage(
                                    model = userProfile.avatarUrl,
                                    contentDescription = "${userProfile.displayName} enlarged profile picture",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = userProfile.displayName.ifBlank { userProfile.username },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = userHandle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { showAvatarPreviewDialog = false },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("profile_avatar_preview_close_button")
                        ) {
                            Text("Close")
                        }
                        Button(
                            onClick = {
                                showAvatarPreviewDialog = false
                                onEditProfileClick()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("profile_avatar_preview_edit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Edit Photo", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    if (showBlockedDialog) {
        BlockedAccountsDialog(
            blockedUsernames = blockedUsernames,
            blockedUserRecords = blockedUserRecords,
            blockSyncState = blockSyncState,
            isCloudSignedIn = isCloudSignedIn,
            onBlockUser = onBlockUser,
            onUnblockUser = onUnblockUser,
            onGoogleAuthSuccess = onGoogleAuthSuccess,
            onDismiss = { showBlockedDialog = false }
        )
    }

    if (showCreateHighlightDialog) {
        CreateHighlightDialog(
            archivedStories = archivedStories,
            onDismiss = { showCreateHighlightDialog = false },
            onSaveHighlight = { title, cover, stories ->
                onCreateHighlight(title, cover, stories)
            }
        )
    }

    if (showFollowingSheet) {
        FollowingListModalSheet(
            followingUsers = followingUsers,
            followingCount = userProfile.followingCount,
            followSyncState = followSyncState,
            isCloudSignedIn = isCloudSignedIn,
            onToggleFollowUser = onToggleFollowUser,
            onUserClick = { username ->
                showFollowingSheet = false
                onUserClick(username)
            },
            onDiscoverPeopleClick = {
                showFollowingSheet = false
                onOpenDiscoverPeople()
            },
            onGoogleAuthSuccess = onGoogleAuthSuccess,
            onDismiss = { showFollowingSheet = false }
        )
    }
}

@Composable
fun BlockedAccountsDialog(
    blockedUsernames: Set<String>,
    onBlockUser: (String) -> Unit,
    onUnblockUser: (String) -> Unit,
    onDismiss: () -> Unit,
    blockedUserRecords: List<BlockedUserRecord> = emptyList(),
    blockSyncState: BlockSyncState = BlockSyncState.LocalOnly,
    isCloudSignedIn: Boolean = false,
    onGoogleAuthSuccess: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { runCatching { CredentialManager.create(context) }.getOrNull() }
    var newUsernameToBlock by remember { mutableStateOf("") }
    var isSigningIn by remember { mutableStateOf(false) }

    val recordsByUsername = remember(blockedUserRecords) {
        blockedUserRecords.associateBy { it.targetUsername.lowercase() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .testTag("blocked_accounts_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Blocked Accounts",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (isCloudSignedIn && blockSyncState is BlockSyncState.Synced) {
                        Icon(
                            imageVector = Icons.Default.CloudDone,
                            contentDescription = "Blocked accounts synced to Firestore",
                            tint = Color(0xFF2E7D32),
                            modifier = Modifier.size(18.dp)
                        )
                    } else if (blockSyncState is BlockSyncState.Syncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Blocked accounts cannot view your profile, posts, or interact with your account on InstaIndi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!isCloudSignedIn) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("blocked_dialog_google_signin_prompt")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Sign in with Google to sync blocks to Firestore",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            TextButton(
                                enabled = !isSigningIn,
                                onClick = {
                                    val cm = credentialManager
                                    if (cm == null) {
                                        Toast.makeText(context, "Google Sign-In unavailable on this device", Toast.LENGTH_SHORT).show()
                                        return@TextButton
                                    }
                                    isSigningIn = true
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = cm,
                                        onAuthSuccess = {
                                            isSigningIn = false
                                            Toast.makeText(context, "Synced blocked list with Firestore ☁️", Toast.LENGTH_SHORT).show()
                                            onGoogleAuthSuccess()
                                        },
                                        onAuthError = { err ->
                                            isSigningIn = false
                                            Toast.makeText(context, "Sign-in failed: $err", Toast.LENGTH_SHORT).show()
                                        },
                                        scope = scope,
                                        onAuthCancelled = { isSigningIn = false }
                                    )
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                if (isSigningIn) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Login,
                                        contentDescription = "Sign in with Google",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Connect", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else if (blockSyncState is BlockSyncState.Error) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = blockSyncState.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Input to block another account
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = newUsernameToBlock,
                        onValueChange = { newUsernameToBlock = it },
                        placeholder = { Text("Username to block...", fontSize = 13.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("block_username_input")
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (newUsernameToBlock.isNotBlank()) {
                                onBlockUser(newUsernameToBlock.trim())
                                newUsernameToBlock = ""
                            }
                        },
                        enabled = newUsernameToBlock.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("block_user_input_button")
                    ) {
                        Text("Block", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(12.dp))

                if (blockedUsernames.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No blocked accounts",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text(
                        text = "Currently Blocked (${blockedUsernames.size})",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        blockedUsernames.forEach { username ->
                            val record = recordsByUsername[username.lowercase()]
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("blocked_user_row_$username")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    AsyncImage(
                                        model = record?.targetAvatarUrl?.takeIf { it.isNotBlank() }
                                            ?: "https://i.pravatar.cc/150?u=$username",
                                        contentDescription = "$username avatar",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "@$username",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        record?.targetDisplayName?.takeIf {
                                            it.isNotBlank() && !it.equals(username, ignoreCase = true)
                                        }?.let { display ->
                                            Text(
                                                text = display,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = { onUnblockUser(username) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("unblock_user_$username")
                                ) {
                                    Text("Unblock", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("close_blocked_dialog_button")
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileStat(
    count: String,
    label: String,
    countTestTag: String,
    containerTestTag: String? = null,
    onClick: (() -> Unit)? = null
) {
    val baseModifier = if (containerTestTag != null) {
        Modifier.testTag(containerTestTag)
    } else {
        Modifier
    }
    val interactiveModifier = if (onClick != null) {
        baseModifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    } else {
        baseModifier.padding(horizontal = 6.dp, vertical = 4.dp)
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = interactiveModifier
    ) {
        Text(
            text = count,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag(countTestTag)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FollowingListModalSheet(
    followingUsers: List<FirestoreUser>,
    followingCount: Int,
    followSyncState: FollowSyncState,
    isCloudSignedIn: Boolean,
    onToggleFollowUser: (FirestoreUser) -> Unit,
    onUserClick: (String) -> Unit,
    onDiscoverPeopleClick: () -> Unit,
    onGoogleAuthSuccess: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { runCatching { CredentialManager.create(context) }.getOrNull() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isSigningIn by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("following_list_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Following ($followingCount)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (isCloudSignedIn && followSyncState is FollowSyncState.Synced) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Default.CloudDone,
                            contentDescription = "Synced with Firestore",
                            tint = Color(0xFF2E7D32),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            if (!isCloudSignedIn) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("following_sheet_google_signin_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Sign in with Google to sync Following list",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            enabled = !isSigningIn,
                            colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                            shape = RoundedCornerShape(8.dp),
                            onClick = {
                                val cm = credentialManager
                                if (cm == null) {
                                    Toast.makeText(context, "Google Sign-In unavailable on this device", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                isSigningIn = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = cm,
                                    onAuthSuccess = {
                                        isSigningIn = false
                                        Toast.makeText(context, "Synced with Google Cloud! ☁️", Toast.LENGTH_SHORT).show()
                                        onGoogleAuthSuccess()
                                    },
                                    onAuthError = { err ->
                                        isSigningIn = false
                                        Toast.makeText(context, "Sign-in failed: $err", Toast.LENGTH_SHORT).show()
                                    },
                                    scope = scope,
                                    onAuthCancelled = { isSigningIn = false }
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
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
                                    contentDescription = "Sign in with Google",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Connect", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (followingUsers.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 32.dp)
                ) {
                    Text(
                        text = "No cloud-followed accounts yet",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Follow creators from search or user profiles to manage them here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onDiscoverPeopleClick,
                        colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Discover People", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .testTag("following_users_list")
                ) {
                    items(followingUsers, key = { it.username }) { user ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onUserClick(user.username) }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            AsyncImage(
                                model = user.avatarUrl,
                                contentDescription = "${user.username} avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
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
                            Spacer(modifier = Modifier.width(10.dp))
                            Button(
                                onClick = { onToggleFollowUser(user) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (user.isFollowing) MaterialTheme.colorScheme.surfaceVariant else IgBlue,
                                    contentColor = if (user.isFollowing) MaterialTheme.colorScheme.onSurface else Color.White
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("following_sheet_toggle_${user.username}")
                            ) {
                                Text(
                                    text = if (user.isFollowing) "Following" else "Follow",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileSyncStatusBanner(
    syncState: ProfileSyncState,
    remotePostsCount: Int,
    onRetry: () -> Unit,
    onGoogleAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { runCatching { CredentialManager.create(context) }.getOrNull() }
    var isSigningIn by remember { mutableStateOf(false) }

    when (syncState) {
        is ProfileSyncState.LocalOnly -> Unit
        is ProfileSyncState.Syncing -> {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_firestore_syncing_badge")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = IgBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Syncing profile and posts from Firestore...",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        is ProfileSyncState.Synced -> {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_firestore_synced_badge")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDone,
                            contentDescription = "Synced with Firestore",
                            tint = Color(0xFF2E7D32),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Profile synced with Firestore • $remotePostsCount posts",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("profile_firestore_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh profile from Firestore",
                            tint = IgBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        is ProfileSyncState.AuthRequired -> {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_google_signin_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sync Profile to Firestore",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Sign in with Google to fetch your profile data and posted photos.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = !isSigningIn,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IgBlue,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(8.dp),
                        onClick = {
                            val cm = credentialManager
                            if (cm == null) {
                                Toast.makeText(context, "Google Sign-In unavailable on this device", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            isSigningIn = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = cm,
                                onAuthSuccess = {
                                    isSigningIn = false
                                    Toast.makeText(context, "Profile synced with Firestore ☁️", Toast.LENGTH_SHORT).show()
                                    onGoogleAuthSuccess()
                                },
                                onAuthError = { err ->
                                    isSigningIn = false
                                    Toast.makeText(context, "Sign-in failed: $err", Toast.LENGTH_SHORT).show()
                                },
                                scope = scope,
                                onAuthCancelled = { isSigningIn = false }
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("profile_google_signin_button")
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Login,
                                contentDescription = "Sign in with Google",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sign in", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        is ProfileSyncState.Error -> {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_firestore_error_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = syncState.message,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("profile_firestore_retry_button")
                    ) {
                        Text("Retry", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
