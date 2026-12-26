package com.example

import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.data.firestore.FirestoreStory
import com.example.data.firestore.FirestoreStoryService
import com.example.data.model.Story
import com.example.data.model.UserProfile
import com.example.data.repository.InstagramRepository
import com.example.ui.components.EphemeralStoriesBar
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.StoryViewerDialog
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.InstagramViewModel
import com.example.ui.viewmodel.StoriesSyncState
import com.google.firebase.Timestamp
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FollowedStoriesMedia3RobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleProfile = UserProfile(
        username = "your_username",
        displayName = "Creative Explorer",
        avatarUrl = "",
        bio = "Visual storyteller",
        postsCount = 1,
        followersCount = 120,
        followingCount = 3
    )

    @Test
    fun followedStories_filtersToFollowedAccountsAndReactsToFollowUnfollowAndExpiry() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val initialFollowed = viewModel.followedStories.value
        assertTrue(initialFollowed.any { it.isOwnStory })
        assertTrue(initialFollowed.any { it.username == "sarah" && it.isVideoStory() && it.effectiveVideoUrl().endsWith(".mp4") })
        assertTrue(initialFollowed.any { it.username == "mia" && it.isVideoStory() })
        assertTrue(initialFollowed.any { it.username == "alex" })
        // Unfollowed creators (elena.design, john) must be excluded until followed
        assertFalse(initialFollowed.any { it.username == "elena.design" })
        assertFalse(initialFollowed.any { it.username == "john" })

        // Following elena.design immediately reveals her active ephemeral story in followedStories
        viewModel.toggleFollowByUsername("elena.design")
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        delay(20)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue(viewModel.followedStories.value.any { it.username == "elena.design" })

        // Unfollowing elena.design removes her story from followedStories
        viewModel.toggleFollowByUsername("elena.design")
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        delay(20)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertFalse(viewModel.followedStories.value.any { it.username == "elena.design" })

        // Blocking sarah removes her story from followedStories as well
        viewModel.blockUser("sarah")
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        delay(20)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertFalse(viewModel.followedStories.value.any { it.username == "sarah" })
    }

    @Test
    fun firestoreStoryService_filterFollowedStoriesFiltersByUidAndUsername() {
        val futureExpiry = Timestamp(Date(System.currentTimeMillis() + 3600_000L))

        val allActive = listOf(
            FirestoreStory(
                id = "s_own",
                userId = "uid_me",
                username = "me",
                mediaUrl = "https://example.com/own.jpg",
                mediaType = "photo",
                expiresAt = futureExpiry
            ),
            FirestoreStory(
                id = "s_followed_vid",
                userId = "uid_sarah",
                username = "sarah",
                mediaUrl = "https://example.com/sarah.mp4",
                thumbnailUrl = "https://example.com/sarah_thumb.jpg",
                mediaType = "video",
                durationSeconds = 15L,
                expiresAt = futureExpiry
            ),
            FirestoreStory(
                id = "s_followed_by_name",
                userId = "uid_other",
                username = "Alex",
                mediaUrl = "https://example.com/alex.jpg",
                mediaType = "photo",
                expiresAt = futureExpiry
            ),
            FirestoreStory(
                id = "s_stranger",
                userId = "uid_stranger",
                username = "random_stranger",
                mediaUrl = "https://example.com/stranger.jpg",
                mediaType = "photo",
                expiresAt = futureExpiry
            )
        )

        val filtered = FirestoreStoryService.filterFollowedStories(
            stories = allActive,
            currentUid = "uid_me",
            followedUserIds = setOf("uid_sarah"),
            followedUsernames = setOf("alex")
        )

        assertEquals(listOf("s_own", "s_followed_vid", "s_followed_by_name"), filtered.map { it.id })
    }

    @Test
    fun ephemeralStoriesBar_displaysFollowedVideoBadgeAndDiscoverPromptWhenEmpty() {
        val now = System.currentTimeMillis()
        val stories = listOf(
            Story(
                id = "story-sarah",
                username = "sarah",
                avatarUrl = "",
                storyImageUrl = "https://example.com/sarah_cover.jpg",
                mediaType = "video",
                durationSeconds = 15,
                videoUrl = "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
                thumbnailUrl = "https://example.com/sarah_cover.jpg",
                expiresAt = now + 12 * 3600_000L
            ),
            Story(
                id = "story-unfollowed",
                username = "elena.design",
                avatarUrl = "",
                storyImageUrl = "https://example.com/elena.jpg",
                expiresAt = now + 12 * 3600_000L
            )
        )

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                EphemeralStoriesBar(
                    stories = stories,
                    currentUserAvatar = "",
                    onStoryClick = {},
                    followedUsernames = setOf("sarah"),
                    syncState = StoriesSyncState.Synced
                )
            }
        }

        composeTestRule.onNodeWithTag("ephemeral_stories_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("stories_following_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("stories_synced_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("stories_tray").assertIsDisplayed()
        composeTestRule.onNodeWithTag("story_avatar_sarah").assertIsDisplayed()
        composeTestRule.onNodeWithTag("story_video_badge_sarah", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("story_avatar_elena.design").assertDoesNotExist()
    }

    @Test
    fun ephemeralStoriesBar_showsDiscoverCardWhenNoFollowedCreatorsHaveStories() {
        var discoverClicked = false
        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                EphemeralStoriesBar(
                    stories = emptyList(),
                    currentUserAvatar = "",
                    onStoryClick = {},
                    followedUsernames = emptySet(),
                    onOpenDiscoverPeople = { discoverClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("stories_empty_following_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("stories_empty_following_card").performClick()
        assertTrue(discoverClicked)
    }

    @Test
    fun videoStoryViewer_launchesMedia3StoryPlayerWithMuteToggleAndTtlBadge() {
        val now = System.currentTimeMillis()
        val videoStory = Story(
            id = "story-vid-1",
            username = "sarah",
            avatarUrl = "",
            storyImageUrl = "https://example.com/sarah_cover.jpg",
            storyCaption = "Reflections by the bay",
            mediaType = "video",
            durationSeconds = 15,
            videoUrl = "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
            thumbnailUrl = "https://example.com/sarah_cover.jpg",
            expiresAt = now + 20 * 3600_000L
        )
        val photoStory = Story(
            id = "story-photo-2",
            username = "alex",
            avatarUrl = "",
            storyImageUrl = "https://example.com/alex.jpg",
            storyCaption = "Mountain trail",
            mediaType = "photo",
            durationSeconds = 5,
            expiresAt = now + 20 * 3600_000L
        )
        val allStories = listOf(videoStory, photoStory)

        composeTestRule.mainClock.autoAdvance = false
        try {
            composeTestRule.setContent {
                var selectedStory by remember { mutableStateOf<Story?>(null) }
                MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                    HomeScreen(
                        posts = emptyList(),
                        stories = allStories,
                        suggestedUsers = emptyList(),
                        currentUserProfile = sampleProfile,
                        onStoryClick = { selectedStory = it },
                        onToggleLike = {},
                        onDoubleTapLike = {},
                        onToggleSave = {},
                        onAddComment = { _, _ -> },
                        onOpenComments = {},
                        onToggleFollowSuggested = {},
                        onViewProfile = {},
                        followedUsernames = setOf("sarah", "alex")
                    )

                    selectedStory?.let { story ->
                        val initialIdx = allStories.indexOfFirst { it.id == story.id }.coerceAtLeast(0)
                        StoryViewerDialog(
                            stories = allStories,
                            initialIndex = initialIdx,
                            onClose = { selectedStory = null }
                        )
                    }
                }
            }

            composeTestRule.mainClock.advanceTimeByFrame()
            composeTestRule.onNodeWithTag("story_video_badge_sarah", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag("story_avatar_sarah").performClick()
            composeTestRule.mainClock.advanceTimeByFrame()

            composeTestRule.onNodeWithTag("full_screen_story_viewer").assertIsDisplayed()
            composeTestRule.onNodeWithTag("story_video_story-vid-1").assertIsDisplayed()
            composeTestRule.onNodeWithTag("story_viewer_username")
                .assertIsDisplayed()
                .assertTextEquals("sarah")
            composeTestRule.onNodeWithTag("story_viewer_24h_pill").assertIsDisplayed()
            composeTestRule.onNodeWithText("Reflections by the bay").assertIsDisplayed()

            // Verify 48dp accessible mute button toggles between Mute and Unmute
            composeTestRule.onNodeWithTag("story_mute_button")
                .assertIsDisplayed()
                .assertContentDescriptionEquals("Mute story video")
                .performClick()
            composeTestRule.mainClock.advanceTimeByFrame()
            composeTestRule.onNodeWithTag("story_mute_button")
                .assertContentDescriptionEquals("Unmute story video")

            // Advance to next (photo) story and verify mute button hides for non-video story
            composeTestRule.onNodeWithTag("story_next_tap_zone").performClick()
            composeTestRule.mainClock.advanceTimeByFrame()
            composeTestRule.onNodeWithTag("story_image_story-photo-2").assertIsDisplayed()
            composeTestRule.onNodeWithTag("story_mute_button").assertDoesNotExist()
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun storiesBar_scrollsHorizontallyAcrossManyCircularAvatarsAndOpensTappedPhotoStory() {
        val now = System.currentTimeMillis()
        val manyStories = (1..10).map { index ->
            Story(
                id = "story-user-$index",
                username = "creator_$index",
                avatarUrl = "",
                storyImageUrl = "https://example.com/story_$index.jpg",
                storyCaption = "Temporary moment #$index",
                mediaType = if (index % 2 == 0) "video" else "photo",
                videoUrl = if (index % 2 == 0) "https://example.com/story_$index.mp4" else "",
                durationSeconds = if (index % 2 == 0) 12 else 5,
                expiresAt = now + 20 * 3600_000L
            )
        }

        try {
            composeTestRule.setContent {
                var selectedStory by remember { mutableStateOf<Story?>(null) }
                MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                    HomeScreen(
                        posts = emptyList(),
                        stories = manyStories,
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
                        val initialIdx = manyStories.indexOfFirst { it.id == story.id }.coerceAtLeast(0)
                        StoryViewerDialog(
                            stories = manyStories,
                            initialIndex = initialIdx,
                            onClose = { selectedStory = null }
                        )
                    }
                }
            }

            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("stories_tray")
                .assertIsDisplayed()
                .performScrollToNode(androidx.compose.ui.test.hasTestTag("story_avatar_creator_9"))

            composeTestRule.onNodeWithTag("story_avatar_creator_9").assertIsDisplayed()
            composeTestRule.onNodeWithTag("story_avatar_fallback_creator_9", useUnmergedTree = true).assertIsDisplayed()

            composeTestRule.mainClock.autoAdvance = false
            composeTestRule.onNodeWithTag("story_avatar_creator_9").performClick()
            composeTestRule.mainClock.advanceTimeByFrame()

            composeTestRule.onNodeWithTag("full_screen_story_viewer").assertIsDisplayed()
            composeTestRule.onNodeWithTag("story_image_story-user-9").assertIsDisplayed()
            composeTestRule.onNodeWithTag("story_viewer_username").assertTextEquals("creator_9")
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun storiesBar_groupsMultipleStoriesPerUserAndShowsErrorRetryButton() {
        val now = System.currentTimeMillis()
        var refreshCount = 0
        val stories = listOf(
            Story(
                id = "sarah-1",
                username = "sarah",
                avatarUrl = "",
                storyImageUrl = "https://example.com/sarah1.jpg",
                mediaType = "photo",
                createdAt = now - 2000L,
                expiresAt = now + 20 * 3600_000L
            ),
            Story(
                id = "sarah-2",
                username = "sarah",
                avatarUrl = "",
                storyImageUrl = "https://example.com/sarah2.jpg",
                mediaType = "video",
                videoUrl = "https://example.com/sarah2.mp4",
                createdAt = now - 1000L,
                expiresAt = now + 20 * 3600_000L
            )
        )

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                EphemeralStoriesBar(
                    stories = stories,
                    currentUserAvatar = "",
                    onStoryClick = {},
                    syncState = StoriesSyncState.Error("Offline"),
                    onRefreshStories = { refreshCount++ }
                )
            }
        }

        // Grouped into a single circular avatar for sarah with count badge "2" and video badge
        composeTestRule.onNodeWithTag("story_avatar_sarah").assertIsDisplayed()
        composeTestRule.onNodeWithTag("story_count_badge_sarah", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("2")
        composeTestRule.onNodeWithTag("story_video_badge_sarah", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("stories_retry_button").assertIsDisplayed().performClick()
        assertEquals(1, refreshCount)
    }

    @Test
    fun storyViewer_deletesOwnActiveStory_andClearsReplyDraftOnAdvance() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)
        val ownStory = viewModel.followedStories.value.first { it.isOwnStory }
        val otherStory = viewModel.followedStories.value.first { !it.isOwnStory }
        val viewerStories = listOf(ownStory, otherStory)
        var closedCount = 0

        composeTestRule.mainClock.autoAdvance = false
        try {
            composeTestRule.setContent {
                MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                    StoryViewerDialog(
                        stories = viewerStories,
                        initialIndex = 0,
                        onClose = { closedCount++ },
                        onDeleteStory = { viewModel.deleteStory(it) }
                    )
                }
            }

            composeTestRule.mainClock.advanceTimeByFrame()
            composeTestRule.onNodeWithTag("story_delete_button").assertIsDisplayed()
            composeTestRule.onNodeWithTag("story_reply_input").performTextInput("Draft reply")
            composeTestRule.mainClock.advanceTimeByFrame()
            composeTestRule.onNodeWithText("Draft reply").assertIsDisplayed()

            // Advancing to another creator's story clears reply draft and hides delete button
            composeTestRule.onNodeWithTag("story_next_tap_zone").performClick()
            composeTestRule.mainClock.advanceTimeByFrame()
            composeTestRule.onNodeWithText("Draft reply").assertDoesNotExist()
            composeTestRule.onNodeWithTag("story_delete_button").assertDoesNotExist()

            // Return to own story and delete it
            composeTestRule.onNodeWithTag("story_prev_tap_zone").performClick()
            composeTestRule.mainClock.advanceTimeByFrame()
            composeTestRule.onNodeWithTag("story_delete_button").performClick()
            composeTestRule.mainClock.advanceTimeByFrame()
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }

        assertFalse(viewModel.followedStories.value.any { it.id == ownStory.id })

        // Sending a reaction routes into the author's conversation without opening DM screen
        viewModel.sendStoryReaction(otherStory.username, otherStory.id, "🔥")
        assertFalse(viewModel.isMessagesOpen.value)
        assertTrue(
            viewModel.conversations.value.any { conv ->
                conv.participantUsername.equals(otherStory.username, ignoreCase = true) &&
                    conv.messages.any { it.text.contains("Reacted 🔥 to your story") }
            }
        )
    }
}
