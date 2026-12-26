package com.example.data.firestore

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class FirestoreLiveStream(
    @DocumentId val id: String = "",
    val hostUserId: String = "",
    val hostUsername: String = "",
    val hostAvatarUrl: String = "",
    val title: String = "",
    val active: Boolean = true,
    val viewerCount: Long = 1L,
    val likesCount: Long = 0L,
    val streamUrl: String = "",
    val thumbnailUrl: String = "",
    val pinnedCommentId: String = "",
    val pinnedCommentAuthor: String = "",
    val pinnedCommentText: String = "",
    @ServerTimestamp val startedAt: Timestamp? = null,
    val endedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreLiveComment(
    @DocumentId val id: String = "",
    val liveStreamId: String = "",
    val senderId: String = "",
    val senderUsername: String = "",
    val senderAvatarUrl: String = "",
    val text: String = "",
    val reaction: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreLiveTip(
    @DocumentId val id: String = "",
    val liveStreamId: String = "",
    val senderId: String = "",
    val senderUsername: String = "",
    val senderAvatarUrl: String = "",
    val giftId: String = "",
    val giftEmoji: String = "",
    val giftName: String = "",
    val coinValue: Int = 0,
    val quantity: Int = 1,
    val message: String = "",
    val isDemoShoutout: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

class FirestoreLiveService(
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val COLLECTION_LIVE_STREAMS = "liveStreams"
        private const val SUBCOLLECTION_COMMENTS = "comments"
        private const val SUBCOLLECTION_TIPS = "tips"
        private const val SUBCOLLECTION_MUTED_USERS = "mutedUsers"
        private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")

        fun isValidId(id: String): Boolean {
            return id.isNotBlank() && id.length <= 128 && VALID_ID_REGEX.matches(id)
        }

        fun create(context: Context): FirestoreLiveService {
            val databaseId = context.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            return FirestoreLiveService(db)
        }
    }

    private val auth get() = Firebase.auth

    fun currentUserId(): String? = auth.currentUser?.uid

    private fun parseLiveStream(doc: DocumentSnapshot): FirestoreLiveStream? {
        if (!doc.exists()) return null
        val hostUserId = doc.getString("hostUserId") ?: return null
        val hostUsername = doc.getString("hostUsername") ?: "creator"
        val hostAvatarUrl = doc.getString("hostAvatarUrl") ?: ""
        val title = doc.getString("title") ?: "Live Broadcast"
        val isLive = doc.getBoolean("isLive") ?: true
        val viewerCount = ((doc.get("viewerCount") as? Number)?.toLong() ?: 1L).coerceAtLeast(0L)
        val likesCount = ((doc.get("likesCount") as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
        val streamUrl = doc.getString("streamUrl") ?: ""
        val thumbnailUrl = doc.getString("thumbnailUrl") ?: ""
        val pinnedCommentId = doc.getString("pinnedCommentId") ?: ""
        val pinnedCommentAuthor = doc.getString("pinnedCommentAuthor") ?: ""
        val pinnedCommentText = doc.getString("pinnedCommentText") ?: ""
        val startedAt = doc.getTimestamp("startedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val endedAt = doc.getTimestamp("endedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

        return FirestoreLiveStream(
            id = doc.id,
            hostUserId = hostUserId,
            hostUsername = hostUsername,
            hostAvatarUrl = hostAvatarUrl,
            title = title,
            active = isLive,
            viewerCount = viewerCount,
            likesCount = likesCount,
            streamUrl = streamUrl,
            thumbnailUrl = thumbnailUrl,
            pinnedCommentId = pinnedCommentId,
            pinnedCommentAuthor = pinnedCommentAuthor,
            pinnedCommentText = pinnedCommentText,
            startedAt = startedAt,
            endedAt = endedAt,
            updatedAt = updatedAt
        )
    }

    private fun parseLiveComment(doc: DocumentSnapshot): FirestoreLiveComment? {
        if (!doc.exists()) return null
        val liveStreamId = doc.getString("liveStreamId") ?: return null
        val senderId = doc.getString("senderId") ?: return null
        val senderUsername = doc.getString("senderUsername") ?: "viewer"
        val senderAvatarUrl = doc.getString("senderAvatarUrl") ?: ""
        val text = doc.getString("text") ?: return null
        val isReaction = doc.getBoolean("isReaction") ?: false
        val createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

        return FirestoreLiveComment(
            id = doc.id,
            liveStreamId = liveStreamId,
            senderId = senderId,
            senderUsername = senderUsername,
            senderAvatarUrl = senderAvatarUrl,
            text = text,
            reaction = isReaction,
            createdAt = createdAt
        )
    }

    fun observeActiveLiveStreams(): Flow<Result<List<FirestoreLiveStream>>> {
        return firestore.collection(COLLECTION_LIVE_STREAMS)
            .whereEqualTo("isLive", true)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.documents
                    .mapNotNull(::parseLiveStream)
                    .sortedByDescending { it.startedAt?.toDate()?.time ?: 0L }
                Result.success(list)
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(Result.failure(error))
            }
    }

    fun observeLiveStream(liveId: String): Flow<Result<FirestoreLiveStream?>> {
        return firestore.collection(COLLECTION_LIVE_STREAMS)
            .document(liveId)
            .snapshots()
            .map { snapshot -> Result.success(parseLiveStream(snapshot)) }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(Result.failure(error))
            }
    }

    fun observeLiveComments(liveId: String): Flow<Result<List<FirestoreLiveComment>>> {
        return firestore.collection(COLLECTION_LIVE_STREAMS)
            .document(liveId)
            .collection(SUBCOLLECTION_COMMENTS)
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limitToLast(100)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.documents.mapNotNull(::parseLiveComment)
                Result.success(list)
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(Result.failure(error))
            }
    }

    suspend fun startLiveStream(
        liveId: String,
        hostUsername: String,
        hostAvatarUrl: String,
        title: String,
        streamUrl: String,
        thumbnailUrl: String
    ): Result<FirestoreLiveStream> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("Google Sign-In required to broadcast Live Video"))
        if (!isValidId(liveId)) {
            return Result.failure(IllegalArgumentException("Invalid live stream ID"))
        }
        val cleanTitle = title.trim().ifBlank { "Live Video" }.take(120)
        val cleanUsername = hostUsername.trim().ifBlank { "creator" }.take(60)
        val path = "$COLLECTION_LIVE_STREAMS/$liveId"
        return try {
            val payload = hashMapOf<String, Any>(
                "hostUserId" to uid,
                "hostUsername" to cleanUsername,
                "hostAvatarUrl" to hostAvatarUrl.take(1000),
                "title" to cleanTitle,
                "isLive" to true,
                "viewerCount" to 1,
                "likesCount" to 0,
                "streamUrl" to streamUrl.take(2000),
                "thumbnailUrl" to thumbnailUrl.take(2000),
                "startedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore.collection(COLLECTION_LIVE_STREAMS)
                .document(liveId)
                .set(payload)
                .await()

            Result.success(
                FirestoreLiveStream(
                    id = liveId,
                    hostUserId = uid,
                    hostUsername = cleanUsername,
                    hostAvatarUrl = hostAvatarUrl,
                    title = cleanTitle,
                    active = true,
                    viewerCount = 1L,
                    likesCount = 0L,
                    streamUrl = streamUrl,
                    thumbnailUrl = thumbnailUrl,
                    startedAt = Timestamp.now(),
                    updatedAt = Timestamp.now()
                )
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(runCatching { handleFirestoreError(e, OperationType.CREATE, path) }.exceptionOrNull() ?: e)
        }
    }

    suspend fun endLiveStream(liveId: String): Result<Unit> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        if (!isValidId(liveId)) {
            return Result.failure(IllegalArgumentException("Invalid live stream ID"))
        }
        val path = "$COLLECTION_LIVE_STREAMS/$liveId"
        return try {
            val snapshot = firestore.collection(COLLECTION_LIVE_STREAMS).document(liveId).get().await()
            if (snapshot.exists() && snapshot.getString("hostUserId") == uid) {
                firestore.collection(COLLECTION_LIVE_STREAMS)
                    .document(liveId)
                    .update(
                        mapOf(
                            "isLive" to false,
                            "endedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(runCatching { handleFirestoreError(e, OperationType.UPDATE, path) }.exceptionOrNull() ?: e)
        }
    }

    suspend fun adjustViewerCount(liveId: String, currentViewerCount: Int, delta: Int): Result<Unit> {
        currentUserId() ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        if (!isValidId(liveId)) return Result.failure(IllegalArgumentException("Invalid live stream ID"))
        val safeDelta = delta.coerceIn(-1, 1)
        if (safeDelta == 0) return Result.success(Unit)
        val path = "$COLLECTION_LIVE_STREAMS/$liveId"
        return try {
            val nextCount = (currentViewerCount + safeDelta).coerceAtLeast(0)
            firestore.collection(COLLECTION_LIVE_STREAMS)
                .document(liveId)
                .update(
                    mapOf(
                        "viewerCount" to nextCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(runCatching { handleFirestoreError(e, OperationType.UPDATE, path) }.exceptionOrNull() ?: e)
        }
    }

    suspend fun incrementLikes(liveId: String, currentLikes: Int): Result<Unit> {
        currentUserId() ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        if (!isValidId(liveId)) return Result.failure(IllegalArgumentException("Invalid live stream ID"))
        val path = "$COLLECTION_LIVE_STREAMS/$liveId"
        return try {
            firestore.collection(COLLECTION_LIVE_STREAMS)
                .document(liveId)
                .update(
                    mapOf(
                        "likesCount" to (currentLikes + 1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(runCatching { handleFirestoreError(e, OperationType.UPDATE, path) }.exceptionOrNull() ?: e)
        }
    }

    suspend fun sendLiveComment(
        liveId: String,
        commentId: String,
        senderUsername: String,
        senderAvatarUrl: String,
        text: String,
        isReaction: Boolean = false
    ): Result<Unit> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("Google Sign-In required"))
        if (!isValidId(liveId) || !isValidId(commentId)) {
            return Result.failure(IllegalArgumentException("Invalid live comment ID"))
        }
        val cleanText = text.trim().take(500)
        if (cleanText.isBlank()) {
            return Result.failure(IllegalArgumentException("Comment text cannot be blank"))
        }
        val path = "$COLLECTION_LIVE_STREAMS/$liveId/$SUBCOLLECTION_COMMENTS/$commentId"
        return try {
            val payload = hashMapOf<String, Any>(
                "liveStreamId" to liveId,
                "senderId" to uid,
                "senderUsername" to senderUsername.trim().ifBlank { "viewer" }.take(60),
                "senderAvatarUrl" to senderAvatarUrl.take(1000),
                "text" to cleanText,
                "isReaction" to isReaction,
                "createdAt" to FieldValue.serverTimestamp()
            )
            firestore.collection(COLLECTION_LIVE_STREAMS)
                .document(liveId)
                .collection(SUBCOLLECTION_COMMENTS)
                .document(commentId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(runCatching { handleFirestoreError(e, OperationType.CREATE, path) }.exceptionOrNull() ?: e)
        }
    }

    private fun parseLiveTip(doc: DocumentSnapshot): FirestoreLiveTip? {
        if (!doc.exists()) return null
        val liveStreamId = doc.getString("liveStreamId") ?: return null
        val senderId = doc.getString("senderId") ?: return null
        val giftId = doc.getString("giftId") ?: return null
        val giftEmoji = doc.getString("giftEmoji") ?: return null
        val giftName = doc.getString("giftName") ?: return null
        return FirestoreLiveTip(
            id = doc.id,
            liveStreamId = liveStreamId,
            senderId = senderId,
            senderUsername = doc.getString("senderUsername") ?: "viewer",
            senderAvatarUrl = doc.getString("senderAvatarUrl") ?: "",
            giftId = giftId,
            giftEmoji = giftEmoji,
            giftName = giftName,
            coinValue = ((doc.get("coinValue") as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            quantity = ((doc.get("quantity") as? Number)?.toInt() ?: 1).coerceIn(1, 5),
            message = doc.getString("message") ?: "",
            isDemoShoutout = doc.getBoolean("isDemoShoutout") ?: true,
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    fun observeLiveTips(liveId: String): Flow<Result<List<FirestoreLiveTip>>> {
        return firestore.collection(COLLECTION_LIVE_STREAMS)
            .document(liveId)
            .collection(SUBCOLLECTION_TIPS)
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limitToLast(50)
            .snapshots()
            .map { snapshot ->
                Result.success(snapshot.documents.mapNotNull(::parseLiveTip))
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(Result.failure(error))
            }
    }

    suspend fun sendLiveTip(
        liveId: String,
        tipId: String,
        senderUsername: String,
        senderAvatarUrl: String,
        giftId: String,
        giftEmoji: String,
        giftName: String,
        coinValue: Int,
        quantity: Int,
        message: String,
        isDemoShoutout: Boolean = true
    ): Result<Unit> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("Sign in required to send a live gift"))
        if (!isValidId(liveId) || !isValidId(tipId)) {
            return Result.failure(IllegalArgumentException("Invalid live gift ID"))
        }
        val safeQty = quantity.coerceIn(1, 5)
        val safeCoins = coinValue.coerceIn(1, 2500)
        val safeMessage = message.trim().take(160)
        val path = "$COLLECTION_LIVE_STREAMS/$liveId/$SUBCOLLECTION_TIPS/$tipId"
        return try {
            val payload = hashMapOf<String, Any>(
                "liveStreamId" to liveId,
                "senderId" to uid,
                "senderUsername" to senderUsername.trim().ifBlank { "viewer" }.take(60),
                "senderAvatarUrl" to senderAvatarUrl.take(1000),
                "giftId" to giftId.take(24),
                "giftEmoji" to giftEmoji.take(16),
                "giftName" to giftName.take(40),
                "coinValue" to safeCoins,
                "quantity" to safeQty,
                "isDemoShoutout" to isDemoShoutout,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (safeMessage.isNotEmpty()) {
                payload["message"] = safeMessage
            }
            firestore.collection(COLLECTION_LIVE_STREAMS)
                .document(liveId)
                .collection(SUBCOLLECTION_TIPS)
                .document(tipId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(runCatching { handleFirestoreError(e, OperationType.CREATE, path) }.exceptionOrNull() ?: e)
        }
    }

    suspend fun pinComment(
        liveId: String,
        commentId: String,
        authorUsername: String,
        text: String
    ): Result<Unit> {
        currentUserId() ?: return Result.failure(IllegalStateException("Sign in required"))
        if (!isValidId(liveId) || !isValidId(commentId)) {
            return Result.failure(IllegalArgumentException("Invalid comment ID"))
        }
        val path = "$COLLECTION_LIVE_STREAMS/$liveId"
        return try {
            firestore.collection(COLLECTION_LIVE_STREAMS)
                .document(liveId)
                .update(
                    mapOf(
                        "pinnedCommentId" to commentId,
                        "pinnedCommentAuthor" to authorUsername.trim().take(60),
                        "pinnedCommentText" to text.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(runCatching { handleFirestoreError(e, OperationType.UPDATE, path) }.exceptionOrNull() ?: e)
        }
    }

    suspend fun unpinComment(liveId: String): Result<Unit> {
        currentUserId() ?: return Result.failure(IllegalStateException("Sign in required"))
        if (!isValidId(liveId)) return Result.failure(IllegalArgumentException("Invalid live stream ID"))
        val path = "$COLLECTION_LIVE_STREAMS/$liveId"
        return try {
            firestore.collection(COLLECTION_LIVE_STREAMS)
                .document(liveId)
                .update(
                    mapOf(
                        "pinnedCommentId" to "",
                        "pinnedCommentAuthor" to "",
                        "pinnedCommentText" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(runCatching { handleFirestoreError(e, OperationType.UPDATE, path) }.exceptionOrNull() ?: e)
        }
    }

    suspend fun deleteLiveComment(liveId: String, commentId: String): Result<Unit> {
        currentUserId() ?: return Result.failure(IllegalStateException("Sign in required"))
        if (!isValidId(liveId) || !isValidId(commentId)) {
            return Result.failure(IllegalArgumentException("Invalid comment ID"))
        }
        val path = "$COLLECTION_LIVE_STREAMS/$liveId/$SUBCOLLECTION_COMMENTS/$commentId"
        return try {
            firestore.collection(COLLECTION_LIVE_STREAMS)
                .document(liveId)
                .collection(SUBCOLLECTION_COMMENTS)
                .document(commentId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(runCatching { handleFirestoreError(e, OperationType.DELETE, path) }.exceptionOrNull() ?: e)
        }
    }

    fun observeMutedUserIds(liveId: String): Flow<Result<Set<String>>> {
        return firestore.collection(COLLECTION_LIVE_STREAMS)
            .document(liveId)
            .collection(SUBCOLLECTION_MUTED_USERS)
            .snapshots()
            .map { snapshot ->
                Result.success(snapshot.documents.map { it.id }.toSet())
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(Result.failure(error))
            }
    }

    fun observeIsUserMuted(liveId: String, viewerUid: String): Flow<Result<Boolean>> {
        return firestore.collection(COLLECTION_LIVE_STREAMS)
            .document(liveId)
            .collection(SUBCOLLECTION_MUTED_USERS)
            .document(viewerUid)
            .snapshots()
            .map { snapshot -> Result.success(snapshot.exists()) }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(Result.failure(error))
            }
    }

    suspend fun muteViewer(liveId: String, viewerUid: String, username: String): Result<Unit> {
        val hostUid = currentUserId() ?: return Result.failure(IllegalStateException("Sign in required"))
        if (!isValidId(liveId) || !isValidId(viewerUid)) {
            return Result.failure(IllegalArgumentException("Invalid viewer ID"))
        }
        val path = "$COLLECTION_LIVE_STREAMS/$liveId/$SUBCOLLECTION_MUTED_USERS/$viewerUid"
        return try {
            val payload = hashMapOf<String, Any>(
                "userId" to viewerUid,
                "username" to username.trim().ifBlank { "viewer" }.take(60),
                "mutedBy" to hostUid,
                "mutedAt" to FieldValue.serverTimestamp()
            )
            firestore.collection(COLLECTION_LIVE_STREAMS)
                .document(liveId)
                .collection(SUBCOLLECTION_MUTED_USERS)
                .document(viewerUid)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(runCatching { handleFirestoreError(e, OperationType.CREATE, path) }.exceptionOrNull() ?: e)
        }
    }

    suspend fun unmuteViewer(liveId: String, viewerUid: String): Result<Unit> {
        currentUserId() ?: return Result.failure(IllegalStateException("Sign in required"))
        if (!isValidId(liveId) || !isValidId(viewerUid)) {
            return Result.failure(IllegalArgumentException("Invalid viewer ID"))
        }
        val path = "$COLLECTION_LIVE_STREAMS/$liveId/$SUBCOLLECTION_MUTED_USERS/$viewerUid"
        return try {
            firestore.collection(COLLECTION_LIVE_STREAMS)
                .document(liveId)
                .collection(SUBCOLLECTION_MUTED_USERS)
                .document(viewerUid)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(runCatching { handleFirestoreError(e, OperationType.DELETE, path) }.exceptionOrNull() ?: e)
        }
    }
}
