package ru.fattum.schedule.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "lesson", indices = [Index(value = ["date", "number", "teacher"], unique = true)])
data class LessonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val number: Int,
    val timeStart: String,
    val timeEnd: String,
    val subject: String,
    val type: String,
    val teacher: String,
    val room: String,
    val status: String = "NONE",
    val note: String = "",
)

@Entity(tableName = "subject_note")
data class SubjectNoteEntity(@PrimaryKey val subject: String, val note: String)

@Entity(tableName = "meta")
data class MetaEntity(@PrimaryKey val name: String, val value: String)

@Dao
interface AppDao {
    @Query("SELECT * FROM lesson WHERE date = :date")
    fun observeDay(date: String): Flow<List<LessonEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLessons(items: List<LessonEntity>)

    @Query("UPDATE lesson SET status = :status WHERE date = :date AND number = :number AND teacher = :teacher")
    suspend fun setStatus(date: String, number: Int, teacher: String, status: String)

    @Query("UPDATE lesson SET note = :note WHERE date = :date AND number = :number AND teacher = :teacher")
    suspend fun setNote(date: String, number: Int, teacher: String, note: String)

    @Query("SELECT * FROM subject_note")
    fun observeSubjectNotes(): Flow<List<SubjectNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putSubjectNote(note: SubjectNoteEntity)

    @Query("DELETE FROM subject_note WHERE subject = :subject")
    suspend fun deleteSubjectNote(subject: String)

    @Query("SELECT value FROM meta WHERE name = :name")
    suspend fun getMeta(name: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putMeta(meta: MetaEntity)
}

@Database(
    entities = [LessonEntity::class, SubjectNoteEntity::class, MetaEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "schedule.db")
                .build().also { instance = it }
        }
    }
}
