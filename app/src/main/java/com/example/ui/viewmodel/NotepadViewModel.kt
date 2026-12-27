package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.FolderEntity
import com.example.data.local.FolderWithCount
import com.example.data.local.NoteEntity
import com.example.data.preferences.AppSettings
import com.example.data.preferences.SettingsDataStore
import com.example.data.preferences.ThemeMode
import com.example.data.repository.NotepadRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NotepadViewModel(
    private val repository: NotepadRepository,
    private val settingsDataStore: SettingsDataStore
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsDataStore.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppSettings()
        )

    val foldersWithCount: StateFlow<List<FolderWithCount>> = repository.foldersWithCount
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val allFolders: StateFlow<List<FolderEntity>> = repository.allFolders
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val allNotesCount: StateFlow<Int> = repository.allNotesCount
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0
        )

    val lockedNotesCount: StateFlow<Int> = repository.lockedNotesCount
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0
        )

    val trashCount: StateFlow<Int> = repository.trashCount
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0
        )

    val allActiveNotes: StateFlow<List<NoteEntity>> = repository.observeAllActiveNotes()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _unlockedNoteIds = MutableStateFlow<Set<Long>>(emptySet())
    val unlockedNoteIds: StateFlow<Set<Long>> = _unlockedNoteIds.asStateFlow()

    private val _isLockedFolderUnlocked = MutableStateFlow(false)
    val isLockedFolderUnlocked: StateFlow<Boolean> = _isLockedFolderUnlocked.asStateFlow()

    fun observeNotesForFolder(folderId: Long): Flow<List<NoteEntity>> {
        return repository.observeNotesForFolder(folderId)
    }

    fun observeNoteById(noteId: Long): Flow<NoteEntity?> {
        return repository.observeNoteById(noteId)
    }

    suspend fun getNoteById(noteId: Long): NoteEntity? = repository.getNoteById(noteId)

    suspend fun getFolderById(folderId: Long): FolderEntity? = repository.getFolderById(folderId)

    fun markNoteUnlocked(noteId: Long) {
        _unlockedNoteIds.update { it + noteId }
    }

    fun markNoteRelocked(noteId: Long) {
        _unlockedNoteIds.update { it - noteId }
    }

    fun markLockedFolderUnlocked(unlocked: Boolean) {
        _isLockedFolderUnlocked.value = unlocked
    }

    fun onAppBackgrounded() {
        if (settings.value.autoLockOnBackground) {
            _unlockedNoteIds.value = emptySet()
            _isLockedFolderUnlocked.value = false
        }
    }

    fun createNote(
        folderId: Long?,
        isLocked: Boolean = false,
        onCreated: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val newId = repository.createNote(folderId = folderId, isLocked = isLocked)
            if (isLocked) {
                markNoteUnlocked(newId)
            }
            onCreated(newId)
        }
    }

    fun saveNote(note: NoteEntity) {
        viewModelScope.launch {
            repository.saveNote(note)
        }
    }

    suspend fun saveNoteImmediate(note: NoteEntity) {
        repository.saveNote(note)
    }

    fun cleanupIfEmpty(noteId: Long, title: String, content: String) {
        if (title.isBlank() && content.isBlank()) {
            viewModelScope.launch {
                val existing = repository.getNoteById(noteId)
                if (existing != null && existing.title.isBlank() && existing.content.isBlank()) {
                    repository.deleteNotePermanently(noteId)
                    markNoteRelocked(noteId)
                }
            }
        }
    }

    fun setNotePinned(noteId: Long, pinned: Boolean) {
        viewModelScope.launch {
            repository.setNotePinned(noteId, pinned)
        }
    }

    fun setNoteLocked(noteId: Long, locked: Boolean, keepUnlockedInSession: Boolean = false) {
        viewModelScope.launch {
            repository.setNoteLocked(noteId, locked)
            if (locked) {
                if (keepUnlockedInSession) markNoteUnlocked(noteId)
                else markNoteRelocked(noteId)
            } else {
                markNoteRelocked(noteId)
            }
        }
    }

    fun moveNoteToFolder(noteId: Long, folderId: Long?) {
        viewModelScope.launch {
            repository.moveNoteToFolder(noteId, folderId)
        }
    }

    fun moveNoteToTrash(noteId: Long) {
        viewModelScope.launch {
            repository.moveNoteToTrash(noteId)
            markNoteRelocked(noteId)
        }
    }

    fun restoreNoteFromTrash(noteId: Long) {
        viewModelScope.launch {
            repository.restoreNoteFromTrash(noteId)
        }
    }

    fun deleteNotePermanently(noteId: Long) {
        viewModelScope.launch {
            repository.deleteNotePermanently(noteId)
            markNoteRelocked(noteId)
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            repository.emptyTrash()
        }
    }

    fun createFolder(name: String, iconName: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.createFolder(trimmed, iconName)
        }
    }

    fun renameFolder(folderId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.renameFolder(folderId, trimmed)
        }
    }

    fun deleteFolder(folderId: Long) {
        viewModelScope.launch {
            repository.deleteFolder(folderId)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            settingsDataStore.setThemeMode(mode)
        }
    }

    fun setRequireBiometricForLocked(required: Boolean) {
        viewModelScope.launch {
            settingsDataStore.setRequireBiometricForLocked(required)
        }
    }

    fun setAutoLockOnBackground(enabled: Boolean) {
        viewModelScope.launch {
            settingsDataStore.setAutoLockOnBackground(enabled)
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return NotepadViewModel(
                        repository = container.repository,
                        settingsDataStore = container.settingsDataStore
                    ) as T
                }
            }
        }
    }
}
