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
import com.example.crypto.EndToEndEncryptionManager
import com.example.data.firestore.FirestoreUser
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.repository.InstagramRepository
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DirectMessagesScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.InstagramViewModel
import com.example.ui.viewmodel.MessagesSyncState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class EndToEndEncryptionRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun ecdhAndAesGcm_roundTripEncryptsDecryptsAndDetectsTampering() {
        val aliceManager = EndToEndEncryptionManager(null)
        val bobManager = EndToEndEncryptionManager(null)

        val alicePub = aliceManager.getPublicKeyBase64("alice_uid_1")
        val bobPub = bobManager.getPublicKeyBase64("bob_uid_2")

        val conversationId = "conv_alice_bob"
        val secretPlaintext = "Meet at 7pm behind the observatory 🔭✨"

        // Encrypt twice -> different IVs & ciphertexts (semantic security)
        val payload1 = aliceManager.encryptMessage(
            plaintext = secretPlaintext,
            myOwnerId = "alice_uid_1",
            peerPublicKeyBase64 = bobPub,
            conversationId = conversationId,
            senderId = "alice_uid_1"
        )
        val payload2 = aliceManager.encryptMessage(
            plaintext = secretPlaintext,
            myOwnerId = "alice_uid_1",
            peerPublicKeyBase64 = bobPub,
            conversationId = conversationId,
            senderId = "alice_uid_1"
        )

        assertNotEquals(payload1.iv, payload2.iv)
        assertNotEquals(payload1.ciphertext, payload2.ciphertext)
        assertEquals(EndToEndEncryptionManager.PROTOCOL_VERSION, payload1.version)

        // Bob decrypts Alice's ciphertext using Bob's private key + Alice's public key
        val bobDecrypted = bobManager.decryptMessage(
            ciphertextBase64 = payload1.ciphertext,
            ivBase64 = payload1.iv,
            myOwnerId = "bob_uid_2",
            peerPublicKeyBase64 = payload1.senderPublicKey,
            conversationId = conversationId,
            senderId = "alice_uid_1"
        )
        assertTrue(bobDecrypted.isSuccess)
        assertEquals(secretPlaintext, bobDecrypted.getOrNull())

        // Alice can also decrypt her own message from Firestore history using Bob's public key
        val aliceDecrypted = aliceManager.decryptMessage(
            ciphertextBase64 = payload1.ciphertext,
            ivBase64 = payload1.iv,
            myOwnerId = "alice_uid_1",
            peerPublicKeyBase64 = bobPub,
            conversationId = conversationId,
            senderId = "alice_uid_1"
        )
        assertEquals(secretPlaintext, aliceDecrypted.getOrNull())

        // Tampered AAD (wrong conversationId) MUST fail GCM tag authentication
        val wrongConvResult = bobManager.decryptMessage(
            ciphertextBase64 = payload1.ciphertext,
            ivBase64 = payload1.iv,
            myOwnerId = "bob_uid_2",
            peerPublicKeyBase64 = alicePub,
            conversationId = "conv_forged_999",
            senderId = "alice_uid_1"
        )
        assertTrue(wrongConvResult.isFailure)

        // Tampered ciphertext MUST fail GCM tag authentication
        val bytes = EndToEndEncryptionManager.decodeBase64(payload1.ciphertext)
        bytes[0] = (bytes[0].toInt() xor 0xFF).toByte()
        val forgedCiphertext = EndToEndEncryptionManager.encodeBase64(bytes)
        val forgedResult = bobManager.decryptMessage(
            ciphertextBase64 = forgedCiphertext,
            ivBase64 = payload1.iv,
            myOwnerId = "bob_uid_2",
            peerPublicKeyBase64 = alicePub,
            conversationId = conversationId,
            senderId = "alice_uid_1"
        )
        assertTrue(forgedResult.isFailure)
    }

    @Test
    fun safetyNumber_isDeterministicRegardlessOfParticipantOrder() {
        val manager = EndToEndEncryptionManager(null)
        val keyA = manager.getPublicKeyBase64("user_a")
        val keyB = manager.getPublicKeyBase64("user_b")

        val safetyAB = manager.computeSafetyNumber(keyA, keyB)
        val safetyBA = manager.computeSafetyNumber(keyB, keyA)

        assertTrue(safetyAB.isNotBlank())
        assertEquals(safetyAB, safetyBA)
        assertEquals(6, safetyAB.split(" ").size)
    }

    @Test
    fun viewModel_sendDirectMessage_encryptsPayloadAndSupportsSafetyKeyVerification() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        val target = FirestoreUser(
            id = "uid_bob_e2ee",
            username = "bob.lens",
            displayName = "Bob Lens"
        )
        viewModel.startConversationWithFirestoreUser(target)
        val conv = viewModel.activeConversation.value!!
        assertTrue(conv.isEncrypted)
        assertTrue(conv.safetyNumber.isNotBlank())

        viewModel.sendDirectMessage(conv.id, "Top secret studio location 📍")
        val updated = viewModel.conversations.first().first { it.id == conv.id }
        val sentMsg = updated.messages.last()
        assertEquals("Top secret studio location 📍", sentMsg.text)
        assertTrue(sentMsg.isEncrypted)
        assertEquals(EndToEndEncryptionManager.PROTOCOL_VERSION, sentMsg.encryptionVersion)
        assertTrue(sentMsg.ciphertextPreview.isNotBlank())

        viewModel.verifyConversationSafetyKey(conv.id, true)
        assertTrue(viewModel.activeConversation.value?.isKeyVerified == true)
    }

    @Test
    fun chatScreen_displaysE2eeBadgesAndVerifiesSafetyDialog() {
        val conv = Conversation(
            id = "conv_e2ee_ui",
            participantUsername = "elena.design",
            participantName = "Elena Rostova",
            participantAvatarUrl = "",
            isOnline = true,
            lastMessage = "Encrypted preview",
            lastMessageTime = "Now",
            messages = listOf(
                DirectMessage(
                    id = "m_e2ee_1",
                    senderUsername = "elena.design",
                    text = "End-to-end encrypted hello!",
                    timestamp = "11:00 AM",
                    isMe = false,
                    isEncrypted = true
                )
            ),
            isEncrypted = true,
            safetyNumber = "12345 67890 12345 67890 12345 67890"
        )

        composeTestRule.setContent {
            var verified by remember { mutableStateOf(false) }
            MyApplicationTheme {
                ChatScreen(
                    conversation = conv.copy(isKeyVerified = verified),
                    onBack = {},
                    onSendMessage = {},
                    messagesSyncState = MessagesSyncState.Synced,
                    ownKeyFingerprint = "A1:B2:C3:D4:E5:F6:07:18",
                    onVerifySafetyKey = { verified = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("chat_header_e2ee_icon", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_privacy_security_banner").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("chat_e2ee_verify_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_safety_number_text").assertIsDisplayed()
        composeTestRule.onNodeWithText("12345 67890 12345 67890 12345 67890").assertIsDisplayed()

        composeTestRule.onNodeWithTag("chat_confirm_verify_key_button").performClick()
        composeTestRule.onNodeWithText("End-to-End Encrypted • Verified • Tap for key details").assertIsDisplayed()
    }

    @Test
    fun directMessagesScreen_displaysE2eeHeaderAndConversationBadges() {
        val conv = Conversation(
            id = "conv_e2ee_ui",
            participantUsername = "elena.design",
            participantName = "Elena Rostova",
            participantAvatarUrl = "",
            isOnline = true,
            lastMessage = "Encrypted preview",
            lastMessageTime = "Now",
            isEncrypted = true
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                DirectMessagesScreen(
                    currentUsername = "creative_user",
                    conversations = listOf(conv),
                    onBack = {},
                    onConversationClick = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("dm_e2ee_header_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("conversation_e2ee_badge_elena.design", useUnmergedTree = true).assertIsDisplayed()
    }
}
