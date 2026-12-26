package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "saved_posts")
data class SavedPostEntity(
    @PrimaryKey
    val postId: String,
    val savedAt: Long = System.currentTimeMillis()
)

@Dao
interface SavedPostDao {
    @Query("SELECT postId FROM saved_posts ORDER BY savedAt DESC")
    fun getSavedPostIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedPost(savedPost: SavedPostEntity)

    @Query("DELETE FROM saved_posts WHERE postId = :postId")
    suspend fun deleteSavedPost(postId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM saved_posts WHERE postId = :postId)")
    fun isPostSaved(postId: String): Flow<Boolean>

    @Query("DELETE FROM saved_posts")
    suspend fun clearAll()
}
