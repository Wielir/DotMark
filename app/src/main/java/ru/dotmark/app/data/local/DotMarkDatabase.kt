package ru.dotmark.app.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "textbooks")
data class TextbookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectName: String,
    val title: String,
    val author: String = "",
    val gradeOrEdition: String = "",
    val notes: String = "",
    val enabledByDefault: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_payloads")
data class CachedPayloadEntity(
    @PrimaryKey val cacheKey: String,
    val jsonData: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "seen_events")
data class SeenEventEntity(
    @PrimaryKey val eventKey: String,
    val eventType: String,
    val seenAt: Long = System.currentTimeMillis()
)

@Dao
interface TextbookDao {
    @Query("SELECT * FROM textbooks ORDER BY subjectName ASC, createdAt ASC")
    fun observeAll(): Flow<List<TextbookEntity>>

    @Query("SELECT * FROM textbooks WHERE LOWER(TRIM(subjectName)) = LOWER(TRIM(:subjectName)) ORDER BY createdAt ASC")
    suspend fun getForSubject(subjectName: String): List<TextbookEntity>

    @Query("SELECT DISTINCT subjectName FROM textbooks")
    suspend fun getAllSubjectNames(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: TextbookEntity): Long

    @Update
    suspend fun update(entity: TextbookEntity)

    @Delete
    suspend fun delete(entity: TextbookEntity)

    @Query("SELECT COUNT(*) FROM textbooks")
    suspend fun count(): Int
}

@Dao
interface CacheDao {
    @Query("SELECT * FROM cached_payloads WHERE cacheKey = :key LIMIT 1")
    suspend fun get(key: String): CachedPayloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: CachedPayloadEntity)

    @Query("DELETE FROM cached_payloads")
    suspend fun clearAll()
}

@Dao
interface SeenEventDao {
    @Query("SELECT eventKey FROM seen_events")
    suspend fun getAllKeys(): List<String>

    @Query("SELECT COUNT(*) FROM seen_events")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<SeenEventEntity>)

    @Query("DELETE FROM seen_events")
    suspend fun clearAll()
}

@Database(
    entities = [TextbookEntity::class, CachedPayloadEntity::class, SeenEventEntity::class],
    version = 1,
    exportSchema = false
)
abstract class DotMarkDatabase : RoomDatabase() {
    abstract fun textbookDao(): TextbookDao
    abstract fun cacheDao(): CacheDao
    abstract fun seenEventDao(): SeenEventDao

    companion object {
        @Volatile
        private var INSTANCE: DotMarkDatabase? = null

        fun getInstance(context: Context): DotMarkDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DotMarkDatabase::class.java,
                    "dotmark.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
