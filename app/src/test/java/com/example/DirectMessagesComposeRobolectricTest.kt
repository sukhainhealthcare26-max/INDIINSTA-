package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.data.firestore.FirestoreDirectMessageService
import com.example.data.firestore.FirestoreUser
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.repository.InstagramRepository
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DirectMessagesScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.InstagramViewModel
import com.example.ui.viewmodel.MessagesSyncState
import kotlinx.coroutines.runBlocking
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
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class DirectMessagesComposeRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleConversations = listOf(
        Conversation(
            id = "conv_1",
            participantUsername = "elena.design",
            participantName = "Elena Rostova",
            participantAvatarUrl = "",
            isOnline = true,
            lastMessage = "Are we still on for the shoot?",
            lastMessageTime = "2m ago",
            unreadCount = 2,
            syncedToCloud = true,
            participantId = "user_elena"
        ),
        Conversation(
            id = "conv_2",
            participantUsername = "alex_adventures",
            participantName = "Alex Rivers",
            participantAvatarUrl = "",
            isOnline = false,
            lastMessage = "Sent you the trail coordinates!",
            lastMessageTime = "1h ago",
            unreadCount = 0,
            syncedToCloud = true,
            participantId = "user_alex"
        )
    )

    @Test
    fun directMessagesScreen_rendersConversationsList_filtersSearch_andOpensNewChatDialog() {
        var clickedConv: Conversation? = null
        var startedUser: FirestoreUser? = null

        composeTestRule.setContent {
            MyApplicationTheme {
                DirectMessagesScreen(
                    currentUsername = "creative_user",
                    conversations = sampleConversations,
                    onBack = {},
                    onConversationClick = { clickedConv = it },
                    blockedUsernames = emptySet(),
                    messagesSyncState = MessagesSyncState.Synced,
                    availableUsers = listOf(
                        FirestoreUser(
                            id = "user_sophia",
                            username = "sophia.vibes",
                            displayName = "Sophia Martinez"
                        )
                    ),
                    onStartConversationUser = { startedUser = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("direct_messages_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("conversations_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dm_sync_status_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Live • Real-time Firestore messaging active").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dm_summary_label").assertIsDisplayed()
        composeTestRule.onNodeWithText("2 unread").assertIsDisplayed()
        composeTestRule.onNodeWithTag("conversation_item_elena.design").assertIsDisplayed()
        composeTestRule.onNodeWithTag("conversation_item_alex_adventures").assertIsDisplayed()
        composeTestRule.onNodeWithTag("conversation_unread_badge_elena.design", useUnmergedTree = true).assertIsDisplayed()

        // Search filters conversations cleanly
        composeTestRule.onNodeWithTag("dm_search_input").performTextInput("trail coordinates")
        composeTestRule.onNodeWithTag("conversation_item_alex_adventures").assertIsDisplayed()
        composeTestRule.onNodeWithTag("conversation_item_elena.design").assertDoesNotExist()

        // Click conversation triggers navigation callback
        composeTestRule.onNodeWithTag("conversation_item_alex_adventures").performClick()
        assertEquals("conv_2", clickedConv?.id)

        // Open New Message dialog and select Firestore user
        composeTestRule.onNodeWithTag("dm_new_chat_button").performClick()
        composeTestRule.onNodeWithTag("dm_new_chat_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dm_select_user_sophia.vibes").performClick()
        assertEquals("sophia.vibes", startedUser?.username)
        assertEquals("user_sophia", startedUser?.id)
    }

    @Test
    fun chatScreen_displaysMessages_sendsNewTextMessage_andShowsDismissibleErrorBanner() {
        val sentMessages = mutableListOf<String>()

        composeTestRule.setContent {
            var error by remember { mutableStateOf<String?>("Network temporarily offline") }
            var messages by remember {
                mutableStateOf(
                    listOf(
                        DirectMessage(
                            id = "m1",
                            senderUsername = "elena.design",
                            text = "Hey! Live message from Firestore!",
                            timestamp = "10:14 AM",
                            isMe = false,
                            readStatus = true
                        ),
                        DirectMessage(
                            id = "m2",
                            senderUsername = "creative_user",
                            text = "Received it!",
                            timestamp = "10:15 AM",
                            isMe = true,
                            isSeen = true,
                            readStatus = true
                        )
                    )
                )
            }

            MyApplicationTheme {
                ChatScreen(
                    conversation = Conversation(
                        id = "conv_1",
                        participantUsername = "elena.design",
                        participantName = "Elena Rostova",
                        participantAvatarUrl = "",
                        isOnline = true,
                        lastMessage = messages.last().text,
                        lastMessageTime = "10:15 AM",
                        messages = messages,
                        syncedToCloud = true
                    ),
                    onBack = {},
                    onSendMessage = { txt ->
                        sentMessages.add(txt)
                        messages = messages + DirectMessage(
                            id = "m_${messages.size + 1}",
                            senderUsername = "creative_user",
                            text = txt,
                            timestamp = "Just now",
                            isMe = true,
                            isSeen = false,
                            readStatus = false
                        )
                    },
                    messagesSyncState = MessagesSyncState.Synced,
                    sendError = error,
                    onDismissError = { error = null }
                )
            }
        }

        composeTestRule.onNodeWithTag("chat_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("Hey! Live message from Firestore!").assertIsDisplayed()
        composeTestRule.onNodeWithText("Received it!").assertIsDisplayed()
        composeTestRule.onNodeWithText("Read").assertIsDisplayed()

        // Error banner displays and can be dismissed
        composeTestRule.onNodeWithTag("chat_error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Dismiss error").performClick()
        composeTestRule.onNodeWithTag("chat_error_banner").assertDoesNotExist()

        // Send button disabled when blank, enabled when text entered
        composeTestRule.onNodeWithTag("chat_send_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("chat_text_input").performTextInput("See you at 5!")
        composeTestRule.onNodeWithTag("chat_send_button").assertIsEnabled().performClick()

        assertEquals(listOf("See you at 5!"), sentMessages)
        composeTestRule.onNodeWithText("See you at 5!").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sent").assertIsDisplayed()
    }

    @Test
    fun viewModel_startConversationWithFirestoreUser_createsConversationWithUidAndUpdatesUnreadCount() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        val target = FirestoreUser(
            id = "uid_real_priya_99",
            username = "priya_shots",
            displayName = "Priya Sharma",
            avatarUrl = "https://example.com/priya.jpg"
        )

        viewModel.startConversationWithFirestoreUser(target)
        assertTrue(viewModel.isMessagesOpen.value)
        val active = viewModel.activeConversation.value
        assertNotNull(active)
        assertEquals("priya_shots", active?.participantUsername)
        assertEquals("uid_real_priya_99", active?.participantId)
        assertTrue(active?.syncedToCloud == true)

        // Incoming synced message increments unreadCount when conversation is closed
        viewModel.closeChat()
        repository.syncRemoteMessages(
            active!!.id,
            listOf(
                DirectMessage(
                    id = "remote_msg_1",
                    senderUsername = "priya_shots",
                    text = "Hey! Check out these golden hour frames",
                    timestamp = "Now",
                    isMe = false,
                    isSeen = false,
                    readStatus = false
                )
            )
        )
        assertTrue(viewModel.unreadMessagesCount.value >= 1)

        // Deterministic ID remains valid under Firestore ID regex
        assertTrue(
            FirestoreDirectMessageService.isValidId(
                FirestoreDirectMessageService.getDeterministicConversationId("uid_a.1", "uid_b@2")
            )
        )
        assertFalse(FirestoreDirectMessageService.isValidId("bad/id/with/slashes"))
    }

    @Test
    fun chatScreen_showsAuthPromptWhenAuthRequiredAndRetryBannerOnSyncError() {
        var retried = false
        composeTestRule.setContent {
            var syncState by remember { mutableStateOf<MessagesSyncState>(MessagesSyncState.AuthRequired) }
            MyApplicationTheme {
                ChatScreen(
                    conversation = Conversation(
                        id = "conv_auth_test",
                        participantUsername = "elena.design",
                        participantName = "Elena Rostova",
                        participantAvatarUrl = "",
                        isOnline = true,
                        lastMessage = "",
                        lastMessageTime = "Just now",
                        messages = emptyList()
                    ),
                    onBack = {},
                    onSendMessage = {},
                    messagesSyncState = syncState,
                    onRefreshSync = {
                        retried = true
                        syncState = MessagesSyncState.Error("Firestore offline")
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("chat_auth_required_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
    }

    @Test
    fun chatScreen_showsSyncErrorBannerWithRetryButtonWhenSyncFails() {
        var retried = false
        composeTestRule.setContent {
            MyApplicationTheme {
                ChatScreen(
                    conversation = Conversation(
                        id = "conv_sync_err",
                        participantUsername = "elena.design",
                        participantName = "Elena Rostova",
                        participantAvatarUrl = "",
                        isOnline = true,
                        lastMessage = "",
                        lastMessageTime = "Just now",
                        messages = emptyList()
                    ),
                    onBack = {},
                    onSendMessage = {},
                    messagesSyncState = MessagesSyncState.Error("Firestore connection interrupted"),
                    onRefreshSync = { retried = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("chat_sync_error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Firestore connection interrupted").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_sync_retry_button").performClick()
        assertTrue(retried)
    }

    @Test
    fun chatScreen_showsEmptyStatePromptForNewConversation_andSyncedInboxHidesSignInCard() {
        composeTestRule.setContent {
            var showChat by remember { mutableStateOf(false) }
            MyApplicationTheme {
                if (!showChat) {
                    DirectMessagesScreen(
                        currentUsername = "creative_user",
                        conversations = sampleConversations,
                        onBack = {},
                        onConversationClick = { showChat = true },
                        messagesSyncState = MessagesSyncState.Synced
                    )
                } else {
                    ChatScreen(
                        conversation = Conversation(
                            id = "conv_new_empty",
                            participantUsername = "elena.design",
                            participantName = "Elena Rostova",
                            participantAvatarUrl = "",
                            isOnline = true,
                            lastMessage = "",
                            lastMessageTime = "Just now",
                            messages = emptyList(),
                            syncedToCloud = true
                        ),
                        onBack = {},
                        onSendMessage = {},
                        messagesSyncState = MessagesSyncState.Synced
                    )
                }
            }
        }

        // Synced DM inbox should not clutter screen with GoogleSignInCard
        composeTestRule.onNodeWithTag("google_sign_in_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("conversation_item_elena.design").performClick()
        composeTestRule.onNodeWithTag("chat_empty_state_prompt").assertIsDisplayed()
        composeTestRule.onNodeWithText("No messages yet").assertIsDisplayed()
    }
}
