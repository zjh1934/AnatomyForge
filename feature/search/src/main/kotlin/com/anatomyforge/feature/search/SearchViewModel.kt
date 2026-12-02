package com.anatomyforge.feature.search

import androidx.lifecycle.ViewModel
import com.anatomyforge.domain.AnatomyRepository
import com.anatomyforge.domain.Structure
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: AnatomyRepository,
) : ViewModel() {
    fun search(query: String): List<Structure> = repository.search(query)

    val quickTerms = listOf("心脏", "肝", "股骨", "视网膜", "甲状腺", "坐骨神经")
}
