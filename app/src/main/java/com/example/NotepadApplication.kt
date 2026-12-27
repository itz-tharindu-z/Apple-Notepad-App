package com.example

import android.app.Application
import com.example.data.local.NotepadDatabase
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.NotepadRepository

class AppContainer(application: Application) {
    private val database: NotepadDatabase by lazy { NotepadDatabase.getInstance(application) }
    val repository: NotepadRepository by lazy {
        NotepadRepository(
            noteDao = database.noteDao(),
            folderDao = database.folderDao()
        )
    }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(application) }
}

class NotepadApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
