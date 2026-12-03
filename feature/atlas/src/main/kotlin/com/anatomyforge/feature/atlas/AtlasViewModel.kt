package com.anatomyforge.feature.atlas

import androidx.lifecycle.ViewModel
import com.anatomyforge.domain.AnatomyRepository
import com.anatomyforge.domain.BodySystem
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class AtlasViewModel @Inject constructor(
    private val repository: AnatomyRepository,
) : ViewModel() {
    val systems: List<BodySystem> = repository.systems()
    fun countOf(system: String): Int = repository.listBySystem(system).size
    fun structuresOf(system: String) = repository.listBySystem(system)
    fun meridianCount(): Int = repository.listBySystem(MERIDIAN).size

    /** 剖面书签跟收藏共用一张表，换机备份和导出日志都自动带着走。 */
    suspend fun saveSectionBookmark(fma: String, note: String) = repository.saveNote(fma, note)

    private companion object {
        const val MERIDIAN = "经络穴位"
    }
}
