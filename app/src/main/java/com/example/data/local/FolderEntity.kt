package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val iconName: String = "folder",
    val createdAt: Long = System.currentTimeMillis(),
    val sortOrder: Int = 0
)

object SystemFolders {
    const val ALL_NOTES_ID = -1L
    const val LOCKED_NOTES_ID = -2L
    const val TRASH_ID = -3L
}
