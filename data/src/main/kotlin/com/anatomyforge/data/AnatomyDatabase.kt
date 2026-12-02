package com.anatomyforge.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "bookmark")
data class BookmarkEntity(
    @PrimaryKey val fma: String,
    val note: String = "",
    val createdAt: Long = 0L,
)

@Serializable
@Entity(tableName = "wrong_question")
data class WrongEntity(
    @PrimaryKey val questionId: String,
    val times: Int = 1,
    val lastAt: Long = 0L,
)

/** 一条流水记一次「点开结构」或「答过题」，首页统计与最近记录从这里聚合。 */
@Serializable
@Entity(tableName = "study_event")
data class StudyEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val fma: String,
    val kind: String,
    val at: Long,
)

@Dao
interface UserDataDao {
    @Query("SELECT * FROM bookmark ORDER BY createdAt DESC")
    fun bookmarks(): Flow<List<BookmarkEntity>>

    @Query("SELECT note FROM bookmark WHERE fma = :fma")
    fun note(fma: String): Flow<String?>

    @Query("SELECT COUNT(*) FROM bookmark WHERE fma = :fma")
    suspend fun has(fma: String): Int

    @Upsert
    suspend fun save(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmark WHERE fma = :fma")
    suspend fun remove(fma: String)

    @Query("SELECT * FROM wrong_question ORDER BY lastAt DESC")
    fun wrongs(): Flow<List<WrongEntity>>

    @Query("SELECT times FROM wrong_question WHERE questionId = :id")
    suspend fun count(id: String): Int?

    @Upsert
    suspend fun saveWrong(wrong: WrongEntity)

    @Query("DELETE FROM wrong_question WHERE questionId = :id")
    suspend fun clearWrong(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: StudyEventEntity)

    @Query("SELECT * FROM study_event ORDER BY at DESC")
    fun events(): Flow<List<StudyEventEntity>>

    @Query("SELECT * FROM bookmark")
    suspend fun allBookmarks(): List<BookmarkEntity>

    @Query("SELECT * FROM wrong_question")
    suspend fun allWrongs(): List<WrongEntity>

    @Query("SELECT * FROM study_event")
    suspend fun allEvents(): List<StudyEventEntity>

    @Upsert
    suspend fun saveBookmarks(items: List<BookmarkEntity>)

    @Upsert
    suspend fun saveWrongs(items: List<WrongEntity>)

    @Query("SELECT COUNT(*) FROM study_event WHERE fma = :fma AND kind = :kind AND at = :at")
    suspend fun eventExists(fma: String, kind: String, at: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEvents(items: List<StudyEventEntity>)
}

@Database(
    entities = [BookmarkEntity::class, WrongEntity::class, StudyEventEntity::class],
    version = RoomContracts.DB_VERSION,
    exportSchema = false,
)
abstract class AnatomyDatabase : RoomDatabase() {
    abstract fun userDataDao(): UserDataDao
}

/** 0.2.0 装机的库是 version 1，加流水表时把老数据完整留着。 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `study_event` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`fma` TEXT NOT NULL, " +
                "`kind` TEXT NOT NULL, " +
                "`at` INTEGER NOT NULL)",
        )
    }
}
