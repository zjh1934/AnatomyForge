package com.anatomyforge.data

import android.content.Context
import com.anatomyforge.domain.AnatomyRepository
import com.anatomyforge.domain.BodySystem
import com.anatomyforge.domain.Bookmark
import com.anatomyforge.domain.QuizQuestion
import com.anatomyforge.domain.Structure
import com.anatomyforge.domain.WrongQuestion
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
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

/** 词表只读一次缓存，用户数据经 Room，题目按结构主键稳定生成。 */
@Singleton
class AnatomyRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: UserDataDao,
) : AnatomyRepository {

    private val structures: List<Structure> by lazy {
        val text = context.assets.open(ASSET_PATH).bufferedReader().use { it.readText() }
        Json { ignoreUnknownKeys = true }.decodeFromString<Wordbook>(text).structures
    }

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

    override fun findByFma(fma: String): Structure? = structures.firstOrNull { it.fma == fma }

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
        dao.wrongs().map { rows -> rows.map { WrongQuestion(it.questionId, it.count, it.lastAt) } }

    override suspend fun recordWrong(questionId: String, correct: Boolean) {
        if (correct) {
            dao.clearWrong(questionId)
        } else {
            dao.saveWrong(WrongEntity(questionId, (dao.count(questionId) ?: 0) + 1, System.currentTimeMillis()))
        }
    }

    /** 两类题：归属系统与主要功能。干扰项由主键哈希固定，重进不跳题。 */
    override fun quizQuestions(count: Int): List<QuizQuestion> {
        val rng = Random(20261202)
        val pool = structures.shuffled(rng).take(count.coerceAtMost(structures.size))
        return pool.map { s ->
            val systemQuestion = s.fma.hashCode() % 2 == 0
            if (systemQuestion) {
                val others = BodySystem.entries.map { it.zhCn }.filter { it != s.system }.shuffled(Random(s.fma.hashCode())).take(3)
                val options = (others + s.system).shuffled(Random(s.fma.hashCode() + 7))
                QuizQuestion(
                    id = "sys:${s.fma}",
                    prompt = "「${s.zhCn}」属于哪个系统？",
                    options = options,
                    answerIndex = options.indexOf(s.system),
                    reason = "${s.zhCn}（${s.en}）归 ${s.system}，位于${s.region}。",
                    relatedFma = s.fma,
                )
            } else {
                val others = structures.filter { it.fma != s.fma }
                    .shuffled(Random(s.fma.hashCode())).take(3).map { it.function }
                val options = (others + s.function).shuffled(Random(s.fma.hashCode() + 11))
                QuizQuestion(
                    id = "fun:${s.fma}",
                    prompt = "「${s.zhCn}」的主要作用是什么？",
                    options = options,
                    answerIndex = options.indexOf(s.function),
                    reason = "${s.zhCn}：${s.function}",
                    relatedFma = s.fma,
                )
            }
        }
    }

    private companion object {
        const val ASSET_PATH = "anatomy/structures.json"
    }
}
