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
import com.example.crypto.EndToEndEncryptionManager
import com.example.data.firestore.FirestoreUser
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.Post
import com.example.data.repository.InstagramRepository
import com.example.ui.components.InstagramTopBar
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DirectMessagesScreen
import com.example.ui.screens.SendPostToDmDialog
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.InstagramViewModel
import com.example.ui.viewmodel.MessagesSyncState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class E2eeChatSystemRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun repository_deterministicMessageId_deduplicatesFirestoreSyncAndHonorsSimulateReadReceiptFlag() = runBlocking {
        val repository = InstagramRepository(database = null)
        val conv = repository.getOrCreateConversationForUser(
            username = "e2ee_cloud_peer",
            participantId = "uid_e2ee_cloud_peer"
        )

        val fixedId = "msg_fixed_1234567890"
        repository.sendMessage(
            conversationId = conv.id,
            text = "Encrypted cloud message",
            isEncrypted = true,
            encryptionVersion = EndToEndEncryptionManager.PROTOCOL_VERSION,
            ciphertextPreview = "AbCdEf123456",
            messageId = fixedId,
            simulateReadReceipt = false
        )

        // Wait longer than local simulated delay (1200ms) -> readStatus must stay false when simulateReadReceipt = false
        delay(1350)
        val beforeSync = repository.getRawConversationById(conv.id)!!
        assertEquals(1, beforeSync.messages.size)
        assertEquals(fixedId, beforeSync.messages.first().id)
        assertFalse(beforeSync.messages.first().readStatus)

        // Remote snapshot arrives with the same deterministic messageId and read = true -> replaces in place without duplicate
        repository.syncRemoteMessages(
            conversationId = conv.id,
            remoteMessages = listOf(
                DirectMessage(
                    id = fixedId,
                    senderUsername = beforeSync.messages.first().senderUsername,
                    text = "Encrypted cloud message",
                    timestamp = "12:01 PM",
                    isMe = true,
                    isSeen = true,
                    readStatus = true,
                    isEncrypted = true,
                    encryptionVersion = EndToEndEncryptionManager.PROTOCOL_VERSION,
                    ciphertextPreview = "AbCdEf123456"
                )
            )
        )

        val afterSync = repository.getRawConversationById(conv.id)!!
        assertEquals(1, afterSync.messages.size)
        assertEquals(fixedId, afterSync.messages.first().id)
        assertTrue(afterSync.messages.first().readStatus)

        // Delete removes message cleanly and clears lastMessage
        val removed = repository.deleteMessage(conv.id, fixedId)
        assertEquals(fixedId, removed?.id)
        val afterDelete = repository.getRawConversationById(conv.id)!!
        assertTrue(afterDelete.messages.isEmpty())
        assertEquals("", afterDelete.lastMessage)
    }

    @Test
    fun viewModel_e2eeKeyRotation_updatesSafetyNumberAndResetsVerificationAndSupportsDelete() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        val peer = FirestoreUser(
            id = "uid_marcus_99",
            username = "marcus_lens",
            displayName = "Marcus Vance"
        )
        viewModel.startConversationWithFirestoreUser(peer)
        val conv = viewModel.activeConversation.value!!
        val originalSafety = conv.safetyNumber
        val originalFingerprint = viewModel.getOwnPublicKeyFingerprint()

        viewModel.verifyConversationSafetyKey(conv.id, true)
        assertTrue(viewModel.activeConversation.value?.isKeyVerified == true)

        viewModel.rotateOwnEncryptionKey(conv.id)
        val rotatedConv = viewModel.activeConversation.value!!
        val newFingerprint = viewModel.getOwnPublicKeyFingerprint()

        assertNotEquals(originalFingerprint, newFingerprint)
        assertNotEquals(originalSafety, rotatedConv.safetyNumber)
        assertFalse(rotatedConv.isKeyVerified)

        // Send and then unsend a message via ViewModel
        viewModel.sendDirectMessage(conv.id, "Ephemeral secret note")
        val afterSend = viewModel.conversations.first().first { it.id == conv.id }
        val sentMsg = afterSend.messages.last()
        assertTrue(sentMsg.isEncrypted)

        viewModel.deleteDirectMessage(conv.id, sentMsg.id)
        val afterUnsend = viewModel.conversations.first().first { it.id == conv.id }
        assertFalse(afterUnsend.messages.any { it.id == sentMsg.id })
    }

    @Test
    fun chatScreen_inspectsCiphertextUnsendsMessageAndRotatesKey() {
        val manager = EndToEndEncryptionManager(null)
        val bobPub = manager.getPublicKeyBase64("bob_uid")
        val initialPayload = manager.encryptMessage(
            plaintext = "Secret rendezvous at 9",
            myOwnerId = "alice_uid",
            peerPublicKeyBase64 = bobPub,
            conversationId = "conv_full_ui",
            senderId = "alice_uid"
        )

        composeTestRule.setContent {
            var safety by remember { mutableStateOf("11111 22222 33333 44444 55555 66666") }
            var verified by remember { mutableStateOf(true) }
            var messages by remember {
                mutableStateOf(
                    listOf(
                        DirectMessage(
                            id = "m_out_1",
                            senderUsername = "creative_user",
                            text = "Secret rendezvous at 9",
                            timestamp = "9:00 PM",
                            isMe = true,
                            isSeen = false,
                            readStatus = false,
                            isEncrypted = true,
                            encryptionVersion = initialPayload.version,
                            ciphertextPreview = initialPayload.ciphertext.take(24)
                        )
                    )
                )
            }

            MyApplicationTheme {
                ChatScreen(
                    conversation = Conversation(
                        id = "conv_full_ui",
                        participantUsername = "bob.lens",
                        participantName = "Bob Lens",
                        participantAvatarUrl = "",
                        isOnline = true,
                        lastMessage = messages.lastOrNull()?.text ?: "",
                        lastMessageTime = "9:00 PM",
                        messages = messages,
                        syncedToCloud = true,
                        isEncrypted = true,
                        safetyNumber = safety,
                        isKeyVerified = verified
                    ),
                    onBack = {},
                    onSendMessage = { text ->
                        messages = messages + DirectMessage(
                            id = "m_out_${messages.size + 1}",
                            senderUsername = "creative_user",
                            text = text,
                            timestamp = "Just now",
                            isMe = true,
                            isEncrypted = true,
                            encryptionVersion = EndToEndEncryptionManager.PROTOCOL_VERSION,
                            ciphertextPreview = "c2VjcmV0Q2lwaGVydGV4dA"
                        )
                    },
                    messagesSyncState = MessagesSyncState.Synced,
                    ownKeyFingerprint = "AA:BB:CC:DD:EE:FF:00:11",
                    onVerifySafetyKey = { verified = it },
                    onDeleteMessage = { msgId ->
                        messages = messages.filterNot { it.id == msgId }
                    },
                    onRotateEncryptionKey = {
                        safety = "99999 88888 77777 66666 55555 44444"
                        verified = false
                    }
                )
            }
        }

        // Send a new message from composer
        composeTestRule.onNodeWithTag("chat_text_input").performTextInput("Second secret")
        composeTestRule.onNodeWithTag("chat_send_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Second secret").assertIsDisplayed()

        // Tap first message bubble to inspect E2EE proof & unsend it
        composeTestRule.onNodeWithTag("message_bubble_m_out_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chat_message_detail_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_message_ciphertext_preview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_unsend_message_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("message_bubble_m_out_1").assertDoesNotExist()

        // Open safety dialog and rotate identity key
        composeTestRule.onNodeWithTag("chat_privacy_security_banner").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chat_e2ee_verify_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_rotate_key_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("99999 88888 77777 66666 55555 44444").assertIsDisplayed()
    }

    @Test
    fun newChatDialog_supportsCustomUsernameAndSendPostToDmDeliversEncryptedPostMessage() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        val samplePost = Post(
            id = "post_dm_share_1",
            authorName = "elena.design",
            authorAvatarUrl = "",
            imageUrl = "https://example.com/photo.jpg",
            caption = "Minimal studio setup in Tokyo",
            likesCount = 42,
            timeAgo = "1h"
        )

        val peer = FirestoreUser(
            id = "uid_alex_share",
            username = "alex_adventures",
            displayName = "Alex Rivers"
        )

        viewModel.openSendPostToDm(samplePost)
        assertEquals(samplePost.id, viewModel.postToShareViaDm.value?.id)

        viewModel.sendPostViaDirectMessage(samplePost, peer, "Check this framing out!")
        assertEquals(null, viewModel.postToShareViaDm.value)
        assertTrue(viewModel.isMessagesOpen.value)
        val activeConv = viewModel.activeConversation.value!!
        assertEquals("alex_adventures", activeConv.participantUsername)
        val delivered = activeConv.messages.last()
        assertTrue(delivered.isEncrypted)
        assertTrue(delivered.text.contains("Check this framing out!"))
        assertTrue(delivered.text.contains("@elena.design"))
    }

    @Test
    fun directMessages_customHandleNewChat_sendPostDialog_andTopBarMessagesButtonAreAccessible() {
        var selectedCustomUser: FirestoreUser? = null
        var topBarDmClicked = false

        composeTestRule.setContent {
            var showMessages by remember { mutableStateOf(false) }
            MyApplicationTheme {
                if (!showMessages) {
                    InstagramTopBar(
                        onActivityClick = {},
                        onMessagesClick = {
                            topBarDmClicked = true
                            showMessages = true
                        },
                        unreadMessagesCount = 3
                    )
                } else {
                    DirectMessagesScreen(
                        currentUsername = "creative_user",
                        conversations = emptyList(),
                        onBack = { showMessages = false },
                        onConversationClick = {},
                        onStartConversationUser = { selectedCustomUser = it }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("topbar_messages_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(topBarDmClicked)

        composeTestRule.onNodeWithTag("dm_new_chat_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dm_new_chat_search_input").performTextInput("maya_custom")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dm_start_custom_chat_button").assertIsDisplayed().performClick()
        assertEquals("maya_custom", selectedCustomUser?.username)
    }

    @Test
    fun sendPostToDmDialog_sendsPostWithOptionalNoteToSelectedUser() {
        var sentTarget: FirestoreUser? = null
        var sentNote = ""

        composeTestRule.setContent {
            MyApplicationTheme {
                SendPostToDmDialog(
                    post = Post(
                        id = "p_share_dialog",
                        authorName = "sophia.vibes",
                        authorAvatarUrl = "",
                        imageUrl = "https://example.com/latte.jpg",
                        caption = "Morning espresso",
                        likesCount = 42,
                        timeAgo = "5m"
                    ),
                    currentUsername = "creative_user",
                    availableUsers = listOf(
                        FirestoreUser(
                            id = "u_alex",
                            username = "alex_adventures",
                            displayName = "Alex Rivers"
                        )
                    ),
                    onSendToUser = { user, note ->
                        sentTarget = user
                        sentNote = note
                    },
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("send_post_dm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("send_post_dm_note_input").performTextInput("Love this shot!")
        composeTestRule.onNodeWithTag("send_post_dm_user_alex_adventures").performClick()

        assertEquals("alex_adventures", sentTarget?.username)
        assertEquals("Love this shot!", sentNote)
    }
}
