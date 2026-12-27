package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [FolderEntity::class, NoteEntity::class],
    version = 1,
    exportSchema = false
)
abstract class NotepadDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun folderDao(): FolderDao

    companion object {
        @Volatile
        private var INSTANCE: NotepadDatabase? = null

        fun getInstance(context: Context): NotepadDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NotepadDatabase::class.java,
                    "notepad_database"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
