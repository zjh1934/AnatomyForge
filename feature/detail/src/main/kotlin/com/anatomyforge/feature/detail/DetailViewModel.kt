package com.anatomyforge.feature.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anatomyforge.domain.AnatomyRepository
import com.anatomyforge.domain.Structure
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DetailViewModel @Inject constructor(
    private val repository: AnatomyRepository,
) : ViewModel() {

    fun structure(fma: String): Structure? = repository.findByFma(fma)

    fun bookmarked(fma: String): Flow<Boolean> =
        repository.bookmarks().map { rows -> rows.any { it.fma == fma } }

    fun note(fma: String): Flow<String> = repository.noteFor(fma)

    fun toggle(fma: String) = viewModelScope.launch { repository.toggleBookmark(fma) }

    fun saveNote(fma: String, text: String) = viewModelScope.launch { repository.saveNote(fma, text) }

    /** 点开一次就留一条流水，首页的「最近看过」与看过总数从这里长出来。 */
    fun markViewed(fma: String) = viewModelScope.launch { repository.recordStudy(fma, "view") }
}
