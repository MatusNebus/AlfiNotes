package sk.alfi.alfinotes.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sk.alfi.alfinotes.data.NotesRepository

data class SettingsState(
    val serverUrl: String,
    val token: String,
)

data class SyncUiState(
    val message: String? = null,
    val syncing: Boolean = false,
    val error: Boolean = false,
)

class MainViewModel(private val repository: NotesRepository) : ViewModel() {
    val tasks = repository.tasks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val notes = repository.notes().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val outboxCount = repository.outboxCount().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _settings = MutableStateFlow(SettingsState(repository.serverUrl(), repository.token()))
    val settings = _settings.asStateFlow()

    private val _settingsMessage = MutableStateFlow<String?>(null)
    val settingsMessage = _settingsMessage.asStateFlow()

    private val _syncState = MutableStateFlow(SyncUiState())
    val syncState = _syncState.asStateFlow()

    init {
        viewModelScope.launch {
            syncInternal()
        }
    }

    fun addTask(text: String) {
        viewModelScope.launch {
            if (repository.addTask(text)) {
                syncInternal()
            }
        }
    }

    fun addNote(title: String?, text: String) {
        viewModelScope.launch {
            if (repository.addNote(title, text)) {
                syncInternal()
            }
        }
    }

    fun setTaskDone(id: Long, done: Boolean) {
        viewModelScope.launch {
            repository.setTaskDone(id, done)
            syncInternal()
        }
    }

    fun saveSettings(serverUrl: String, token: String) {
        repository.updateSettings(serverUrl, token)
        _settings.value = SettingsState(repository.serverUrl(), repository.token())
        _settingsMessage.value = "Settings saved"
        viewModelScope.launch {
            delay(1800)
            if (_settingsMessage.value == "Settings saved") {
                _settingsMessage.value = null
            }
        }
        viewModelScope.launch { syncInternal() }
    }

    fun sync() {
        viewModelScope.launch { syncInternal() }
    }

    fun clearSyncMessage() {
        if (!_syncState.value.syncing) {
            _syncState.value = SyncUiState()
        }
    }

    private suspend fun syncInternal() {
        _syncState.value = SyncUiState(message = "Syncing...", syncing = true)
        val result = repository.syncOnce()
        if (result.error == null) {
            val message = when {
                result.remainingCount > 0 -> "Not synced: ${result.remainingCount} items"
                result.pulledCount > 0 -> "Pulled ${result.pulledCount}"
                else -> "Synced"
            }
            _syncState.value = SyncUiState(message = message)
            if (result.remainingCount == 0) {
                delay(1400)
                if (_syncState.value.message == message && !_syncState.value.error) {
                    _syncState.value = SyncUiState()
                }
            }
        } else {
            _syncState.value = SyncUiState(message = "Sync failed: ${result.error}", error = true)
        }
    }
}

class MainViewModelFactory(private val repository: NotesRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(repository) as T
}
