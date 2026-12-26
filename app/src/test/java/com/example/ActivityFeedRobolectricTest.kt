package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import com.example.data.model.ActivityItem
import com.example.data.model.ActivityType
import com.example.data.model.UserProfile
import com.example.data.model.computeActivitySection
import com.example.data.repository.InstagramRepository
import com.example.ui.components.InstagramBottomNav
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.InstagramViewModel
import com.example.ui.viewmodel.NavigationTab
import com.example.ui.viewmodel.NotificationSyncState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class ActivityFeedRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun computeActivitySection_mapsChronologicalTimeBuckets() {
        val now = 1_750_000_000_000L
        val hour = 3_600_000L
        val day = 86_400_000L

        assertEquals("Today", computeActivitySection(now - 2 * hour, now))
        assertEquals("Today", computeActivitySection(now - 23 * hour, now))
        assertEquals("Yesterday", computeActivitySection(now - 24 * hour, now))
        assertEquals("Yesterday", computeActivitySection(now - 47 * hour, now))
        assertEquals("This week", computeActivitySection(now - 3 * day, now))
        assertEquals("This week", computeActivitySection(now - 6 * day, now))
        assertEquals("Earlier", computeActivitySection(now - 7 * day, now))
        assertEquals("Earlier", computeActivitySection(now - 20 * day, now))
    }

    @Test
    fun repository_ordersActivitiesChronologicallyAcrossRealtimeAndCloudSync() = runBlocking {
        val repo = InstagramRepository(database = null)
        val now = System.currentTimeMillis()
        val hour = 3_600_000L

        val olderCloud = ActivityItem(
            id = "cloud-old",
            type = ActivityType.FOLLOW,
            username = "cloud_follower",
            userAvatarUrl = "https://i.pravatar.cc/150?img=11",
            actionText = "started following you.",
            timeAgo = "2d ago",
            section = "This week",
            isRead = false,
            syncedToCloud = true,
            timestampMillis = now - 48 * hour
        )
        val newestCloud = ActivityItem(
            id = "cloud-new",
            type = ActivityType.LIKE,
            username = "cloud_liker",
            userAvatarUrl = "https://i.pravatar.cc/150?img=12",
            actionText = "liked your photo.",
            timeAgo = "Just now",
            section = "Today",
            isRead = false,
            syncedToCloud = true,
            timestampMillis = now
        )

        repo.syncCloudNotificationsAsActivities(listOf(olderCloud, newestCloud))

        val midLocal = ActivityItem(
            id = "local-mid",
            type = ActivityType.COMMENT,
            username = "local_commenter",
            userAvatarUrl = "https://i.pravatar.cc/150?img=14",
            actionText = "commented: 'Awesome!'",
            commentSnippet = "Awesome!",
            timeAgo = "30m ago",
            section = "Today",
            isRead = false,
            syncedToCloud = false,
            timestampMillis = now - (hour / 2)
        )
        repo.prependRealtimeActivity(midLocal)

        val current = repo.activities.value
        val timestamps = current.map { it.timestampMillis }
        assertEquals(timestamps.sortedDescending(), timestamps)
        assertEquals("cloud-new", current.first().id)
        val midIdx = current.indexOfFirst { it.id == "local-mid" }
        val oldIdx = current.indexOfFirst { it.id == "cloud-old" }
        assertTrue(midIdx in 1 until oldIdx)
    }

    @Test
    fun viewModel_toggleFollowActivity_updatesActivityAndFollowedUsernamesAndMarkRead() {
        val vm = InstagramViewModel(InstagramRepository(database = null))
        val target = vm.activities.value.first { it.type == ActivityType.FOLLOW && !it.isFollowing }

        assertFalse(vm.isFollowingUsername(target.username))
        vm.toggleFollowActivity(target.id)

        val updated = vm.activities.value.first { it.id == target.id }
        assertTrue(updated.isFollowing)
        assertTrue(vm.isFollowingUsername(target.username))

        // Real-time activity triggers unread count, and markAllNotificationsRead clears it
        vm.markAllNotificationsRead()
        assertEquals(0, vm.unreadNotificationCount.value)
        assertTrue(vm.activities.value.all { it.isRead })
    }

    @Test
    fun activityScreen_rendersChronologicalSectionsFiltersFollowAndUnreadState() {
        val now = 1_750_000_000_000L
        val hour = 3_600_000L
        val day = 86_400_000L

        var activitiesState by mutableStateOf(
            listOf(
                ActivityItem(
                    id = "a-earlier",
                    type = ActivityType.COMMENT,
                    username = "retro_cam",
                    userAvatarUrl = "",
                    actionText = "commented: 'Classic vibe'",
                    commentSnippet = "Classic vibe",
                    timeAgo = "10d ago",
                    section = "Earlier",
                    isRead = true,
                    timestampMillis = now - 10 * day
                ),
                ActivityItem(
                    id = "a-today-like",
                    type = ActivityType.LIKE,
                    username = "sarah",
                    userAvatarUrl = "",
                    actionText = "liked your photo.",
                    timeAgo = "1h ago",
                    section = "Today",
                    isRead = false,
                    timestampMillis = now - 1 * hour
                ),
                ActivityItem(
                    id = "a-yesterday-follow",
                    type = ActivityType.FOLLOW,
                    username = "wanderlust_mark",
                    userAvatarUrl = "",
                    actionText = "started following you.",
                    timeAgo = "1d ago",
                    section = "Yesterday",
                    isFollowing = false,
                    isRead = false,
                    timestampMillis = now - 26 * hour
                )
            )
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                ActivityScreen(
                    activities = activitiesState,
                    unreadCount = activitiesState.count { !it.isRead },
                    notificationSyncState = NotificationSyncState.Synced,
                    onToggleFollow = { id ->
                        activitiesState = activitiesState.map {
                            if (it.id == id) it.copy(isFollowing = !it.isFollowing) else it
                        }
                    },
                    onMarkAllRead = {
                        activitiesState = activitiesState.map { it.copy(isRead = true) }
                    }
                )
            }
        }

        // Unread badge & live sync banner displayed
        composeTestRule.onNodeWithTag("activity_unread_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("activity_sync_banner_synced").assertIsDisplayed()
        composeTestRule.onNodeWithTag("activity_unread_dot_a-today-like", useUnmergedTree = true).assertIsDisplayed()

        // Chronological sections Today, Yesterday, Earlier displayed
        composeTestRule.onNodeWithTag("activity_section_today").assertIsDisplayed()
        composeTestRule.onNodeWithTag("activity_section_yesterday").assertIsDisplayed()
        composeTestRule.onNodeWithTag("activity_screen")
            .performScrollToNode(hasTestTag("activity_section_earlier"))
        composeTestRule.onNodeWithTag("activity_section_earlier").assertIsDisplayed()

        // Filter to Follows only
        composeTestRule.onNodeWithTag("activity_filter_follows").performClick()
        composeTestRule.onNodeWithTag("activity_item_a-yesterday-follow").assertIsDisplayed()
        composeTestRule.onNodeWithTag("activity_item_a-today-like").assertDoesNotExist()

        // Tap Follow-back button
        composeTestRule.onNodeWithTag("activity_follow_button_a-yesterday-follow").performClick()
        composeTestRule.onNodeWithText("Following").assertIsDisplayed()

        // Filter to Mentions -> shows empty state
        composeTestRule.onNodeWithTag("activity_filter_mentions").performClick()
        composeTestRule.onNodeWithTag("activity_empty_state").assertIsDisplayed()

        // Switch back to All and Mark Read
        composeTestRule.onNodeWithTag("activity_filter_all").performClick()
        composeTestRule.onNodeWithTag("activity_mark_all_read").performClick()
        composeTestRule.onNodeWithTag("activity_unread_badge").assertDoesNotExist()
        composeTestRule.onNodeWithTag("activity_unread_dot_a-today-like", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun activityScreen_showsAuthAndErrorSyncBannersAndRetryCallback() {
        var syncState by mutableStateOf<NotificationSyncState>(NotificationSyncState.AuthRequired)
        var refreshCalls = 0

        composeTestRule.setContent {
            MyApplicationTheme {
                ActivityScreen(
                    activities = emptyList(),
                    notificationSyncState = syncState,
                    onToggleFollow = {},
                    onRefresh = { refreshCalls++ }
                )
            }
        }

        composeTestRule.onNodeWithTag("activity_sync_banner_auth").assertIsDisplayed()
        composeTestRule.onNodeWithTag("activity_google_signin_button").assertIsDisplayed()

        syncState = NotificationSyncState.Error("Offline network timeout")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("activity_sync_banner_error").assertIsDisplayed()
        composeTestRule.onNodeWithText("Offline network timeout").assertIsDisplayed()
        composeTestRule.onNodeWithTag("activity_sync_retry_button").performClick()
        assertEquals(1, refreshCalls)
    }

    @Test
    fun bottomNav_displaysActivityUnreadBadgeAndSwitchesTab() {
        var selectedTab by mutableStateOf(NavigationTab.HOME)

        composeTestRule.setContent {
            MyApplicationTheme {
                InstagramBottomNav(
                    currentTab = selectedTab,
                    userAvatarUrl = "",
                    unreadNotificationsCount = 4,
                    onTabSelected = { selectedTab = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("nav_activity").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bottom_nav_activity_badge", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_activity").performClick()
        assertEquals(NavigationTab.ACTIVITY, selectedTab)
    }

    @Test
    fun profileScreen_activityTabDisplaysLikesCommentsFollowersAndSupportsFollowFilterAndMarkRead() {
        val now = 1_750_000_000_000L
        val hour = 3_600_000L
        var activitiesState by mutableStateOf(
            listOf(
                ActivityItem(
                    id = "prof-like-1",
                    type = ActivityType.LIKE,
                    username = "maya.captures",
                    userAvatarUrl = "",
                    actionText = "liked your photo.",
                    timeAgo = "2h ago",
                    section = "Today",
                    isRead = false,
                    timestampMillis = now - 2 * hour
                ),
                ActivityItem(
                    id = "prof-comment-1",
                    type = ActivityType.COMMENT,
                    username = "rohan_vibes",
                    userAvatarUrl = "",
                    actionText = "commented: 'Crisp shadows!'",
                    commentSnippet = "Crisp shadows!",
                    timeAgo = "4h ago",
                    section = "Today",
                    isRead = false,
                    timestampMillis = now - 4 * hour
                ),
                ActivityItem(
                    id = "prof-follow-1",
                    type = ActivityType.FOLLOW,
                    username = "ananya.art",
                    userAvatarUrl = "",
                    actionText = "started following you.",
                    timeAgo = "1d ago",
                    section = "Yesterday",
                    isFollowing = false,
                    isRead = false,
                    timestampMillis = now - 26 * hour
                )
            )
        )
        var clickedActivityId by mutableStateOf<String?>(null)

        composeTestRule.setContent {
            MyApplicationTheme {
                ProfileScreen(
                    userProfile = UserProfile(
                        username = "alex_studio",
                        displayName = "Alex Studio",
                        bio = "Visual storytelling",
                        followersCount = 1280,
                        followingCount = 340
                    ),
                    allPosts = emptyList(),
                    savedPosts = emptyList(),
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onOpenComments = {},
                    activities = activitiesState,
                    unreadActivityCount = activitiesState.count { !it.isRead },
                    notificationSyncState = NotificationSyncState.Synced,
                    onToggleActivityFollow = { id ->
                        activitiesState = activitiesState.map {
                            if (it.id == id) it.copy(isFollowing = !it.isFollowing) else it
                        }
                    },
                    onMarkAllActivitiesRead = {
                        activitiesState = activitiesState.map { it.copy(isRead = true) }
                    },
                    onActivityClick = { clickedActivityId = it.id }
                )
            }
        }

        // Open Activity feed inside Profile via top-bar heart shortcut
        composeTestRule.onNodeWithTag("profile_activity_shortcut_button").performClick()

        composeTestRule.onNodeWithTag("profile_screen")
            .performScrollToNode(hasTestTag("profile_activity_section"))
        composeTestRule.onNodeWithTag("profile_activity_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_activity_unread_badge").assertIsDisplayed()

        // Chronological sections & items (likes, comments, new followers)
        composeTestRule.onNodeWithTag("profile_screen")
            .performScrollToNode(hasTestTag("profile_activity_item_prof-like-1"))
        composeTestRule.onNodeWithTag("profile_activity_item_prof-like-1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_screen")
            .performScrollToNode(hasTestTag("profile_activity_item_prof-comment-1"))
        composeTestRule.onNodeWithTag("profile_activity_item_prof-comment-1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_screen")
            .performScrollToNode(hasTestTag("profile_activity_item_prof-follow-1"))
        composeTestRule.onNodeWithTag("profile_activity_item_prof-follow-1").assertIsDisplayed()

        // Click an activity row triggers callback
        composeTestRule.onNodeWithTag("profile_activity_item_prof-comment-1").performClick()
        assertEquals("prof-comment-1", clickedActivityId)

        // Filter to Follows and tap Follow back
        composeTestRule.onNodeWithTag("profile_screen")
            .performScrollToNode(hasTestTag("profile_activity_filter_follows"))
        composeTestRule.onNodeWithTag("profile_activity_filter_follows").performClick()
        composeTestRule.onNodeWithTag("profile_screen")
            .performScrollToNode(hasTestTag("profile_activity_follow_button_prof-follow-1"))
        composeTestRule.onNodeWithTag("profile_activity_follow_button_prof-follow-1").performClick()
        composeTestRule.onNodeWithTag("profile_activity_follow_button_prof-follow-1").assertTextEquals("Following")

        // Switch back to All and mark all read
        composeTestRule.onNodeWithTag("profile_activity_filter_all").performClick()
        composeTestRule.onNodeWithTag("profile_activity_mark_read_button").performClick()
        composeTestRule.onNodeWithTag("profile_activity_unread_badge").assertDoesNotExist()
    }
}
