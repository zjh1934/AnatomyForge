package com.anatomyforge.data

import android.content.Context
import com.anatomyforge.domain.AnatomyRepository
import com.anatomyforge.domain.BodySystem
import com.anatomyforge.domain.Bookmark
import com.anatomyforge.domain.DayCount
import com.anatomyforge.domain.QuizQuestion
import com.anatomyforge.domain.StudyEvent
import com.anatomyforge.domain.StudyOverview
import com.anatomyforge.domain.StudyReport
import com.anatomyforge.domain.Structure
import com.anatomyforge.domain.SystemCount
import com.anatomyforge.domain.WrongQuestion
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

@Serializable
private data class Wordbook(
    val source: String = "",
    val version: String = "",
    val structures: List<Structure> = emptyList(),
)

private val backupJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }
private val wordbookJson = Json { ignoreUnknownKeys = true }

/** 解剖结构与经络穴位各读一份资产合进同一张表；解剖题只从结构里出，用户数据经 Room。 */
@Singleton
class AnatomyRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: UserDataDao,
) : AnatomyRepository {

    private val structures: List<Structure> by lazy {
        listOf(ANATOMY_PATH, ACUPOINT_PATH).flatMap { path ->
            val text = context.assets.open(path).bufferedReader().use { it.readText() }
            wordbookJson.decodeFromString<Wordbook>(text).structures
        }
    }

    /** 题库与系统进度只看十二系统，穴位单独在经络页里学。 */
    private val anatomy: List<Structure> by lazy { structures.filter { it.system != MERIDIAN } }

    override fun systems(): List<BodySystem> = BodySystem.entries.toList()

    override fun listBySystem(system: String): List<Structure> =
        structures.filter { it.system == system }

    override fun search(query: String): List<Structure> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return structures.filter {
            it.zhCn.contains(q, true) || it.en.contains(q, true) ||
                it.fma.contains(q, true) || it.region.contains(q, true) ||
                it.system.contains(q, true)
        }
    }

    /** 合并后的词表条数：解剖结构 + 经络穴位，搜索页直接读这个数。 */
    override fun totalCount(): Int = structures.size

    override fun findByFma(fma: String): Structure? = structures.firstOrNull { it.fma == fma }

    /** 十四经按 WHO 标准顺序，词表里每条穴位的 region 就是经脉中文名。 */
    override fun meridians(): List<String> = MERIDIAN_ORDER.toList()

    override fun bookmarks(): Flow<List<Bookmark>> =
        dao.bookmarks().map { rows -> rows.map { Bookmark(it.fma, it.note, it.createdAt) } }

    override suspend fun toggleBookmark(fma: String) {
        if (dao.has(fma) > 0) dao.remove(fma) else dao.save(BookmarkEntity(fma, "", System.currentTimeMillis()))
    }

    override suspend fun saveNote(fma: String, note: String) {
        dao.save(BookmarkEntity(fma, note, System.currentTimeMillis()))
    }

    override fun noteFor(fma: String): Flow<String> = dao.note(fma).map { it.orEmpty() }

    override fun wrongQuestions(): Flow<List<WrongQuestion>> =
        dao.wrongs().map { rows -> rows.map { WrongQuestion(it.questionId, it.times, it.lastAt) } }

    override suspend fun recordWrong(questionId: String, correct: Boolean) {
        if (correct) {
            dao.clearWrong(questionId)
        } else {
            dao.saveWrong(WrongEntity(questionId, (dao.count(questionId) ?: 0) + 1, System.currentTimeMillis()))
        }
        dao.insertEvent(StudyEventEntity(fma = questionId.substringAfter(":"), kind = ANSWER, at = System.currentTimeMillis()))
    }

    override fun quizQuestions(count: Int, system: String?): List<QuizQuestion> {
        val pool = if (system.isNullOrBlank()) anatomy else anatomy.filter { it.system == system }
        val picked = pool.shuffled(Random((system ?: "all").hashCode() + count)).take(count.coerceAtMost(pool.size))
        return picked.map { questionFor(it) }
    }

    /** 题号里带着结构主键，错题本只要存题号就能把原题还原出来。 */
    override fun questionById(id: String): QuizQuestion? {
        val fma = id.substringAfter(":")
        val structure = anatomy.firstOrNull { it.fma == fma } ?: return null
        return questionFor(structure, forceSystem = id.startsWith("sys:"))
    }

    private fun questionFor(structure: Structure, forceSystem: Boolean = structure.fma.hashCode() % 2 == 0): QuizQuestion {
        val seed = structure.fma.hashCode()
        return if (forceSystem) {
            val others = BodySystem.entries.map { it.zhCn }.filter { it != structure.system }
                .shuffled(Random(seed)).take(3)
            val options = (others + structure.system).shuffled(Random(seed + 7))
            QuizQuestion(
                id = "sys:${structure.fma}",
                prompt = "「${structure.zhCn}」属于哪个系统？",
                options = options,
                answerIndex = options.indexOf(structure.system),
                reason = "${structure.zhCn}（${structure.en}）归 ${structure.system}，位于${structure.region}。",
                relatedFma = structure.fma,
            )
        } else {
            val others = anatomy.filter { it.fma != structure.fma }
                .shuffled(Random(seed)).take(3).map { it.function }
            val options = (others + structure.function).shuffled(Random(seed + 11))
            QuizQuestion(
                id = "fun:${structure.fma}",
                prompt = "「${structure.zhCn}」的主要作用是什么？",
                options = options,
                answerIndex = options.indexOf(structure.function),
                reason = "${structure.zhCn}：${structure.function}",
                relatedFma = structure.fma,
            )
        }
    }

    override suspend fun recordStudy(fma: String, kind: String) {
        dao.insertEvent(StudyEventEntity(fma = fma, kind = kind, at = System.currentTimeMillis()))
    }

    override fun recentViews(): Flow<List<StudyEvent>> =
        dao.events().map { rows ->
            rows.filter { it.kind == VIEW && findByFma(it.fma) != null }
                .distinctBy { it.fma }
                .take(6)
                .map { StudyEvent(it.fma, it.kind, it.at) }
        }

    override fun overview(): Flow<StudyOverview> =
        combine(dao.bookmarks(), dao.wrongs(), dao.events()) { marks, wrongs, events ->
            val today = dayIndex(System.currentTimeMillis())
            StudyOverview(
                todayAnswers = events.count { it.kind == ANSWER && dayIndex(it.at) == today },
                bookmarkCount = marks.size,
                wrongCount = wrongs.size,
                streakDays = streak(events.map { dayIndex(it.at) }.toSet(), today),
                viewedCount = events.filter { it.kind == VIEW }.distinctBy { it.fma }.size,
            )
        }

    /** 三十天按日排格子，十二系统按「看过几个 / 一共几个」出进度，报告页只读这一份。 */
    override fun report(): Flow<StudyReport> = dao.events().map { rows ->
        val today = dayIndex(System.currentTimeMillis())
        val byDay = rows.groupBy { dayIndex(it.at) }
        val days = ((today - 29)..today).map { day ->
            val list = byDay[day].orEmpty()
            DayCount(day, list.count { it.kind == VIEW }, list.count { it.kind == ANSWER })
        }
        val viewed = rows.filter { it.kind == VIEW }.map { it.fma }.toSet()
        val bySystem = systems().map { system ->
            val all = listBySystem(system.zhCn)
            SystemCount(system.zhCn, all.count { it.fma in viewed }, all.size)
        }
        StudyReport(
            days = days,
            bySystem = bySystem,
            totalViews = viewed.size,
            totalAnswers = rows.count { it.kind == ANSWER },
            streakDays = streak(rows.map { dayIndex(it.at) }.toSet(), today),
        )
    }

    override suspend fun exportBackup(): String = backupJson.encodeToString(
        BackupFile(
            exportedAt = System.currentTimeMillis(),
            bookmarks = dao.allBookmarks(),
            wrongs = dao.allWrongs(),
            events = dao.allEvents(),
        ),
    )

    /** 收藏与错题按主键合并，流水按「条目+类型+时间」去重，重复导入同一份也不会翻倍。 */
    override suspend fun importBackup(json: String): Int {
        val file = backupJson.decodeFromString<BackupFile>(json)
        if (file.app != "层见") return 0
        if (file.bookmarks.isNotEmpty()) dao.saveBookmarks(file.bookmarks)
        if (file.wrongs.isNotEmpty()) dao.saveWrongs(file.wrongs)
        val fresh = file.events
            .filter { dao.eventExists(it.fma, it.kind, it.at) == 0 }
            .map { it.copy(id = 0L) }
        if (fresh.isNotEmpty()) dao.insertEvents(fresh)
        return file.bookmarks.size + file.wrongs.size + fresh.size
    }

    /** 手机时区按东八区算日序号，今天没学时从昨天往前数，连续有记录的天数就是打卡天数。 */
    private fun dayIndex(epochMs: Long): Long = (epochMs + 8L * 3600L * 1000L) / 86_400_000L

    private fun streak(days: Set<Long>, today: Long): Int {
        if (days.isEmpty()) return 0
        var cursor = if (days.contains(today)) today else today - 1
        var n = 0
        while (days.contains(cursor)) {
            n++
            cursor--
        }
        return n
    }

    private companion object {
        const val ANATOMY_PATH = "anatomy/structures.json"
        const val ACUPOINT_PATH = "anatomy/acupoints.json"
        const val MERIDIAN = "经络穴位"
        const val VIEW = "view"
        const val ANSWER = "answer"
        val MERIDIAN_ORDER = listOf(
            "手太阴肺经", "手阳明大肠经", "足阳明胃经", "足太阴脾经",
            "手少阴心经", "手太阳小肠经", "足太阳膀胱经", "足少阴肾经",
            "手厥阴心包经", "手少阳三焦经", "足少阳胆经", "足厥阴肝经",
            "督脉", "任脉",
        )
    }
}
