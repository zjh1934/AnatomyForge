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

    private companion object {
        const val MERIDIAN = "经络穴位"
    }
}
