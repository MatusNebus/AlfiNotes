package sk.alfi.alfinotes.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(indices = [Index(value = ["remoteKey"], unique = true)])
data class LocalTask(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
    val synced: Boolean = false,
    val done: Boolean = false,
    val remoteKey: String? = null,
    val source: String? = null,
)

@Entity
data class LocalNote(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String?,
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
    val synced: Boolean = false,
)

@Entity
data class OutboxItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val localEntityId: Long?,
    val title: String?,
    val text: String?,
    val uri: String?,
    val mimeType: String?,
    val createdAt: Long = System.currentTimeMillis(),
    val attempts: Int = 0,
)
