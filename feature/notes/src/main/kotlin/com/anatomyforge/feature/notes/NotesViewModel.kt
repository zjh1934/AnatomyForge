package com.anatomyforge.feature.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anatomyforge.domain.AnatomyRepository
import com.anatomyforge.domain.Bookmark
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NotesViewModel @Inject constructor(
    private val repository: AnatomyRepository,
) : ViewModel() {
    val bookmarks: Flow<List<Bookmark>> = repository.bookmarks()

    fun title(fma: String): String = repository.findByFma(fma)?.zhCn ?: fma

    fun english(fma: String): String = repository.findByFma(fma)?.en.orEmpty()

    fun remove(fma: String) = viewModelScope.launch { repository.toggleBookmark(fma) }
}
