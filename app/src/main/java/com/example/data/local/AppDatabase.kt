package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LikedPostEntity::class,
        SavedPostEntity::class,
        MessageEntity::class,
        BlockedUserEntity::class,
        UserProfileEntity::class,
        HighlightEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun likedPostDao(): LikedPostDao
    abstract fun savedPostDao(): SavedPostDao
    abstract fun messageDao(): MessageDao
    abstract fun blockedUserDao(): BlockedUserDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun highlightDao(): HighlightDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "instaindi_database.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
