package com.example.data.repository

import com.example.data.local.FolderDao
import com.example.data.local.FolderEntity
import com.example.data.local.FolderWithCount
import com.example.data.local.NoteDao
import com.example.data.local.NoteEntity
import com.example.data.local.SystemFolders
import kotlinx.coroutines.flow.Flow

class NotepadRepository(
    private val noteDao: NoteDao,
    private val folderDao: FolderDao
) {
    val foldersWithCount: Flow<List<FolderWithCount>> = folderDao.observeFoldersWithCount()
    val allFolders: Flow<List<FolderEntity>> = folderDao.observeAllFolders()
    val allNotesCount: Flow<Int> = noteDao.observeAllNotesCount()
    val lockedNotesCount: Flow<Int> = noteDao.observeLockedNotesCount()
    val trashCount: Flow<Int> = noteDao.observeTrashCount()

    fun observeNotesForFolder(folderId: Long): Flow<List<NoteEntity>> {
        return when (folderId) {
            SystemFolders.ALL_NOTES_ID -> noteDao.observeAllActiveNotes()
            SystemFolders.LOCKED_NOTES_ID -> noteDao.observeLockedNotes()
            SystemFolders.TRASH_ID -> noteDao.observeTrashedNotes()
            else -> noteDao.observeNotesByFolder(folderId)
        }
    }

    fun observeAllActiveNotes(): Flow<List<NoteEntity>> = noteDao.observeAllActiveNotes()

    fun observeNoteById(noteId: Long): Flow<NoteEntity?> = noteDao.observeNoteById(noteId)

    suspend fun getNoteById(noteId: Long): NoteEntity? = noteDao.getNoteById(noteId)

    suspend fun getFolderById(folderId: Long): FolderEntity? = folderDao.getFolderById(folderId)

    suspend fun createNote(
        title: String = "",
        content: String = "",
        folderId: Long? = null,
        isLocked: Boolean = false
    ): Long {
        val now = System.currentTimeMillis()
        val resolvedFolderId = folderId?.takeIf { it > 0L }
        return noteDao.insertNote(
            NoteEntity(
                title = title,
                content = content,
                folderId = resolvedFolderId,
                isLocked = isLocked,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun saveNote(note: NoteEntity) {
        noteDao.updateNote(note.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun setNotePinned(noteId: Long, pinned: Boolean) {
        noteDao.setPinned(noteId, pinned)
    }

    suspend fun setNoteLocked(noteId: Long, locked: Boolean) {
        noteDao.setLocked(noteId, locked)
    }

    suspend fun moveNoteToFolder(noteId: Long, folderId: Long?) {
        noteDao.moveToFolder(noteId, folderId?.takeIf { it > 0L })
    }

    suspend fun moveNoteToTrash(noteId: Long) {
        noteDao.moveToTrash(noteId)
    }

    suspend fun restoreNoteFromTrash(noteId: Long) {
        noteDao.restoreFromTrash(noteId)
    }

    suspend fun deleteNotePermanently(noteId: Long) {
        noteDao.deletePermanently(noteId)
    }

    suspend fun emptyTrash() {
        noteDao.emptyTrash()
    }

    suspend fun createFolder(name: String, iconName: String = "folder"): Long {
        return folderDao.insertFolder(
            FolderEntity(
                name = name.trim(),
                iconName = iconName,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun renameFolder(folderId: Long, newName: String) {
        folderDao.renameFolder(folderId, newName.trim())
    }

    suspend fun deleteFolder(folderId: Long) {
        folderDao.deleteFolderById(folderId)
    }
}
