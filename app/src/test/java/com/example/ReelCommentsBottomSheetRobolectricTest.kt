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
import com.example.data.model.Comment
import com.example.data.model.Reel
import com.example.data.repository.InstagramRepository
import com.example.ui.screens.ReelCommentsBottomSheet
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
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class ReelCommentsBottomSheetRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleReel(
        comments: List<Comment> = emptyList(),
        commentsCount: Int = comments.size
    ) = Reel(
        id = "reel_amalfi_1",
        authorUsername = "sarah",
        authorAvatarUrl = "",
        videoThumbnailUrl = "",
        videoUrl = "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
        durationSeconds = 15,
        caption = "Sunset cliff jump in Amalfi",
        audioTitle = "Original Audio - sarah",
        likesCount = 2450,
        commentsCount = commentsCount,
        comments = comments
    )

    @Test
    fun reelCommentsBottomSheet_emptyState_rendersAndRejectsBlankInput() {
        var addedCount = 0

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                ReelCommentsBottomSheet(
                    reel = sampleReel(),
                    currentUserAvatar = "",
                    onDismiss = {},
                    onAddComment = { _, _ -> addedCount++ }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_comments_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithText("Comments (0)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reel_comments_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithText("No comments on this reel yet.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reel_post_comment_btn").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("reel_comment_input_field").performTextInput("   ")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_post_comment_btn").assertIsNotEnabled()
        assertEquals(0, addedCount)
    }

    @Test
    fun reelCommentsBottomSheet_viewExistingAndAddNewComment_updatesListAndCount() {
        val existingComment = Comment(
            id = "rc_1",
            authorName = "alex",
            authorAvatarUrl = "",
            text = "That splash timing was unreal!",
            timeAgo = "12m ago",
            likesCount = 4,
            postId = "reel_reel_amalfi_1",
            syncedToCloud = true
        )

        composeTestRule.setContent {
            var activeReel by remember {
                mutableStateOf(sampleReel(comments = listOf(existingComment), commentsCount = 1))
            }
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                ReelCommentsBottomSheet(
                    reel = activeReel,
                    currentUserAvatar = "",
                    currentUsername = "your_username",
                    syncState = CommentsSyncState.Synced,
                    onDismiss = {},
                    onAddComment = { reelId, text ->
                        assertEquals("reel_amalfi_1", reelId)
                        val appended = Comment(
                            id = "rc_new_${activeReel.comments.size}",
                            authorName = "your_username",
                            authorAvatarUrl = "",
                            text = text,
                            postId = "reel_$reelId"
                        )
                        activeReel = activeReel.copy(
                            comments = activeReel.comments + appended,
                            commentsCount = activeReel.commentsCount + 1
                        )
                    }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Comments (1)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reel_comments_firestore_synced_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sunset cliff jump in Amalfi").assertIsDisplayed()
        composeTestRule.onNodeWithText("That splash timing was unreal!").assertIsDisplayed()
        composeTestRule.onNodeWithText("4 likes").assertIsDisplayed()

        composeTestRule.onNodeWithTag("reel_comment_input_field")
            .performTextInput("  Instant replay loop!  ")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_post_comment_btn").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Comments (2)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Instant replay loop!").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun reelCommentsBottomSheet_replyQuickEmojiLikeReactDeleteAndClose_workCorrectly() {
        val otherComment = Comment(
            id = "rc_mia",
            authorName = "mia",
            authorAvatarUrl = "",
            text = "Ocean color is gorgeous",
            timeAgo = "30m ago",
            postId = "reel_reel_amalfi_1"
        )
        val ownComment = Comment(
            id = "rc_own",
            authorName = "your_username",
            authorAvatarUrl = "",
            text = "Shot on wide lens",
            timeAgo = "5m ago",
            postId = "reel_reel_amalfi_1"
        )
        var dismissed = false
        var likedCommentId: String? = null
        var lastAddedText: String? = null
        var deletedId: String? = null

        composeTestRule.setContent {
            var activeReel by remember {
                mutableStateOf(
                    sampleReel(
                        comments = listOf(otherComment, ownComment),
                        commentsCount = 2
                    )
                )
            }
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                ReelCommentsBottomSheet(
                    reel = activeReel,
                    currentUserAvatar = "",
                    currentUsername = "your_username",
                    onDismiss = { dismissed = true },
                    onAddComment = { _, text -> lastAddedText = text },
                    onReactComment = { commentId, emoji ->
                        activeReel = activeReel.copy(
                            comments = activeReel.comments.map {
                                if (it.id == commentId) {
                                    it.copy(reactions = (it.reactions + emoji).distinct(), userReaction = emoji)
                                } else it
                            }
                        )
                    },
                    onToggleCommentLike = { commentId ->
                        likedCommentId = commentId
                        activeReel = activeReel.copy(
                            comments = activeReel.comments.map {
                                if (it.id == commentId) {
                                    it.copy(isLiked = !it.isLiked, likesCount = it.likesCount + 1)
                                } else it
                            }
                        )
                    },
                    onDeleteComment = { commentId ->
                        deletedId = commentId
                        activeReel = activeReel.copy(
                            comments = activeReel.comments.filterNot { it.id == commentId },
                            commentsCount = (activeReel.commentsCount - 1).coerceAtLeast(0)
                        )
                    }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_comment_like_btn_rc_mia").performClick()
        composeTestRule.waitForIdle()
        assertEquals("rc_mia", likedCommentId)
        composeTestRule.onNodeWithTag("reel_comment_likes_count_rc_mia").assertIsDisplayed()

        // React with quick emoji reaction picker
        composeTestRule.onNodeWithTag("reel_comment_react_btn_rc_mia").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_comment_emoji_reaction_bar_rc_mia").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reel_reaction_emoji_🔥").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_comment_reactions_badge_rc_mia").assertIsDisplayed()

        // Reply prefill + quick comment emoji + Post
        composeTestRule.onNodeWithTag("reel_comment_reply_btn_rc_mia").performClick()
        composeTestRule.onNodeWithTag("reel_quick_comment_emoji_🔥").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_post_comment_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals("@mia 🔥", lastAddedText)

        // Delete own comment via options menu
        composeTestRule.onNodeWithTag("reel_comment_options_btn_rc_own").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_comment_delete_rc_own").performClick()
        composeTestRule.waitForIdle()
        assertEquals("rc_own", deletedId)
        composeTestRule.onNodeWithTag("reel_comment_item_rc_own").assertDoesNotExist()

        // Close button dismisses bottom sheet
        composeTestRule.onNodeWithTag("reel_comments_close_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(dismissed)
    }

    @Test
    fun reelCommentsBottomSheet_syncStates_renderErrorRetryBanner() {
        var retryClicked = false

        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false, dynamicColor = false) {
                ReelCommentsBottomSheet(
                    reel = sampleReel(),
                    currentUserAvatar = "",
                    syncState = CommentsSyncState.Error("Offline retry needed"),
                    onDismiss = {},
                    onAddComment = { _, _ -> },
                    onRetrySync = { retryClicked = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_comments_error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reel_comments_retry_sync_button").performClick()
        assertTrue(retryClicked)
    }

    @Test
    fun viewModel_openAddLikeReactDeleteReelComments_updatesStateConsistently() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)
        val targetReel = repository.reels.value.first()
        val initialCount = targetReel.commentsCount

        viewModel.openReelComments(targetReel)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(targetReel.id, viewModel.commentingReel.value?.id)

        viewModel.addReelComment(targetReel.id, "Seamless loop cinematography!")
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        delay(20)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val afterAdd = viewModel.commentingReel.value!!
        assertEquals(initialCount + 1, afterAdd.commentsCount)
        val added = afterAdd.comments.last()
        assertEquals("Seamless loop cinematography!", added.text)
        assertEquals("reel_${targetReel.id}", added.postId)

        viewModel.toggleReelCommentLike(targetReel.id, added.id)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val afterLike = viewModel.commentingReel.value!!.comments.first { it.id == added.id }
        assertTrue(afterLike.isLiked)
        assertEquals(1, afterLike.likesCount)

        viewModel.addReelCommentReaction(targetReel.id, added.id, "👏")
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val afterReact = viewModel.commentingReel.value!!.comments.first { it.id == added.id }
        assertTrue(afterReact.reactions.contains("👏"))
        assertEquals("👏", afterReact.userReaction)

        viewModel.deleteReelComment(targetReel.id, added.id)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertFalse(
            viewModel.commentingReel.value!!.comments.any { it.id == added.id }
        )
        assertEquals(initialCount, viewModel.commentingReel.value!!.commentsCount)

        viewModel.closeReelComments()
        assertNull(viewModel.commentingReel.value)
    }
}
