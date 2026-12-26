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
data class FirestorePostComment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val userId: String = "",
    val authorName: String = "",
    val authorAvatarUrl: String = "",
    val text: String = "",
    val likesCount: Long = 0L,
    val reactions: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any?> = mapOf(
        "postId" to postId,
        "userId" to userId,
        "authorName" to authorName,
        "authorAvatarUrl" to authorAvatarUrl,
        "text" to text,
        "likesCount" to likesCount.coerceAtLeast(0L),
        "reactions" to reactions.take(20),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

class FirestoreCommentService(
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val TAG = "FirestoreCommentService"
        private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")

        fun isValidId(id: String): Boolean {
            return id.isNotBlank() && id.length <= 128 && VALID_ID_REGEX.matches(id)
        }

        fun create(context: Context): FirestoreCommentService {
            val databaseId = context.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            return FirestoreCommentService(db)
        }
    }

    private val auth get() = Firebase.auth

    fun currentUserId(): String? = auth.currentUser?.uid

    fun isUserSignedIn(): Boolean = auth.currentUser != null

    /**
     * Real-time stream of comments for a post ordered chronologically by server createdAt.
     * Unwraps failures into Result<List<FirestorePostComment>> and only re-throws pure CancellationException.
     */
    fun observeComments(postId: String): Flow<Result<List<FirestorePostComment>>> {
        if (!isValidId(postId)) {
            return flowOf(Result.failure(IllegalArgumentException("Invalid postId: $postId")))
        }
        val path = "posts/$postId/comments"
        return firestore.collection("posts")
            .document(postId)
            .collection("comments")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.documents.mapNotNull { doc ->
                    try {
                        val id = doc.id
                        val rawPostId = doc.getString("postId") ?: postId
                        val rawUserId = doc.getString("userId") ?: ""
                        val authorName = doc.getString("authorName") ?: "user"
                        val authorAvatarUrl = doc.getString("authorAvatarUrl") ?: ""
                        val text = doc.getString("text") ?: ""
                        val likesCount = (doc.getLong("likesCount") ?: 0L).coerceAtLeast(0L)
                        val rawReactions = (doc.get("reactions") as? List<*>)
                            ?.mapNotNull { it as? String }
                            ?: emptyList()
                        val createdAt = doc.getTimestamp(
                            "createdAt",
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        val updatedAt = doc.getTimestamp(
                            "updatedAt",
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        if (text.isBlank()) {
                            null
                        } else {
                            FirestorePostComment(
                                id = id,
                                postId = rawPostId,
                                userId = rawUserId,
                                authorName = authorName,
                                authorAvatarUrl = authorAvatarUrl,
                                text = text,
                                likesCount = likesCount,
                                reactions = rawReactions,
                                createdAt = createdAt,
                                updatedAt = updatedAt
                            )
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Skipping malformed comment ${doc.id}: ${e.message}")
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
     * Persists a new comment under /posts/{postId}/comments/{commentId}.
     * Enforces auth UID matching and rules field constraints (no "id" field stored in document body).
     */
    suspend fun addComment(
        postId: String,
        authorName: String,
        authorAvatarUrl: String,
        text: String,
        commentId: String = "cmt_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    ): Result<FirestorePostComment> {
        val currentUser = auth.currentUser
            ?: return Result.failure(IllegalStateException("Sign in with Google to persist comments to Cloud Firestore"))
        val cleanText = text.trim()
        if (!isValidId(postId) || !isValidId(commentId)) {
            return Result.failure(IllegalArgumentException("Invalid postId or commentId"))
        }
        if (cleanText.isEmpty() || cleanText.length > 1000) {
            return Result.failure(IllegalArgumentException("Comment text must be between 1 and 1000 characters"))
        }
        val cleanAuthor = authorName.trim().ifBlank { currentUser.displayName ?: "user" }.take(60)
        val cleanAvatar = authorAvatarUrl.trim().take(1000)
        val path = "posts/$postId/comments/$commentId"

        val comment = FirestorePostComment(
            id = commentId,
            postId = postId,
            userId = currentUser.uid,
            authorName = cleanAuthor,
            authorAvatarUrl = cleanAvatar,
            text = cleanText,
            likesCount = 0L,
            reactions = emptyList(),
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )

        return try {
            firestore.collection("posts")
                .document(postId)
                .collection("comments")
                .document(commentId)
                .set(comment.toCreateMap())
                .await()
            Result.success(comment)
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
            Log.e(TAG, "Failed to add comment at $path: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Updates likesCount and reactions on an existing Firestore comment.
     * Matches firestore.rules partial update keys: ['likesCount', 'reactions', 'updatedAt'].
     */
    suspend fun updateCommentReactionsAndLikes(
        postId: String,
        commentId: String,
        likesCount: Int,
        reactions: List<String>
    ): Result<Unit> {
        auth.currentUser
            ?: return Result.failure(IllegalStateException("Sign in with Google to update comment reactions"))
        if (!isValidId(postId) || !isValidId(commentId)) {
            return Result.failure(IllegalArgumentException("Invalid postId or commentId"))
        }
        val path = "posts/$postId/comments/$commentId"
        return try {
            firestore.collection("posts")
                .document(postId)
                .collection("comments")
                .document(commentId)
                .update(
                    mapOf(
                        "likesCount" to likesCount.coerceAtLeast(0).toLong(),
                        "reactions" to reactions.filter { it.isNotBlank() }.distinct().take(20),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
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
            Log.e(TAG, "Failed to update comment at $path: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Deletes the authenticated author's comment from Firestore.
     */
    suspend fun deleteComment(postId: String, commentId: String): Result<Unit> {
        auth.currentUser
            ?: return Result.failure(IllegalStateException("Sign in with Google to delete comments"))
        if (!isValidId(postId) || !isValidId(commentId)) {
            return Result.failure(IllegalArgumentException("Invalid postId or commentId"))
        }
        val path = "posts/$postId/comments/$commentId"
        return try {
            firestore.collection("posts")
                .document(postId)
                .collection("comments")
                .document(commentId)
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
            Log.e(TAG, "Failed to delete comment at $path: ${e.message}", e)
            Result.failure(e)
        }
    }
}
