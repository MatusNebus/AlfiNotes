package sk.alfi.alfinotes.data

import android.content.SharedPreferences
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import retrofit2.HttpException
import sk.alfi.alfinotes.BuildConfig
import sk.alfi.alfinotes.sync.CaptureNoteRequest
import sk.alfi.alfinotes.sync.CaptureShareRequest
import sk.alfi.alfinotes.sync.CaptureTaskRequest
import sk.alfi.alfinotes.sync.SyncApi

data class SyncResult(
    val syncedCount: Int,
    val pulledCount: Int = 0,
    val remainingCount: Int,
    val error: String? = null,
)

class NotesRepository(
    private val database: AppDatabase,
    private val preferences: SharedPreferences,
    private val apiFactory: (baseUrl: String, token: String) -> SyncApi,
) {
    private val dao = database.dao()

    fun tasks(): Flow<List<LocalTask>> = dao.tasks()

    fun notes(): Flow<List<LocalNote>> = dao.notes()

    fun outboxCount(): Flow<Int> = dao.outboxCount()

    fun serverUrl(): String = preferences.getString(KEY_SERVER_URL, DEFAULT_SERVER_URL) ?: DEFAULT_SERVER_URL

    fun token(): String = preferences.getString(KEY_TOKEN, DEFAULT_TOKEN) ?: DEFAULT_TOKEN

    fun updateSettings(serverUrl: String, token: String) {
        preferences.edit()
            .putString(KEY_SERVER_URL, normalizeBaseUrl(serverUrl))
            .putString(KEY_TOKEN, token.trim())
            .apply()
    }

    suspend fun addTask(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        val id = dao.insertTask(LocalTask(text = trimmed))
        dao.insertOutbox(OutboxItem(type = "task", localEntityId = id, title = null, text = trimmed, uri = null, mimeType = null))
        return true
    }

    suspend fun addNote(title: String?, text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        val cleanTitle = title?.trim()?.ifEmpty { null }
        val id = dao.insertNote(LocalNote(title = cleanTitle, text = trimmed))
        dao.insertOutbox(OutboxItem(type = "note", localEntityId = id, title = cleanTitle, text = trimmed, uri = null, mimeType = null))
        return true
    }

    suspend fun queueShare(title: String?, text: String?, uri: String?, mimeType: String?): Boolean {
        dao.insertOutbox(
            OutboxItem(
                type = "share",
                localEntityId = null,
                title = title,
                text = text,
                uri = uri,
                mimeType = mimeType,
            ),
        )
        return true
    }

    suspend fun setTaskDone(id: Long, done: Boolean) {
        val task = dao.taskById(id) ?: return
        dao.setTaskDone(id, done)
        if (done) {
            dao.deleteTaskOutbox(id)
        } else if (!task.synced) {
            dao.insertOutbox(OutboxItem(type = "task", localEntityId = id, title = null, text = task.text, uri = null, mimeType = null))
        }
    }

    suspend fun syncOnce(): SyncResult {
        val api = apiFactory(serverUrl(), token())
        var syncedCount = 0
        dao.outbox().forEach { item ->
            try {
                when (item.type) {
                    "task" -> {
                        val task = item.localEntityId?.let { dao.taskById(it) }
                        if (task?.done == true) {
                            dao.deleteOutbox(item.id)
                            return@forEach
                        }
                        api.captureTask(CaptureTaskRequest(text = item.text.orEmpty()))
                        item.localEntityId?.let { dao.markTaskSynced(it) }
                    }

                    "note" -> {
                        api.captureNote(CaptureNoteRequest(title = item.title ?: "AlfiNotes", text = item.text.orEmpty()))
                        item.localEntityId?.let { dao.markNoteSynced(it) }
                    }

                    "share" -> {
                        api.captureShare(
                            CaptureShareRequest(
                                title = item.title ?: "Shared item",
                                text = item.text,
                                url = item.uri,
                                mimeType = item.mimeType,
                            ),
                        )
                    }
                }
                dao.deleteOutbox(item.id)
                syncedCount += 1
            } catch (exception: Exception) {
                dao.bumpAttempt(item.id)
                return SyncResult(
                    syncedCount = syncedCount,
                    pulledCount = 0,
                    remainingCount = dao.outbox().size,
                    error = exception.syncErrorText(),
                )
            }
        }
        return try {
            val pulledCount = pullRemoteTasks(api)
            SyncResult(syncedCount = syncedCount, pulledCount = pulledCount, remainingCount = dao.outbox().size)
        } catch (exception: Exception) {
            SyncResult(
                syncedCount = syncedCount,
                pulledCount = 0,
                remainingCount = dao.outbox().size,
                error = exception.syncErrorText(),
            )
        }
    }

    private suspend fun pullRemoteTasks(api: SyncApi): Int {
        var pulledCount = 0
        api.tasks().tasks
            .mapNotNull { line -> line.toRemoteTask() }
            .distinctBy { it.remoteKey }
            .forEach { remoteTask ->
                val existingByKey = dao.taskByRemoteKey(remoteTask.remoteKey)
                if (existingByKey != null) {
                    if (!existingByKey.synced || existingByKey.source != REMOTE_SOURCE) {
                        dao.markTaskPulled(existingByKey.id, remoteTask.remoteKey, REMOTE_SOURCE)
                    }
                    return@forEach
                }

                val existingByText = dao.taskByText(remoteTask.text)
                if (existingByText != null) {
                    dao.markTaskPulled(existingByText.id, remoteTask.remoteKey, REMOTE_SOURCE)
                    return@forEach
                }

                dao.insertTask(
                    LocalTask(
                        text = remoteTask.text,
                        synced = true,
                        remoteKey = remoteTask.remoteKey,
                        source = REMOTE_SOURCE,
                    ),
                )
                pulledCount += 1
            }
        return pulledCount
    }

    private data class RemoteTask(val text: String, val remoteKey: String)

    private fun String.toRemoteTask(): RemoteTask? {
        val text = replace(Regex("<!--.*?-->"), "")
            .replace(Regex("^\\s*[-*+]?\\s*(?:\\[[ xX]\\]\\s*)?"), "")
            .replace(Regex("\\s*_\\([^)]*\\)_\\s*$"), "")
            .trim()
        if (text.isEmpty()) return null
        return RemoteTask(text = text, remoteKey = text.lowercase())
    }

    private fun Exception.syncErrorText(): String =
        when (this) {
            is HttpException -> {
                val message = response()?.message()?.takeIf { it.isNotBlank() } ?: message()
                "${code()} $message"
            }

            is IOException -> "network error"
            else -> localizedMessage?.takeIf { it.isNotBlank() } ?: "unknown error"
        }

    private fun normalizeBaseUrl(value: String): String {
        val trimmed = value.trim().ifEmpty { DEFAULT_SERVER_URL }
        return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
    }

    companion object {
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_TOKEN = "token"
        private const val REMOTE_SOURCE = "backend"
        private val DEFAULT_SERVER_URL = BuildConfig.ALFINOTES_BASE_URL
        private val DEFAULT_TOKEN = BuildConfig.ALFINOTES_TOKEN
    }
}
