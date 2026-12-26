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
import java.util.Date
import java.util.UUID

@Keep
@IgnoreExtraProperties
data class FirestoreStory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val userAvatarUrl: String = "",
    val mediaUrl: String = "",
    val thumbnailUrl: String = "",
    val mediaType: String = MEDIA_TYPE_PHOTO,
    val durationSeconds: Long = DEFAULT_PHOTO_DURATION_SECONDS.toLong(),
    val caption: String = "",
    val filterName: String = "Normal",
    @ServerTimestamp val createdAt: Timestamp? = null,
    val expiresAt: Timestamp? = null
) {
    companion object {
        const val MEDIA_TYPE_PHOTO = "photo"
        const val MEDIA_TYPE_VIDEO = "video"
        const val MAX_STORY_DURATION_SECONDS = 15
        const val DEFAULT_PHOTO_DURATION_SECONDS = 5
        const val TTL_24_HOURS_MS = 24L * 60L * 60L * 1000L

        fun computeExpiryTimestamp(nowMs: Long = System.currentTimeMillis()): Timestamp {
            return Timestamp(Date(nowMs + TTL_24_HOURS_MS))
        }
    }

    /**
     * Converts to a Firestore document payload matching /stories/{storyId} rules.
     * Deliberately excludes the @DocumentId "id" field.
     */
    fun toCreateMap(nowMs: Long = System.currentTimeMillis()): Map<String, Any?> {
        val safeMediaType = if (mediaType.equals(MEDIA_TYPE_VIDEO, ignoreCase = true)) {
            MEDIA_TYPE_VIDEO
        } else {
            MEDIA_TYPE_PHOTO
        }
        val safeDuration = durationSeconds.coerceIn(1L, MAX_STORY_DURATION_SECONDS.toLong())
        val safeExpiry = expiresAt ?: computeExpiryTimestamp(nowMs)
        return mapOf(
            "userId" to userId,
            "username" to username.take(60),
            "userAvatarUrl" to userAvatarUrl.take(1000),
            "mediaUrl" to mediaUrl.take(2000),
            "thumbnailUrl" to thumbnailUrl.take(2000),
            "mediaType" to safeMediaType,
            "durationSeconds" to safeDuration,
            "caption" to caption.take(500),
            "filterName" to filterName.take(40),
            "createdAt" to FieldValue.serverTimestamp(),
            "expiresAt" to safeExpiry
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreStoryReaction(
    @DocumentId val id: String = "",
    val storyId: String = "",
    val storyAuthorId: String = "",
    val storyAuthorUsername: String = "",
    val senderId: String = "",
    val senderUsername: String = "",
    val senderAvatarUrl: String = "",
    val emoji: String = "❤️",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    /**
     * Converts to a Firestore payload matching /stories/{storyId}/reactions/{reactionId} rules.
     * Deliberately excludes the @DocumentId "id" field.
     */
    fun toCreateMap(): Map<String, Any?> = mapOf(
        "storyId" to storyId.trim().take(128),
        "storyAuthorId" to storyAuthorId.trim().take(128),
        "storyAuthorUsername" to storyAuthorUsername.trim().ifBlank { "creator" }.take(60),
        "senderId" to senderId.trim().take(128),
        "senderUsername" to senderUsername.trim().ifBlank { "viewer" }.take(60),
        "senderAvatarUrl" to senderAvatarUrl.trim().take(1000),
        "emoji" to emoji.trim().ifBlank { "❤️" }.take(32),
        "createdAt" to FieldValue.serverTimestamp()
    )
}

class FirestoreStoryService(
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val TAG = "FirestoreStoryService"
        private const val COLLECTION_STORIES = "stories"
        private const val SUBCOLLECTION_REACTIONS = "reactions"
        val QUICK_STORY_REACTION_EMOJIS = listOf("❤️", "🔥", "😂", "😮", "😢", "👏")
        private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")

        fun isValidId(id: String): Boolean {
            return id.isNotBlank() && id.length <= 128 && VALID_ID_REGEX.matches(id)
        }

        fun normalizeMediaType(mediaType: String): String {
            return if (mediaType.equals(FirestoreStory.MEDIA_TYPE_VIDEO, ignoreCase = true)) {
                FirestoreStory.MEDIA_TYPE_VIDEO
            } else {
                FirestoreStory.MEDIA_TYPE_PHOTO
            }
        }

        fun clampDurationSeconds(durationSeconds: Int, mediaType: String): Int {
            val defaultVal = if (normalizeMediaType(mediaType) == FirestoreStory.MEDIA_TYPE_VIDEO) {
                FirestoreStory.MAX_STORY_DURATION_SECONDS
            } else {
                FirestoreStory.DEFAULT_PHOTO_DURATION_SECONDS
            }
            val raw = if (durationSeconds <= 0) defaultVal else durationSeconds
            return raw.coerceIn(1, FirestoreStory.MAX_STORY_DURATION_SECONDS)
        }

        fun filterFollowedStories(
            stories: List<FirestoreStory>,
            currentUid: String?,
            followedUserIds: Set<String>,
            followedUsernames: Set<String>
        ): List<FirestoreStory> {
            val followedLower = followedUsernames.map { it.trim().lowercase() }.filter { it.isNotBlank() }.toSet()
            return stories.filter { story ->
                (!currentUid.isNullOrBlank() && story.userId == currentUid) ||
                    (story.userId.isNotBlank() && followedUserIds.contains(story.userId)) ||
                    followedLower.contains(story.username.trim().lowercase())
            }
        }

        fun create(context: Context): FirestoreStoryService {
            val databaseId = context.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            return FirestoreStoryService(db)
        }
    }

    private val auth get() = Firebase.auth

    fun currentUserId(): String? = auth.currentUser?.uid

    fun isUserSignedIn(): Boolean = auth.currentUser != null

    private fun parseActiveStories(documents: List<DocumentSnapshot>, nowMs: Long): List<FirestoreStory> {
        return documents.mapNotNull { doc ->
            try {
                val userId = doc.getString("userId") ?: ""
                val username = doc.getString("username") ?: "user"
                val userAvatarUrl = doc.getString("userAvatarUrl") ?: ""
                val mediaUrl = doc.getString("mediaUrl") ?: ""
                val thumbnailUrl = doc.getString("thumbnailUrl") ?: ""
                val mediaType = normalizeMediaType(doc.getString("mediaType") ?: FirestoreStory.MEDIA_TYPE_PHOTO)
                val durationSeconds = (doc.getLong("durationSeconds")
                    ?: FirestoreStory.DEFAULT_PHOTO_DURATION_SECONDS.toLong())
                    .coerceIn(1L, FirestoreStory.MAX_STORY_DURATION_SECONDS.toLong())
                val caption = doc.getString("caption") ?: ""
                val filterName = doc.getString("filterName") ?: "Normal"
                val createdAt = doc.getTimestamp(
                    "createdAt",
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                val expiresAt = doc.getTimestamp("expiresAt")

                if (mediaUrl.isBlank() || expiresAt == null || expiresAt.toDate().time <= nowMs) {
                    null
                } else {
                    FirestoreStory(
                        id = doc.id,
                        userId = userId,
                        username = username,
                        userAvatarUrl = userAvatarUrl,
                        mediaUrl = mediaUrl,
                        thumbnailUrl = thumbnailUrl,
                        mediaType = mediaType,
                        durationSeconds = durationSeconds,
                        caption = caption,
                        filterName = filterName,
                        createdAt = createdAt,
                        expiresAt = expiresAt
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Skipping malformed story ${doc.id}: ${e.message}")
                null
            }
        }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
    }

    /**
     * Filters active stories to those posted by the signed-in user or accounts they follow.
     */
    fun filterFollowedStories(
        stories: List<FirestoreStory>,
        currentUid: String?,
        followedUserIds: Set<String>,
        followedUsernames: Set<String>
    ): List<FirestoreStory> = Companion.filterFollowedStories(
        stories = stories,
        currentUid = currentUid,
        followedUserIds = followedUserIds,
        followedUsernames = followedUsernames
    )

    /**
     * Real-time stream of active (non-expired) stories ordered by expiresAt ascending.
     * Queries only documents whose TTL expiresAt > Timestamp.now(), ensuring expired stories
     * vanish immediately even before Firestore background TTL compaction sweeps them.
     */
    fun observeActiveStories(): Flow<Result<List<FirestoreStory>>> {
        return firestore.collection(COLLECTION_STORIES)
            .whereGreaterThan("expiresAt", Timestamp.now())
            .orderBy("expiresAt", Query.Direction.ASCENDING)
            .snapshots()
            .map { snapshot ->
                Result.success(parseActiveStories(snapshot.documents, System.currentTimeMillis()))
            }
            .catch { error ->
                if (error is CancellationException) throw error
                val wrapped = try {
                    handleFirestoreError(error, OperationType.LIST, COLLECTION_STORIES)
                } catch (logged: RuntimeException) {
                    logged
                }
                emit(Result.failure(wrapped))
            }
    }

    /**
     * Real-time stream of ephemeral stories specifically from followed accounts + the user's own stories.
     */
    fun observeFollowedStories(
        currentUid: String?,
        followedUserIds: Set<String>,
        followedUsernames: Set<String>
    ): Flow<Result<List<FirestoreStory>>> {
        return observeActiveStories().map { result ->
            result.map { active ->
                filterFollowedStories(
                    stories = active,
                    currentUid = currentUid,
                    followedUserIds = followedUserIds,
                    followedUsernames = followedUsernames
                )
            }
        }
    }

    /**
     * One-shot Firestore fetch of active ephemeral stories from followed accounts + own stories.
     */
    suspend fun fetchFollowedStoriesOnce(
        currentUid: String?,
        followedUserIds: Set<String>,
        followedUsernames: Set<String>
    ): Result<List<FirestoreStory>> {
        auth.currentUser
            ?: return Result.failure(IllegalStateException("Sign in with Google to fetch followed stories"))
        return try {
            val snapshot = firestore.collection(COLLECTION_STORIES)
                .whereGreaterThan("expiresAt", Timestamp.now())
                .orderBy("expiresAt", Query.Direction.ASCENDING)
                .get()
                .await()
            val active = parseActiveStories(snapshot.documents, System.currentTimeMillis())
            Result.success(
                filterFollowedStories(
                    stories = active,
                    currentUid = currentUid,
                    followedUserIds = followedUserIds,
                    followedUsernames = followedUsernames
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val wrapped = try {
                handleFirestoreError(e, OperationType.LIST, COLLECTION_STORIES)
            } catch (logged: RuntimeException) {
                logged
            }
            Result.failure(wrapped)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch followed stories: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Publishes an ephemeral 15-second photo/video story to /stories/{storyId} with a 24-hour TTL
     * Timestamp on expiresAt.
     */
    suspend fun publishStory(
        username: String,
        userAvatarUrl: String,
        mediaUrl: String,
        mediaType: String,
        durationSeconds: Int,
        caption: String = "",
        filterName: String = "Normal",
        thumbnailUrl: String = "",
        storyId: String = "story_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    ): Result<FirestoreStory> {
        val currentUser = auth.currentUser
            ?: return Result.failure(IllegalStateException("Sign in with Google to publish ephemeral stories to Firestore"))

        if (!isValidId(storyId)) {
            return Result.failure(IllegalArgumentException("Invalid storyId: $storyId"))
        }
        val cleanMediaUrl = mediaUrl.trim()
        if (cleanMediaUrl.isEmpty() || cleanMediaUrl.length > 2000) {
            return Result.failure(IllegalArgumentException("Story media reference must be between 1 and 2000 characters"))
        }

        val normalizedType = normalizeMediaType(mediaType)
        val clampedDuration = clampDurationSeconds(durationSeconds, normalizedType)
        val cleanUsername = username.trim().ifBlank { currentUser.displayName ?: "user" }.take(60)
        val cleanAvatar = userAvatarUrl.trim().take(1000)
        val cleanThumb = thumbnailUrl.trim().take(2000)
        val cleanCaption = caption.trim().take(500)
        val cleanFilter = filterName.trim().ifBlank { "Normal" }.take(40)

        val nowMs = System.currentTimeMillis()
        val createdTs = Timestamp(Date(nowMs))
        val expiresTs = FirestoreStory.computeExpiryTimestamp(nowMs)
        val path = "$COLLECTION_STORIES/$storyId"

        val storyDoc = FirestoreStory(
            id = storyId,
            userId = currentUser.uid,
            username = cleanUsername,
            userAvatarUrl = cleanAvatar,
            mediaUrl = cleanMediaUrl,
            thumbnailUrl = cleanThumb,
            mediaType = normalizedType,
            durationSeconds = clampedDuration.toLong(),
            caption = cleanCaption,
            filterName = cleanFilter,
            createdAt = createdTs,
            expiresAt = expiresTs
        )

        return try {
            firestore.collection(COLLECTION_STORIES)
                .document(storyId)
                .set(storyDoc.toCreateMap(nowMs))
                .await()
            Result.success(storyDoc)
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
            Log.e(TAG, "Failed to publish story at $path: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        auth.currentUser
            ?: return Result.failure(IllegalStateException("Sign in with Google to delete stories"))
        if (!isValidId(storyId)) {
            return Result.failure(IllegalArgumentException("Invalid storyId"))
        }
        val path = "$COLLECTION_STORIES/$storyId"
        return try {
            firestore.collection(COLLECTION_STORIES)
                .document(storyId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val wrapped = try {
                handleFirestoreError(e, OperationType.DELETE, path)
            } catch (logged: RuntimeException) {
                logged
            }
            Result.failure(wrapped)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete story at $path: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Real-time stream of emoji reactions on /stories/{storyId}/reactions ordered newest first.
     */
    fun observeStoryReactions(
        storyId: String,
        limitCount: Long = 50L
    ): Flow<Result<List<FirestoreStoryReaction>>> {
        if (!isValidId(storyId)) {
            return flowOf(Result.failure(IllegalArgumentException("Invalid storyId")))
        }
        val path = "$COLLECTION_STORIES/$storyId/$SUBCOLLECTION_REACTIONS"
        return firestore.collection(COLLECTION_STORIES)
            .document(storyId)
            .collection(SUBCOLLECTION_REACTIONS)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limitCount)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.documents.mapNotNull { doc ->
                    try {
                        val emoji = doc.getString("emoji") ?: return@mapNotNull null
                        val senderUsername = doc.getString("senderUsername") ?: "member"
                        val createdAt = doc.getTimestamp(
                            "createdAt",
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        FirestoreStoryReaction(
                            id = doc.id,
                            storyId = doc.getString("storyId") ?: storyId,
                            storyAuthorId = doc.getString("storyAuthorId") ?: "",
                            storyAuthorUsername = doc.getString("storyAuthorUsername") ?: "",
                            senderId = doc.getString("senderId") ?: "",
                            senderUsername = senderUsername,
                            senderAvatarUrl = doc.getString("senderAvatarUrl") ?: "",
                            emoji = emoji,
                            createdAt = createdAt
                        )
                    } catch (e: Exception) {
                        Log.w(TAG, "Skipping malformed story reaction ${doc.id}: ${e.message}")
                        null
                    }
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
     * Persists a quick emoji reaction under /stories/{storyId}/reactions/{reactionId}.
     */
    suspend fun addStoryReaction(
        storyId: String,
        storyAuthorId: String,
        storyAuthorUsername: String,
        senderUsername: String,
        senderAvatarUrl: String,
        emoji: String,
        reactionId: String = "sreact_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    ): Result<FirestoreStoryReaction> {
        val currentUser = auth.currentUser
            ?: return Result.failure(IllegalStateException("Sign in with Google to save story reactions to Firestore"))
        if (!isValidId(storyId) || !isValidId(reactionId)) {
            return Result.failure(IllegalArgumentException("Invalid storyId or reactionId"))
        }
        val cleanEmoji = emoji.trim().take(32)
        if (cleanEmoji.isEmpty()) {
            return Result.failure(IllegalArgumentException("Reaction emoji cannot be empty"))
        }
        val cleanAuthorUsername = storyAuthorUsername.trim().ifBlank { "creator" }.take(60)
        val resolvedAuthorId = storyAuthorId.trim().ifBlank {
            FirestoreUserService.canonicalTargetUserId("", cleanAuthorUsername)
        }.take(128)
        val cleanSenderUsername = senderUsername.trim().ifBlank { currentUser.displayName ?: "viewer" }.take(60)
        val cleanSenderAvatar = senderAvatarUrl.trim().take(1000)

        val reactionDoc = FirestoreStoryReaction(
            id = reactionId,
            storyId = storyId,
            storyAuthorId = resolvedAuthorId,
            storyAuthorUsername = cleanAuthorUsername,
            senderId = currentUser.uid,
            senderUsername = cleanSenderUsername,
            senderAvatarUrl = cleanSenderAvatar,
            emoji = cleanEmoji,
            createdAt = Timestamp.now()
        )
        val docRef = firestore.collection(COLLECTION_STORIES)
            .document(storyId)
            .collection(SUBCOLLECTION_REACTIONS)
            .document(reactionId)
        val path = docRef.path

        return try {
            docRef.set(reactionDoc.toCreateMap()).await()
            Result.success(reactionDoc)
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
            Log.e(TAG, "Failed saving story reaction at $path: ${e.message}", e)
            Result.failure(e)
        }
    }
}
