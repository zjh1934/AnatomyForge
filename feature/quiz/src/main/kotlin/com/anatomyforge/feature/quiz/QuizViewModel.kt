package com.anatomyforge.feature.quiz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anatomyforge.domain.AnatomyRepository
import com.anatomyforge.domain.QuizMode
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
    val mode: QuizMode = QuizMode.RANDOM,
    val system: String = "",
)

/** 三分法借鉴章节习题、收藏习题与每日练习的成熟做法：随机、按系统、错题重练。 */
@HiltViewModel
class QuizViewModel @Inject constructor(
    private val repository: AnatomyRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(QuizUiState())
    val ui = _ui.asStateFlow()
    val wrongs: Flow<List<WrongQuestion>> = repository.wrongQuestions()
    private var wrongIds: List<String> = emptyList()

    fun load(modeName: String, system: String, ids: List<String>) {
        wrongIds = ids
        val mode = QuizMode.entries.firstOrNull { it.name == modeName } ?: QuizMode.RANDOM
        val questions = when (mode) {
            QuizMode.RANDOM -> repository.quizQuestions(10)
            QuizMode.SYSTEM -> repository.quizQuestions(10, system.ifBlank { null })
            QuizMode.WRONGS -> ids.mapNotNull { repository.questionById(it) }
        }
        _ui.value = QuizUiState(questions = questions, mode = mode, system = system)
    }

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
        val state = _ui.value
        load(state.mode.name, state.system, wrongIds)
    }

    fun structureName(fma: String): String = repository.findByFma(fma)?.zhCn ?: fma
    fun systems() = repository.systems()
}
