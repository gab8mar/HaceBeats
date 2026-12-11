package com.hacebeats.studio.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProjectEntity::class,
        ChannelEntity::class,
        MidiNoteEntity::class,
        AudioTrackEntity::class,
        CloudPackEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class HaceBeatsDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun cloudPackDao(): CloudPackDao

    companion object {
        @Volatile
        private var instance: HaceBeatsDatabase? = null

        fun getInstance(context: Context): HaceBeatsDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    HaceBeatsDatabase::class.java,
                    "hacebeats_studio.db"
                ).build().also { instance = it }
            }
        }
    }
}
