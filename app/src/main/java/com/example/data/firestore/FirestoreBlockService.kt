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
data class BlockedUserRecord(
    @DocumentId val id: String = "",
    val targetUserId: String = "",
    val targetUsername: String = "",
    val targetDisplayName: String = "",
    val targetAvatarUrl: String = "",
    @ServerTimestamp val blockedAt: Timestamp? = null
) {
    /**
     * Write payload matching /users/{userId}/blocked/{blockedUserId} rules.
     * Deliberately excludes @DocumentId "id".
     */
    fun toCreateMap(): Map<String, Any?> = mapOf(
        "targetUserId" to targetUserId.trim().take(128),
        "targetUsername" to targetUsername.trim().removePrefix("@").ifBlank { "member" }.take(60),
        "targetDisplayName" to targetDisplayName.trim().take(80),
        "targetAvatarUrl" to targetAvatarUrl.trim().take(1000),
        "blockedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreUserPost(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val authorAvatarUrl: String = "",
    val imageUrl: String = "",
    val mediaType: String = "photo",
    val videoUrl: String = "",
    val caption: String = "",
    val location: String? = null,
    val likesCount: Long = 0L,
    val filterId: String = "original",
    val filterIntensity: Double = 1.0,
    val hashtags: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    /**
     * Write payload matching /users/{userId}/posts/{postId} rules.
     * Deliberately excludes @DocumentId "id" and omits null/blank optional location.
     */
    fun toCreateMap(): Map<String, Any?> = buildMap {
        put("userId", userId.trim().take(128))
        put("authorName", authorName.trim().ifBlank { "member" }.take(60))
        put("authorAvatarUrl", authorAvatarUrl.trim().take(1000))
        put("imageUrl", imageUrl.trim().take(2000))
        val normalizedMedia = if (mediaType.equals("video", ignoreCase = true)) "video" else "photo"
        put("mediaType", normalizedMedia)
        videoUrl.trim().take(2000).takeIf { it.isNotEmpty() }?.let { put("videoUrl", it) }
        put("caption", caption.trim().take(2200))
        location?.trim()?.take(120)?.takeIf { it.isNotEmpty() }?.let { put("location", it) }
        put("likesCount", likesCount.coerceAtLeast(0L))
        put("filterId", filterId.trim().ifBlank { "original" }.take(40))
        put("filterIntensity", filterIntensity.coerceIn(0.0, 1.0))
        val normalizedTags = hashtags.mapNotNull {
            com.example.data.model.Post.normalizeHashtag(it).takeIf { clean -> clean.isNotEmpty() }
        }.distinct().take(com.example.data.model.Post.MAX_HASHTAGS)
        if (normalizedTags.isNotEmpty()) {
            put("hashtags", normalizedTags)
        }
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

class FirestoreBlockService(
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val TAG = "FirestoreBlockService"
        private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")

        fun isValidId(id: String): Boolean {
            return id.isNotBlank() && id.length <= 128 && VALID_ID_REGEX.matches(id)
        }

        fun create(context: Context): FirestoreBlockService {
            val databaseId = context.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            return FirestoreBlockService(db)
        }
    }

    private val auth get() = Firebase.auth

    fun currentUserId(): String? = auth.currentUser?.uid

    fun isUserSignedIn(): Boolean = auth.currentUser != null

    /**
     * Real-time stream of accounts blocked by the authenticated user (/users/{uid}/blocked).
     */
    fun observeBlockedUsers(): Flow<Result<List<BlockedUserRecord>>> {
        val uid = currentUserId()
            ?: return flowOf(Result.failure(IllegalStateException("Sign in with Google to sync blocked accounts.")))
        if (!isValidId(uid)) {
            return flowOf(Result.failure(IllegalArgumentException("Invalid uid")))
        }
        val path = "users/$uid/blocked"
        return firestore.collection("users")
            .document(uid)
            .collection("blocked")
            .orderBy("blockedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.documents.mapNotNull { doc ->
                    val targetUsername = doc.getString("targetUsername") ?: return@mapNotNull null
                    val targetUserId = doc.getString("targetUserId") ?: doc.id
                    val targetDisplayName = doc.getString("targetDisplayName") ?: targetUsername
                    val targetAvatarUrl = doc.getString("targetAvatarUrl") ?: ""
                    val blockedAt = doc.getTimestamp(
                        "blockedAt",
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    BlockedUserRecord(
                        id = doc.id,
                        targetUserId = targetUserId,
                        targetUsername = targetUsername,
                        targetDisplayName = targetDisplayName,
                        targetAvatarUrl = targetAvatarUrl,
                        blockedAt = blockedAt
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
     * Real-time stream checking whether [targetUserId] has blocked the current user
     * (/users/{targetUserId}/blocked/{currentUid}).
     */
    fun observeIsBlockedByTarget(targetUserId: String): Flow<Result<Boolean>> {
        val currentUid = currentUserId() ?: return flowOf(Result.success(false))
        if (!isValidId(targetUserId) || !isValidId(currentUid) || targetUserId == currentUid) {
            return flowOf(Result.success(false))
        }
        val path = "users/$targetUserId/blocked/$currentUid"
        return firestore.collection("users")
            .document(targetUserId)
            .collection("blocked")
            .document(currentUid)
            .snapshots()
            .map { snap -> Result.success(snap.exists()) }
            .catch { error ->
                if (error is CancellationException) throw error
                val firestoreErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    emit(Result.success(true))
                } else {
                    val wrapped = try {
                        handleFirestoreError(error, OperationType.GET, path)
                    } catch (logged: RuntimeException) {
                        logged
                    }
                    emit(Result.failure(wrapped))
                }
            }
    }

    /**
     * Atomically blocks [targetUsername] in Firestore (/users/{uid}/blocked/{targetId})
     * and cleans up any active /following/{targetId} relationship + follower/following counts.
     */
    suspend fun blockUserTransaction(
        targetUserId: String,
        targetUsername: String,
        targetDisplayName: String = targetUsername,
        targetAvatarUrl: String = ""
    ): Result<BlockedUserRecord> {
        val currentUid = currentUserId()
            ?: return Result.failure(IllegalStateException("Sign in with Google to persist blocked accounts to Firestore."))
        val cleanUsername = targetUsername.trim().removePrefix("@").ifBlank { return Result.failure(IllegalArgumentException("Blank username")) }
        val resolvedTargetId = FirestoreUserService.canonicalTargetUserId(targetUserId, cleanUsername)
        if (!isValidId(currentUid) || !isValidId(resolvedTargetId)) {
            return Result.failure(IllegalArgumentException("Invalid user ID"))
        }
        if (resolvedTargetId == currentUid) {
            return Result.failure(IllegalArgumentException("You cannot block your own account"))
        }

        val blockDocRef = firestore.collection("users")
            .document(currentUid)
            .collection("blocked")
            .document(resolvedTargetId)
        val followDocRef = firestore.collection("users")
            .document(currentUid)
            .collection("following")
            .document(resolvedTargetId)
        val currentUserRef = firestore.collection("users").document(currentUid)
        val targetUserRef = firestore.collection("users").document(resolvedTargetId)
        val path = blockDocRef.path

        val record = BlockedUserRecord(
            id = resolvedTargetId,
            targetUserId = resolvedTargetId,
            targetUsername = cleanUsername,
            targetDisplayName = targetDisplayName.ifBlank { cleanUsername },
            targetAvatarUrl = targetAvatarUrl.ifBlank { "https://i.pravatar.cc/150?u=$cleanUsername" }
        )

        return try {
            firestore.runTransaction { transaction ->
                // All reads MUST execute before any writes in a Firestore transaction
                val blockSnap = transaction.get(blockDocRef)
                val followSnap = transaction.get(followDocRef)
                val currentUserSnap = transaction.get(currentUserRef)
                val targetUserSnap = transaction.get(targetUserRef)

                if (!blockSnap.exists()) {
                    transaction.set(blockDocRef, record.toCreateMap())
                }

                if (followSnap.exists()) {
                    transaction.delete(followDocRef)
                    if (currentUserSnap.exists()) {
                        val existingFollowing = (currentUserSnap.getLong("followingCount") ?: 0L).toInt()
                        transaction.update(
                            currentUserRef,
                            mapOf(
                                "followingCount" to (existingFollowing - 1).coerceAtLeast(0),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    if (targetUserSnap.exists()) {
                        val existingFollowers = (targetUserSnap.getLong("followersCount") ?: 0L).toInt()
                        transaction.update(
                            targetUserRef,
                            mapOf(
                                "followersCount" to (existingFollowers - 1).coerceAtLeast(0),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                record
            }.await()
            Result.success(record)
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
            Log.e(TAG, "Failed blocking user at $path: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Removes a block record from /users/{uid}/blocked/{targetId}.
     */
    suspend fun unblockUser(
        targetUserId: String,
        targetUsername: String
    ): Result<Unit> {
        val currentUid = currentUserId()
            ?: return Result.failure(IllegalStateException("Sign in with Google to update blocked accounts in Firestore."))
        val resolvedTargetId = FirestoreUserService.canonicalTargetUserId(targetUserId, targetUsername)
        if (!isValidId(currentUid) || !isValidId(resolvedTargetId)) {
            return Result.failure(IllegalArgumentException("Invalid user ID"))
        }
        val docRef = firestore.collection("users")
            .document(currentUid)
            .collection("blocked")
            .document(resolvedTargetId)
        val path = docRef.path
        return try {
            docRef.delete().await()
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
            Log.e(TAG, "Failed unblocking user at $path: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Publishes a user's post under /users/{uid}/posts/{postId} so Firestore rules enforce
     * that blocked accounts cannot read or interact with the user's posts.
     */
    suspend fun publishPost(
        postId: String = "post_${UUID.randomUUID().toString().replace("-", "").take(12)}",
        authorName: String,
        authorAvatarUrl: String,
        imageUrl: String,
        caption: String,
        location: String?,
        filterId: String,
        filterIntensity: Float,
        mediaType: String = "photo",
        videoUrl: String = "",
        explicitHashtags: List<String> = emptyList()
    ): Result<FirestoreUserPost> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("Sign in with Google to publish posts to Firestore."))
        if (!isValidId(uid) || !isValidId(postId)) {
            return Result.failure(IllegalArgumentException("Invalid UID or postId"))
        }
        val docRef = firestore.collection("users")
            .document(uid)
            .collection("posts")
            .document(postId)
        val path = docRef.path

        val normalizedMedia = if (mediaType.equals("video", ignoreCase = true)) "video" else "photo"
        val extractedHashtags = com.example.data.model.Post.extractHashtags(caption, explicitHashtags)
        val userPost = FirestoreUserPost(
            id = postId,
            userId = uid,
            authorName = authorName,
            authorAvatarUrl = authorAvatarUrl,
            imageUrl = imageUrl,
            mediaType = normalizedMedia,
            videoUrl = videoUrl,
            caption = caption,
            location = location,
            likesCount = 0L,
            filterId = filterId,
            filterIntensity = filterIntensity.toDouble().coerceIn(0.0, 1.0),
            hashtags = extractedHashtags
        )

        return try {
            docRef.set(userPost.toCreateMap()).await()
            Result.success(userPost)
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
            Log.e(TAG, "Failed publishing post at $path: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Real-time stream of a user's posts under /users/{targetUserId}/posts.
     * Denied cleanly by Firestore rules whenever [targetUserId] has blocked the viewer.
     */
    fun observeUserPosts(targetUserId: String): Flow<Result<List<FirestoreUserPost>>> {
        currentUserId()
            ?: return flowOf(Result.failure(IllegalStateException("Sign in with Google to view cloud posts.")))
        if (!isValidId(targetUserId)) {
            return flowOf(Result.failure(IllegalArgumentException("Invalid targetUserId")))
        }
        val path = "users/$targetUserId/posts"
        return firestore.collection("users")
            .document(targetUserId)
            .collection("posts")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.documents.mapNotNull { doc ->
                    val imageUrl = doc.getString("imageUrl") ?: return@mapNotNull null
                    FirestoreUserPost(
                        id = doc.id,
                        userId = doc.getString("userId") ?: targetUserId,
                        authorName = doc.getString("authorName") ?: "member",
                        authorAvatarUrl = doc.getString("authorAvatarUrl") ?: "",
                        imageUrl = imageUrl,
                        mediaType = doc.getString("mediaType") ?: "photo",
                        videoUrl = doc.getString("videoUrl") ?: "",
                        caption = doc.getString("caption") ?: "",
                        location = doc.getString("location"),
                        likesCount = (doc.getLong("likesCount") ?: 0L).coerceAtLeast(0L),
                        filterId = doc.getString("filterId") ?: "original",
                        filterIntensity = (doc.getDouble("filterIntensity") ?: 1.0).coerceIn(0.0, 1.0),
                        hashtags = (doc.get("hashtags") as? List<*>)
                            ?.mapNotNull { (it as? String)?.let(com.example.data.model.Post::normalizeHashtag)?.takeIf(String::isNotEmpty) }
                            .orEmpty(),
                        createdAt = doc.getTimestamp(
                            "createdAt",
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ),
                        updatedAt = doc.getTimestamp(
                            "updatedAt",
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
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
     * One-shot fetch of a user's posts under /users/{targetUserId}/posts for manual pull-to-refresh.
     */
    suspend fun fetchUserPostsOnce(targetUserId: String, limit: Long = 25L): Result<List<FirestoreUserPost>> {
        currentUserId()
            ?: return Result.failure(IllegalStateException("Sign in with Google to sync cloud posts."))
        if (!isValidId(targetUserId)) {
            return Result.failure(IllegalArgumentException("Invalid targetUserId"))
        }
        val path = "users/$targetUserId/posts"
        return try {
            val snapshot = firestore.collection("users")
                .document(targetUserId)
                .collection("posts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit.coerceIn(1L, 50L))
                .get()
                .await()
            val list = snapshot.documents.mapNotNull { doc ->
                val imageUrl = doc.getString("imageUrl") ?: return@mapNotNull null
                FirestoreUserPost(
                    id = doc.id,
                    userId = doc.getString("userId") ?: targetUserId,
                    authorName = doc.getString("authorName") ?: "member",
                    authorAvatarUrl = doc.getString("authorAvatarUrl") ?: "",
                    imageUrl = imageUrl,
                    mediaType = doc.getString("mediaType") ?: "photo",
                    videoUrl = doc.getString("videoUrl") ?: "",
                    caption = doc.getString("caption") ?: "",
                    location = doc.getString("location"),
                    likesCount = (doc.getLong("likesCount") ?: 0L).coerceAtLeast(0L),
                    filterId = doc.getString("filterId") ?: "original",
                    filterIntensity = (doc.getDouble("filterIntensity") ?: 1.0).coerceIn(0.0, 1.0),
                    hashtags = (doc.get("hashtags") as? List<*>)
                        ?.mapNotNull { (it as? String)?.let(com.example.data.model.Post::normalizeHashtag)?.takeIf(String::isNotEmpty) }
                        .orEmpty(),
                    createdAt = doc.getTimestamp(
                        "createdAt",
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ),
                    updatedAt = doc.getTimestamp(
                        "updatedAt",
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                )
            }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val wrapped = try {
                handleFirestoreError(e, OperationType.LIST, path)
            } catch (logged: RuntimeException) {
                logged
            }
            Result.failure(wrapped)
        } catch (e: Exception) {
            Log.e(TAG, "Failed fetching posts at $path: ${e.message}", e)
            Result.failure(e)
        }
    }
}
