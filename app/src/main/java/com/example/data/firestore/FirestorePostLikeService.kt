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
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class FirestorePostLikeState(
    @DocumentId val id: String = "",
    val postId: String = "",
    val userId: String = "",
    val liked: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    /**
     * Write payload matching /users/{userId}/likedPosts/{postId} security rules.
     * Deliberately excludes @DocumentId "id".
     */
    fun toWriteMap(): Map<String, Any?> = mapOf(
        "postId" to postId.trim().take(128),
        "userId" to userId.trim().take(128),
        "liked" to liked,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestorePostLikeCounter(
    @DocumentId val id: String = "",
    val postId: String = "",
    val likesCount: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    /**
     * Write payload matching /posts/{postId} security rules.
     * Deliberately excludes @DocumentId "id".
     */
    fun toCreateMap(): Map<String, Any?> = mapOf(
        "postId" to postId.trim().take(128),
        "likesCount" to likesCount.coerceAtLeast(0L),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

data class PostLikeMutationResult(
    val postId: String,
    val liked: Boolean,
    val likesCount: Int
)

class FirestorePostLikeService(
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val TAG = "FirestorePostLikeSvc"
        private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")

        fun isValidId(id: String): Boolean =
            id.isNotBlank() && id.length <= 128 && VALID_ID_REGEX.matches(id)

        fun create(context: Context): FirestorePostLikeService {
            val databaseId = context.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            return FirestorePostLikeService(db)
        }
    }

    private val auth get() = Firebase.auth

    fun currentUserId(): String? = auth.currentUser?.uid

    fun isUserSignedIn(): Boolean = auth.currentUser != null

    /**
     * Real-time stream of the signed-in user's per-post boolean liked state
     * under /users/{uid}/likedPosts/{postId}.
     */
    fun observeUserLikedPosts(uid: String = currentUserId().orEmpty()): Flow<Result<Map<String, Boolean>>> {
        if (uid.isBlank() || !isValidId(uid)) {
            return flowOf(Result.failure(IllegalStateException("Sign in with Google to sync post likes.")))
        }
        val path = "users/$uid/likedPosts"
        return firestore.collection("users")
            .document(uid)
            .collection("likedPosts")
            .snapshots()
            .map { snapshot ->
                val map = LinkedHashMap<String, Boolean>(snapshot.documents.size)
                for (doc in snapshot.documents) {
                    val liked = doc.getBoolean("liked") ?: false
                    val pid = doc.getString("postId")?.takeIf { it.isNotBlank() } ?: doc.id
                    doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    map[pid] = liked
                }
                Result.success<Map<String, Boolean>>(map)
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
     * Real-time stream of aggregate like counters stored at /posts/{postId}.
     */
    fun observePostLikeCounters(): Flow<Result<Map<String, Int>>> {
        currentUserId()
            ?: return flowOf(Result.failure(IllegalStateException("Sign in with Google to sync live like counters.")))
        val path = "posts"
        return firestore.collection("posts")
            .snapshots()
            .map { snapshot ->
                val counters = LinkedHashMap<String, Int>(snapshot.documents.size)
                for (doc in snapshot.documents) {
                    val pid = doc.getString("postId")?.takeIf { it.isNotBlank() } ?: doc.id
                    val count = (doc.get("likesCount") as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
                    counters[pid] = count
                }
                Result.success<Map<String, Int>>(counters)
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
     * One-shot fetch of user's liked posts and aggregate like counters for manual pull-to-refresh.
     */
    suspend fun fetchLatestLikesStateOnce(
        uid: String = currentUserId().orEmpty()
    ): Result<Pair<Map<String, Boolean>, Map<String, Int>>> {
        if (uid.isBlank() || !isValidId(uid)) {
            return Result.failure(IllegalStateException("Sign in with Google to sync post likes."))
        }
        return try {
            val likedSnapshot = firestore.collection("users")
                .document(uid)
                .collection("likedPosts")
                .get()
                .await()
            val likedMap = LinkedHashMap<String, Boolean>(likedSnapshot.documents.size)
            for (doc in likedSnapshot.documents) {
                val liked = doc.getBoolean("liked") ?: false
                val pid = doc.getString("postId")?.takeIf { it.isNotBlank() } ?: doc.id
                likedMap[pid] = liked
            }

            val countersSnapshot = firestore.collection("posts")
                .get()
                .await()
            val countersMap = LinkedHashMap<String, Int>(countersSnapshot.documents.size)
            for (doc in countersSnapshot.documents) {
                val pid = doc.getString("postId")?.takeIf { it.isNotBlank() } ?: doc.id
                val count = (doc.get("likesCount") as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
                countersMap[pid] = count
            }
            Result.success(likedMap to countersMap)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val wrapped = try {
                handleFirestoreError(e, OperationType.LIST, "posts")
            } catch (logged: RuntimeException) {
                logged
            }
            Result.failure(wrapped)
        } catch (e: Exception) {
            Log.e(TAG, "Failed fetching latest like counters: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Atomically updates the current user's boolean like state under /users/{uid}/likedPosts/{postId}
     * and increments/decrements the shared post counter under /posts/{postId}.
     */
    suspend fun setPostLike(
        postId: String,
        desiredLiked: Boolean,
        baselineCountBeforeToggle: Int
    ): Result<PostLikeMutationResult> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("Sign in with Google to save likes to Firestore."))
        if (!isValidId(uid) || !isValidId(postId)) {
            return Result.failure(IllegalArgumentException("Invalid userId or postId"))
        }

        val userLikeRef = firestore.collection("users")
            .document(uid)
            .collection("likedPosts")
            .document(postId)
        val postCounterRef = firestore.collection("posts").document(postId)
        val path = userLikeRef.path

        return try {
            val result = firestore.runTransaction { tx ->
                // All reads MUST execute before any writes in a Firestore transaction
                val userLikeSnap = tx.get(userLikeRef)
                val postCounterSnap = tx.get(postCounterRef)

                val wasLiked = userLikeSnap.exists() && (userLikeSnap.getBoolean("liked") == true)
                val nextCount: Long = if (postCounterSnap.exists()) {
                    val existingCount = (postCounterSnap.get("likesCount") as? Number)
                        ?.toLong()
                        ?.coerceAtLeast(0L) ?: 0L
                    when {
                        desiredLiked && !wasLiked -> existingCount + 1L
                        !desiredLiked && wasLiked -> (existingCount - 1L).coerceAtLeast(0L)
                        else -> existingCount
                    }
                } else {
                    val base = baselineCountBeforeToggle.toLong().coerceAtLeast(0L)
                    if (desiredLiked) base + 1L else (base - 1L).coerceAtLeast(0L)
                }

                if (!userLikeSnap.exists() || wasLiked != desiredLiked) {
                    val stateDoc = FirestorePostLikeState(
                        id = postId,
                        postId = postId,
                        userId = uid,
                        liked = desiredLiked
                    )
                    tx.set(userLikeRef, stateDoc.toWriteMap())
                }

                if (!postCounterSnap.exists()) {
                    val counterDoc = FirestorePostLikeCounter(
                        id = postId,
                        postId = postId,
                        likesCount = nextCount
                    )
                    tx.set(postCounterRef, counterDoc.toCreateMap())
                } else {
                    val existingCount = (postCounterSnap.get("likesCount") as? Number)
                        ?.toLong()
                        ?.coerceAtLeast(0L) ?: 0L
                    if (nextCount != existingCount) {
                        tx.update(
                            postCounterRef,
                            mapOf(
                                "likesCount" to nextCount,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                PostLikeMutationResult(
                    postId = postId,
                    liked = desiredLiked,
                    likesCount = nextCount.toInt()
                )
            }.await()

            Result.success(result)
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
            Log.e(TAG, "Failed updating post like at $path: ${e.message}", e)
            Result.failure(e)
        }
    }
}
