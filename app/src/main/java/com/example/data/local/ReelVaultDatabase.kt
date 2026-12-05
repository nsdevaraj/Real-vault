package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [WatchedFolderEntity::class, BackupVideoEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ReelVaultDatabase : RoomDatabase() {
    abstract fun reelVaultDao(): ReelVaultDao

    companion object {
        @Volatile
        private var instance: ReelVaultDatabase? = null

        fun getInstance(context: Context): ReelVaultDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ReelVaultDatabase::class.java,
                    "reelvault.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
