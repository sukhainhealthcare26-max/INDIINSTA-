package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LikedPostDao {
    @Query("SELECT postId FROM liked_posts")
    fun getLikedPostIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLikedPost(likedPost: LikedPostEntity)

    @Query("DELETE FROM liked_posts WHERE postId = :postId")
    suspend fun deleteLikedPost(postId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM liked_posts WHERE postId = :postId)")
    suspend fun isPostLiked(postId: String): Boolean
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM private_messages WHERE conversationId = :conversationId ORDER BY timestamp ASC")
    fun getMessagesForConversation(conversationId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM private_messages ORDER BY timestamp DESC")
    fun getAllMessages(): Flow<List<MessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<MessageEntity>)

    @Query("UPDATE private_messages SET readStatus = 1 WHERE conversationId = :conversationId")
    suspend fun markMessagesAsRead(conversationId: String)

    @Query("UPDATE private_messages SET readStatus = :readStatus WHERE id = :messageId")
    suspend fun updateMessageReadStatus(messageId: String, readStatus: Boolean)

    @Query("DELETE FROM private_messages WHERE id = :id")
    suspend fun deleteMessage(id: String)

    @Query("DELETE FROM private_messages WHERE conversationId = :conversationId")
    suspend fun deleteMessagesByConversation(conversationId: String)
}

@Dao
interface BlockedUserDao {
    @Query("SELECT username FROM blocked_users")
    fun getBlockedUsernames(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun blockUser(entity: BlockedUserEntity)

    @Query("DELETE FROM blocked_users WHERE username = :username")
    suspend fun unblockUser(username: String)

    @Query("SELECT EXISTS(SELECT 1 FROM blocked_users WHERE username = :username)")
    suspend fun isUserBlocked(username: String): Boolean
}

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE username = :username LIMIT 1")
    fun getUserProfile(username: String = "your_username"): Flow<UserProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveUserProfile(profile: UserProfileEntity)
}

@Dao
interface HighlightDao {
    @Query("SELECT * FROM story_highlights ORDER BY createdAt ASC")
    fun getAllHighlights(): Flow<List<HighlightEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHighlight(highlight: HighlightEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHighlights(highlights: List<HighlightEntity>)

    @Query("DELETE FROM story_highlights WHERE id = :id")
    suspend fun deleteHighlight(id: String)

    @Query("SELECT COUNT(*) FROM story_highlights")
    suspend fun getHighlightCount(): Int

    @Query("DELETE FROM story_highlights")
    suspend fun clearAll()
}

