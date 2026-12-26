package com.example.data.model

import com.example.filters.PhotoFilter

data class Comment(
    val id: String,
    val authorName: String,
    val authorAvatarUrl: String,
    val text: String,
    val timeAgo: String = "Just now",
    val likesCount: Int = 0,
    val isLiked: Boolean = false,
    val reactions: List<String> = emptyList(),
    val userReaction: String? = null,
    val userId: String = "",
    val syncedToCloud: Boolean = false,
    val postId: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class Post(
    val id: String,
    val authorName: String,
    val authorAvatarUrl: String,
    val imageUrl: String,
    val likesCount: Int,
    val isLiked: Boolean = false,
    val isSaved: Boolean = false,
    val caption: String,
    val comments: List<Comment> = emptyList(),
    val timeAgo: String = "2 hours ago",
    val location: String? = null,
    val filterId: String = PhotoFilter.ORIGINAL.id,
    val filterIntensity: Float = 1f,
    val mediaType: String = "photo",
    val videoUrl: String = "",
    val hashtags: List<String> = emptyList(),
    val authorId: String = ""
) {
    val photoFilter: PhotoFilter
        get() = PhotoFilter.fromId(filterId)

    fun effectiveVideoUrl(): String {
        if (videoUrl.isNotBlank()) return videoUrl
        val candidate = imageUrl.trim()
        return if (
            mediaType.equals("video", ignoreCase = true) ||
            candidate.endsWith(".mp4", ignoreCase = true) ||
            candidate.endsWith(".webm", ignoreCase = true)
        ) {
            candidate
        } else {
            ""
        }
    }

    fun isVideoPost(): Boolean =
        mediaType.equals("video", ignoreCase = true) || effectiveVideoUrl().isNotBlank()

    fun effectiveHashtags(): List<String> {
        val combined = linkedSetOf<String>()
        for (raw in hashtags) {
            val clean = normalizeHashtag(raw)
            if (clean.isNotEmpty()) combined.add(clean)
        }
        for (clean in extractHashtags(caption)) {
            combined.add(clean)
        }
        return combined.take(MAX_HASHTAGS)
    }

    companion object {
        const val MAX_HASHTAGS = 20
        private val HASHTAG_TOKEN_REGEX = Regex("#([A-Za-z0-9_]{1,50})")

        fun normalizeHashtag(raw: String): String {
            return raw.trim()
                .removePrefix("#")
                .lowercase()
                .replace(Regex("[^a-z0-9_]"), "")
                .take(50)
        }

        fun extractHashtags(text: String, extraTags: List<String> = emptyList()): List<String> {
            val result = linkedSetOf<String>()
            for (tag in extraTags) {
                val clean = normalizeHashtag(tag)
                if (clean.isNotEmpty()) result.add(clean)
            }
            for (match in HASHTAG_TOKEN_REGEX.findAll(text)) {
                val clean = normalizeHashtag(match.groupValues[1])
                if (clean.isNotEmpty()) result.add(clean)
            }
            return result.take(MAX_HASHTAGS)
        }
    }
}

data class Story(
    val id: String,
    val username: String,
    val avatarUrl: String,
    val storyImageUrl: String,
    val storyCaption: String = "",
    val timeAgo: String = "3h",
    val isSeen: Boolean = false,
    val isOwnStory: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val expiresAt: Long = createdAt + 24 * 60 * 60 * 1000L,
    val mediaType: String = "photo",
    val durationSeconds: Int = 5,
    val filterName: String = "Normal",
    val userId: String = "",
    val syncedToCloud: Boolean = false,
    val videoUrl: String = "",
    val thumbnailUrl: String = ""
) {
    fun effectiveVideoUrl(): String {
        if (videoUrl.isNotBlank()) return videoUrl.trim()
        val candidate = storyImageUrl.trim()
        val lower = candidate.lowercase()
        return if (
            mediaType.equals("video", ignoreCase = true) && candidate.isNotBlank() ||
            lower.endsWith(".mp4") ||
            lower.endsWith(".webm") ||
            lower.endsWith(".m3u8")
        ) {
            candidate
        } else {
            ""
        }
    }

    fun effectiveThumbnailUrl(): String {
        if (thumbnailUrl.isNotBlank()) return thumbnailUrl.trim()
        val candidate = storyImageUrl.trim()
        val lower = candidate.lowercase()
        return if (
            candidate.isNotBlank() &&
            !lower.endsWith(".mp4") &&
            !lower.endsWith(".webm") &&
            !lower.endsWith(".m3u8")
        ) {
            candidate
        } else {
            avatarUrl
        }
    }

    fun isVideoStory(): Boolean =
        mediaType.equals("video", ignoreCase = true) || effectiveVideoUrl().isNotBlank()

    fun isExpired(now: Long = System.currentTimeMillis()): Boolean = now >= expiresAt
    fun remainingHours(now: Long = System.currentTimeMillis()): Int {
        val diffMs = (expiresAt - now).coerceAtLeast(0)
        val hours = (diffMs / (1000 * 60 * 60)).toInt()
        return if (hours == 0 && diffMs > 0) 1 else hours.coerceIn(0, 24)
    }
}

data class StoryReaction(
    val id: String,
    val storyId: String,
    val storyAuthorId: String = "",
    val storyAuthorUsername: String = "",
    val senderId: String = "",
    val senderUsername: String,
    val senderAvatarUrl: String = "",
    val emoji: String,
    val createdAt: Long = System.currentTimeMillis(),
    val syncedToCloud: Boolean = false
)

data class StoryHighlight(
    val id: String,
    val title: String,
    val coverImageUrl: String,
    val storyIds: List<String> = emptyList(),
    val stories: List<ArchivedStory> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

data class ArchivedStory(
    val id: String,
    val imageUrl: String,
    val caption: String = "",
    val dateFormatted: String = "Yesterday",
    val timestamp: Long = System.currentTimeMillis()
)

data class SuggestedUser(
    val id: String,
    val username: String,
    val name: String,
    val avatarUrl: String,
    val subtitle: String,
    val isFollowing: Boolean = false
)

data class Reel(
    val id: String,
    val authorUsername: String,
    val authorAvatarUrl: String,
    val videoThumbnailUrl: String,
    val caption: String,
    val audioTitle: String,
    val likesCount: Int,
    val commentsCount: Int,
    val isLiked: Boolean = false,
    val isFollowing: Boolean = false,
    val comments: List<Comment> = emptyList(),
    val videoUrl: String = "",
    val durationSeconds: Int = 15,
    val audioUrl: String = "",
    val audioStartOffsetMs: Long = 0L,
    val originalAudioVolume: Float = 0.25f,
    val musicVolume: Float = 1f,
    val isSaved: Boolean = false
) {
    fun effectiveVideoUrl(): String {
        if (videoUrl.isNotBlank()) return videoUrl
        val thumb = videoThumbnailUrl.trim()
        return if (
            thumb.endsWith(".mp4", ignoreCase = true) ||
            thumb.endsWith(".webm", ignoreCase = true) ||
            thumb.startsWith("file://", ignoreCase = true) ||
            thumb.startsWith("content://", ignoreCase = true)
        ) {
            thumb
        } else {
            ""
        }
    }
}

data class UserProfile(
    val username: String = "your_username",
    val displayName: String = "Creative Explorer",
    val avatarUrl: String = "https://i.pravatar.cc/150?img=12",
    val bio: String = "📸 Capturing raw frames & vibrant perspectives\n✈️ Currently exploring Tokyo & Kyoto\n✨ Design & Tech creator",
    val website: String = "creative.lens/portfolio",
    val postsCount: Int = 12,
    val followersCount: Int = 1420,
    val followingCount: Int = 384,
    val highlights: List<StoryHighlight> = listOf(
        StoryHighlight("h1", "Travel ✈️", "https://images.unsplash.com/photo-1500530855697-b586d89ba3ee?auto=format&fit=crop&w=300&q=80"),
        StoryHighlight("h2", "Nature 🌿", "https://images.unsplash.com/photo-1470770841072-f978cf4d019e?auto=format&fit=crop&w=300&q=80"),
        StoryHighlight("h3", "Vibes ✨", "https://images.unsplash.com/photo-1517841905240-472988babdf9?auto=format&fit=crop&w=300&q=80"),
        StoryHighlight("h4", "City 🏙️", "https://images.unsplash.com/photo-1493246507139-91e8fad9978e?auto=format&fit=crop&w=300&q=80")
    )
)

data class DirectMessage(
    val id: String,
    val senderUsername: String,
    val text: String,
    val timestamp: String = "Just now",
    val isMe: Boolean = true,
    val isSeen: Boolean = true,
    val seenAt: String = "Just now",
    val readStatus: Boolean = true,
    val isEncrypted: Boolean = true,
    val encryptionVersion: String = "e2ee-v1",
    val ciphertextPreview: String = "",
    val sharedPost: SharedPostAttachment? = null,
    val reactions: Map<String, String> = emptyMap()
)

data class Conversation(
    val id: String,
    val participantUsername: String,
    val participantName: String,
    val participantAvatarUrl: String,
    val isOnline: Boolean = true,
    val lastMessage: String,
    val lastMessageTime: String,
    val unreadCount: Int = 0,
    val messages: List<DirectMessage> = emptyList(),
    val participantId: String = "",
    val syncedToCloud: Boolean = false,
    val isEncrypted: Boolean = true,
    val peerPublicKey: String = "",
    val safetyNumber: String = "",
    val isKeyVerified: Boolean = false
)

enum class ActivityType {
    LIKE,
    COMMENT,
    MENTION,
    FOLLOW
}

data class ActivityItem(
    val id: String,
    val type: ActivityType,
    val username: String,
    val userAvatarUrl: String,
    val actionText: String,
    val targetPostImageUrl: String? = null,
    val commentSnippet: String? = null,
    val timeAgo: String,
    val section: String = "Today",
    val isFollowing: Boolean = false,
    val targetId: String? = null,
    val isRead: Boolean = true,
    val syncedToCloud: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
)

fun computeActivitySection(
    timestampMillis: Long,
    nowMillis: Long = System.currentTimeMillis()
): String {
    val diffMs = (nowMillis - timestampMillis).coerceAtLeast(0L)
    val hours = diffMs / 3_600_000L
    val days = diffMs / 86_400_000L
    return when {
        hours < 24L -> "Today"
        days < 2L -> "Yesterday"
        days < 7L -> "This week"
        else -> "Earlier"
    }
}

data class LiveStream(
    val id: String,
    val hostUserId: String = "",
    val hostUsername: String,
    val hostAvatarUrl: String,
    val title: String,
    val isLive: Boolean = true,
    val viewerCount: Int = 1,
    val likesCount: Int = 0,
    val streamUrl: String = "",
    val thumbnailUrl: String = "",
    val startedAt: Long = System.currentTimeMillis(),
    val isOwnStream: Boolean = false,
    val syncedToCloud: Boolean = false,
    val pinnedCommentId: String = "",
    val pinnedCommentAuthor: String = "",
    val pinnedCommentText: String = ""
)

data class LiveComment(
    val id: String,
    val liveStreamId: String,
    val senderId: String = "",
    val senderUsername: String,
    val senderAvatarUrl: String = "",
    val text: String,
    val isReaction: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

enum class PostStatsRange(val days: Int, val label: String) {
    SEVEN_DAYS(7, "7D"),
    FOURTEEN_DAYS(14, "14D"),
    THIRTY_DAYS(30, "30D")
}

enum class PostTrendMetric(val label: String) {
    REACH("Reach"),
    IMPRESSIONS("Impressions"),
    PROFILE_VISITS("Profile Visits")
}

data class PostTrendPoint(
    val label: String,
    val reach: Int,
    val impressions: Int,
    val profileVisits: Int
)

data class PostInsightsData(
    val postId: String,
    val totalImpressions: Int,
    val reachCount: Int,
    val profileVisits: Int,
    val impressionsDeltaPercent: Int,
    val reachDeltaPercent: Int,
    val profileVisitsDeltaPercent: Int,
    val followerReachPercent: Int,
    val nonFollowerReachPercent: Int,
    val engagementCount: Int,
    val dailyTrends: List<PostTrendPoint>
)

enum class AudioSourceType {
    TRENDING,
    LOCAL
}

data class AudioTrack(
    val id: String,
    val title: String,
    val artist: String,
    val durationSeconds: Int,
    val audioUrl: String,
    val coverUrl: String = "",
    val genre: String = "Pop",
    val isTrending: Boolean = false,
    val sourceType: AudioSourceType = AudioSourceType.TRENDING,
    val bpm: Int = 112,
    val usageCountLabel: String = "14.2K reels"
) {
    val formattedTitle: String
        get() = if (artist.isNotBlank()) "$title • $artist" else title
}

data class ReelAudioSelection(
    val track: AudioTrack,
    val startOffsetMs: Long = 0L,
    val musicVolume: Float = 1f,
    val originalAudioVolume: Float = 0.25f
)



