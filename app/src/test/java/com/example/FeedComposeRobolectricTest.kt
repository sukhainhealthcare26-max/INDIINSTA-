package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Comment
import com.example.data.model.Post
import com.example.data.model.Story
import com.example.data.model.UserProfile
import com.example.data.repository.InstagramRepository
import com.example.ui.components.InstagramTopBar
import com.example.ui.screens.CreatePostSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.StoryViewerDialog
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.FeedSyncState
import com.example.ui.viewmodel.InstagramViewModel
import com.example.utils.CameraPhotoHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class FeedComposeRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleProfile = UserProfile(
        username = "you_demo",
        displayName = "Demo User",
        bio = "Photographer",
        avatarUrl = "",
        postsCount = 1,
        followersCount = 10,
        followingCount = 5
    )

    private val samplePosts = listOf(
        Post(
            id = "post-1",
            authorName = "alex",
            authorAvatarUrl = "",
            imageUrl = "https://images.unsplash.com/photo-1500530855697-b586d89ba3ee?auto=format&fit=crop&w=1080&q=80",
            likesCount = 128,
            isLiked = false,
            caption = "Golden hour mountain trail",
            comments = listOf(
                Comment("c1", "sarah", "", "Amazing!", "1h ago", 2)
            ),
            timeAgo = "2h ago",
            location = "Yosemite"
        )
    )

    @Test
    fun topBar_displaysGeneratedLogoBadgeAndTitle() {
        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                InstagramTopBar(
                    onActivityClick = {},
                    onMessagesClick = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("instagram_logo_icon").assertIsDisplayed()
        composeTestRule.onNodeWithTag("instagram_logo_title").assertIsDisplayed()
        composeTestRule.onNodeWithText("InstaIndi").assertIsDisplayed()
    }

    @Test
    fun verticalFeed_displaysPostCardImageHandleCaptionAndLikeCommentActions() {
        var likedPostId: String? = null
        var commentedPostId: String? = null

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                HomeScreen(
                    posts = samplePosts,
                    stories = listOf(
                        Story(
                            id = "story-1",
                            username = "alex",
                            avatarUrl = "",
                            storyImageUrl = ""
                        )
                    ),
                    suggestedUsers = emptyList(),
                    currentUserProfile = sampleProfile,
                    onStoryClick = {},
                    onToggleLike = { likedPostId = it },
                    onDoubleTapLike = {},
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onOpenComments = { commentedPostId = it.id },
                    onToggleFollowSuggested = {},
                    onViewProfile = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("feed_lazy_column").assertIsDisplayed()
        composeTestRule.onNodeWithTag("post_card_post-1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("post_author_handle_post-1", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("@alex").assertIsDisplayed()
        composeTestRule.onNodeWithTag("post_image_post-1")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("post_caption_post-1")
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("like_button_post-1")
            .performScrollTo()
            .performClick()
        assertEquals("post-1", likedPostId)

        composeTestRule.onNodeWithTag("comment_button_post-1")
            .performScrollTo()
            .performClick()
        assertEquals("post-1", commentedPostId)
    }

    @Test
    fun verticalFeed_displaysEmptyStateWhenNoPosts() {
        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                HomeScreen(
                    posts = emptyList(),
                    stories = emptyList(),
                    suggestedUsers = emptyList(),
                    currentUserProfile = sampleProfile,
                    onStoryClick = {},
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onOpenComments = {},
                    onToggleFollowSuggested = {},
                    onViewProfile = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("feed_lazy_column").assertIsDisplayed()
        composeTestRule.onNodeWithTag("feed_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithText("Your feed is quiet").assertIsDisplayed()
    }

    @Test
    fun cameraPostFab_triggersCaptureClick() {
        var clicked = false
        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                CameraPostFab(onClick = { clicked = true })
            }
        }

        composeTestRule.onNodeWithTag("feed_camera_fab").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Take photo to post").assertIsDisplayed()
        composeTestRule.onNodeWithTag("feed_camera_fab").performClick()
        assertTrue(clicked)
    }

    @Test
    fun cameraPhotoHelper_createsFileProviderUriAndPersistsCapturedPhotoToFeed() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempFile = CameraPhotoHelper.createTempCaptureFile(context)
        val contentUri = CameraPhotoHelper.getUriForCaptureFile(context, tempFile)
        assertEquals("content", contentUri.scheme)
        assertEquals("${context.packageName}.fileprovider", contentUri.authority)

        tempFile.writeBytes(byteArrayOf(0x01, 0x02, 0x03, 0x04))
        val persistedUri = CameraPhotoHelper.persistFileToPostStorage(context, tempFile, contentUri)
        assertTrue(persistedUri.startsWith("file://"))
        assertFalse(tempFile.exists())

        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository = repository)
        viewModel.openCreatePostWithPhoto(persistedUri)
        assertTrue(viewModel.isCreatePostOpen.value)
        assertEquals(persistedUri, viewModel.pendingPostImageUri.value)

        viewModel.addPost(persistedUri, "Freshly captured photo!")
        assertFalse(viewModel.isCreatePostOpen.value)
        assertNull(viewModel.pendingPostImageUri.value)
        val uploaded = viewModel.posts.value.firstOrNull { it.imageUrl == persistedUri }
        assertNotNull(uploaded)
        assertEquals("Freshly captured photo!", uploaded?.caption)
    }

    @Test
    fun createPostSheet_preloadsCapturedPhotoAndSubmitsPost() {
        var submittedUrl: String? = null
        var submittedCaption: String? = null
        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                CreatePostSheet(
                    initialImageUrl = "file:///tmp/captured_sample.jpg",
                    onDismiss = {},
                    onPostCreated = { imageUrl, caption, _, _, _ ->
                        submittedUrl = imageUrl
                        submittedCaption = caption
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("create_post_take_photo_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("submit_create_post_button").performClick()
        assertEquals("file:///tmp/captured_sample.jpg", submittedUrl)
        assertEquals("", submittedCaption)
    }

    @Test
    fun profileSection_displaysAvatarBioFollowerCountAndPostedPhotosGrid() {
        val ownPosts = listOf(
            Post(
                id = "own-1",
                authorName = "you_demo",
                authorAvatarUrl = "",
                imageUrl = "",
                likesCount = 42,
                caption = "First studio frame"
            ),
            Post(
                id = "own-2",
                authorName = "you_demo",
                authorAvatarUrl = "",
                imageUrl = "",
                likesCount = 87,
                caption = "Evening cityscape"
            ),
            Post(
                id = "other-1",
                authorName = "someone_else",
                authorAvatarUrl = "",
                imageUrl = "",
                likesCount = 12,
                caption = "Not my post"
            )
        )
        val profile = sampleProfile.copy(followersCount = 1420)

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                ProfileScreen(
                    userProfile = profile,
                    allPosts = ownPosts,
                    savedPosts = emptyList(),
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onOpenComments = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("profile_header_handle").assertIsDisplayed()
        composeTestRule.onNodeWithText("@you_demo").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_header_avatar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_header_display_name").assertIsDisplayed()
        composeTestRule.onNodeWithText("Demo User").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_header_bio").assertIsDisplayed()
        composeTestRule.onNodeWithText("Photographer").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_header_followers_count").assertIsDisplayed()
        composeTestRule.onNodeWithText("1,420").assertIsDisplayed()

        // Grid displays user's own posted photos and excludes other authors
        composeTestRule.onNodeWithTag("profile_post_grid_item_own-1")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_post_grid_item_own-2")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_post_grid_item_other-1").assertDoesNotExist()

        // Tapping a grid photo opens its PostCard detail dialog
        composeTestRule.onNodeWithTag("profile_post_grid_item_own-1").performClick()
        composeTestRule.onNodeWithTag("profile_post_detail_dialog").assertIsDisplayed()
    }

    @Test
    fun profileSection_displaysEmptyGridStateWhenUserHasNoPosts() {
        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                ProfileScreen(
                    userProfile = sampleProfile,
                    allPosts = emptyList(),
                    savedPosts = emptyList(),
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onOpenComments = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("profile_posts_empty_state")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("No posts yet").assertIsDisplayed()
    }

    @Test
    fun storiesBar_displaysCircularAvatarsAtTopOfFeedAndHidesExpiredStories() {
        val now = System.currentTimeMillis()
        val stories = listOf(
            Story(
                id = "story-alex",
                username = "alex",
                avatarUrl = "",
                storyImageUrl = "",
                storyCaption = "Golden hour trail",
                expiresAt = now + 20 * 60 * 60 * 1000L
            ),
            Story(
                id = "story-sarah",
                username = "sarah",
                avatarUrl = "",
                storyImageUrl = "",
                storyCaption = "Morning matcha",
                expiresAt = now + 18 * 60 * 60 * 1000L
            ),
            Story(
                id = "story-expired",
                username = "expired_user",
                avatarUrl = "",
                storyImageUrl = "",
                storyCaption = "Expired yesterday",
                createdAt = now - 30 * 60 * 60 * 1000L,
                expiresAt = now - 6 * 60 * 60 * 1000L
            )
        )
        var clickedStoryId: String? = null

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                HomeScreen(
                    posts = samplePosts,
                    stories = stories,
                    suggestedUsers = emptyList(),
                    currentUserProfile = sampleProfile,
                    onStoryClick = { clickedStoryId = it.id },
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onOpenComments = {},
                    onToggleFollowSuggested = {},
                    onViewProfile = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("stories_tray").assertIsDisplayed()
        composeTestRule.onNodeWithTag("story_avatar_alex").assertIsDisplayed()
        composeTestRule.onNodeWithTag("story_avatar_sarah").assertIsDisplayed()
        composeTestRule.onNodeWithTag("story_avatar_expired_user").assertDoesNotExist()

        composeTestRule.onNodeWithTag("story_avatar_sarah").performClick()
        assertEquals("story-sarah", clickedStoryId)
    }

    @Test
    fun storiesBar_tapCircularAvatarOpensFullScreenEphemeralViewerAndNavigatesStories() {
        val now = System.currentTimeMillis()
        val activeStories = listOf(
            Story(
                id = "story-1",
                username = "alex",
                avatarUrl = "",
                storyImageUrl = "",
                storyCaption = "Sunrise ridge",
                durationSeconds = 5,
                expiresAt = now + 24 * 60 * 60 * 1000L
            ),
            Story(
                id = "story-2",
                username = "sarah",
                avatarUrl = "",
                storyImageUrl = "",
                storyCaption = "Coffee break",
                durationSeconds = 5,
                expiresAt = now + 24 * 60 * 60 * 1000L
            )
        )
        val seenIds = mutableListOf<String>()

        composeTestRule.mainClock.autoAdvance = false
        try {
            composeTestRule.setContent {
                var selectedStory by remember { mutableStateOf<Story?>(null) }
                MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                    HomeScreen(
                        posts = emptyList(),
                        stories = activeStories,
                        suggestedUsers = emptyList(),
                        currentUserProfile = sampleProfile,
                        onStoryClick = { selectedStory = it },
                        onToggleLike = {},
                        onDoubleTapLike = {},
                        onToggleSave = {},
                        onAddComment = { _, _ -> },
                        onOpenComments = {},
                        onToggleFollowSuggested = {},
                        onViewProfile = {}
                    )

                    selectedStory?.let { story ->
                        val initialIdx = activeStories.indexOfFirst { it.id == story.id }.coerceAtLeast(0)
                        StoryViewerDialog(
                            stories = activeStories,
                            initialIndex = initialIdx,
                            onClose = { selectedStory = null },
                            onStorySeen = { seenIds.add(it) }
                        )
                    }
                }
            }

            composeTestRule.mainClock.advanceTimeByFrame()
            composeTestRule.onNodeWithTag("story_avatar_alex").performClick()
            composeTestRule.mainClock.advanceTimeByFrame()

            composeTestRule.onNodeWithTag("full_screen_story_viewer").assertIsDisplayed()
            composeTestRule.onNodeWithTag("story_image_story-1").assertIsDisplayed()
            composeTestRule.onNodeWithTag("story_viewer_username")
                .assertIsDisplayed()
                .assertTextEquals("alex")
            composeTestRule.onNodeWithTag("story_viewer_caption").assertIsDisplayed()
            composeTestRule.onNodeWithTag("story_viewer_24h_pill").assertIsDisplayed()
            composeTestRule.onNodeWithTag("story_progress_segments").assertIsDisplayed()

            // Tap right tap zone to move to next story
            composeTestRule.onNodeWithTag("story_next_tap_zone").performClick()
            composeTestRule.mainClock.advanceTimeByFrame()
            composeTestRule.onNodeWithTag("story_image_story-2").assertIsDisplayed()
            composeTestRule.onNodeWithTag("story_viewer_username")
                .assertIsDisplayed()
                .assertTextEquals("sarah")

            // Tap left tap zone to return to previous story
            composeTestRule.onNodeWithTag("story_prev_tap_zone").performClick()
            composeTestRule.mainClock.advanceTimeByFrame()
            composeTestRule.onNodeWithTag("story_image_story-1").assertIsDisplayed()

            // Close the full-screen viewer
            composeTestRule.onNodeWithTag("close_story_button").performClick()
            composeTestRule.mainClock.advanceTimeByFrame()
            composeTestRule.onNodeWithTag("full_screen_story_viewer").assertDoesNotExist()
            assertTrue(seenIds.contains("story-1"))
            assertTrue(seenIds.contains("story-2"))
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun homeScreen_pullToRefreshSwipeAndFooterButtonTriggerOnRefresh() {
        var refreshCount = 0

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                HomeScreen(
                    posts = samplePosts,
                    stories = emptyList(),
                    suggestedUsers = emptyList(),
                    currentUserProfile = sampleProfile,
                    onStoryClick = {},
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onOpenComments = {},
                    onToggleFollowSuggested = {},
                    onViewProfile = {},
                    isRefreshing = false,
                    onRefresh = { refreshCount++ }
                )
            }
        }

        composeTestRule.onNodeWithTag("feed_swipe_refresh").assertIsDisplayed()
        composeTestRule.onNodeWithTag("feed_lazy_column").performTouchInput {
            swipeDown(startY = top + 40f, endY = bottom - 40f, durationMillis = 300L)
        }
        composeTestRule.waitForIdle()
        assertTrue("Expected swipe-down gesture to invoke onRefresh", refreshCount >= 1)

        val countAfterSwipe = refreshCount
        composeTestRule.onNodeWithTag("feed_lazy_column")
            .performScrollToKey("feed_end_footer")
        composeTestRule.onNodeWithTag("feed_footer_refresh_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertEquals(countAfterSwipe + 1, refreshCount)
    }

    @Test
    fun homeScreen_displaysFeedSyncStatusBannerForSyncedAndErrorStatesWithRetryAndDismiss() {
        var refreshClicks = 0
        var dismissClicks = 0
        var currentSyncState by mutableStateOf<FeedSyncState>(
            FeedSyncState.Synced(syncedPostsCount = 2, timestampLabel = "Just now")
        )

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                HomeScreen(
                    posts = samplePosts,
                    stories = emptyList(),
                    suggestedUsers = emptyList(),
                    currentUserProfile = sampleProfile,
                    onStoryClick = {},
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onOpenComments = {},
                    onToggleFollowSuggested = {},
                    onViewProfile = {},
                    onRefresh = { refreshClicks++ },
                    feedSyncState = currentSyncState,
                    onDismissFeedSyncStatus = {
                        dismissClicks++
                        currentSyncState = FeedSyncState.Idle
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("feed_sync_status_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Synced 2 latest post(s) • Just now").assertIsDisplayed()
        composeTestRule.onNodeWithTag("feed_sync_dismiss_button").performClick()
        assertEquals(1, dismissClicks)
        composeTestRule.onNodeWithTag("feed_sync_status_banner").assertDoesNotExist()

        currentSyncState = FeedSyncState.Error("Unable to sync latest feed posts")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("feed_sync_status_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Unable to sync latest feed posts").assertIsDisplayed()
        composeTestRule.onNodeWithTag("feed_sync_retry_button").performClick()
        assertEquals(1, refreshClicks)
    }

    @Test
    fun repositoryAndViewModel_refreshFeedSyncsRemotePostsPreservingSavedAndComments() {
        val repository = InstagramRepository(database = null)
        val localPost = repository.addPost(
            imageUrl = "file:///tmp/local_post.jpg",
            caption = "Original local caption"
        )
        repository.toggleSave(localPost.id)
        repository.addComment(localPost.id, "Keeping this comment!")

        val updatedRemoteMatch = localPost.copy(
            caption = "Updated remote caption",
            likesCount = 99,
            isSaved = false,
            comments = emptyList()
        )
        val brandNewRemotePost = Post(
            id = "remote-post-999",
            authorName = "sarah",
            authorAvatarUrl = "",
            imageUrl = "",
            likesCount = 15,
            caption = "Freshly fetched cloud post",
            timeAgo = "Just now"
        )

        val changedCount = repository.syncRemoteFeedPosts(listOf(brandNewRemotePost, updatedRemoteMatch))
        assertEquals(2, changedCount)

        val postsAfterSync = repository.posts.value
        assertEquals("remote-post-999", postsAfterSync.first().id)

        val mergedLocal = postsAfterSync.firstOrNull { it.id == localPost.id }
        assertNotNull(mergedLocal)
        assertEquals("Updated remote caption", mergedLocal?.caption)
        assertEquals(99, mergedLocal?.likesCount)
        assertTrue(mergedLocal?.isSaved == true)
        assertTrue(mergedLocal?.comments?.any { it.text == "Keeping this comment!" } == true)

        repository.refreshFeed()
        assertEquals("1m ago", repository.posts.value.first { it.id == "remote-post-999" }.timeAgo)

        val viewModel = InstagramViewModel(repository = repository)
        viewModel.refreshFeed()
        ShadowLooper.idleMainLooper(600L, TimeUnit.MILLISECONDS)
        assertFalse(viewModel.isRefreshingFeed.value)
        assertTrue(viewModel.feedSyncState.value is FeedSyncState.Synced)

        viewModel.dismissFeedSyncStatus()
        assertEquals(FeedSyncState.Idle, viewModel.feedSyncState.value)
    }
}
