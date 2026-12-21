package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.model.ChatMessage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long,
    val actionBadge: String? = null,
    val isError: Boolean = false
)

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestampMillis ASC, id ASC LIMIT 60")
    fun observeMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ChatMessageEntity)

    @Query("DELETE FROM chat_messages")
    suspend fun clearAll()
}

@Database(entities = [ChatMessageEntity::class], version = 1, exportSchema = false)
abstract class JarvisDatabase : RoomDatabase() {
    abstract fun chatMessageDao(): ChatMessageDao

    companion object {
        @Volatile
        private var INSTANCE: JarvisDatabase? = null

        fun getInstance(context: Context): JarvisDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    JarvisDatabase::class.java,
                    "jarvis_local_cache.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class LocalChatCacheRepository(private val dao: ChatMessageDao) {
    val messagesFlow: Flow<List<ChatMessage>> = dao.observeMessages().map { rows ->
        rows.map { row ->
            ChatMessage(
                id = row.id,
                isUser = row.isUser,
                text = row.text,
                timestampMillis = row.timestampMillis,
                actionBadge = row.actionBadge,
                isError = row.isError
            )
        }
    }

    suspend fun saveMessage(message: ChatMessage) {
        dao.insert(
            ChatMessageEntity(
                isUser = message.isUser,
                text = message.text,
                timestampMillis = message.timestampMillis,
                actionBadge = message.actionBadge,
                isError = message.isError
            )
        )
    }

    suspend fun clearAll() {
        dao.clearAll()
    }
}
