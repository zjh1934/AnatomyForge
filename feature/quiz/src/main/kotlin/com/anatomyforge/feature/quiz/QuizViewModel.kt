package com.anatomyforge.feature.quiz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anatomyforge.domain.AnatomyRepository
import com.anatomyforge.domain.QuizQuestion
import com.anatomyforge.domain.WrongQuestion
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class QuizUiState(
    val questions: List<QuizQuestion> = emptyList(),
    val index: Int = 0,
    val score: Int = 0,
    val selected: Int? = null,
    val answered: Boolean = false,
    val finished: Boolean = false,
)

@HiltViewModel
class QuizViewModel @Inject constructor(
    private val repository: AnatomyRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(QuizUiState(questions = repository.quizQuestions(10)))
    val ui = _ui.asStateFlow()
    val wrongs: Flow<List<WrongQuestion>> = repository.wrongQuestions()

    val current: QuizQuestion? get() = _ui.value.questions.getOrNull(_ui.value.index)

    fun choose(optionIndex: Int) {
        val state = _ui.value
        if (state.answered) return
        val question = state.questions.getOrNull(state.index) ?: return
        val correct = optionIndex == question.answerIndex
        _ui.update {
            it.copy(
                selected = optionIndex,
                answered = true,
                score = if (correct) it.score + 1 else it.score,
            )
        }
        viewModelScope.launch { repository.recordWrong(question.id, correct) }
    }

    fun next() {
        val state = _ui.value
        val hasNext = state.index + 1 < state.questions.size
        _ui.update {
            if (hasNext) it.copy(index = it.index + 1, selected = null, answered = false)
            else it.copy(finished = true)
        }
    }

    fun restart() {
        _ui.value = QuizUiState(questions = repository.quizQuestions(10))
    }

    fun structureName(fma: String): String = repository.findByFma(fma)?.zhCn ?: fma
}
