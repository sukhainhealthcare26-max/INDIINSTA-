package com.example

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.firestore.FirestorePostLikeCounter
import com.example.data.firestore.FirestorePostLikeState
import com.example.data.model.UserProfile
import com.example.data.repository.InstagramRepository
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.InstagramViewModel
import com.example.ui.viewmodel.LikesSyncState
import com.google.firebase.firestore.FieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp")
class PostLikesFirestoreRobolectricTest {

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

    @Test
    fun firestoreLikeModels_produceRuleCompliantMapsWithoutDocumentId() {
        val state = FirestorePostLikeState(
            id = "post-1",
            postId = "post-1",
            userId = "uid_alice",
            liked = true
        )
        val stateMap = state.toWriteMap()
        assertFalse(stateMap.containsKey("id"))
        assertEquals(setOf("postId", "userId", "liked", "updatedAt"), stateMap.keys)
        assertEquals("post-1", stateMap["postId"])
        assertEquals("uid_alice", stateMap["userId"])
        assertEquals(true, stateMap["liked"])
        assertTrue(stateMap["updatedAt"] is FieldValue)

        val counter = FirestorePostLikeCounter(
            id = "post-1",
            postId = "post-1",
            likesCount = -5L
        )
        val counterMap = counter.toCreateMap()
        assertFalse(counterMap.containsKey("id"))
        assertEquals(setOf("postId", "likesCount", "updatedAt"), counterMap.keys)
        assertEquals("post-1", counterMap["postId"])
        assertEquals(0L, counterMap["likesCount"])
        assertTrue(counterMap["updatedAt"] is FieldValue)
    }

    @Test
    fun repositoryReconcileRemoteLikes_synchronizesBooleansAndSharedCounters() {
        val repository = InstagramRepository(database = null)
        val initialPost1 = repository.posts.value.first { it.id == "post-1" }
        assertFalse(initialPost1.isLiked)
        assertEquals(128, initialPost1.likesCount)

        // Simulate real-time Firestore snapshot updates from both user likedPosts and /posts/{postId}
        repository.reconcileRemoteLikes(
            likedMap = mapOf("post-1" to true, "post-self-2" to false),
            counterMap = mapOf("post-1" to 135, "post-self-2" to 341)
        )

        val updatedPost1 = repository.posts.value.first { it.id == "post-1" }
        assertTrue(updatedPost1.isLiked)
        assertEquals(135, updatedPost1.likesCount)

        val updatedSelf2 = repository.posts.value.first { it.id == "post-self-2" }
        assertFalse(updatedSelf2.isLiked)
        assertEquals(341, updatedSelf2.likesCount)

        // Toggle back locally and verify counter decrements cleanly
        repository.toggleLike("post-1")
        val afterToggle = repository.posts.value.first { it.id == "post-1" }
        assertFalse(afterToggle.isLiked)
        assertEquals(134, afterToggle.likesCount)
    }

    @Test
    fun viewModelToggleAndDoubleTapLike_updateStateOptimisticallyAndRemainIdempotentOnDoubleTap() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository = repository)
        val targetId = "post-2"
        val baseline = viewModel.posts.value.first { it.id == targetId }
        assertFalse(baseline.isLiked)

        // Double tap likes once
        viewModel.doubleTapLike(targetId)
        val afterFirstDoubleTap = viewModel.posts.value.first { it.id == targetId }
        assertTrue(afterFirstDoubleTap.isLiked)
        assertEquals(baseline.likesCount + 1, afterFirstDoubleTap.likesCount)

        // Second double tap does not unlike or over-increment
        viewModel.doubleTapLike(targetId)
        val afterSecondDoubleTap = viewModel.posts.value.first { it.id == targetId }
        assertTrue(afterSecondDoubleTap.isLiked)
        assertEquals(baseline.likesCount + 1, afterSecondDoubleTap.likesCount)

        // Like button toggle unlikes and decrements back to baseline
        viewModel.toggleLike(targetId)
        val afterUnlike = viewModel.posts.value.first { it.id == targetId }
        assertFalse(afterUnlike.isLiked)
        assertEquals(baseline.likesCount, afterUnlike.likesCount)
    }

    @Test
    fun homeFeedLikeButton_togglesCounterInUiAndUpdatesWithRealtimeFirestoreSync() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository = repository)

        composeTestRule.setContent {
            val posts by viewModel.posts.collectAsState()
            val stories by viewModel.stories.collectAsState()
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                HomeScreen(
                    posts = posts,
                    stories = stories,
                    suggestedUsers = emptyList(),
                    currentUserProfile = sampleProfile,
                    onStoryClick = {},
                    onToggleLike = { viewModel.toggleLike(it) },
                    onDoubleTapLike = { viewModel.doubleTapLike(it) },
                    onToggleSave = {},
                    onAddComment = { _, _ -> },
                    onOpenComments = {},
                    onToggleFollowSuggested = {},
                    onViewProfile = {},
                    likesSyncState = LikesSyncState.Synced
                )
            }
        }

        composeTestRule.onNodeWithTag("live_likes_sync_pill").assertIsDisplayed()
        composeTestRule.onNodeWithText("Real-time likes synced with Firestore").assertIsDisplayed()

        composeTestRule.onNodeWithTag("likes_count_post-1")
            .performScrollTo()
            .assertTextEquals("128 likes")
        composeTestRule.onNodeWithContentDescription("Like post").assertIsDisplayed()

        // Tap Like button
        composeTestRule.onNodeWithTag("like_button_post-1")
            .performScrollTo()
            .performClick()

        composeTestRule.onNodeWithTag("likes_count_post-1")
            .performScrollTo()
            .assertTextEquals("129 likes")
        composeTestRule.onNodeWithContentDescription("Unlike post").assertIsDisplayed()

        // Simulate incoming remote Firestore snapshot incrementing counter from another device
        repository.reconcileRemoteLikes(
            likedMap = mapOf("post-1" to true),
            counterMap = mapOf("post-1" to 142)
        )
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("likes_count_post-1")
            .performScrollTo()
            .assertTextEquals("142 likes")

        // Tap Like again to unlike
        composeTestRule.onNodeWithTag("like_button_post-1")
            .performScrollTo()
            .performClick()

        composeTestRule.onNodeWithTag("likes_count_post-1")
            .performScrollTo()
            .assertTextEquals("141 likes")
    }

    @Test
    fun homeFeedLikesErrorBanner_displaysMessageAndTriggersRetryCallback() {
        val repository = InstagramRepository(database = null)
        var retryTapped = false

        composeTestRule.setContent {
            val posts by repository.posts.collectAsState()
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                HomeScreen(
                    posts = posts,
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
                    likesSyncState = LikesSyncState.Error("Offline: waiting to sync likes"),
                    onRetryLikesSync = { retryTapped = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("likes_sync_error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Offline: waiting to sync likes").assertIsDisplayed()
        val retryNode = composeTestRule.onNodeWithTag("likes_sync_retry_button")
        assertNotNull(retryNode)
        retryNode.performClick()
        assertTrue(retryTapped)
    }
}
