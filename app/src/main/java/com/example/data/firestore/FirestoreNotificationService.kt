package com.example.data.firestore

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

@Keep
@IgnoreExtraProperties
data class FirestoreNotification(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val senderId: String = "",
    val senderUsername: String = "",
    val senderAvatarUrl: String = "",
    val type: String = TYPE_LIKE,
    val title: String = "",
    val body: String = "",
    val targetId: String = "",
    val targetPostImageUrl: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    companion object {
        const val TYPE_LIKE = "like"
        const val TYPE_COMMENT = "comment"
        const val TYPE_FOLLOW = "follow"
        const val TYPE_MESSAGE = "message"
        const val TYPE_STORY_REACTION = "story_reaction"
        val ALLOWED_TYPES = setOf(TYPE_LIKE, TYPE_COMMENT, TYPE_FOLLOW, TYPE_MESSAGE, TYPE_STORY_REACTION)

        fun normalizeType(raw: String): String {
            val lower = raw.trim().lowercase()
            return if (ALLOWED_TYPES.contains(lower)) lower else TYPE_LIKE
        }
    }

    /**
     * Write payload matching /users/{userId}/notifications/{notificationId} rules.
     * Deliberately excludes @DocumentId "id".
     */
    fun toCreateMap(): Map<String, Any?> = mapOf(
        "recipientId" to recipientId.trim().take(128),
        "senderId" to senderId.trim().take(128),
        "senderUsername" to senderUsername.trim().ifBlank { "member" }.take(60),
        "senderAvatarUrl" to senderAvatarUrl.trim().take(1000),
        "type" to normalizeType(type),
        "title" to title.trim().ifBlank { "New Notification" }.take(120),
        "body" to body.trim().ifBlank { "New update on InstaIndi" }.take(500),
        "targetId" to targetId.trim().take(128),
        "targetPostImageUrl" to targetPostImageUrl.trim().take(1000),
        "read" to read,
        "createdAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FcmTokenRegistration(
    @DocumentId val id: String = "",
    val token: String = "",
    val platform: String = "android",
    val topics: List<String> = listOf("likes", "comments", "follows", "messages"),
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    /**
     * Write payload matching /users/{userId}/fcmTokens/{tokenId} rules.
     * Deliberately excludes @DocumentId "id".
     */
    fun toWriteMap(): Map<String, Any?> = mapOf(
        "token" to token.trim().take(1024),
        "platform" to "android",
        "topics" to topics.filter { it.isNotBlank() }.distinct().take(10),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

class FirestoreNotificationService(
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val TAG = "FirestoreNotifService"
        private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")

        fun isValidId(id: String): Boolean {
            return id.isNotBlank() && id.length <= 128 && VALID_ID_REGEX.matches(id)
        }

        fun canonicalTokenDocId(token: String): String {
            val hash = token.trim().hashCode().toUInt().toString(16)
            return "android_$hash"
        }

        fun create(context: Context): FirestoreNotificationService {
            val databaseId = context.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            return FirestoreNotificationService(db)
        }
    }

    private val auth get() = Firebase.auth

    fun currentUserId(): String? = auth.currentUser?.uid

    fun isUserSignedIn(): Boolean = auth.currentUser != null

    /**
     * Registers or updates the device's FCM registration token & subscribed alert topics
     * under /users/{uid}/fcmTokens/{tokenId}.
     */
    suspend fun registerFcmToken(
        token: String,
        topics: List<String> = listOf("likes", "comments", "follows", "messages")
    ): Result<Unit> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("Sign in with Google to sync FCM token."))
        val cleanToken = token.trim()
        if (cleanToken.isBlank() || !isValidId(uid)) {
            return Result.failure(IllegalArgumentException("Invalid UID or empty FCM token."))
        }
        val docId = canonicalTokenDocId(cleanToken)
        val docRef = firestore.collection("users")
            .document(uid)
            .collection("fcmTokens")
            .document(docId)
        val path = docRef.path

        return try {
            val registration = FcmTokenRegistration(
                id = docId,
                token = cleanToken,
                platform = "android",
                topics = topics
            )
            docRef.set(registration.toWriteMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val wrapped = try {
                handleFirestoreError(e, OperationType.WRITE, path)
            } catch (logged: RuntimeException) {
                logged
            }
            Result.failure(wrapped)
        } catch (e: Exception) {
            Log.e(TAG, "Failed registering FCM token at $path: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Real-time snapshot stream of notifications in /users/{uid}/notifications ordered newest first.
     */
    fun observeNotifications(limitCount: Long = 50L): Flow<Result<List<FirestoreNotification>>> {
        val uid = currentUserId()
            ?: return flowOf(Result.failure(IllegalStateException("Sign in with Google to stream live notifications.")))
        if (!isValidId(uid)) {
            return flowOf(Result.failure(IllegalArgumentException("Invalid UID")))
        }
        val path = "users/$uid/notifications"
        return firestore.collection("users")
            .document(uid)
            .collection("notifications")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limitCount)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.documents.mapNotNull { doc ->
                    val senderUsername = doc.getString("senderUsername") ?: return@mapNotNull null
                    val type = doc.getString("type") ?: FirestoreNotification.TYPE_LIKE
                    val title = doc.getString("title") ?: ""
                    val body = doc.getString("body") ?: ""
                    val createdAt = doc.getTimestamp(
                        "createdAt",
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    FirestoreNotification(
                        id = doc.id,
                        recipientId = doc.getString("recipientId") ?: uid,
                        senderId = doc.getString("senderId") ?: "",
                        senderUsername = senderUsername,
                        senderAvatarUrl = doc.getString("senderAvatarUrl") ?: "",
                        type = FirestoreNotification.normalizeType(type),
                        title = title,
                        body = body,
                        targetId = doc.getString("targetId") ?: "",
                        targetPostImageUrl = doc.getString("targetPostImageUrl") ?: "",
                        read = doc.getBoolean("read") ?: false,
                        createdAt = createdAt
                    )
                }
                Result.success(list)
            }
            .catch { error ->
                if (error is CancellationException) throw error
                val wrapped = try {
                    handleFirestoreError(error, OperationType.LIST, path)
                } catch (logged: RuntimeException) {
                    logged
                }
                emit(Result.failure(wrapped))
            }
    }

    /**
     * Publishes a real-time notification event for a like, comment, or follow to /users/{recipientId}/notifications.
     */
    suspend fun sendNotificationEvent(
        recipientId: String,
        senderUsername: String,
        senderAvatarUrl: String,
        type: String,
        title: String,
        body: String,
        targetId: String = "",
        targetPostImageUrl: String = "",
        notificationId: String = "notif_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    ): Result<String> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("Sign in with Google before dispatching notification events."))
        val cleanRecipient = recipientId.trim()
        if (!isValidId(cleanRecipient) || !isValidId(notificationId)) {
            return Result.failure(IllegalArgumentException("Invalid notification target or ID."))
        }
        val docRef = firestore.collection("users")
            .document(cleanRecipient)
            .collection("notifications")
            .document(notificationId)
        val path = docRef.path

        return try {
            val event = FirestoreNotification(
                id = notificationId,
                recipientId = cleanRecipient,
                senderId = uid,
                senderUsername = senderUsername,
                senderAvatarUrl = senderAvatarUrl,
                type = FirestoreNotification.normalizeType(type),
                title = title,
                body = body,
                targetId = targetId,
                targetPostImageUrl = targetPostImageUrl,
                read = false
            )
            docRef.set(event.toCreateMap()).await()
            Result.success(notificationId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val wrapped = try {
                handleFirestoreError(e, OperationType.CREATE, path)
            } catch (logged: RuntimeException) {
                logged
            }
            Result.failure(wrapped)
        } catch (e: Exception) {
            Log.e(TAG, "Failed sending notification event at $path: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("User must be signed in."))
        if (!isValidId(uid) || !isValidId(notificationId)) {
            return Result.failure(IllegalArgumentException("Invalid notification ID."))
        }
        val docRef = firestore.collection("users")
            .document(uid)
            .collection("notifications")
            .document(notificationId)
        val path = docRef.path
        return try {
            docRef.update("read", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val wrapped = try {
                handleFirestoreError(e, OperationType.UPDATE, path)
            } catch (logged: RuntimeException) {
                logged
            }
            Result.failure(wrapped)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(unreadIds: List<String>): Result<Unit> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("User must be signed in."))
        val validIds = unreadIds.filter { isValidId(it) }.take(50)
        if (validIds.isEmpty()) return Result.success(Unit)
        val path = "users/$uid/notifications"
        return try {
            val batch = firestore.batch()
            val col = firestore.collection("users").document(uid).collection("notifications")
            for (id in validIds) {
                batch.update(col.document(id), "read", true)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val wrapped = try {
                handleFirestoreError(e, OperationType.UPDATE, path)
            } catch (logged: RuntimeException) {
                logged
            }
            Result.failure(wrapped)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
