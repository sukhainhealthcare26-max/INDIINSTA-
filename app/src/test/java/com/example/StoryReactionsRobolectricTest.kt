package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.firestore.FirestoreNotification
import com.example.data.firestore.FirestoreStoryReaction
import com.example.data.model.ActivityItem
import com.example.data.model.ActivityType
import com.example.data.model.Story
import com.example.data.model.StoryReaction
import com.example.data.repository.InstagramRepository
import com.example.notification.FcmNotificationEvent
import com.example.notification.NotificationHelper
import com.example.service.InstagramFirebaseMessagingService
import com.example.ui.components.StoryViewerOverlay
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.InstagramViewModel
import com.example.ui.viewmodel.StoryReactionSyncState
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class StoryReactionsRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var notificationManager: NotificationManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val app = context as Application
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancelAll()
        NotificationHelper.setPreferenceEnabled(context, NotificationHelper.TYPE_LIKE, true)
        NotificationHelper.syncBlockedSenders(context, emptySet())
    }

    @Test
    fun `FirestoreStoryReaction and FirestoreNotification produce schema-aligned payloads without id`() {
        val reaction = FirestoreStoryReaction(
            id = "sreact_123",
            storyId = "story_sarah",
            storyAuthorId = "user_sarah",
            storyAuthorUsername = "sarah",
            senderId = "uid_alex",
            senderUsername = "alex",
            senderAvatarUrl = "https://example.com/alex.jpg",
            emoji = "🔥"
        )
        val map = reaction.toCreateMap()
        assertFalse(map.containsKey("id"))
        assertEquals("story_sarah", map["storyId"])
        assertEquals("user_sarah", map["storyAuthorId"])
        assertEquals("sarah", map["storyAuthorUsername"])
        assertEquals("uid_alex", map["senderId"])
        assertEquals("alex", map["senderUsername"])
        assertEquals("🔥", map["emoji"])
        assertNotNull(map["createdAt"])

        assertEquals(
            FirestoreNotification.TYPE_STORY_REACTION,
            FirestoreNotification.normalizeType("STORY_REACTION")
        )
        val notifMap = FirestoreNotification(
            id = "notif_sr_1",
            recipientId = "user_sarah",
            senderId = "uid_alex",
            senderUsername = "alex",
            type = FirestoreNotification.TYPE_STORY_REACTION,
            title = "🔥 Story Reaction from alex",
            body = "alex reacted 🔥 to your story",
            targetId = "story_sarah"
        ).toCreateMap()
        assertEquals("story_reaction", notifMap["type"])
        assertEquals("story_sarah", notifMap["targetId"])
        assertFalse(notifMap.containsKey("id"))
    }

    @Test
    fun `NotificationHelper and FCM service handle story_reaction notifications and suppress blocked senders`() = runBlocking {
        val notifId = NotificationHelper.showStoryReactionNotification(
            context = context,
            reactorUsername = "priya_lens",
            emoji = "🔥",
            storyId = "story-alex",
            storyThumbnailUrl = "https://example.com/story.jpg"
        )
        assertTrue(notifId > 0)

        val posted = Shadows.shadowOf(notificationManager).allNotifications
        assertEquals(1, posted.size)
        val systemNotif = posted.first()
        assertEquals(NotificationHelper.CHANNEL_ID_LIKES, systemNotif.channelId)
        assertEquals(
            "🔥 Story Reaction from priya_lens",
            systemNotif.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        )
        assertEquals(
            "priya_lens reacted 🔥 to your story",
            systemNotif.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        )

        val launchedIntent: Intent = Shadows.shadowOf(systemNotif.contentIntent).savedIntent
        assertEquals(
            NotificationHelper.TYPE_STORY_REACTION,
            launchedIntent.getStringExtra(NotificationHelper.EXTRA_NOTIFICATION_TYPE)
        )
        assertEquals("story-alex", launchedIntent.getStringExtra(NotificationHelper.EXTRA_TARGET_ID))

        // FCM service parses story_reaction payload and respects blocked-sender filter
        val service = Robolectric.setupService(InstagramFirebaseMessagingService::class.java)
        val eventDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            NotificationHelper.realtimeEvents.first()
        }
        val remoteMessage = RemoteMessage.Builder("sender@fcm.googleapis.com")
            .setMessageId("fcm_sreact_${System.nanoTime()}")
            .addData("type", "story_reaction")
            .addData("senderUsername", "kabir_frames")
            .addData("emoji", "👏")
            .addData("storyId", "story-mia")
            .build()
        service.onMessageReceived(remoteMessage)

        val event: FcmNotificationEvent = eventDeferred.await()
        assertEquals(NotificationHelper.TYPE_STORY_REACTION, event.type)
        assertEquals("kabir_frames", event.sender)
        assertEquals("story-mia", event.targetId)
        assertEquals(2, Shadows.shadowOf(notificationManager).allNotifications.size)

        // Blocked sender suppressed cleanly
        NotificationHelper.syncBlockedSenders(context, setOf("blocked_reactor"))
        val blockedMsg = RemoteMessage.Builder("blocked@fcm.googleapis.com")
            .setMessageId("fcm_sreact_blocked_${System.nanoTime()}")
            .addData("type", "story_reaction")
            .addData("senderUsername", "blocked_reactor")
            .addData("emoji", "❤️")
            .addData("storyId", "story-mia")
            .build()
        service.onMessageReceived(blockedMsg)
        assertEquals(2, Shadows.shadowOf(notificationManager).allNotifications.size)
    }

    @Test
    fun `ViewModel records quick story emoji reactions, hides blocked senders, and deep-links story_reaction alerts`() {
        val repo = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repo)
        val targetStory = viewModel.stories.value.first { !it.isOwnStory }

        viewModel.sendStoryReaction(targetStory.username, targetStory.id, "🔥")
        viewModel.sendStoryReaction(targetStory.username, targetStory.id, "❤️")

        val reactions = viewModel.storyReactionsByStoryId.value[targetStory.id].orEmpty()
        assertEquals(2, reactions.size)
        assertEquals("❤️", reactions.first().emoji)
        assertEquals("🔥", reactions.last().emoji)

        // Cloud/FCM story_reaction notification click opens the target active story
        viewModel.handleInAppNotificationClick(
            FcmNotificationEvent(
                type = NotificationHelper.TYPE_STORY_REACTION,
                title = "🔥 Story Reaction from sarah",
                body = "sarah reacted 🔥 to your story",
                sender = "sarah",
                targetId = targetStory.id
            )
        )
        assertEquals(targetStory.id, viewModel.selectedStory.value?.id)
        viewModel.closeStory()

        // Activity feed item referencing a story also opens the target story
        viewModel.handleActivityClick(
            ActivityItem(
                id = "act_story_1",
                username = "alex",
                userAvatarUrl = "",
                actionText = "reacted 👏 to your story",
                timeAgo = "Just now",
                section = "Today",
                type = ActivityType.LIKE,
                targetId = targetStory.id
            )
        )
        assertEquals(targetStory.id, viewModel.selectedStory.value?.id)

        // Blocking a user hides their stored story reactions
        repo.addLocalStoryReaction(
            StoryReaction(
                id = "sreact_block_test",
                storyId = targetStory.id,
                senderUsername = "spammer_x",
                emoji = "😂"
            )
        )
        assertTrue(viewModel.storyReactionsByStoryId.value[targetStory.id].orEmpty().any { it.senderUsername == "spammer_x" })
        viewModel.blockUser("spammer_x")
        assertFalse(viewModel.storyReactionsByStoryId.value[targetStory.id].orEmpty().any { it.senderUsername == "spammer_x" })
    }

    @Test
    fun `StoryViewerOverlay renders quick emoji bar, triggers callback, burst animation, and summary chips`() {
        val story = Story(
            id = "story_ui_1",
            username = "sarah",
            avatarUrl = "",
            storyImageUrl = "https://example.com/photo.jpg",
            storyCaption = "Golden hour views"
        )
        var reactionsMap by mutableStateOf<Map<String, List<StoryReaction>>>(emptyMap())
        val sentReactions = mutableListOf<Triple<String, String, String>>()

        composeTestRule.setContent {
            MyApplicationTheme {
                StoryViewerOverlay(
                    stories = listOf(story),
                    initialIndex = 0,
                    onClose = {},
                    onStorySeen = {},
                    onSendStoryReaction = { username, storyId, emoji ->
                        sentReactions.add(Triple(username, storyId, emoji))
                        val existing = reactionsMap[storyId].orEmpty()
                        reactionsMap = mapOf(
                            storyId to listOf(
                                StoryReaction(
                                    id = "r_${existing.size + 1}",
                                    storyId = storyId,
                                    storyAuthorUsername = username,
                                    senderUsername = "your_username",
                                    emoji = emoji,
                                    syncedToCloud = true
                                )
                            ) + existing
                        )
                    },
                    storyReactionsMap = reactionsMap,
                    reactionSyncState = StoryReactionSyncState.Synced
                )
            }
        }

        composeTestRule.onNodeWithTag("story_quick_reactions_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("story_reaction_🔥").assertIsDisplayed().performClick()

        assertEquals(1, sentReactions.size)
        assertEquals(Triple("sarah", "story_ui_1", "🔥"), sentReactions.first())

        composeTestRule.onNodeWithTag("story_reactions_summary").assertIsDisplayed()
        composeTestRule.onNodeWithTag("story_reaction_count_🔥").assertIsDisplayed()
        composeTestRule.onNodeWithText("your_username 🔥 ☁️").assertIsDisplayed()

        // Tapping another quick emoji increments summary chips
        composeTestRule.onNodeWithTag("story_reaction_👏").performClick()
        assertEquals(2, sentReactions.size)
        composeTestRule.onNodeWithTag("story_reaction_count_👏").assertIsDisplayed()
    }
}
