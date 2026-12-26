package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.data.firestore.FirestoreHashtagPost
import com.example.data.firestore.FirestoreHashtagService
import com.example.data.firestore.FirestoreUser
import com.example.data.firestore.FirestoreUserService
import com.example.data.model.Post
import com.example.data.repository.InstagramRepository
import com.example.filters.PhotoFilter
import com.example.ui.components.InstagramTopBar
import com.example.ui.components.PostCard
import com.example.ui.screens.FeedCameraStudio
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.HashtagSearchState
import com.example.ui.viewmodel.InstagramViewModel
import com.example.ui.viewmodel.NavigationTab
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SearchCameraXDirectMessagesRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun profileSearch_matchesByHandleAndByFullOrLastName() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository = repository)

        // Switching to Search tab triggers Firestore/seed user population
        viewModel.selectTab(NavigationTab.SEARCH)
        assertEquals(NavigationTab.SEARCH, viewModel.currentTab.value)
        assertTrue(viewModel.searchedUsers.value.isNotEmpty())

        // Search by @handle
        viewModel.onSearchQueryChanged("@alex_adventures")
        assertTrue(viewModel.searchedUsers.value.any { it.username == "alex_adventures" })

        // Search by surname (displayName)
        viewModel.onSearchQueryChanged("Rostova")
        assertTrue(viewModel.searchedUsers.value.any { it.displayName == "Elena Rostova" })

        // Search by first name case-insensitively
        viewModel.onSearchQueryChanged("tanaka")
        assertTrue(viewModel.searchedUsers.value.any { it.displayName == "Kai Tanaka" })
    }

    @Test
    fun searchScreen_displaysProfileDirectoryWithFollowAndMessageButtons() {
        var messagedUser: FirestoreUser? = null
        var followedUser: FirestoreUser? = null
        var openedDmInbox = false
        val users = listOf(
            FirestoreUserService.SEED_USERS[1] // elena.design / Elena Rostova
        )

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                SearchScreen(
                    searchQuery = "Rostova",
                    onSearchQueryChanged = {},
                    filteredPosts = emptyList(),
                    allPosts = emptyList(),
                    currentUserAvatar = "",
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onOpenComments = {},
                    firestoreUsers = users,
                    onToggleFollowUser = { followedUser = it },
                    onMessageUser = { messagedUser = it },
                    unreadMessagesCount = 2,
                    onOpenMessages = { openedDmInbox = true }
                )
            }
        }

        // Open Accounts tab to inspect full Firestore Profile search results
        composeTestRule.onNodeWithTag("filter_tag_accounts").performClick()
        composeTestRule.onNodeWithTag("search_user_results_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("search_user_item_elena.design").assertIsDisplayed()
        composeTestRule.onNodeWithText("Elena Rostova").assertIsDisplayed()

        // Tap Follow button
        composeTestRule.onNodeWithTag("search_follow_user_elena.design").performClick()
        assertEquals("elena.design", followedUser?.username)

        // Tap Message button directly from searched profile
        composeTestRule.onNodeWithTag("search_message_user_elena.design").performClick()
        assertEquals("elena.design", messagedUser?.username)

        // Tap Search header DM button
        composeTestRule.onNodeWithTag("search_messages_button").performClick()
        assertTrue(openedDmInbox)
    }

    @Test
    fun feedCameraStudio_capturesPhotoWithCaptionAndLocationAndPublishesToFeed() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository = repository)
        val initialCount = viewModel.posts.value.size

        viewModel.openFeedCamera()
        assertTrue(viewModel.isFeedCameraOpen.value)

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                FeedCameraStudio(
                    onDismiss = { viewModel.closeFeedCamera() },
                    onPublishPost = { imageUrl, caption, location, filter, intensity, mediaType, videoUrl ->
                        viewModel.addPost(
                            imageUrl = imageUrl,
                            caption = caption,
                            location = location,
                            filter = filter,
                            filterIntensity = intensity,
                            mediaType = mediaType,
                            videoUrl = videoUrl
                        )
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("feed_camera_studio").assertIsDisplayed()
        composeTestRule.onNodeWithTag("feed_camera_mode_photo").assertIsDisplayed()

        // Capture photo -> transitions to review + caption composer
        composeTestRule.onNodeWithTag("feed_camera_shutter_button").performClick()
        composeTestRule.onNodeWithTag("feed_camera_review_screen").assertIsDisplayed()

        composeTestRule.onNodeWithTag("feed_camera_caption_input")
            .performTextInput("CameraX sunset shot!")
        composeTestRule.onNodeWithTag("feed_camera_location_input")
            .performTextInput("Big Sur")
        composeTestRule.onNodeWithTag("feed_camera_post_button").performClick()

        assertFalse(viewModel.isFeedCameraOpen.value)
        assertEquals(NavigationTab.HOME, viewModel.currentTab.value)
        assertEquals(initialCount + 1, viewModel.posts.value.size)

        val newest = viewModel.posts.value.first()
        assertEquals("CameraX sunset shot!", newest.caption)
        assertEquals("Big Sur", newest.location)
        assertEquals("photo", newest.mediaType)
        assertFalse(newest.isVideoPost())
    }

    @Test
    fun feedCameraStudio_videoModeCapturesAndPublishesVideoFeedPost() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository = repository)

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                FeedCameraStudio(
                    onDismiss = {},
                    onPublishPost = { imageUrl, caption, location, filter, intensity, mediaType, videoUrl ->
                        viewModel.addPost(
                            imageUrl = imageUrl,
                            caption = caption,
                            location = location,
                            filter = filter,
                            filterIntensity = intensity,
                            mediaType = mediaType,
                            videoUrl = videoUrl
                        )
                    }
                )
            }
        }

        // Switch to Video mode, start simulated recording, then stop to review
        composeTestRule.onNodeWithTag("feed_camera_mode_video").performClick()
        composeTestRule.onNodeWithTag("feed_camera_shutter_button").performClick()
        composeTestRule.mainClock.advanceTimeBy(1200L)
        composeTestRule.onNodeWithTag("feed_camera_shutter_button").performClick()

        composeTestRule.onNodeWithTag("feed_camera_review_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("feed_camera_video_badge").assertIsDisplayed()

        composeTestRule.onNodeWithTag("feed_camera_caption_input")
            .performTextInput("Live CameraX motion clip")
        composeTestRule.onNodeWithTag("feed_camera_post_button").performClick()

        val newest = viewModel.posts.value.first()
        assertEquals("video", newest.mediaType)
        assertTrue(newest.isVideoPost())
        assertTrue(newest.effectiveVideoUrl().isNotBlank())
        assertEquals("Live CameraX motion clip", newest.caption)
    }

    @Test
    fun postCard_rendersVideoBadgeAndMuteControlForVideoFeedPosts() {
        val videoPost = Post(
            id = "post_vid_99",
            authorName = "alex_adventures",
            authorAvatarUrl = "https://example.com/a.jpg",
            imageUrl = "https://example.com/thumb.jpg",
            likesCount = 12,
            caption = "Ocean waves in motion",
            mediaType = "video",
            videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4"
        )

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                PostCard(
                    post = videoPost,
                    currentUserAvatar = "",
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onOpenComments = {},
                    onMessageAuthor = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("post_video_post_vid_99").assertIsDisplayed()
        composeTestRule.onNodeWithTag("post_video_badge_post_vid_99").assertIsDisplayed()
        composeTestRule.onNodeWithTag("post_video_mute_post_vid_99").assertIsDisplayed()
    }

    @Test
    fun directMessaging_isEnabledAndReachableFromTopBarProfileAndSearch() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository = repository)
        val target = FirestoreUserService.SEED_USERS.first()

        // Start a conversation directly from a searched Firestore profile
        viewModel.startConversationWithFirestoreUser(target)
        assertTrue(viewModel.isMessagesOpen.value)
        assertNotNull(viewModel.activeConversation.value)
        assertEquals(target.username, viewModel.activeConversation.value?.participantUsername)

        // Send a DM locally right away even offline
        val convId = viewModel.activeConversation.value!!.id
        viewModel.sendDirectMessage(convId, "Hello Alex, testing instant DMs!")
        val updatedConv = viewModel.conversations.first().first { it.id == convId }
        assertTrue(updatedConv.messages.any { it.text == "Hello Alex, testing instant DMs!" })

        viewModel.closeChat()
        viewModel.closeMessages()

        // Verify TopBar DM button is present and clickable
        var topBarClicked = false
        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                InstagramTopBar(
                    onActivityClick = {},
                    onMessagesClick = { topBarClicked = true },
                    unreadMessagesCount = 3
                )
            }
        }
        composeTestRule.onNodeWithTag("topbar_messages_btn").performClick()
        assertTrue(topBarClicked)
    }

    @Test
    fun profileScreen_displaysMessagesButtonAndVideoPostBadge() {
        val repository = InstagramRepository(database = null)
        val videoPost = Post(
            id = "my_vid_1",
            authorName = repository.userProfile.value.username,
            authorAvatarUrl = "",
            imageUrl = "https://example.com/poster.jpg",
            likesCount = 5,
            caption = "My CameraX clip",
            filterId = PhotoFilter.ORIGINAL.id,
            mediaType = "video",
            videoUrl = "file:///tmp/sample.mp4"
        )
        var messagesOpened = false

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                ProfileScreen(
                    userProfile = repository.userProfile.value,
                    allPosts = listOf(videoPost),
                    savedPosts = emptyList(),
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onOpenComments = {},
                    unreadMessagesCount = 2,
                    onOpenMessages = { messagesOpened = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("profile_messages_button").assertIsDisplayed().performClick()
        assertTrue(messagesOpened)
        composeTestRule.onNodeWithTag("profile_screen")
            .performScrollToNode(hasTestTag("profile_post_grid_item_my_vid_1"))
        composeTestRule.onNodeWithTag("profile_post_video_badge_my_vid_1", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun hashtagModel_extractsNormalizesAndCreatesFirestorePayloadWithoutId() {
        val extracted = Post.extractHashtags(
            text = "Sunset #Travel #PHOTOGRAPHY #travel #nature_2025!",
            extraTags = listOf("#Alps")
        )
        assertEquals(listOf("alps", "travel", "photography", "nature_2025"), extracted)
        assertEquals("travel", FirestoreHashtagService.normalizeHashtagQuery("  #Travel vibes "))

        val firestoreDoc = FirestoreHashtagPost(
            id = "post_abc123",
            userId = "user_xyz",
            authorName = "alex_adventures",
            authorAvatarUrl = "https://example.com/avatar.jpg",
            imageUrl = "https://example.com/photo.jpg",
            mediaType = "photo",
            videoUrl = "   ",
            caption = "Golden ridge #Travel #alps",
            location = null,
            hashtags = listOf("#Travel", "alps", "ALPS"),
            likesCount = 4L
        )
        val payload = firestoreDoc.toCreateMap()
        assertFalse(payload.containsKey("id"))
        assertFalse(payload.containsKey("videoUrl"))
        assertFalse(payload.containsKey("location"))
        assertEquals(listOf("travel", "alps"), payload["hashtags"])
        assertEquals("user_xyz", payload["userId"])
        assertEquals(4L, payload["likesCount"])
    }

    @Test
    fun hashtagSearch_viewModelQueriesPostsExtractsOnPublishAndClears() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository = repository)

        assertTrue(viewModel.trendingHashtags.value.any { it.first == "fashion" || it.first == "food" })

        viewModel.onSearchQueryChanged("#fashion")
        assertEquals("fashion", viewModel.activeHashtag.value)
        val fashionState = viewModel.hashtagSearchState.value as? HashtagSearchState.Results
        assertNotNull(fashionState)
        assertTrue(fashionState!!.posts.any { it.id == "post-5" })

        viewModel.addPost(
            imageUrl = "https://example.com/alpine.jpg",
            caption = "Dawn ridge walk #alps #sunrise",
            location = "Dolomites"
        )
        val newest = viewModel.posts.value.first()
        assertEquals(listOf("alps", "sunrise"), newest.hashtags)

        viewModel.selectHashtag("alps")
        assertEquals("#alps", viewModel.searchQuery.value)
        assertEquals("alps", viewModel.activeHashtag.value)
        val alpsState = viewModel.hashtagSearchState.value as? HashtagSearchState.Results
        assertNotNull(alpsState)
        assertTrue(alpsState!!.posts.any { it.id == newest.id })

        viewModel.clearHashtagSearch()
        assertNull(viewModel.activeHashtag.value)
        assertTrue(viewModel.hashtagSearchState.value is HashtagSearchState.Idle)
    }

    @Test
    fun searchScreen_hashtagResultsRenderInGridAndOpenDetailDialog() {
        val travelPost1 = Post(
            id = "hash_post_1",
            authorName = "alex_adventures",
            authorAvatarUrl = "https://example.com/a1.jpg",
            imageUrl = "https://example.com/p1.jpg",
            likesCount = 21,
            caption = "Alpine lake sunrise #travel #nature",
            hashtags = listOf("travel", "nature")
        )
        val travelPost2 = Post(
            id = "hash_post_2",
            authorName = "elena.design",
            authorAvatarUrl = "https://example.com/a2.jpg",
            imageUrl = "https://example.com/p2.jpg",
            likesCount = 44,
            caption = "Coastal cliffs #travel #santorini",
            hashtags = listOf("travel", "santorini")
        )
        var selectedChip: String? = null
        var cleared = false

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                SearchScreen(
                    searchQuery = "#travel",
                    onSearchQueryChanged = {},
                    filteredPosts = listOf(travelPost1, travelPost2),
                    allPosts = listOf(travelPost1, travelPost2),
                    currentUserAvatar = "",
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onOpenComments = {},
                    hashtagSearchState = HashtagSearchState.Results(
                        hashtag = "travel",
                        posts = listOf(travelPost1, travelPost2),
                        sourceLabel = "Firestore"
                    ),
                    activeHashtag = "travel",
                    trendingHashtags = listOf("travel" to 3, "fashion" to 2),
                    onSelectHashtag = { selectedChip = it },
                    onClearHashtag = { cleared = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("search_trending_hashtags_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hashtag_chip_fashion").assertIsDisplayed().performClick()
        assertEquals("fashion", selectedChip)

        composeTestRule.onNodeWithTag("hashtag_results_header").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hashtag_results_grid").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hashtag_grid_post_hash_post_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hashtag_grid_post_hash_post_2").assertIsDisplayed()

        composeTestRule.onNodeWithTag("hashtag_grid_post_hash_post_1").performClick()
        composeTestRule.onNodeWithTag("search_post_detail_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Alpine lake sunrise #travel #nature", substring = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("hashtag_clear_button").performClick()
        assertTrue(cleared)
    }

    @Test
    fun searchScreen_hashtagEmptyAndErrorStatesWorkWithRetry() {
        var retryTapped = false

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                SearchScreen(
                    searchQuery = "#unknown_tag",
                    onSearchQueryChanged = {},
                    filteredPosts = emptyList(),
                    allPosts = emptyList(),
                    currentUserAvatar = "",
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onOpenComments = {},
                    hashtagSearchState = HashtagSearchState.Error(
                        hashtag = "unknown_tag",
                        message = "Firestore unavailable"
                    ),
                    activeHashtag = "unknown_tag",
                    onRetryHashtagSearch = { retryTapped = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("hashtag_search_error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hashtag_search_retry_button").performClick()
        assertTrue(retryTapped)
    }

    @Test
    fun searchScreen_hashtagEmptyStateDisplaysHelpfulMessage() {
        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                SearchScreen(
                    searchQuery = "#stargazing",
                    onSearchQueryChanged = {},
                    filteredPosts = emptyList(),
                    allPosts = emptyList(),
                    currentUserAvatar = "",
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onOpenComments = {},
                    hashtagSearchState = HashtagSearchState.Results(
                        hashtag = "stargazing",
                        posts = emptyList(),
                        sourceLabel = "Firestore"
                    ),
                    activeHashtag = "stargazing"
                )
            }
        }

        composeTestRule.onNodeWithTag("hashtag_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithText("No posts found for #stargazing").assertIsDisplayed()
    }
}
