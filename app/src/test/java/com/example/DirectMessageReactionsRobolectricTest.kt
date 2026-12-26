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
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.repository.InstagramRepository
import com.example.ui.screens.ChatScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.MessagesSyncState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class DirectMessageReactionsRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun reactionPicker_togglesQuickReaction_andRemovesByTappingBadge() {
        val currentUserKey = "uid_me"

        composeTestRule.setContent {
            var messages by remember {
                mutableStateOf(
                    listOf(
                        DirectMessage(
                            id = "m_in_1",
                            senderUsername = "elena.design",
                            text = "Love this color grading!",
                            timestamp = "10:12 AM",
                            isMe = false,
                            readStatus = true
                        )
                    )
                )
            }

            MyApplicationTheme {
                ChatScreen(
                    conversation = Conversation(
                        id = "conv_react_1",
                        participantUsername = "elena.design",
                        participantName = "Elena Rostova",
                        participantAvatarUrl = "",
                        isOnline = true,
                        lastMessage = messages.last().text,
                        lastMessageTime = "10:12 AM",
                        messages = messages,
                        syncedToCloud = true
                    ),
                    onBack = {},
                    onSendMessage = {},
                    messagesSyncState = MessagesSyncState.Synced,
                    currentUserReactionKey = currentUserKey,
                    onToggleReaction = { msgId, emoji ->
                        messages = messages.map { msg ->
                            if (msg.id != msgId) msg else {
                                val next = msg.reactions.toMutableMap()
                                if (next[currentUserKey] == emoji) {
                                    next.remove(currentUserKey)
                                } else {
                                    next[currentUserKey] = emoji
                                }
                                msg.copy(reactions = next)
                            }
                        }
                    }
                )
            }
        }

        // Open reaction picker via the dedicated react icon button
        composeTestRule.onNodeWithTag("message_react_button_m_in_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dm_reaction_picker_dialog").assertIsDisplayed()

        // Select heart quick reaction
        composeTestRule.onNodeWithTag("dm_reaction_option_❤️").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dm_reaction_picker_dialog").assertDoesNotExist()
        composeTestRule.onNodeWithTag("message_reaction_badge_m_in_1_❤️").assertIsDisplayed()

        // Tapping the active badge removes the user's reaction
        composeTestRule.onNodeWithTag("message_reaction_badge_m_in_1_❤️").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("message_reaction_badge_m_in_1_❤️").assertDoesNotExist()
    }

    @Test
    fun reactionPicker_expandsFullEmojiGrid_andAppliesExtendedEmoji() {
        val currentUserKey = "uid_me"

        composeTestRule.setContent {
            var messages by remember {
                mutableStateOf(
                    listOf(
                        DirectMessage(
                            id = "m_out_grid",
                            senderUsername = "creative_user",
                            text = "Drop looks ready",
                            timestamp = "10:20 AM",
                            isMe = true,
                            isSeen = true,
                            readStatus = true,
                            seenAt = "10:21 AM"
                        )
                    )
                )
            }

            MyApplicationTheme {
                ChatScreen(
                    conversation = Conversation(
                        id = "conv_react_grid",
                        participantUsername = "elena.design",
                        participantName = "Elena Rostova",
                        participantAvatarUrl = "",
                        isOnline = true,
                        lastMessage = messages.last().text,
                        lastMessageTime = "10:20 AM",
                        messages = messages,
                        syncedToCloud = true
                    ),
                    onBack = {},
                    onSendMessage = {},
                    messagesSyncState = MessagesSyncState.Synced,
                    currentUserReactionKey = currentUserKey,
                    onToggleReaction = { msgId, emoji ->
                        messages = messages.map { msg ->
                            if (msg.id != msgId) msg else {
                                val next = msg.reactions.toMutableMap()
                                if (next[currentUserKey] == emoji) next.remove(currentUserKey)
                                else next[currentUserKey] = emoji
                                msg.copy(reactions = next)
                            }
                        }
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("message_react_button_m_out_grid").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dm_reaction_more_emojis_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dm_reaction_emoji_grid").assertIsDisplayed()

        composeTestRule.onNodeWithTag("dm_reaction_grid_option_🔥").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("message_reaction_badge_m_out_grid_🔥").assertIsDisplayed()
    }

    @Test
    fun readReceipts_showCheckmarks_andSeenAvatarOnlyOnLatestReadOutgoingMessage() {
        val sampleMessages = listOf(
            DirectMessage(
                id = "m_old_read",
                senderUsername = "creative_user",
                text = "First read message",
                timestamp = "9:00 AM",
                isMe = true,
                isSeen = true,
                readStatus = true,
                seenAt = "9:01 AM"
            ),
            DirectMessage(
                id = "m_latest_read",
                senderUsername = "creative_user",
                text = "Latest read message",
                timestamp = "9:05 AM",
                isMe = true,
                isSeen = true,
                readStatus = true,
                seenAt = "9:06 AM",
                reactions = mapOf("uid_other" to "👍", "uid_me" to "❤️")
            ),
            DirectMessage(
                id = "m_unread_sent",
                senderUsername = "creative_user",
                text = "Still waiting for read",
                timestamp = "9:10 AM",
                isMe = true,
                isSeen = false,
                readStatus = false
            )
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                ChatScreen(
                    conversation = Conversation(
                        id = "conv_receipts",
                        participantUsername = "elena.design",
                        participantName = "Elena Rostova",
                        participantAvatarUrl = "",
                        isOnline = true,
                        lastMessage = sampleMessages.last().text,
                        lastMessageTime = "9:10 AM",
                        messages = sampleMessages,
                        syncedToCloud = true
                    ),
                    onBack = {},
                    onSendMessage = {},
                    messagesSyncState = MessagesSyncState.Synced,
                    currentUserReactionKey = "uid_me"
                )
            }
        }

        // Old read message: double check, NO mini seen avatar
        composeTestRule.onNodeWithTag("message_read_checkmark_m_old_read").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_seen_avatar_m_old_read").assertDoesNotExist()

        // Latest read outgoing message: double check AND mini seen avatar + timestamp
        composeTestRule.onNodeWithTag("message_read_checkmark_m_latest_read").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_seen_avatar_m_latest_read").assertIsDisplayed()
        composeTestRule.onNodeWithText("Seen • 9:06 AM").assertIsDisplayed()

        // Unread outgoing message: single sent check, NO seen avatar
        composeTestRule.onNodeWithTag("message_sent_checkmark_m_unread_sent").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_seen_avatar_m_unread_sent").assertDoesNotExist()

        // Open details dialog via picker actions to verify read status & reaction summary
        composeTestRule.onNodeWithTag("message_react_button_m_latest_read").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dm_reaction_details_action").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("chat_message_detail_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_detail_read_status").assertIsDisplayed()
        composeTestRule.onNodeWithText("Status: Read • 9:06 AM").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_detail_reactions_summary").assertIsDisplayed()
    }

    @Test
    fun repository_toggleMessageReaction_addsSwitchesAndRemoves() = runBlocking {
        val repository = InstagramRepository(database = null)
        val created = repository.getOrCreateConversationForUser(
            username = "elena.design",
            name = "Elena Rostova",
            avatarUrl = "",
            participantId = "uid_elena",
            conversationIdOverride = "conv_repo_react"
        )
        val convId = created.id
        repository.syncRemoteMessages(
            convId,
            listOf(
                DirectMessage(
                    id = "msg_1",
                    senderUsername = "elena.design",
                    text = "Testing reactions",
                    timestamp = "Now",
                    isMe = false
                )
            )
        )

        repository.toggleMessageReaction(convId, "msg_1", "uid_1", "❤️")
        var msg = repository.conversations.value.first { it.id == convId }.messages.first { it.id == "msg_1" }
        assertEquals("❤️", msg.reactions["uid_1"])

        // Switching emoji replaces the user's reaction
        repository.toggleMessageReaction(convId, "msg_1", "uid_1", "😂")
        msg = repository.conversations.value.first { it.id == convId }.messages.first { it.id == "msg_1" }
        assertEquals("😂", msg.reactions["uid_1"])

        // Another user's reaction coexists
        repository.toggleMessageReaction(convId, "msg_1", "uid_2", "😂")
        msg = repository.conversations.value.first { it.id == convId }.messages.first { it.id == "msg_1" }
        assertEquals(2, msg.reactions.size)

        // Tapping same emoji again removes only uid_1's reaction
        repository.toggleMessageReaction(convId, "msg_1", "uid_1", "😂")
        msg = repository.conversations.value.first { it.id == convId }.messages.first { it.id == "msg_1" }
        assertNull(msg.reactions["uid_1"])
        assertEquals("😂", msg.reactions["uid_2"])
    }
}
