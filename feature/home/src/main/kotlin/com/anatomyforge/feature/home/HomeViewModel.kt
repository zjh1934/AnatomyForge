package com.anatomyforge.feature.home

import androidx.lifecycle.ViewModel
import com.anatomyforge.domain.AnatomyRepository
import com.anatomyforge.domain.BodySystem
import com.anatomyforge.domain.StudyEvent
import com.anatomyforge.domain.StudyOverview
import com.anatomyforge.domain.Structure
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: AnatomyRepository,
) : ViewModel() {

    val overview: Flow<StudyOverview> = repository.overview()
    val recentViews: Flow<List<StudyEvent>> = repository.recentViews()
    val systems: List<BodySystem> = repository.systems()

    private val allStructures: List<Structure> by lazy {
        systems.flatMap { repository.listBySystem(it.zhCn) }
    }

    /** 每天换一个结构，打开 App 就有一句能记住的东西。 */
    fun todayStructure(): Structure {
        val day = (System.currentTimeMillis() / 86_400_000L).toInt()
        return allStructures[day % allStructures.size]
    }

    fun nameOf(fma: String): String = repository.findByFma(fma)?.zhCn ?: fma
    fun englishOf(fma: String): String = repository.findByFma(fma)?.en.orEmpty()
    fun systemOf(fma: String): String = repository.findByFma(fma)?.system.orEmpty()
    fun structure(fma: String): Structure? = repository.findByFma(fma)
}
