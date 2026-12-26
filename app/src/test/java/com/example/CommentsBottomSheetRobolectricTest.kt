package com.example

import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.firestore.FirestorePostComment
import com.example.data.model.Comment
import com.example.data.model.Post
import com.example.data.repository.InstagramRepository
import com.example.ui.screens.CommentsBottomSheet
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.CommentsSyncState
import com.example.ui.viewmodel.InstagramViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp")
class CommentsBottomSheetRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun samplePost(comments: List<Comment> = emptyList()) = Post(
        id = "post_alpine_1",
        authorName = "sarah",
        authorAvatarUrl = "",
        imageUrl = "https://example.com/alpine.jpg",
        likesCount = 42,
        caption = "Sunrise above the ridge",
        comments = comments,
        timeAgo = "2h ago"
    )

    @Test
    fun commentDataModel_andFirestoreModel_preservePostAssociationAndValidationMap() {
        val comment = Comment(
            id = "cmt_001",
            authorName = "alex",
            authorAvatarUrl = "https://example.com/alex.jpg",
            text = "What a crisp morning view!",
            timeAgo = "5m ago",
            likesCount = 3,
            isLiked = true,
            reactions = listOf("🔥"),
            userReaction = "🔥",
            userId = "uid_alex",
            syncedToCloud = true,
            postId = "post_alpine_1"
        )

        assertEquals("cmt_001", comment.id)
        assertEquals("post_alpine_1", comment.postId)
        assertEquals("What a crisp morning view!", comment.text)
        assertEquals(3, comment.likesCount)
        assertTrue(comment.isLiked)
        assertTrue(comment.createdAt > 0L)

        val fsComment = FirestorePostComment(
            id = "cmt_001",
            postId = "post_alpine_1",
            userId = "uid_alex",
            authorName = "alex",
            authorAvatarUrl = "https://example.com/alex.jpg",
            text = "What a crisp morning view!",
            likesCount = 3L,
            reactions = listOf("🔥")
        )
        val createMap = fsComment.toCreateMap()
        assertEquals("post_alpine_1", createMap["postId"])
        assertEquals("uid_alex", createMap["userId"])
        assertEquals("alex", createMap["authorName"])
        assertEquals("What a crisp morning view!", createMap["text"])
        assertFalse(createMap.containsKey("id"))
    }

    @Test
    fun commentsBottomSheet_emptyState_rendersAndRejectsBlankInput() {
        var addedCount = 0

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                CommentsBottomSheet(
                    post = samplePost(),
                    currentUserAvatar = "",
                    onDismiss = {},
                    onAddComment = { _, _ -> addedCount++ }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("comments_bottom_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithText("Comments (0)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("comments_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithText("No comments yet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("comment_submit_button").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("comment_input_field").performTextInput("   ")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("comment_submit_button").assertIsNotEnabled()
        assertEquals(0, addedCount)
    }

    @Test
    fun commentsBottomSheet_viewExistingAndAddNewComment_updatesListAndCount() {
        val initialComment = Comment(
            id = "cmt_existing",
            authorName = "alex",
            authorAvatarUrl = "",
            text = "Incredible lighting!",
            timeAgo = "15m ago",
            likesCount = 2,
            postId = "post_alpine_1",
            syncedToCloud = true
        )

        composeTestRule.setContent {
            var activePost by remember { mutableStateOf(samplePost(comments = listOf(initialComment))) }
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                CommentsBottomSheet(
                    post = activePost,
                    currentUserAvatar = "",
                    currentUsername = "creative_me",
                    syncState = CommentsSyncState.Synced,
                    onDismiss = {},
                    onAddComment = { postId, text ->
                        assertEquals("post_alpine_1", postId)
                        activePost = activePost.copy(
                            comments = activePost.comments + Comment(
                                id = "cmt_new_${activePost.comments.size}",
                                authorName = "creative_me",
                                authorAvatarUrl = "",
                                text = text,
                                postId = postId
                            )
                        )
                    }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Comments (1)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("comments_firestore_synced_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sunrise above the ridge").assertIsDisplayed()
        composeTestRule.onNodeWithText("Incredible lighting!").assertIsDisplayed()
        composeTestRule.onNodeWithText("2 likes").assertIsDisplayed()

        composeTestRule.onNodeWithTag("comment_input_field").performTextInput("   Love these mountain colors!   ")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("comment_submit_button").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Comments (2)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Love these mountain colors!").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun commentsBottomSheet_replyQuickEmojiLikeAndCloseActions_workCorrectly() {
        val comment = Comment(
            id = "cmt_1",
            authorName = "mia",
            authorAvatarUrl = "",
            text = "Trail looks peaceful",
            timeAgo = "1h ago",
            postId = "post_alpine_1"
        )
        var dismissed = false
        var likedCommentId: String? = null
        var lastAddedText: String? = null

        composeTestRule.setContent {
            var activePost by remember { mutableStateOf(samplePost(comments = listOf(comment))) }
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                CommentsBottomSheet(
                    post = activePost,
                    currentUserAvatar = "",
                    onDismiss = { dismissed = true },
                    onAddComment = { _, text -> lastAddedText = text },
                    onToggleCommentLike = { commentId ->
                        likedCommentId = commentId
                        activePost = activePost.copy(
                            comments = activePost.comments.map {
                                if (it.id == commentId) it.copy(isLiked = !it.isLiked, likesCount = it.likesCount + 1)
                                else it
                            }
                        )
                    }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("comment_like_btn_cmt_1").performClick()
        composeTestRule.waitForIdle()
        assertEquals("cmt_1", likedCommentId)
        composeTestRule.onNodeWithTag("comment_likes_count_cmt_1").assertIsDisplayed()

        // Tap Reply to prefill @mia, append quick emoji, and post
        composeTestRule.onNodeWithTag("comment_reply_btn_cmt_1").performClick()
        composeTestRule.onNodeWithTag("quick_comment_emoji_🔥").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("comment_submit_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("@mia 🔥", lastAddedText)

        // Tap Close button in header
        composeTestRule.onNodeWithTag("comments_close_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(dismissed)
    }

    @Test
    fun commentsBottomSheet_syncStates_renderSignInAndRetryBanners() {
        var retryClicked = false

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                CommentsBottomSheet(
                    post = samplePost(),
                    currentUserAvatar = "",
                    syncState = CommentsSyncState.Error("Offline retry needed"),
                    onDismiss = {},
                    onAddComment = { _, _ -> },
                    onRetrySync = { retryClicked = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("comments_error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("comments_retry_sync_button").performClick()
        assertTrue(retryClicked)
    }

    @Test
    fun viewModel_openAddLikeDeleteComments_worksEvenForRemoteNonFeedPost() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        val remoteProfilePost = Post(
            id = "remote_post_99",
            authorName = "elena.design",
            authorAvatarUrl = "",
            imageUrl = "https://example.com/studio.jpg",
            likesCount = 19,
            caption = "Studio desk tour"
        )

        viewModel.openComments(remoteProfilePost)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals("remote_post_99", viewModel.commentingPost.value?.id)

        viewModel.addComment("remote_post_99", "Love the lighting setup!")
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        delay(20)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val afterAdd = viewModel.commentingPost.value
        assertEquals(1, afterAdd?.comments?.size)
        val added = afterAdd!!.comments.first()
        assertEquals("Love the lighting setup!", added.text)
        assertEquals("remote_post_99", added.postId)

        viewModel.toggleCommentLike("remote_post_99", added.id)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val afterLike = viewModel.commentingPost.value!!.comments.first()
        assertTrue(afterLike.isLiked)
        assertEquals(1, afterLike.likesCount)

        viewModel.deleteComment("remote_post_99", added.id)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue(viewModel.commentingPost.value!!.comments.isEmpty())

        viewModel.closeComments()
        assertNull(viewModel.commentingPost.value)
    }
}
