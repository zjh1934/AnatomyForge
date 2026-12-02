package com.anatomyforge.domain

import kotlinx.coroutines.flow.Flow

/** 结构数据来自 APK 内只读词表，用户数据落 Room；两边都经这一个仓库进出。 */
interface AnatomyRepository {
    fun systems(): List<BodySystem>
    fun listBySystem(system: String): List<Structure>
    fun search(query: String): List<Structure>
    fun findByFma(fma: String): Structure?

    fun bookmarks(): Flow<List<Bookmark>>
    suspend fun toggleBookmark(fma: String)
    suspend fun saveNote(fma: String, note: String)
    fun noteFor(fma: String): Flow<String>

    fun wrongQuestions(): Flow<List<WrongQuestion>>
    suspend fun recordWrong(questionId: String, correct: Boolean)

    fun quizQuestions(count: Int): List<QuizQuestion>
}

@kotlinx.serialization.Serializable
data class Bookmark(val fma: String, val note: String = "", val createdAt: Long = 0L)

@kotlinx.serialization.Serializable
data class WrongQuestion(val questionId: String, val count: Int, val lastAt: Long)

@kotlinx.serialization.Serializable
data class QuizQuestion(
    val id: String,
    val prompt: String,
    val options: List<String>,
    val answerIndex: Int,
    val reason: String,
    val relatedFma: String,
)

interface AssetRepository { fun verifySha256(ref: String): Boolean }
