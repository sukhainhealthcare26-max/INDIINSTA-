package com.example.data.firestore

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.example.data.model.Post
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
import java.util.UUID

@Keep
@IgnoreExtraProperties
data class FirestoreHashtagPost(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val authorAvatarUrl: String = "",
    val imageUrl: String = "",
    val mediaType: String = "photo",
    val videoUrl: String = "",
    val caption: String = "",
    val location: String? = null,
    val hashtags: List<String> = emptyList(),
    val likesCount: Long = 0L,
    val filterId: String = "original",
    val filterIntensity: Double = 1.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    /**
     * Write payload matching /hashtagPosts/{postId} rules.
     * Deliberately excludes @DocumentId "id" and strips blank/null optional fields.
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
        val normalizedTags = hashtags.mapNotNull {
            Post.normalizeHashtag(it).takeIf { clean -> clean.isNotEmpty() }
        }.distinct().take(Post.MAX_HASHTAGS)
        put("hashtags", normalizedTags)
        put("likesCount", likesCount.coerceAtLeast(0L))
        put("filterId", filterId.trim().ifBlank { "original" }.take(40))
        put("filterIntensity", filterIntensity.coerceIn(0.0, 1.0))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun toPost(
        isLiked: Boolean = false,
        isSaved: Boolean = false,
        timeAgo: String = "Just now"
    ): Post = Post(
        id = id,
        authorName = authorName.ifBlank { "member" },
        authorAvatarUrl = authorAvatarUrl,
        imageUrl = imageUrl,
        likesCount = likesCount.toInt().coerceAtLeast(0),
        isLiked = isLiked,
        isSaved = isSaved,
        caption = caption,
        comments = emptyList(),
        timeAgo = timeAgo,
        location = location,
        filterId = filterId.ifBlank { "original" },
        filterIntensity = filterIntensity.toFloat().coerceIn(0f, 1f),
        mediaType = mediaType.ifBlank { "photo" },
        videoUrl = videoUrl,
        hashtags = hashtags,
        authorId = userId
    )
}

class FirestoreHashtagService(
    private val firestore: FirebaseFirestore
) {
    companion object {
        private const val TAG = "FirestoreHashtagService"
        private const val COLLECTION_HASHTAG_POSTS = "hashtagPosts"
        private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")

        fun isValidId(id: String): Boolean {
            return id.isNotBlank() && id.length <= 128 && VALID_ID_REGEX.matches(id)
        }

        fun normalizeHashtagQuery(rawQuery: String): String {
            val firstToken = rawQuery.trim()
                .split(Regex("\\s+"))
                .firstOrNull()
                .orEmpty()
            return Post.normalizeHashtag(firstToken)
        }

        fun extractHashtags(caption: String, extraTags: List<String> = emptyList()): List<String> {
            return Post.extractHashtags(caption, extraTags)
        }

        fun create(context: Context): FirestoreHashtagService {
            val databaseId = context.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            return FirestoreHashtagService(db)
        }
    }

    private val auth get() = Firebase.auth

    fun currentUserId(): String? = auth.currentUser?.uid

    fun isUserSignedIn(): Boolean = auth.currentUser != null

    /**
     * Publishes a post with extracted hashtags to /hashtagPosts/{postId} so any
     * authenticated user can query it by hashtag via whereArrayContains("hashtags", tag).
     */
    suspend fun publishHashtagPost(
        postId: String = "post_${UUID.randomUUID().toString().replace("-", "").take(12)}",
        authorName: String,
        authorAvatarUrl: String,
        imageUrl: String,
        caption: String,
        location: String? = null,
        filterId: String = "original",
        filterIntensity: Float = 1f,
        mediaType: String = "photo",
        videoUrl: String = "",
        explicitHashtags: List<String> = emptyList()
    ): Result<FirestoreHashtagPost> {
        val uid = currentUserId()
            ?: return Result.failure(IllegalStateException("Sign in with Google to publish hashtag posts to Firestore."))
        if (!isValidId(uid) || !isValidId(postId)) {
            return Result.failure(IllegalArgumentException("Invalid UID or postId"))
        }
        if (imageUrl.isBlank()) {
            return Result.failure(IllegalArgumentException("Post imageUrl cannot be blank"))
        }
        val normalizedTags = extractHashtags(caption, explicitHashtags)
        if (normalizedTags.isEmpty()) {
            return Result.failure(IllegalArgumentException("Post contains no valid hashtags"))
        }

        val docRef = firestore.collection(COLLECTION_HASHTAG_POSTS).document(postId)
        val path = docRef.path
        val normalizedMedia = if (mediaType.equals("video", ignoreCase = true)) "video" else "photo"
        val entry = FirestoreHashtagPost(
            id = postId,
            userId = uid,
            authorName = authorName,
            authorAvatarUrl = authorAvatarUrl,
            imageUrl = imageUrl,
            mediaType = normalizedMedia,
            videoUrl = videoUrl,
            caption = caption,
            location = location,
            hashtags = normalizedTags,
            likesCount = 0L,
            filterId = filterId,
            filterIntensity = filterIntensity.toDouble().coerceIn(0.0, 1.0)
        )

        return try {
            docRef.set(entry.toCreateMap()).await()
            Result.success(entry)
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
            Log.e(TAG, "Failed publishing hashtag post at $path: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Real-time Firestore listener querying /hashtagPosts where `hashtags` array contains [rawHashtag].
     */
    fun observePostsByHashtag(rawHashtag: String, limit: Long = 40L): Flow<Result<List<FirestoreHashtagPost>>> {
        currentUserId()
            ?: return flowOf(Result.failure(IllegalStateException("Sign in with Google to search Firestore hashtags.")))
        val tag = normalizeHashtagQuery(rawHashtag)
        if (tag.isEmpty()) {
            return flowOf(Result.success(emptyList()))
        }
        return firestore.collection(COLLECTION_HASHTAG_POSTS)
            .whereArrayContains("hashtags", tag)
            .limit(limit.coerceIn(1L, 50L))
            .snapshots()
            .map { snapshot ->
                val list = snapshot.documents
                    .mapNotNull { parseHashtagPostDoc(it) }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                Result.success(list)
            }
            .catch { error ->
                if (error is CancellationException) throw error
                val wrapped = try {
                    handleFirestoreError(error, OperationType.LIST, COLLECTION_HASHTAG_POSTS)
                } catch (logged: RuntimeException) {
                    logged
                }
                emit(Result.failure(wrapped))
            }
    }

    /**
     * One-shot Firestore query fetching posts matching [rawHashtag] via array-contains.
     */
    suspend fun searchPostsByHashtag(rawHashtag: String, limit: Long = 40L): Result<List<FirestoreHashtagPost>> {
        currentUserId()
            ?: return Result.failure(IllegalStateException("Sign in with Google to search Firestore hashtags."))
        val tag = normalizeHashtagQuery(rawHashtag)
        if (tag.isEmpty()) {
            return Result.success(emptyList())
        }
        return try {
            val snap = firestore.collection(COLLECTION_HASHTAG_POSTS)
                .whereArrayContains("hashtags", tag)
                .limit(limit.coerceIn(1L, 50L))
                .get()
                .await()
            val list = snap.documents
                .mapNotNull { parseHashtagPostDoc(it) }
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val wrapped = try {
                handleFirestoreError(e, OperationType.LIST, COLLECTION_HASHTAG_POSTS)
            } catch (logged: RuntimeException) {
                logged
            }
            Result.failure(wrapped)
        } catch (e: Exception) {
            Log.e(TAG, "Failed searching hashtag #$tag in Firestore: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Fetches recent hashtag posts from Firestore and aggregates popular hashtags with post counts.
     */
    suspend fun fetchTrendingHashtags(limit: Long = 40L): Result<List<Pair<String, Int>>> {
        currentUserId()
            ?: return Result.failure(IllegalStateException("Sign in with Google to load trending Firestore hashtags."))
        return try {
            val snap = firestore.collection(COLLECTION_HASHTAG_POSTS)
                .limit(limit.coerceIn(1L, 50L))
                .get()
                .await()
            val counts = linkedMapOf<String, Int>()
            for (doc in snap.documents) {
                val post = parseHashtagPostDoc(doc) ?: continue
                for (tag in post.hashtags.distinct()) {
                    counts[tag] = (counts[tag] ?: 0) + 1
                }
            }
            val sorted = counts.entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .map { it.key to it.value }
            Result.success(sorted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val wrapped = try {
                handleFirestoreError(e, OperationType.LIST, COLLECTION_HASHTAG_POSTS)
            } catch (logged: RuntimeException) {
                logged
            }
            Result.failure(wrapped)
        } catch (e: Exception) {
            Log.e(TAG, "Failed loading trending hashtags: ${e.message}", e)
            Result.failure(e)
        }
    }

    private fun parseHashtagPostDoc(doc: DocumentSnapshot): FirestoreHashtagPost? {
        val imageUrl = doc.getString("imageUrl") ?: return null
        val rawTags = (doc.get("hashtags") as? List<*>)
            ?.mapNotNull { (it as? String)?.let(Post::normalizeHashtag)?.takeIf(String::isNotEmpty) }
            .orEmpty()
        return FirestoreHashtagPost(
            id = doc.id,
            userId = doc.getString("userId") ?: "",
            authorName = doc.getString("authorName") ?: "member",
            authorAvatarUrl = doc.getString("authorAvatarUrl") ?: "",
            imageUrl = imageUrl,
            mediaType = doc.getString("mediaType") ?: "photo",
            videoUrl = doc.getString("videoUrl") ?: "",
            caption = doc.getString("caption") ?: "",
            location = doc.getString("location"),
            hashtags = rawTags,
            likesCount = ((doc.get("likesCount") as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
            filterId = doc.getString("filterId") ?: "original",
            filterIntensity = ((doc.get("filterIntensity") as? Number)?.toDouble() ?: 1.0).coerceIn(0.0, 1.0),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }
}
