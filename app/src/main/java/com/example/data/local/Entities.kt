package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "liked_posts")
data class LikedPostEntity(
    @PrimaryKey
    val postId: String,
    val likedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "private_messages")
data class MessageEntity(
    @PrimaryKey
    val id: String,
    val conversationId: String,
    val senderUsername: String,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val timeFormatted: String = "Just now",
    val isMe: Boolean = false,
    val readStatus: Boolean = false
)

@Entity(tableName = "blocked_users")
data class BlockedUserEntity(
    @PrimaryKey
    val username: String,
    val blockedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey
    val username: String = "your_username",
    val displayName: String,
    val bio: String,
    val avatarUrl: String = "https://i.pravatar.cc/150?img=12",
    val website: String = "creative.lens/portfolio",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "story_highlights")
data class HighlightEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val coverImageUrl: String,
    val storyIdsCsv: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

