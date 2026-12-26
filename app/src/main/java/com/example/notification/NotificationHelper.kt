package com.example.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

data class FcmNotificationEvent(
    val id: String = "fcm_${UUID.randomUUID().toString().replace("-", "").take(10)}",
    val type: String,
    val title: String,
    val body: String,
    val sender: String,
    val targetId: String? = null,
    val senderAvatarUrl: String = "",
    val postImageUrl: String? = null,
    val fromSystemPush: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

data class NotificationPreferences(
    val likesEnabled: Boolean = true,
    val commentsEnabled: Boolean = true,
    val followsEnabled: Boolean = true,
    val messagesEnabled: Boolean = true
) {
    fun enabledTopics(): List<String> = buildList {
        if (likesEnabled) add("likes")
        if (commentsEnabled) add("comments")
        if (followsEnabled) add("follows")
        if (messagesEnabled) add("messages")
    }
}

object NotificationHelper {

    private const val TAG = "NotificationHelper"
    private const val PREFS_NAME = "fcm_notification_prefs"
    private const val KEY_FCM_TOKEN = "key_fcm_token"
    private const val KEY_PREF_LIKES = "key_pref_likes"
    private const val KEY_PREF_COMMENTS = "key_pref_comments"
    private const val KEY_PREF_FOLLOWS = "key_pref_follows"
    private const val KEY_PREF_MESSAGES = "key_pref_messages"
    private const val KEY_BLOCKED_SENDERS = "key_blocked_senders"

    const val CHANNEL_ID_LIKES = "ig_channel_likes"
    const val CHANNEL_ID_COMMENTS = "ig_channel_comments"
    const val CHANNEL_ID_FOLLOWS = "ig_channel_follows"
    const val CHANNEL_ID_MESSAGES = "ig_channel_messages"

    const val TOPIC_LIKES = "likes"
    const val TOPIC_COMMENTS = "comments"
    const val TOPIC_FOLLOWS = "follows"
    const val TOPIC_MESSAGES = "messages"

    const val EXTRA_NOTIFICATION_TYPE = "extra_notification_type"
    const val EXTRA_TARGET_ID = "extra_target_id"
    const val EXTRA_SENDER = "extra_sender"

    const val TYPE_LIKE = "like"
    const val TYPE_COMMENT = "comment"
    const val TYPE_FOLLOW = "follow"
    const val TYPE_MESSAGE = "message"
    const val TYPE_STORY_REACTION = "story_reaction"

    private val notificationIdCounter = AtomicInteger(1000)

    private val _realtimeEvents = MutableSharedFlow<FcmNotificationEvent>(extraBufferCapacity = 32)
    val realtimeEvents: SharedFlow<FcmNotificationEvent> = _realtimeEvents.asSharedFlow()

    fun emitRealtimeEvent(event: FcmNotificationEvent) {
        _realtimeEvents.tryEmit(event)
    }

    fun getPreferences(context: Context): NotificationPreferences {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return NotificationPreferences(
            likesEnabled = prefs.getBoolean(KEY_PREF_LIKES, true),
            commentsEnabled = prefs.getBoolean(KEY_PREF_COMMENTS, true),
            followsEnabled = prefs.getBoolean(KEY_PREF_FOLLOWS, true),
            messagesEnabled = prefs.getBoolean(KEY_PREF_MESSAGES, true)
        )
    }

    fun setPreferenceEnabled(context: Context, type: String, enabled: Boolean): NotificationPreferences {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val normalized = type.lowercase()
        val key = when (normalized) {
            TYPE_LIKE -> KEY_PREF_LIKES
            TYPE_COMMENT -> KEY_PREF_COMMENTS
            TYPE_FOLLOW -> KEY_PREF_FOLLOWS
            TYPE_MESSAGE -> KEY_PREF_MESSAGES
            else -> return getPreferences(context)
        }
        prefs.edit().putBoolean(key, enabled).apply()
        val topic = when (normalized) {
            TYPE_LIKE -> TOPIC_LIKES
            TYPE_COMMENT -> TOPIC_COMMENTS
            TYPE_FOLLOW -> TOPIC_FOLLOWS
            TYPE_MESSAGE -> TOPIC_MESSAGES
            else -> null
        }
        if (topic != null) {
            updateTopicSubscription(topic, enabled)
        }
        return getPreferences(context)
    }

    fun syncBlockedSenders(context: Context, blockedUsernames: Set<String>) {
        val normalized = blockedUsernames
            .map { it.trim().removePrefix("@").lowercase() }
            .filter { it.isNotBlank() }
            .toSet()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putStringSet(KEY_BLOCKED_SENDERS, normalized).apply()
    }

    fun isSenderBlocked(context: Context, sender: String?): Boolean {
        val clean = sender?.trim()?.removePrefix("@")?.lowercase().orEmpty()
        if (clean.isBlank()) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val blocked = prefs.getStringSet(KEY_BLOCKED_SENDERS, emptySet()) ?: emptySet()
        return blocked.contains(clean)
    }

    fun isCategoryEnabled(context: Context, type: String): Boolean {
        val prefs = getPreferences(context)
        return when (type.lowercase()) {
            TYPE_LIKE, TYPE_STORY_REACTION -> prefs.likesEnabled
            TYPE_COMMENT -> prefs.commentsEnabled
            TYPE_FOLLOW -> prefs.followsEnabled
            TYPE_MESSAGE -> prefs.messagesEnabled
            else -> true
        }
    }

    fun syncFcmTopicSubscriptions(context: Context) {
        val prefs = getPreferences(context)
        updateTopicSubscription(TOPIC_LIKES, prefs.likesEnabled)
        updateTopicSubscription(TOPIC_COMMENTS, prefs.commentsEnabled)
        updateTopicSubscription(TOPIC_FOLLOWS, prefs.followsEnabled)
        updateTopicSubscription(TOPIC_MESSAGES, prefs.messagesEnabled)
    }

    private fun updateTopicSubscription(topic: String, subscribe: Boolean) {
        runCatching {
            val messaging = FirebaseMessaging.getInstance()
            if (subscribe) {
                messaging.subscribeToTopic(topic)
            } else {
                messaging.unsubscribeFromTopic(topic)
            }
        }.onFailure { e ->
            Log.d(TAG, "Skipped FCM topic subscription ($topic=$subscribe): ${e.message}")
        }
    }

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return

            val likesChannel = NotificationChannel(
                CHANNEL_ID_LIKES,
                "Likes & Reactions",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when someone likes your photos, videos, or reels"
                enableLights(true)
                lightColor = Color.rgb(225, 48, 108)
                enableVibration(true)
                setShowBadge(true)
            }

            val commentsChannel = NotificationChannel(
                CHANNEL_ID_COMMENTS,
                "Comments & Mentions",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when someone comments on your post or mentions you"
                enableLights(true)
                lightColor = Color.rgb(88, 81, 219)
                enableVibration(true)
                setShowBadge(true)
            }

            val followsChannel = NotificationChannel(
                CHANNEL_ID_FOLLOWS,
                "New Followers",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when someone starts following your profile"
                enableLights(true)
                lightColor = Color.rgb(76, 175, 80)
                enableVibration(true)
                setShowBadge(true)
            }

            val messagesChannel = NotificationChannel(
                CHANNEL_ID_MESSAGES,
                "Direct Messages",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts for incoming direct messages and private chats"
                enableLights(true)
                lightColor = Color.rgb(0, 149, 246)
                enableVibration(true)
                setShowBadge(true)
            }

            notificationManager.createNotificationChannels(
                listOf(likesChannel, commentsChannel, followsChannel, messagesChannel)
            )
            Log.d(TAG, "Notification channels initialized successfully.")
        }
    }

    fun saveFcmToken(context: Context, token: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_FCM_TOKEN, token).apply()
        Log.d(TAG, "Saved FCM Token: $token")
    }

    fun getSavedFcmToken(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_FCM_TOKEN, null)
    }

    fun fetchFcmToken(
        context: Context,
        forceRefresh: Boolean = false,
        onTokenReceived: (String?) -> Unit
    ) {
        val cached = getSavedFcmToken(context)
        if (!forceRefresh && !cached.isNullOrBlank() && !cached.startsWith("fcm_token_preview_")) {
            onTokenReceived(cached)
            return
        }

        try {
            FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                if (task.isSuccessful && task.result != null) {
                    val token = task.result
                    saveFcmToken(context, token)
                    onTokenReceived(token)
                } else {
                    Log.w(TAG, "Fetching FCM registration token failed", task.exception)
                    val fallbackToken = cached
                        ?: "fcm_token_preview_${Build.BOARD.hashCode().toString(16)}_${System.currentTimeMillis() % 100000}"
                    saveFcmToken(context, fallbackToken)
                    onTokenReceived(fallbackToken)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "FirebaseMessaging.getInstance error: ${e.message}")
            val fallbackToken = cached
                ?: "fcm_token_preview_${System.currentTimeMillis() % 100000}"
            saveFcmToken(context, fallbackToken)
            onTokenReceived(fallbackToken)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun showNotification(
        context: Context,
        type: String,
        title: String,
        body: String,
        targetId: String? = null,
        sender: String? = null,
        senderAvatarUrl: String = "",
        postImageUrl: String? = null,
        emitInAppBanner: Boolean = true,
        fromSystemPush: Boolean = false
    ): Int {
        createNotificationChannels(context)

        val normalizedType = type.lowercase()
        val channelId = when (normalizedType) {
            TYPE_LIKE, TYPE_STORY_REACTION -> CHANNEL_ID_LIKES
            TYPE_COMMENT -> CHANNEL_ID_COMMENTS
            TYPE_FOLLOW -> CHANNEL_ID_FOLLOWS
            TYPE_MESSAGE -> CHANNEL_ID_MESSAGES
            else -> CHANNEL_ID_LIKES
        }

        if (emitInAppBanner && isCategoryEnabled(context, normalizedType)) {
            emitRealtimeEvent(
                FcmNotificationEvent(
                    type = normalizedType,
                    title = title,
                    body = body,
                    sender = sender ?: "Someone",
                    targetId = targetId,
                    senderAvatarUrl = senderAvatarUrl,
                    postImageUrl = postImageUrl,
                    fromSystemPush = fromSystemPush
                )
            )
        }

        val notificationId = notificationIdCounter.incrementAndGet()
        if (!isCategoryEnabled(context, normalizedType)) {
            Log.d(TAG, "Notification category '$normalizedType' muted by user preference.")
            return notificationId
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NOTIFICATION_TYPE, normalizedType)
            if (targetId != null) putExtra(EXTRA_TARGET_ID, targetId)
            if (sender != null) putExtra(EXTRA_SENDER, sender)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val category = when (normalizedType) {
            TYPE_MESSAGE -> NotificationCompat.CATEGORY_MESSAGE
            TYPE_COMMENT, TYPE_FOLLOW, TYPE_STORY_REACTION -> NotificationCompat.CATEGORY_SOCIAL
            TYPE_LIKE -> NotificationCompat.CATEGORY_EVENT
            else -> NotificationCompat.CATEGORY_SOCIAL
        }

        val accentColor = when (normalizedType) {
            TYPE_FOLLOW -> Color.rgb(76, 175, 80)
            TYPE_COMMENT -> Color.rgb(88, 81, 219)
            TYPE_MESSAGE -> Color.rgb(0, 149, 246)
            else -> Color.rgb(225, 48, 108)
        }

        val groupKey = "ig_${normalizedType}_${targetId ?: sender ?: "general"}"

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(category)
            .setAutoCancel(true)
            .setColor(accentColor)
            .setGroup(groupKey)
            .setContentIntent(pendingIntent)

        if (normalizedType == TYPE_MESSAGE) {
            val senderLabel = sender?.ifBlank { "Member" } ?: "Member"
            val senderPerson = Person.Builder()
                .setName(senderLabel)
                .setKey(senderLabel)
                .build()
            val mePerson = Person.Builder()
                .setName("You")
                .setKey("me")
                .build()
            builder.setStyle(
                NotificationCompat.MessagingStyle(mePerson)
                    .addMessage(body, System.currentTimeMillis(), senderPerson)
            )
        } else {
            builder.setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(body)
            )
        }

        if (hasNotificationPermission(context)) {
            try {
                NotificationManagerCompat.from(context).notify(notificationId, builder.build())
                Log.d(TAG, "Notification posted: $title | $body [ID: $notificationId, Type: $normalizedType]")
            } catch (e: SecurityException) {
                Log.e(TAG, "SecurityException posting notification: ${e.message}")
            }
        } else {
            Log.w(TAG, "POST_NOTIFICATIONS permission not granted. System notification skipped.")
        }

        return notificationId
    }

    fun showLikeNotification(
        context: Context,
        author: String,
        postCaption: String,
        postId: String = "post-1",
        postImageUrl: String? = null,
        senderAvatarUrl: String = ""
    ): Int {
        val snippet = if (postCaption.isNotBlank()) " on: \"$postCaption\"" else ""
        return showNotification(
            context = context,
            type = TYPE_LIKE,
            title = "❤️ New Like",
            body = "$author liked your post$snippet",
            targetId = postId,
            sender = author,
            senderAvatarUrl = senderAvatarUrl,
            postImageUrl = postImageUrl
        )
    }

    fun showCommentNotification(
        context: Context,
        author: String,
        commentText: String,
        postId: String = "post-1",
        postImageUrl: String? = null,
        senderAvatarUrl: String = ""
    ): Int {
        return showNotification(
            context = context,
            type = TYPE_COMMENT,
            title = "💬 New Comment from $author",
            body = "\"$commentText\"",
            targetId = postId,
            sender = author,
            senderAvatarUrl = senderAvatarUrl,
            postImageUrl = postImageUrl
        )
    }

    fun showFollowNotification(
        context: Context,
        followerUsername: String,
        displayName: String = followerUsername,
        userId: String = followerUsername
    ): Int {
        val label = displayName.ifBlank { followerUsername }
        return showNotification(
            context = context,
            type = TYPE_FOLLOW,
            title = "👤 New Follower",
            body = "$label (@$followerUsername) started following you.",
            targetId = followerUsername.ifBlank { userId },
            sender = followerUsername
        )
    }

    fun showMessageNotification(
        context: Context,
        senderUsername: String,
        messageText: String,
        conversationId: String = "conv-sarah",
        senderAvatarUrl: String = ""
    ): Int {
        return showNotification(
            context = context,
            type = TYPE_MESSAGE,
            title = "✉️ Message from $senderUsername",
            body = messageText,
            targetId = conversationId,
            sender = senderUsername,
            senderAvatarUrl = senderAvatarUrl
        )
    }

    fun showStoryReactionNotification(
        context: Context,
        reactorUsername: String,
        emoji: String,
        storyId: String,
        storyThumbnailUrl: String? = null,
        emitInAppBanner: Boolean = true
    ): Int {
        val cleanEmoji = emoji.trim().ifBlank { "❤️" }
        val cleanReactor = reactorUsername.trim().ifBlank { "Someone" }
        return showNotification(
            context = context,
            type = TYPE_STORY_REACTION,
            title = "$cleanEmoji Story Reaction from $cleanReactor",
            body = "$cleanReactor reacted $cleanEmoji to your story",
            targetId = storyId,
            sender = cleanReactor,
            postImageUrl = storyThumbnailUrl,
            emitInAppBanner = emitInAppBanner
        )
    }
}
