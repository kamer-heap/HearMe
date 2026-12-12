package com.hearme.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import com.hearme.app.domain.MessageSource
import com.hearme.app.domain.Mode
import com.hearme.app.domain.Severity
import kotlinx.coroutines.flow.Flow

class Converters {
    @TypeConverter
    fun severitiesToString(map: Map<Mode, Severity>): String =
        map.entries.joinToString(";") { "${it.key.name}=${it.value.name}" }

    @TypeConverter
    fun stringToSeverities(s: String): Map<Mode, Severity> =
        s.split(";").filter { it.contains("=") }.associate {
            val (m, v) = it.split("=")
            Mode.valueOf(m) to Severity.valueOf(v)
        }

    @TypeConverter
    fun vectorsToString(list: List<FloatArray>): String =
        list.joinToString("|") { v -> v.joinToString(",") }

    @TypeConverter
    fun stringToVectors(s: String): List<FloatArray> =
        if (s.isBlank()) emptyList()
        else s.split("|").map { part -> part.split(",").map { it.toFloat() }.toFloatArray() }

    @TypeConverter fun severityToString(s: Severity): String = s.name
    @TypeConverter fun stringToSeverity(s: String): Severity = Severity.valueOf(s)
    @TypeConverter fun modeToString(m: Mode): String = m.name
    @TypeConverter fun stringToMode(s: String): Mode = Mode.valueOf(s)
    @TypeConverter fun sourceToString(m: MessageSource): String = m.name
    @TypeConverter fun stringToSource(s: String): MessageSource = MessageSource.valueOf(s)
}

@Dao
interface SoundDao {
    @Query("SELECT * FROM sound_profiles ORDER BY builtinKey IS NULL, id")
    fun observeAll(): Flow<List<SoundProfile>>

    @Query("SELECT * FROM sound_profiles")
    suspend fun getAll(): List<SoundProfile>

    @Query("SELECT * FROM sound_profiles WHERE id = :id")
    suspend fun get(id: Long): SoundProfile?

    @Query("SELECT COUNT(*) FROM sound_profiles")
    suspend fun count(): Int

    @Insert suspend fun insert(p: SoundProfile): Long
    @Insert suspend fun insertAll(p: List<SoundProfile>)
    @Update suspend fun update(p: SoundProfile)
    @Delete suspend fun delete(p: SoundProfile)

    @Query("DELETE FROM sound_profiles WHERE builtinKey IS NULL")
    suspend fun deleteCustom()
}

@Dao
interface AlertDao {
    @Query("SELECT * FROM alert_events ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<AlertEvent>>

    @Query("SELECT * FROM alert_events ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<AlertEvent>>

    @Query("SELECT * FROM alert_events WHERE id = :id")
    suspend fun get(id: Long): AlertEvent?

    @Insert suspend fun insert(e: AlertEvent): Long
    @Update suspend fun update(e: AlertEvent)
    @Delete suspend fun delete(e: AlertEvent)

    @Query("DELETE FROM alert_events")
    suspend fun deleteAll()

    @Query("DELETE FROM alert_events WHERE timestamp < :before")
    suspend fun deleteOlderThan(before: Long)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages ORDER BY timestamp ASC")
    fun observeAll(): Flow<List<Message>>

    @Query("SELECT * FROM messages WHERE timestamp >= :since ORDER BY timestamp ASC")
    fun observeSince(since: Long): Flow<List<Message>>

    @Insert suspend fun insert(m: Message): Long
    @Delete suspend fun delete(m: Message)

    @Query("DELETE FROM messages")
    suspend fun deleteAll()

    @Query("DELETE FROM messages WHERE timestamp < :before")
    suspend fun deleteOlderThan(before: Long)
}

@Dao
interface ContactDao {
    @Query("SELECT * FROM emergency_contacts ORDER BY name")
    fun observeAll(): Flow<List<EmergencyContact>>

    @Query("SELECT * FROM emergency_contacts")
    suspend fun getAll(): List<EmergencyContact>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(c: EmergencyContact): Long
    @Delete suspend fun delete(c: EmergencyContact)

    @Query("DELETE FROM emergency_contacts")
    suspend fun deleteAll()
}

/**
 * Sign language was removed in v1.2. The table is kept (unused) so the database stays at
 * version 1 with no migration and no risk to other data. "Delete all data" still clears it.
 */
@Dao
interface SignDao {
    @Query("SELECT * FROM sign_templates ORDER BY label")
    fun observeAll(): Flow<List<SignTemplate>>

    @Insert suspend fun insert(s: SignTemplate): Long
    @Delete suspend fun delete(s: SignTemplate)

    @Query("DELETE FROM sign_templates")
    suspend fun deleteAll()
}

@Database(
    entities = [SoundProfile::class, AlertEvent::class, Message::class, EmergencyContact::class, SignTemplate::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class HearMeDatabase : RoomDatabase() {
    abstract fun sounds(): SoundDao
    abstract fun alerts(): AlertDao
    abstract fun messages(): MessageDao
    abstract fun contacts(): ContactDao
    abstract fun signs(): SignDao

    companion object {
        fun create(context: Context): HearMeDatabase =
            // No destructive fallback: a future schema change MUST add an explicit Migration,
            // otherwise Room fails loudly instead of silently deleting the user's history,
            // custom sounds and contacts (v1.x used fallbackToDestructiveMigration()).
            Room.databaseBuilder(context, HearMeDatabase::class.java, "hearme.db")
                .build()
    }
}
