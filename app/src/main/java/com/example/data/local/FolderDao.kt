package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class FolderWithCount(
    val id: Long,
    val name: String,
    val iconName: String,
    val createdAt: Long,
    val sortOrder: Int,
    val noteCount: Int
)

@Dao
interface FolderDao {
    @Query(
        """
        SELECT f.id, f.name, f.iconName, f.createdAt, f.sortOrder,
               COUNT(n.id) AS noteCount
        FROM folders f
        LEFT JOIN notes n ON n.folderId = f.id AND n.isDeleted = 0
        GROUP BY f.id
        ORDER BY f.sortOrder ASC, f.name COLLATE NOCASE ASC
        """
    )
    fun observeFoldersWithCount(): Flow<List<FolderWithCount>>

    @Query("SELECT * FROM folders ORDER BY sortOrder ASC, name COLLATE NOCASE ASC")
    fun observeAllFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE id = :id LIMIT 1")
    suspend fun getFolderById(id: Long): FolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: FolderEntity): Long

    @Update
    suspend fun updateFolder(folder: FolderEntity)

    @Query("UPDATE folders SET name = :name WHERE id = :id")
    suspend fun renameFolder(id: Long, name: String)

    @Delete
    suspend fun deleteFolder(folder: FolderEntity)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteFolderById(id: Long)
}
