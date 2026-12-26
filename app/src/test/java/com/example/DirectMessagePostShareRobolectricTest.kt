package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.crypto.EndToEndEncryptionManager
import com.example.data.firestore.FirestoreUser
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.Post
import com.example.data.model.SharedPostMessageCodec
import com.example.data.repository.InstagramRepository
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DirectMessagesScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.InstagramViewModel
import com.example.ui.viewmodel.MessagesSyncState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class DirectMessagePostShareRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val samplePosts = listOf(
        Post(
            id = "post_dm_1",
            authorName = "elena.design",
            authorAvatarUrl = "",
            imageUrl = "https://example.com/kyoto.jpg",
            likesCount = 128,
            isLiked = false,
            caption = "Golden hour lanterns in Kyoto",
            timeAgo = "2h ago",
            location = "Kyoto, Japan"
        ),
        Post(
            id = "post_dm_2",
            authorName = "kai_lens",
            authorAvatarUrl = "",
            imageUrl = "https://example.com/ridge.jpg",
            likesCount = 95,
            isLiked = false,
            caption = "Morning mist over mountain ridge",
            timeAgo = "4h ago",
            location = "Nagano",
            mediaType = "video"
        )
    )

    @Test
    fun sharedPostMessageCodec_roundTripsE2eePayloadAndPreservesPlainTextFallback() {
        val attachment = SharedPostMessageCodec.fromPost(samplePosts[0], note = "Must see this!")
        val summary = SharedPostMessageCodec.buildReadableSummary(samplePosts[0], note = "Must see this!")
        val wire = SharedPostMessageCodec.encodeWirePayload(summary, attachment)

        val e2ee = EndToEndEncryptionManager(null)
        val senderPub = e2ee.getPublicKeyBase64("uid_sender")
        val peerPub = e2ee.getPublicKeyBase64("uid_peer")
        val encrypted = e2ee.encryptMessage(
            plaintext = wire,
            myOwnerId = "uid_sender",
            peerPublicKeyBase64 = peerPub,
            conversationId = "conv_share_test",
            senderId = "uid_sender"
        )
        val decryptedWire = e2ee.decryptMessage(
            ciphertextBase64 = encrypted.ciphertext,
            ivBase64 = encrypted.iv,
            myOwnerId = "uid_peer",
            peerPublicKeyBase64 = senderPub,
            conversationId = "conv_share_test",
            senderId = "uid_sender"
        ).getOrThrow()

        val (decodedSummary, decodedAttachment) = SharedPostMessageCodec.decodeWirePayload(decryptedWire)
        assertEquals(summary, decodedSummary)
        assertNotNull(decodedAttachment)
        assertEquals("post_dm_1", decodedAttachment?.postId)
        assertEquals("elena.design", decodedAttachment?.authorName)
        assertEquals("Must see this!", decodedAttachment?.note)
        assertEquals("Kyoto, Japan", decodedAttachment?.location)

        val (plainText, plainAttachment) = SharedPostMessageCodec.decodeWirePayload("Regular chat message")
        assertEquals("Regular chat message", plainText)
        assertNull(plainAttachment)
    }

    @Test
    fun viewModel_sendPostInConversation_andSendPostViaDirectMessage_attachRichPostPreview() {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        val friend = FirestoreUser(
            id = "uid_alex_friend",
            username = "alex_adventures",
            displayName = "Alex Rivers"
        )
        viewModel.startConversationWithFirestoreUser(friend)
        val conv = viewModel.activeConversation.value!!

        viewModel.sendPostInConversation(conv.id, samplePosts[0], "Look at this lighting!")
        val updatedAfterInChat = viewModel.activeConversation.value!!
        val lastMsg = updatedAfterInChat.messages.last()
        assertNotNull(lastMsg.sharedPost)
        assertEquals("post_dm_1", lastMsg.sharedPost?.postId)
        assertEquals("Look at this lighting!", lastMsg.sharedPost?.note)
        assertTrue(lastMsg.text.contains("Look at this lighting!"))
        assertTrue(lastMsg.text.contains("@elena.design"))

        viewModel.sendPostViaDirectMessage(samplePosts[1], friend, "Check out this reel")
        val afterExternalShare = viewModel.activeConversation.value!!
        val reelMsg = afterExternalShare.messages.last()
        assertNotNull(reelMsg.sharedPost)
        assertEquals("post_dm_2", reelMsg.sharedPost?.postId)
        assertTrue(reelMsg.sharedPost?.isVideo() == true)
    }

    @Test
    fun chatScreen_inChatPostPicker_sharesPostCard_andOpensPostPreviewOnTap() {
        val initialConv = Conversation(
            id = "conv_friends",
            participantUsername = "alex_adventures",
            participantName = "Alex Rivers",
            participantAvatarUrl = "",
            isOnline = true,
            lastMessage = "Hey!",
            lastMessageTime = "1m ago",
            messages = listOf(
                DirectMessage(
                    id = "m_init",
                    senderUsername = "alex_adventures",
                    text = "Hey! Seen any cool shots today?",
                    timestamp = "1m ago",
                    isMe = false
                )
            ),
            syncedToCloud = true
        )

        composeTestRule.setContent {
            var activeConv by remember { mutableStateOf<Conversation?>(null) }
            var convState by remember { mutableStateOf(initialConv) }
            var postsState by remember { mutableStateOf(samplePosts) }

            MyApplicationTheme {
                if (activeConv == null) {
                    DirectMessagesScreen(
                        currentUsername = "your_username",
                        conversations = listOf(convState),
                        onBack = {},
                        onConversationClick = { activeConv = convState },
                        messagesSyncState = MessagesSyncState.Synced
                    )
                } else {
                    ChatScreen(
                        conversation = convState,
                        onBack = { activeConv = null },
                        onSendMessage = { txt ->
                            val msg = DirectMessage(
                                id = "m_${convState.messages.size + 1}",
                                senderUsername = "your_username",
                                text = txt,
                                timestamp = "Just now",
                                isMe = true
                            )
                            convState = convState.copy(
                                lastMessage = txt,
                                messages = convState.messages + msg
                            )
                        },
                        messagesSyncState = MessagesSyncState.Synced,
                        shareablePosts = postsState,
                        onSharePostInChat = { post, note ->
                            val summary = SharedPostMessageCodec.buildReadableSummary(post, note)
                            val attachment = SharedPostMessageCodec.fromPost(post, note)
                            val msg = DirectMessage(
                                id = "m_${convState.messages.size + 1}",
                                senderUsername = "your_username",
                                text = summary,
                                timestamp = "Just now",
                                isMe = true,
                                sharedPost = attachment
                            )
                            convState = convState.copy(
                                lastMessage = summary,
                                messages = convState.messages + msg
                            )
                        },
                        onToggleLike = { postId ->
                            postsState = postsState.map {
                                if (it.id == postId) {
                                    it.copy(
                                        isLiked = !it.isLiked,
                                        likesCount = if (it.isLiked) it.likesCount - 1 else it.likesCount + 1
                                    )
                                } else it
                            }
                        }
                    )
                }
            }
        }

        // Open friend chat from DirectMessagesScreen
        composeTestRule.onNodeWithTag("conversation_item_alex_adventures").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chat_screen").assertIsDisplayed()

        // Open in-chat post picker
        composeTestRule.onNodeWithTag("chat_share_post_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chat_post_picker_dialog").assertIsDisplayed()

        // Add note, filter to Kyoto post, and share it
        composeTestRule.onNodeWithTag("chat_post_picker_note_input").performTextInput("Check this Kyoto shot")
        composeTestRule.onNodeWithTag("chat_post_picker_search_input").performTextInput("Kyoto")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chat_pick_post_send_post_dm_1").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        // Verify shared post card and note appear in chat
        composeTestRule.onNodeWithTag("shared_post_card_post_dm_1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Check this Kyoto shot").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tap to view post").assertIsDisplayed()

        // Tap shared post card to open interactive post preview dialog
        composeTestRule.onNodeWithTag("shared_post_card_post_dm_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chat_shared_post_preview_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Kyoto, Japan").assertIsDisplayed()

        // Close preview dialog and navigate back to inbox; multiline summary renders cleanly
        composeTestRule.onNodeWithTag("chat_shared_post_preview_close_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chat_back_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("direct_messages_screen").assertIsDisplayed()
        assertTrue(
            composeTestRule.onAllNodesWithText(
                "Check this Kyoto shot • 📸 Shared post by @elena.design: \"Golden hour lanterns in Kyoto\"",
                substring = false
            ).fetchSemanticsNodes().isNotEmpty()
        )
    }
}
