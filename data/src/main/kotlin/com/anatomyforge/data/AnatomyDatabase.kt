package com.anatomyforge.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "bookmark")
data class BookmarkEntity(
    @PrimaryKey val fma: String,
    val note: String = "",
    val createdAt: Long = 0L,
)

@Entity(tableName = "wrong_question")
data class WrongEntity(
    @PrimaryKey val questionId: String,
    val times: Int = 1,
    val lastAt: Long = 0L,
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
}

@Database(entities = [BookmarkEntity::class, WrongEntity::class], version = RoomContracts.DB_VERSION, exportSchema = false)
abstract class AnatomyDatabase : RoomDatabase() {
    abstract fun userDataDao(): UserDataDao
}
