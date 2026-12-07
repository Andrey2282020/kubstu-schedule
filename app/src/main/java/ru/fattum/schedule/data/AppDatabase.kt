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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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

@Entity(tableName = "reminder")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val number: Int,
    val teacher: String,
    val subject: String,
    val timeStart: String,
    val text: String,
    val minutesBefore: Int,
    val triggerAt: Long,
)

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

    @Query("SELECT * FROM reminder WHERE date = :date")
    fun observeReminders(date: String): Flow<List<ReminderEntity>>

    @Insert
    suspend fun insertReminder(reminder: ReminderEntity): Long

    @Query("DELETE FROM reminder WHERE id = :id")
    suspend fun deleteReminder(id: Long)

    @Query("SELECT * FROM reminder WHERE triggerAt > :now")
    suspend fun futureReminders(now: Long): List<ReminderEntity>

    @Query("SELECT * FROM lesson")
    suspend fun allLessons(): List<LessonEntity>

    @Query("SELECT * FROM reminder")
    suspend fun allReminders(): List<ReminderEntity>

    @Query("SELECT * FROM lesson")
    fun observeAll(): Flow<List<LessonEntity>>

    @Query("SELECT value FROM meta WHERE name = :name")
    suspend fun getMeta(name: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putMeta(meta: MetaEntity)
}

@Database(
    entities = [LessonEntity::class, ReminderEntity::class, MetaEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        @Volatile private var instance: AppDatabase? = null
        @Volatile private var instanceName: String? = null

        /** База выбранной группы: у каждой группы своя, у группы по умолчанию прежняя schedule.db. */
        fun get(context: Context): AppDatabase {
            val name = "schedule" + groupSuffix(currentGroup(context)) + ".db"
            instance?.takeIf { instanceName == name }?.let { return it }
            return synchronized(this) {
                instance?.takeIf { instanceName == name } ?: run {
                    instance?.close()
                    Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, name)
                        .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                        .build().also { instance = it; instanceName = name }
                }
            }
        }
    }
}

/** Заметки к предмету больше не нужны: удаляем таблицу, отметки не трогаем. */
private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS subject_note")
    }
}

/** Напоминания о дз: новая таблица, остальные данные не затрагиваются. */
private val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `reminder` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`date` TEXT NOT NULL, `number` INTEGER NOT NULL, `teacher` TEXT NOT NULL, " +
                "`subject` TEXT NOT NULL, `timeStart` TEXT NOT NULL, `text` TEXT NOT NULL, " +
                "`minutesBefore` INTEGER NOT NULL, `triggerAt` INTEGER NOT NULL)"
        )
    }
}
