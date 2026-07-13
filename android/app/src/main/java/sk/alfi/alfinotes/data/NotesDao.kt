package sk.alfi.alfinotes.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NotesDao {
    @Query("SELECT * FROM LocalTask ORDER BY createdAt DESC")
    fun tasks(): Flow<List<LocalTask>>

    @Query("SELECT * FROM LocalNote ORDER BY createdAt DESC")
    fun notes(): Flow<List<LocalNote>>

    @Query("SELECT * FROM OutboxItem ORDER BY createdAt ASC")
    suspend fun outbox(): List<OutboxItem>

    @Query("SELECT COUNT(*) FROM OutboxItem")
    fun outboxCount(): Flow<Int>

    @Query("SELECT * FROM LocalTask WHERE id = :id")
    suspend fun taskById(id: Long): LocalTask?

    @Query("SELECT * FROM LocalTask WHERE remoteKey = :remoteKey LIMIT 1")
    suspend fun taskByRemoteKey(remoteKey: String): LocalTask?

    @Query("SELECT * FROM LocalTask WHERE text = :text LIMIT 1")
    suspend fun taskByText(text: String): LocalTask?

    @Insert
    suspend fun insertTask(task: LocalTask): Long

    @Insert
    suspend fun insertNote(note: LocalNote): Long

    @Insert
    suspend fun insertOutbox(item: OutboxItem): Long

    @Query("UPDATE LocalTask SET synced = 1 WHERE id = :id")
    suspend fun markTaskSynced(id: Long)

    @Query("UPDATE LocalTask SET synced = 1, remoteKey = :remoteKey, source = :source WHERE id = :id")
    suspend fun markTaskPulled(id: Long, remoteKey: String, source: String)

    @Query("UPDATE LocalTask SET done = :done WHERE id = :id")
    suspend fun setTaskDone(id: Long, done: Boolean)

    @Query("UPDATE LocalNote SET synced = 1 WHERE id = :id")
    suspend fun markNoteSynced(id: Long)

    @Query("DELETE FROM OutboxItem WHERE id = :id")
    suspend fun deleteOutbox(id: Long)

    @Query("DELETE FROM OutboxItem WHERE type = 'task' AND localEntityId = :taskId")
    suspend fun deleteTaskOutbox(taskId: Long)

    @Query("UPDATE OutboxItem SET attempts = attempts + 1 WHERE id = :id")
    suspend fun bumpAttempt(id: Long)
}
