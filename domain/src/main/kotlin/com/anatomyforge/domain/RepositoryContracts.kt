package com.anatomyforge.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/** 结构词表与经络穴位词表都来自 APK 内只读资产，用户数据落 Room，统一经这一个仓库进出。 */
interface AnatomyRepository {
    fun systems(): List<BodySystem>
    fun listBySystem(system: String): List<Structure>
    fun search(query: String): List<Structure>
    fun totalCount(): Int
    fun findByFma(fma: String): Structure?

    /** 十四经按 WHO 标准顺序，经络页按这个顺序分组。 */
    fun meridians(): List<String>

    fun bookmarks(): Flow<List<Bookmark>>
    suspend fun toggleBookmark(fma: String)
    suspend fun saveNote(fma: String, note: String)
    fun noteFor(fma: String): Flow<String>

    fun wrongQuestions(): Flow<List<WrongQuestion>>
    suspend fun recordWrong(questionId: String, correct: Boolean)

    /** 限定系统时从该系统出题，不限定时从全库抽题；题号由结构主键稳定生成。 */
    fun quizQuestions(count: Int, system: String? = null): List<QuizQuestion>
    fun questionById(id: String): QuizQuestion?

    suspend fun recordStudy(fma: String, kind: String)
    fun recentViews(): Flow<List<StudyEvent>>
    fun overview(): Flow<StudyOverview>

    /** 三十天热力与十二系统进度，报告页从这一份聚合读。 */
    fun report(): Flow<StudyReport>

    /** 导出本机用户数据成一段 JSON；导入时按主键合并，返回带进来的条数。 */
    suspend fun exportBackup(): String
    suspend fun importBackup(json: String): Int
}

@Serializable
data class Bookmark(val fma: String, val note: String = "", val createdAt: Long = 0L)

@Serializable
data class WrongQuestion(val questionId: String, val count: Int, val lastAt: Long)

@Serializable
data class QuizQuestion(
    val id: String,
    val prompt: String,
    val options: List<String>,
    val answerIndex: Int,
    val reason: String,
    val relatedFma: String,
)

/** view 表示点开过结构，answer 表示答过一道题。 */
@Serializable
data class StudyEvent(val fma: String, val kind: String, val at: Long)

/** 首页四张卡片与最近记录共用一份聚合。 */
@Serializable
data class StudyOverview(
    val todayAnswers: Int = 0,
    val bookmarkCount: Int = 0,
    val wrongCount: Int = 0,
    val streakDays: Int = 0,
    val viewedCount: Int = 0,
)

/** day 是东八区日序号，报告页按它排格子。 */
@Serializable
data class DayCount(val day: Long, val views: Int, val answers: Int)

@Serializable
data class SystemCount(val system: String, val viewed: Int, val total: Int)

@Serializable
data class StudyReport(
    val days: List<DayCount> = emptyList(),
    val bySystem: List<SystemCount> = emptyList(),
    val totalViews: Int = 0,
    val totalAnswers: Int = 0,
    val streakDays: Int = 0,
)

@Serializable
enum class QuizMode(val zhCn: String) {
    RANDOM("随堂十题"),
    SYSTEM("按系统练"),
    WRONGS("错题重练"),
}

interface AssetRepository { fun verifySha256(ref: String): Boolean }
