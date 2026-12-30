package com.example.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import android.content.Context
import kotlinx.coroutines.flow.Flow

enum class CutieMood(val label: String, val hindiLabel: String, val pitchBoost: Float, val rateFactor: Float) {
    HAPPY("Happy", "Khush", 1.24f, 0.96f),
    CARING("Caring", "Pyaar Bhari", 1.20f, 0.92f),
    EXCITED("Excited", "Bahut Khush", 1.28f, 1.02f),
    SAD("Sad", "Udaas", 1.08f, 0.82f),
    CRYING("Crying", "Ro Rahi Hoon", 1.02f, 0.76f),
    PROTECTIVE("Protective", "Boss Shield", 1.15f, 0.95f),
    STUDY("Focused", "Study Mode", 1.18f, 0.94f)
}

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val isFromUser: Boolean,
    val text: String,
    val mood: String = CutieMood.CARING.name,
    val mode: String = "Chat",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "mind_entries")
data class MindEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val category: String = "Personal",
    val isActive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "call_logs")
data class CallLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val callerName: String,
    val callerNumber: String,
    val direction: String, // "Incoming", "AI Answered", "Voice Note"
    val durationSeconds: Int,
    val transcript: String,
    val summary: String,
    val actionTask: String,
    val audioPath: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "guard_events")
data class GuardEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // "FOCUS_BLOCK", "WA_LOCATION", "INTRUDER_LOCK", "INTRUDER_PASS"
    val title: String,
    val detail: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "voice_profiles")
data class VoiceProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val samplePath: String,
    val elevenLabsVoiceId: String = "",
    val pitch: Float = 1.22f,
    val speed: Float = 0.94f,
    val isActive: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface CutieDao {
    // Chat
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun observeMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(msg: ChatMessageEntity)

    @Query("DELETE FROM chat_messages")
    suspend fun clearMessages()

    // Mind
    @Query("SELECT * FROM mind_entries ORDER BY isActive DESC, updatedAt DESC")
    fun observeMindEntries(): Flow<List<MindEntryEntity>>

    @Query("SELECT * FROM mind_entries WHERE isActive = 1 ORDER BY updatedAt DESC")
    suspend fun getActiveMindEntries(): List<MindEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMindEntry(entry: MindEntryEntity)

    @Update
    suspend fun updateMindEntry(entry: MindEntryEntity)

    @Query("DELETE FROM mind_entries WHERE id = :id")
    suspend fun deleteMindEntry(id: Long)

    // Calls
    @Query("SELECT * FROM call_logs ORDER BY timestamp DESC")
    fun observeCallLogs(): Flow<List<CallLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCallLog(log: CallLogEntity)

    @Query("DELETE FROM call_logs WHERE id = :id")
    suspend fun deleteCallLog(id: Long)

    // Guard Events
    @Query("SELECT * FROM guard_events ORDER BY timestamp DESC LIMIT 50")
    fun observeGuardEvents(): Flow<List<GuardEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGuardEvent(event: GuardEventEntity)

    // Voice Profiles
    @Query("SELECT * FROM voice_profiles ORDER BY createdAt DESC")
    fun observeVoiceProfiles(): Flow<List<VoiceProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVoiceProfile(profile: VoiceProfileEntity)

    @Query("UPDATE voice_profiles SET isActive = CASE WHEN id = :id THEN 1 ELSE 0 END")
    suspend fun setActiveVoiceProfile(id: Long)

    @Query("DELETE FROM voice_profiles WHERE id = :id")
    suspend fun deleteVoiceProfile(id: Long)
}

@Database(
    entities = [
        ChatMessageEntity::class,
        MindEntryEntity::class,
        CallLogEntity::class,
        GuardEventEntity::class,
        VoiceProfileEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class CutieDatabase : RoomDatabase() {
    abstract fun cutieDao(): CutieDao

    companion object {
        @Volatile
        private var INSTANCE: CutieDatabase? = null

        fun getInstance(context: Context): CutieDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CutieDatabase::class.java,
                    "cutie_ai_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
