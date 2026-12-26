package com.example.data.model

import org.json.JSONObject

/**
 * Structured snapshot of a feed post or reel shared inside a Direct Message.
 * Embedded inside the E2EE ciphertext envelope so shared post previews survive
 * Firestore encryption and Room local storage without schema changes.
 */
data class SharedPostAttachment(
    val postId: String,
    val authorName: String,
    val authorAvatarUrl: String = "",
    val imageUrl: String = "",
    val caption: String = "",
    val mediaType: String = "photo",
    val location: String = "",
    val likesCount: Int = 0,
    val timeAgo: String = "",
    val note: String = ""
) {
    fun isVideo(): Boolean = mediaType.equals("video", ignoreCase = true)

    fun toPost(): Post = Post(
        id = postId,
        authorName = authorName,
        authorAvatarUrl = authorAvatarUrl,
        imageUrl = imageUrl,
        likesCount = likesCount,
        isLiked = false,
        caption = caption,
        timeAgo = timeAgo.ifBlank { "Shared" },
        location = location,
        mediaType = mediaType
    )
}

object SharedPostMessageCodec {
    private const val WIRE_VERSION = 1
    private const val TYPE_SHARED_POST = "shared_post"

    fun fromPost(post: Post, note: String = ""): SharedPostAttachment {
        return SharedPostAttachment(
            postId = post.id,
            authorName = post.authorName.take(80),
            authorAvatarUrl = post.authorAvatarUrl.take(400),
            imageUrl = post.imageUrl.take(400),
            caption = post.caption.trim().take(220),
            mediaType = post.mediaType.ifBlank { "photo" }.take(24),
            location = post.location?.trim()?.take(80).orEmpty(),
            likesCount = post.likesCount,
            timeAgo = post.timeAgo.take(32),
            note = note.trim().take(200)
        )
    }

    fun buildReadableSummary(post: Post, note: String = ""): String {
        val cleanNote = note.trim()
        val captionPreview = post.caption.trim().take(120)
        val isVideo = post.mediaType.equals("video", ignoreCase = true)
        val postSummary = if (captionPreview.isNotBlank()) {
            if (isVideo) "🎬 Shared reel by @${post.authorName}: \"$captionPreview\""
            else "📸 Shared post by @${post.authorName}: \"$captionPreview\""
        } else {
            if (isVideo) "🎬 Shared a reel by @${post.authorName}"
            else "📸 Shared a post by @${post.authorName}"
        }
        return if (cleanNote.isNotBlank()) "$cleanNote\n$postSummary" else postSummary
    }

    fun encodeWirePayload(readableText: String, sharedPost: SharedPostAttachment?): String {
        if (sharedPost == null) return readableText
        return runCatching {
            JSONObject().apply {
                put("__ig_dm_v", WIRE_VERSION)
                put("type", TYPE_SHARED_POST)
                put("text", readableText.take(600))
                put("postId", sharedPost.postId.take(128))
                put("authorName", sharedPost.authorName.take(80))
                put("authorAvatarUrl", sharedPost.authorAvatarUrl.take(400))
                put("imageUrl", sharedPost.imageUrl.take(400))
                put("caption", sharedPost.caption.take(220))
                put("mediaType", sharedPost.mediaType.take(24))
                put("location", sharedPost.location.take(80))
                put("likesCount", sharedPost.likesCount)
                put("timeAgo", sharedPost.timeAgo.take(32))
                put("note", sharedPost.note.take(200))
            }.toString()
        }.getOrElse { readableText }
    }

    fun decodeWirePayload(raw: String): Pair<String, SharedPostAttachment?> {
        val trimmed = raw.trimStart()
        if (!trimmed.startsWith("{") || !trimmed.contains("\"__ig_dm_v\"")) {
            return raw to null
        }
        return runCatching {
            val json = JSONObject(trimmed)
            if (json.optString("type") != TYPE_SHARED_POST) {
                return@runCatching raw to null
            }
            val postId = json.optString("postId")
            val authorName = json.optString("authorName")
            if (postId.isBlank() || authorName.isBlank()) {
                return@runCatching raw to null
            }
            val attachment = SharedPostAttachment(
                postId = postId,
                authorName = authorName,
                authorAvatarUrl = json.optString("authorAvatarUrl"),
                imageUrl = json.optString("imageUrl"),
                caption = json.optString("caption"),
                mediaType = json.optString("mediaType", "photo").ifBlank { "photo" },
                location = json.optString("location"),
                likesCount = json.optInt("likesCount", 0),
                timeAgo = json.optString("timeAgo"),
                note = json.optString("note")
            )
            val fallbackSummary = if (attachment.isVideo()) {
                "🎬 Shared reel by @${attachment.authorName}"
            } else {
                "📸 Shared post by @${attachment.authorName}"
            }
            val displayText = json.optString("text").ifBlank { fallbackSummary }
            displayText to attachment
        }.getOrElse {
            raw to null
        }
    }
}
