package sk.alfi.alfinotes

import android.app.Application
import sk.alfi.alfinotes.data.AppDatabase
import sk.alfi.alfinotes.data.NotesRepository
import sk.alfi.alfinotes.sync.SyncApi

class AlfiNotesApp : Application() {
    val repository: NotesRepository by lazy {
        NotesRepository(
            database = AppDatabase.open(this),
            preferences = getSharedPreferences("alfinotes", MODE_PRIVATE),
            apiFactory = { baseUrl, token -> SyncApi.create(baseUrl = baseUrl, token = token) },
        )
    }
}
