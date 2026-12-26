package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import com.example.data.firestore.FirestoreNotification
import com.example.data.model.Reel
import com.example.data.repository.InstagramRepository
import com.example.notification.FcmNotificationEvent
import com.example.notification.NotificationHelper
import com.example.service.InstagramFirebaseMessagingService
import com.example.ui.viewmodel.InstagramViewModel
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FcmPushNotificationsRobolectricTest {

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
        NotificationHelper.setPreferenceEnabled(context, NotificationHelper.TYPE_COMMENT, true)
        NotificationHelper.setPreferenceEnabled(context, NotificationHelper.TYPE_FOLLOW, true)
        NotificationHelper.setPreferenceEnabled(context, NotificationHelper.TYPE_MESSAGE, true)
        NotificationHelper.syncBlockedSenders(context, emptySet())
    }

    @Test
    fun `notification channels for likes, comments, and direct messages use high importance`() {
        NotificationHelper.createNotificationChannels(context)

        val likesChannel = notificationManager.getNotificationChannel(NotificationHelper.CHANNEL_ID_LIKES)
        assertNotNull(likesChannel)
        assertEquals("Likes & Reactions", likesChannel.name)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, likesChannel.importance)

        val commentsChannel = notificationManager.getNotificationChannel(NotificationHelper.CHANNEL_ID_COMMENTS)
        assertNotNull(commentsChannel)
        assertEquals("Comments & Mentions", commentsChannel.name)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, commentsChannel.importance)

        val messagesChannel = notificationManager.getNotificationChannel(NotificationHelper.CHANNEL_ID_MESSAGES)
        assertNotNull(messagesChannel)
        assertEquals("Direct Messages", messagesChannel.name)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, messagesChannel.importance)
    }

    @Test
    fun `showCommentNotification posts BigTextStyle notification with deep-link intent extras`() {
        val id = NotificationHelper.showCommentNotification(
            context = context,
            author = "sarah_jenkins",
            commentText = "Love the golden hour lighting on this trail!",
            postId = "post_golden_99",
            postImageUrl = "https://example.com/trail.jpg"
        )
        assertTrue(id > 0)

        val posted = Shadows.shadowOf(notificationManager).allNotifications
        assertEquals(1, posted.size)
        val notif = posted.first()
        assertEquals(NotificationHelper.CHANNEL_ID_COMMENTS, notif.channelId)
        assertEquals("💬 New Comment from sarah_jenkins", notif.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertEquals("\"Love the golden hour lighting on this trail!\"", notif.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString())

        val launchedIntent: Intent = Shadows.shadowOf(notif.contentIntent).savedIntent
        assertEquals(NotificationHelper.TYPE_COMMENT, launchedIntent.getStringExtra(NotificationHelper.EXTRA_NOTIFICATION_TYPE))
        assertEquals("post_golden_99", launchedIntent.getStringExtra(NotificationHelper.EXTRA_TARGET_ID))
        assertEquals("sarah_jenkins", launchedIntent.getStringExtra(NotificationHelper.EXTRA_SENDER))
    }

    @Test
    fun `showMessageNotification posts MessagingStyle notification with DM extras`() {
        val id = NotificationHelper.showMessageNotification(
            context = context,
            senderUsername = "elena.design",
            messageText = "Did you export the RAW stills yet?",
            conversationId = "conv_elena_42"
        )
        assertTrue(id > 0)

        val posted = Shadows.shadowOf(notificationManager).allNotifications
        assertEquals(1, posted.size)
        val notif = posted.first()
        assertEquals(NotificationHelper.CHANNEL_ID_MESSAGES, notif.channelId)

        val messagingStyle = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notif)
        assertNotNull("DM notification must use NotificationCompat.MessagingStyle", messagingStyle)
        assertEquals(1, messagingStyle?.messages?.size)
        assertEquals("Did you export the RAW stills yet?", messagingStyle?.messages?.first()?.text?.toString())
        assertEquals("elena.design", messagingStyle?.messages?.first()?.person?.name?.toString())

        val launchedIntent: Intent = Shadows.shadowOf(notif.contentIntent).savedIntent
        assertEquals(NotificationHelper.TYPE_MESSAGE, launchedIntent.getStringExtra(NotificationHelper.EXTRA_NOTIFICATION_TYPE))
        assertEquals("conv_elena_42", launchedIntent.getStringExtra(NotificationHelper.EXTRA_TARGET_ID))
        assertEquals("elena.design", launchedIntent.getStringExtra(NotificationHelper.EXTRA_SENDER))
    }

    @Test
    fun `category preference disables system notification and realtime event for muted comments or messages`() {
        NotificationHelper.setPreferenceEnabled(context, NotificationHelper.TYPE_COMMENT, false)
        NotificationHelper.showCommentNotification(
            context = context,
            author = "alex",
            commentText = "Muted comment",
            postId = "post-1"
        )
        assertTrue(Shadows.shadowOf(notificationManager).allNotifications.isEmpty())

        NotificationHelper.setPreferenceEnabled(context, NotificationHelper.TYPE_MESSAGE, false)
        NotificationHelper.showMessageNotification(
            context = context,
            senderUsername = "alex",
            messageText = "Muted DM",
            conversationId = "conv-1"
        )
        assertTrue(Shadows.shadowOf(notificationManager).allNotifications.isEmpty())
    }

    @Test
    fun `messaging service normalizes incoming payload types and deduplicates recent IDs`() {
        assertEquals(NotificationHelper.TYPE_LIKE, InstagramFirebaseMessagingService.normalizeIncomingType("like"))
        assertEquals(NotificationHelper.TYPE_LIKE, InstagramFirebaseMessagingService.normalizeIncomingType("post_like"))
        assertEquals(NotificationHelper.TYPE_LIKE, InstagramFirebaseMessagingService.normalizeIncomingType("reel_like"))
        assertEquals(NotificationHelper.TYPE_COMMENT, InstagramFirebaseMessagingService.normalizeIncomingType("comment"))
        assertEquals(NotificationHelper.TYPE_COMMENT, InstagramFirebaseMessagingService.normalizeIncomingType("post_comment"))
        assertEquals(NotificationHelper.TYPE_COMMENT, InstagramFirebaseMessagingService.normalizeIncomingType("Reply"))
        assertEquals(NotificationHelper.TYPE_COMMENT, InstagramFirebaseMessagingService.normalizeIncomingType("mention"))
        assertEquals(NotificationHelper.TYPE_MESSAGE, InstagramFirebaseMessagingService.normalizeIncomingType("message"))
        assertEquals(NotificationHelper.TYPE_MESSAGE, InstagramFirebaseMessagingService.normalizeIncomingType("dm"))
        assertEquals(NotificationHelper.TYPE_MESSAGE, InstagramFirebaseMessagingService.normalizeIncomingType("direct_message"))
        assertEquals(NotificationHelper.TYPE_MESSAGE, InstagramFirebaseMessagingService.normalizeIncomingType("chat"))

        val uniqueKey = "dedupe_test_${System.nanoTime()}"
        assertTrue(InstagramFirebaseMessagingService.markHandledIfNew(uniqueKey))
        assertFalse(InstagramFirebaseMessagingService.markHandledIfNew(uniqueKey))
        assertTrue(InstagramFirebaseMessagingService.markHandledIfNew(null))
    }

    @Test
    fun `FirebaseMessagingService handles onNewToken plus comment and direct_message RemoteMessages`() = runBlocking {
        val service = Robolectric.setupService(InstagramFirebaseMessagingService::class.java)

        service.onNewToken("fcm_real_token_device_001")
        assertEquals("fcm_real_token_device_001", NotificationHelper.getSavedFcmToken(context))

        val firstEventDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            NotificationHelper.realtimeEvents.first()
        }
        val commentRemoteMessage = RemoteMessage.Builder("sender123@fcm.googleapis.com")
            .setMessageId("fcm_cmt_msg_${System.nanoTime()}")
            .addData("type", "comment")
            .addData("senderUsername", "priya_lens")
            .addData("commentText", "Color grading on point!")
            .addData("postId", "post_777")
            .addData("notificationId", "notif_cmt_${System.nanoTime()}")
            .build()

        service.onMessageReceived(commentRemoteMessage)

        val commentEvent: FcmNotificationEvent = firstEventDeferred.await()
        assertEquals(NotificationHelper.TYPE_COMMENT, commentEvent.type)
        assertEquals("priya_lens", commentEvent.sender)
        assertEquals("Color grading on point!", commentEvent.body)
        assertEquals("post_777", commentEvent.targetId)
        assertTrue(commentEvent.fromSystemPush)

        val postedAfterComment = Shadows.shadowOf(notificationManager).allNotifications
        assertEquals(1, postedAfterComment.size)
        assertEquals(NotificationHelper.CHANNEL_ID_COMMENTS, postedAfterComment.first().channelId)

        // Duplicate delivery with same notificationId must be ignored
        service.onMessageReceived(commentRemoteMessage)
        assertEquals(1, Shadows.shadowOf(notificationManager).allNotifications.size)

        // Incoming DM RemoteMessage with alias type "direct_message" & "conversationId"
        val dmEventDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            NotificationHelper.realtimeEvents.first()
        }
        val dmRemoteMessage = RemoteMessage.Builder("sender456@fcm.googleapis.com")
            .setMessageId("fcm_dm_msg_${System.nanoTime()}")
            .addData("type", "direct_message")
            .addData("sender", "arjun.travel")
            .addData("messageText", "Meet at Gateway of India at 6am?")
            .addData("conversationId", "conv_arjun_01")
            .addData("messageId", "msg_dedupe_${System.nanoTime()}")
            .build()

        service.onMessageReceived(dmRemoteMessage)

        val dmEvent = dmEventDeferred.await()
        assertEquals(NotificationHelper.TYPE_MESSAGE, dmEvent.type)
        assertEquals("arjun.travel", dmEvent.sender)
        assertEquals("Meet at Gateway of India at 6am?", dmEvent.body)
        assertEquals("conv_arjun_01", dmEvent.targetId)
        assertTrue(dmEvent.fromSystemPush)

        val allPosted = Shadows.shadowOf(notificationManager).allNotifications
        assertEquals(2, allPosted.size)
        val dmNotif = allPosted.last()
        assertEquals(NotificationHelper.CHANNEL_ID_MESSAGES, dmNotif.channelId)
        assertNotNull(NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(dmNotif))

        // Duplicate DM delivery suppressed
        service.onMessageReceived(dmRemoteMessage)
        assertEquals(2, Shadows.shadowOf(notificationManager).allNotifications.size)

        // Incoming Like RemoteMessage
        val likeEventDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            NotificationHelper.realtimeEvents.first()
        }
        val likeRemoteMessage = RemoteMessage.Builder("sender789@fcm.googleapis.com")
            .setMessageId("fcm_like_msg_${System.nanoTime()}")
            .addData("type", "post_like")
            .addData("senderUsername", "alex_adventures")
            .addData("body", "alex_adventures liked your photo")
            .addData("postId", "post_777")
            .addData("notificationId", "notif_like_${System.nanoTime()}")
            .build()

        service.onMessageReceived(likeRemoteMessage)

        val likeEvent = likeEventDeferred.await()
        assertEquals(NotificationHelper.TYPE_LIKE, likeEvent.type)
        assertEquals("alex_adventures", likeEvent.sender)
        assertEquals("post_777", likeEvent.targetId)
        assertEquals(3, Shadows.shadowOf(notificationManager).allNotifications.size)
        assertEquals(
            NotificationHelper.CHANNEL_ID_LIKES,
            Shadows.shadowOf(notificationManager).allNotifications.last().channelId
        )
    }

    @Test
    fun `FirebaseMessagingService suppresses notifications from blocked senders and resolves reelId payloads`() = runBlocking {
        val service = Robolectric.setupService(InstagramFirebaseMessagingService::class.java)

        NotificationHelper.syncBlockedSenders(context, setOf("spam_user"))
        assertTrue(NotificationHelper.isSenderBlocked(context, "SPAM_USER"))

        val blockedMessage = RemoteMessage.Builder("spam@fcm.googleapis.com")
            .setMessageId("fcm_blocked_${System.nanoTime()}")
            .addData("type", "direct_message")
            .addData("senderUsername", "spam_user")
            .addData("messageText", "Unwanted spam message")
            .addData("conversationId", "conv_spam")
            .build()
        service.onMessageReceived(blockedMessage)
        assertTrue(Shadows.shadowOf(notificationManager).allNotifications.isEmpty())

        // Unblocked sender referencing a reelId works cleanly
        val reelEventDeferred = async(start = CoroutineStart.UNDISPATCHED) {
            NotificationHelper.realtimeEvents.first()
        }
        val reelCommentMessage = RemoteMessage.Builder("friend@fcm.googleapis.com")
            .setMessageId("fcm_reel_cmt_${System.nanoTime()}")
            .addData("type", "comment")
            .addData("fromUsername", "kavya_films")
            .addData("commentText", "Smooth gimbal pan!")
            .addData("reelId", "reel_900")
            .build()
        service.onMessageReceived(reelCommentMessage)

        val reelEvent = reelEventDeferred.await()
        assertEquals(NotificationHelper.TYPE_COMMENT, reelEvent.type)
        assertEquals("kavya_films", reelEvent.sender)
        assertEquals("reel_900", reelEvent.targetId)
        assertEquals(1, Shadows.shadowOf(notificationManager).allNotifications.size)
    }

    @Test
    fun `ViewModel deep-links comment, reel comment, and DM FCM banner clicks and suppresses banner when already in active chat`() = runBlocking {
        val repository = InstagramRepository(database = null)
        val viewModel = InstagramViewModel(repository)

        val samplePost = viewModel.posts.value.first()
        viewModel.handleInAppNotificationClick(
            FcmNotificationEvent(
                type = NotificationHelper.TYPE_COMMENT,
                title = "💬 New Comment from sarah",
                body = "Awesome composition!",
                sender = "sarah",
                targetId = samplePost.id
            )
        )
        assertEquals(samplePost.id, viewModel.commentingPost.value?.id)
        viewModel.closeComments()

        val firstConversation = viewModel.conversations.value.first()
        viewModel.handleInAppNotificationClick(
            FcmNotificationEvent(
                type = NotificationHelper.TYPE_MESSAGE,
                title = "✉️ Message from ${firstConversation.participantUsername}",
                body = "Hey! Just pushed the new photos.",
                sender = firstConversation.participantUsername,
                targetId = firstConversation.id
            )
        )
        assertTrue(viewModel.isMessagesOpen.value)
        assertEquals(firstConversation.id, viewModel.activeConversation.value?.id)
        assertNull(viewModel.activeInAppNotification.value)

        // While activeConversation matches incoming DM notification targetId, banner should be suppressed
        NotificationHelper.showMessageNotification(
            context = context,
            senderUsername = firstConversation.participantUsername,
            messageText = "Silent inside open chat",
            conversationId = firstConversation.id
        )
        delay(50)
        assertNull(viewModel.activeInAppNotification.value)

        // A DM from a DIFFERENT conversation DOES show the in-app banner
        NotificationHelper.showMessageNotification(
            context = context,
            senderUsername = "other_sender",
            messageText = "Ping from another chat!",
            conversationId = "conv_other_thread_999"
        )
        delay(50)
        assertNotNull(viewModel.activeInAppNotification.value)
        assertEquals(NotificationHelper.TYPE_MESSAGE, viewModel.activeInAppNotification.value?.type)
        assertEquals("conv_other_thread_999", viewModel.activeInAppNotification.value?.targetId)

        // Test addReelComment and deep-linking comment notification targeting a Reel
        val firstReel: Reel = viewModel.reels.value.first()
        viewModel.handleInAppNotificationClick(
            FcmNotificationEvent(
                type = NotificationHelper.TYPE_COMMENT,
                title = "💬 New Comment from alex",
                body = "Reel comment check",
                sender = "alex",
                targetId = firstReel.id
            )
        )
        assertEquals(firstReel.id, viewModel.commentingReel.value?.id)

        viewModel.addReelComment(firstReel.id, "Clean transitions!")
        assertTrue(
            viewModel.commentingReel.value?.comments?.any { it.text == "Clean transitions!" } == true
        )
        viewModel.closeReelComments()

        // Test liking a Reel updates liked state and deep-linking like/comment taps open the right surface
        val unlikeReel = viewModel.reels.value.first { !it.isLiked }
        viewModel.toggleReelLike(unlikeReel.id)
        assertTrue(viewModel.reels.value.first { it.id == unlikeReel.id }.isLiked)

        // Trigger local test push alert for Like and confirm banner + deep-link tap
        viewModel.triggerTestPushAlert(context, NotificationHelper.TYPE_LIKE)
        delay(50)
        assertEquals(NotificationHelper.TYPE_LIKE, viewModel.activeInAppNotification.value?.type)

        viewModel.handleNotificationTap(
            type = NotificationHelper.TYPE_LIKE,
            targetId = samplePost.id,
            sender = "alex_adventures"
        )
        assertEquals(samplePost.id, viewModel.commentingPost.value?.id)
        viewModel.closeComments()

        viewModel.handleNotificationTap(
            type = NotificationHelper.TYPE_LIKE,
            targetId = firstReel.id,
            sender = "alex_adventures"
        )
        assertEquals(firstReel.id, viewModel.commentingReel.value?.id)
        viewModel.closeReelComments()
    }

    @Test
    fun `FirestoreNotification model normalizes like, comment, and message notification payloads`() {
        assertEquals(FirestoreNotification.TYPE_LIKE, FirestoreNotification.normalizeType("LIKE"))
        assertEquals(FirestoreNotification.TYPE_COMMENT, FirestoreNotification.normalizeType("COMMENT"))
        assertEquals(FirestoreNotification.TYPE_MESSAGE, FirestoreNotification.normalizeType("message"))

        val likePayload = FirestoreNotification(
            id = "notif_like_1",
            recipientId = "uid_bob",
            senderId = "uid_alice",
            senderUsername = "alice",
            type = FirestoreNotification.TYPE_LIKE,
            title = "❤️ New Like",
            body = "alice liked your post",
            targetId = "post_101"
        ).toCreateMap()
        assertFalse(likePayload.containsKey("id"))
        assertEquals("like", likePayload["type"])
        assertEquals("post_101", likePayload["targetId"])

        val commentPayload = FirestoreNotification(
            id = "notif_cmt_1",
            recipientId = "uid_bob",
            senderId = "uid_alice",
            senderUsername = "alice",
            type = FirestoreNotification.TYPE_COMMENT,
            title = "💬 New Comment from alice",
            body = "Love this shot!",
            targetId = "post_101"
        ).toCreateMap()
        assertFalse(commentPayload.containsKey("id"))
        assertEquals("comment", commentPayload["type"])
        assertEquals("Love this shot!", commentPayload["body"])

        val dmPayload = FirestoreNotification(
            id = "notif_1",
            recipientId = "uid_bob",
            senderId = "uid_alice",
            senderUsername = "alice",
            type = FirestoreNotification.TYPE_MESSAGE,
            title = "✉️ Message from alice",
            body = "Check out this shot",
            targetId = "conv_alice_bob"
        ).toCreateMap()

        assertFalse(dmPayload.containsKey("id"))
        assertEquals("message", dmPayload["type"])
        assertEquals("conv_alice_bob", dmPayload["targetId"])
        assertEquals("uid_alice", dmPayload["senderId"])
    }
}
