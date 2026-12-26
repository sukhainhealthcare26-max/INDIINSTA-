package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.Post
import com.example.data.model.Reel
import com.example.data.repository.InstagramRepository
import com.example.ui.components.OtherUserProfileDialog
import com.example.ui.components.ReelsComponent
import com.example.ui.screens.DirectMessagesScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.HashtagSearchState
import com.example.ui.viewmodel.InstagramViewModel
import com.example.ui.viewmodel.MessagesSyncState
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class UserBlockingRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun viewModel_blockingProfileHidesPostsHashtagResultsStoriesReelsAndDirectMessages_andUnblockingRestoresThem() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        val target = "sarah"
        val sarahPost = viewModel.posts.value.first { it.authorName.equals(target, ignoreCase = true) }
        val sarahTag = sarahPost.effectiveHashtags().firstOrNull() ?: "travel"

        // Ensure sarah has an unread DM and appears in hashtag search, posts, stories, reels
        val sarahConv = viewModel.conversations.value.first { it.participantUsername.equals(target, ignoreCase = true) }
        repository.receiveMessage(
            conversationId = sarahConv.id,
            senderUsername = target,
            text = "Hey, check out the photos!"
        )
        assertTrue(viewModel.unreadMessagesCount.value >= 1)
        val unreadBeforeBlock = viewModel.unreadMessagesCount.value

        viewModel.toggleSave(sarahPost.id)
        viewModel.onSearchQueryChanged("#$sarahTag")
        delay(50)
        val initialHashtagState = viewModel.hashtagSearchState.value as HashtagSearchState.Results
        assertTrue(initialHashtagState.posts.any { it.authorName.equals(target, ignoreCase = true) })

        // Block sarah and let combined StateFlows (e.g. followedStories) settle
        viewModel.blockUser(target)
        delay(50)
        ShadowLooper.idleMainLooper()

        // Posts, saved posts, hashtag search grid, stories, reels, and activities hide sarah
        assertFalse(viewModel.posts.value.any { it.authorName.equals(target, ignoreCase = true) })
        assertFalse(viewModel.savedPosts.value.any { it.authorName.equals(target, ignoreCase = true) })
        assertFalse(viewModel.stories.value.any { it.username.equals(target, ignoreCase = true) })
        assertFalse(viewModel.followedStories.value.any { it.username.equals(target, ignoreCase = true) })
        assertFalse(viewModel.reels.value.any { it.authorUsername.equals(target, ignoreCase = true) })
        assertFalse(viewModel.activities.value.any { it.username.equals(target, ignoreCase = true) })
        assertFalse(viewModel.searchedUsers.value.any { it.username.equals(target, ignoreCase = true) })

        val hashtagAfterBlock = viewModel.hashtagSearchState.value as HashtagSearchState.Results
        assertFalse(hashtagAfterBlock.posts.any { it.authorName.equals(target, ignoreCase = true) })

        // Conversations & unread count hide sarah's DMs
        assertFalse(viewModel.conversations.value.any { it.participantUsername.equals(target, ignoreCase = true) })
        assertTrue(viewModel.unreadMessagesCount.value < unreadBeforeBlock)

        // Incoming and outgoing DMs while blocked are dropped
        val rawBefore = repository.getRawConversationById(sarahConv.id)!!.messages.size
        repository.receiveMessage(sarahConv.id, target, "Can you still see this?")
        viewModel.sendDirectMessage(sarahConv.id, "Blocked reply attempt")
        viewModel.openChatWithUser(target)
        assertEquals(rawBefore, repository.getRawConversationById(sarahConv.id)!!.messages.size)
        assertFalse(viewModel.isMessagesOpen.value)

        // Unblock sarah restores posts, hashtag results, reels, and conversations
        viewModel.unblockUser(target)
        delay(50)
        ShadowLooper.idleMainLooper()

        assertTrue(viewModel.posts.value.any { it.authorName.equals(target, ignoreCase = true) })
        assertTrue(viewModel.reels.value.any { it.authorUsername.equals(target, ignoreCase = true) })
        assertTrue(viewModel.conversations.value.any { it.participantUsername.equals(target, ignoreCase = true) })
        val hashtagAfterUnblock = viewModel.hashtagSearchState.value as HashtagSearchState.Results
        assertTrue(hashtagAfterUnblock.posts.any { it.authorName.equals(target, ignoreCase = true) })
    }

    @Test
    fun otherUserProfileDialog_blockConfirmsHidesPostsGrid_andUnblockRestoresGrid() {
        val samplePosts = listOf(
            Post(
                id = "p_elena_1",
                authorName = "elena.design",
                authorAvatarUrl = "",
                imageUrl = "https://example.com/1.jpg",
                likesCount = 12,
                isLiked = false,
                caption = "Studio lighting"
            )
        )

        composeTestRule.setContent {
            var isBlocked by remember { mutableStateOf(false) }
            MyApplicationTheme {
                OtherUserProfileDialog(
                    username = "elena.design",
                    avatarUrl = "",
                    posts = if (isBlocked) emptyList() else samplePosts,
                    isBlocked = isBlocked,
                    onBlockUser = { isBlocked = true },
                    onUnblockUser = { isBlocked = false },
                    onDismiss = {}
                )
            }
        }

        // Initially visible
        composeTestRule.onNodeWithTag("user_profile_posts_grid").assertIsDisplayed()
        composeTestRule.onNodeWithTag("user_profile_block_button").performClick()
        composeTestRule.waitForIdle()

        // Confirm in dialog
        composeTestRule.onNodeWithTag("block_profile_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_block_profile_dialog_button").performClick()
        composeTestRule.waitForIdle()

        // Blocked banner & hidden posts placeholder replace grid and actions
        composeTestRule.onNodeWithTag("user_profile_blocked_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("user_profile_blocked_posts_placeholder").assertIsDisplayed()
        composeTestRule.onNodeWithText("Posts are hidden").assertIsDisplayed()
        composeTestRule.onNodeWithTag("user_profile_posts_grid").assertDoesNotExist()
        composeTestRule.onNodeWithTag("user_profile_message_button").assertDoesNotExist()

        // Unblock restores posts grid
        composeTestRule.onNodeWithTag("user_profile_unblock_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("user_profile_blocked_banner").assertDoesNotExist()
        composeTestRule.onNodeWithTag("user_profile_posts_grid").assertIsDisplayed()
    }

    @Test
    fun directMessagesScreen_blockedAccountsDialog_blocksAndHidesConversationsAndUnreadCount() {
        val sampleConvs = listOf(
            Conversation(
                id = "conv_1",
                participantUsername = "elena.design",
                participantName = "Elena Rostova",
                participantAvatarUrl = "",
                isOnline = true,
                lastMessage = "Are we still shooting today?",
                lastMessageTime = "2m ago",
                unreadCount = 3,
                messages = listOf(
                    DirectMessage(
                        id = "m1",
                        senderUsername = "elena.design",
                        text = "Are we still shooting today?",
                        timestamp = "2m ago",
                        isMe = false
                    )
                )
            ),
            Conversation(
                id = "conv_2",
                participantUsername = "alex_adventures",
                participantName = "Alex Rivers",
                participantAvatarUrl = "",
                isOnline = false,
                lastMessage = "See you at the trailhead",
                lastMessageTime = "1h ago",
                unreadCount = 0
            )
        )

        composeTestRule.setContent {
            var blocked by remember { mutableStateOf(emptySet<String>()) }
            MyApplicationTheme {
                DirectMessagesScreen(
                    currentUsername = "creative_user",
                    conversations = sampleConvs,
                    onBack = {},
                    onConversationClick = {},
                    blockedUsernames = blocked,
                    onBlockUser = { username ->
                        val clean = username.trim().removePrefix("@")
                        if (clean.isNotBlank()) blocked = blocked + clean
                    },
                    onUnblockUser = { username ->
                        val clean = username.trim().removePrefix("@")
                        blocked = blocked.filterNot { it.equals(clean, ignoreCase = true) }.toSet()
                    },
                    messagesSyncState = MessagesSyncState.Synced
                )
            }
        }

        // Both conversations and 3 unread are initially visible
        composeTestRule.onNodeWithTag("conversation_item_elena.design").assertIsDisplayed()
        composeTestRule.onNodeWithTag("conversation_item_alex_adventures").assertIsDisplayed()
        composeTestRule.onNodeWithText("3 unread").assertIsDisplayed()

        // Open Blocked Accounts dialog from DM top bar and block elena.design
        composeTestRule.onNodeWithTag("dm_blocked_accounts_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("block_username_input").performTextInput("elena.design")
        composeTestRule.onNodeWithTag("block_user_input_button").performClick()
        composeTestRule.waitForIdle()

        // Blocked row shown in dialog; dismiss dialog and confirm elena's conversation and unread badge are hidden
        composeTestRule.onNodeWithTag("blocked_user_row_elena.design").assertIsDisplayed()
        composeTestRule.onNodeWithTag("close_blocked_dialog_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("conversation_item_elena.design").assertDoesNotExist()
        composeTestRule.onNodeWithTag("conversation_item_alex_adventures").assertIsDisplayed()
        composeTestRule.onNodeWithText("1 chats").assertIsDisplayed()

        // Re-open Blocked Accounts dialog and unblock elena.design
        composeTestRule.onNodeWithTag("dm_blocked_accounts_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("unblock_user_elena.design").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("close_blocked_dialog_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("conversation_item_elena.design").assertIsDisplayed()
        composeTestRule.onNodeWithText("3 unread").assertIsDisplayed()
    }

    @Test
    fun reelsComponent_optionsMenuAllowsBlockingReelCreator() {
        var blockedCreator: String? = null
        val sampleReels = listOf(
            Reel(
                id = "reel_1",
                authorUsername = "marcus_films",
                authorAvatarUrl = "",
                videoThumbnailUrl = "",
                videoUrl = "",
                caption = "Night lights #cinema",
                audioTitle = "Original Sound",
                likesCount = 24,
                commentsCount = 3,
                isLiked = false,
                isFollowing = false
            )
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                ReelsComponent(
                    reels = sampleReels,
                    onToggleLike = {},
                    onDoubleTapLike = {},
                    onToggleFollow = {},
                    onOpenComments = {},
                    isFeedActive = false,
                    onBlockUser = { blockedCreator = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("reel_options_button_reel_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reel_block_user_menu_item").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("block_reel_author_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_block_reel_author_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals("marcus_films", blockedCreator)
    }
}
