package com.example.service

import android.util.Log
import com.example.data.firestore.FirestoreNotificationService
import com.example.notification.NotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Collections

class InstagramFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        private const val TAG = "InstagramFCMService"
        private const val MAX_RECENT_IDS = 128

        private val recentlyHandledIds: MutableSet<String> = Collections.synchronizedSet(LinkedHashSet())

        internal fun normalizeIncomingType(rawType: String?): String {
            return when (rawType?.trim()?.lowercase()) {
                "message", "dm", "direct_message", "chat", "msg" -> NotificationHelper.TYPE_MESSAGE
                "comment", "post_comment", "reel_comment", "reply", "mention" -> NotificationHelper.TYPE_COMMENT
                "follow" -> NotificationHelper.TYPE_FOLLOW
                "story_reaction", "story_emoji", "reaction" -> NotificationHelper.TYPE_STORY_REACTION
                "like", "post_like", "reel_like", "liked", "favorite" -> NotificationHelper.TYPE_LIKE
                else -> NotificationHelper.TYPE_LIKE
            }
        }

        internal fun markHandledIfNew(dedupeKey: String?): Boolean {
            if (dedupeKey.isNullOrBlank()) return true
            synchronized(recentlyHandledIds) {
                if (recentlyHandledIds.contains(dedupeKey)) return false
                if (recentlyHandledIds.size >= MAX_RECENT_IDS) {
                    val oldest = recentlyHandledIds.firstOrNull()
                    if (oldest != null) recentlyHandledIds.remove(oldest)
                }
                recentlyHandledIds.add(dedupeKey)
                return true
            }
        }
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "New FCM Token received: $token")
        NotificationHelper.saveFcmToken(applicationContext, token)
        NotificationHelper.syncFcmTopicSubscriptions(applicationContext)

        serviceScope.launch {
            runCatching {
                val service = FirestoreNotificationService.create(applicationContext)
                if (service.isUserSignedIn()) {
                    val prefs = NotificationHelper.getPreferences(applicationContext)
                    service.registerFcmToken(token = token, topics = prefs.enabledTopics())
                }
            }.onFailure { err ->
                Log.w(TAG, "Skipped syncing refreshed FCM token to Firestore: ${err.message}")
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        Log.d(TAG, "FCM message received from: ${remoteMessage.from}")

        val data = remoteMessage.data
        val notification = remoteMessage.notification

        val currentUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        val senderId = data["senderId"]
        if (!currentUid.isNullOrBlank() && senderId == currentUid) {
            Log.d(TAG, "Ignoring self-authored FCM push event.")
            return
        }

        val dedupeKey = data["notificationId"] ?: data["messageId"] ?: data["commentId"] ?: remoteMessage.messageId
        if (!markHandledIfNew(dedupeKey)) {
            Log.d(TAG, "Skipping duplicate FCM push event: $dedupeKey")
            return
        }

        val rawType = data["type"]
            ?: data["notification_type"]
            ?: data["category"]
            ?: data["event"]
        val type = normalizeIncomingType(rawType)
        val sender = data["sender"]
            ?: data["senderUsername"]
            ?: data["senderName"]
            ?: data["fromUsername"]
            ?: data["author"]
            ?: data["username"]
            ?: "Someone"
        if (NotificationHelper.isSenderBlocked(applicationContext, sender)) {
            Log.d(TAG, "Suppressing FCM push event from blocked user: $sender")
            return
        }

        val emoji = data["emoji"]?.trim()?.takeIf { it.isNotBlank() } ?: "❤️"
        val title = notification?.title
            ?: data["title"]
            ?: when (type) {
                NotificationHelper.TYPE_LIKE -> "❤️ New Like"
                NotificationHelper.TYPE_COMMENT -> "💬 New Comment from $sender"
                NotificationHelper.TYPE_FOLLOW -> "👤 New Follower"
                NotificationHelper.TYPE_MESSAGE -> "✉️ Message from $sender"
                NotificationHelper.TYPE_STORY_REACTION -> "$emoji Story Reaction from $sender"
                else -> "New notification"
            }

        val body = notification?.body
            ?: data["commentText"]
            ?: data["messageText"]
            ?: data["text"]
            ?: data["body"]
            ?: data["message"]
            ?: when (type) {
                NotificationHelper.TYPE_LIKE -> "$sender liked your post."
                NotificationHelper.TYPE_COMMENT -> "$sender commented on your post."
                NotificationHelper.TYPE_FOLLOW -> "$sender started following you."
                NotificationHelper.TYPE_MESSAGE -> "$sender sent you a direct message."
                NotificationHelper.TYPE_STORY_REACTION -> "$sender reacted $emoji to your story."
                else -> "You have a new update on InstaIndi"
            }

        val targetId = data["targetId"]
            ?: when (type) {
                NotificationHelper.TYPE_MESSAGE -> data["conversationId"] ?: data["postId"] ?: data["reelId"] ?: data["storyId"]
                NotificationHelper.TYPE_COMMENT -> data["postId"] ?: data["reelId"] ?: data["storyId"] ?: data["conversationId"]
                NotificationHelper.TYPE_STORY_REACTION -> data["storyId"] ?: data["postId"] ?: data["reelId"]
                else -> data["postId"] ?: data["reelId"] ?: data["storyId"] ?: data["conversationId"]
            }
            ?: sender
        val senderAvatarUrl = data["senderAvatarUrl"] ?: ""
        val postImageUrl = data["targetPostImageUrl"] ?: data["postImageUrl"]

        Log.d(TAG, "Dispatching FCM alert: type=$type, title=$title, sender=$sender, targetId=$targetId")

        NotificationHelper.showNotification(
            context = applicationContext,
            type = type,
            title = title,
            body = body,
            targetId = targetId,
            sender = sender,
            senderAvatarUrl = senderAvatarUrl,
            postImageUrl = postImageUrl,
            emitInAppBanner = true,
            fromSystemPush = true
        )
    }
}
