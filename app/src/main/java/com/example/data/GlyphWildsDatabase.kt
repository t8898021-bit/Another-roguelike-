package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SavedRunSummary::class,
        HallOfFameEntry::class,
        ArtifactCodexEntry::class
    ],
    version = 1,
    exportSchema = false
)
abstract class GlyphWildsDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao

    companion object {
        @Volatile
        private var instance: GlyphWildsDatabase? = null

        fun getInstance(context: Context): GlyphWildsDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GlyphWildsDatabase::class.java,
                    "glyphwilds_offline.db"
                ).build().also { instance = it }
            }
        }
    }
}
