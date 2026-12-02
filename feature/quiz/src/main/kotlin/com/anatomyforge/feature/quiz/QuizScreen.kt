package com.anatomyforge.feature.quiz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anatomyforge.domain.QuizQuestion
import com.anatomyforge.domain.WrongQuestion

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizScreen(
    onOpenDetail: (String) -> Unit,
    viewModel: QuizViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val wrongs by viewModel.wrongs.collectAsStateWithLifecycle(emptyList())

    Scaffold(topBar = { TopAppBar(title = { Text("随堂练习") }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (state.finished) "这一组做完了" else "第 ${state.index + 1} / ${state.questions.size} 题 · 已得 ${state.score} 分",
                style = MaterialTheme.typography.labelMedium,
            )
            if (state.finished) {
                FinishCard(state.score, state.questions.size, wrongs, viewModel, onRestart = { viewModel.restart() })
            } else {
                val question = state.questions[state.index]
                QuestionCard(question, state.selected, state.answered, onChoose = { viewModel.choose(it) })
                if (state.answered) {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text(question.reason, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = { onOpenDetail(question.relatedFma) }) { Text("看这个结构") }
                        }
                    }
                    Button(onClick = { viewModel.next() }, Modifier.fillMaxWidth()) {
                        Text(if (state.index + 1 == state.questions.size) "看结果" else "下一题")
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestionCard(
    question: QuizQuestion,
    selected: Int?,
    answered: Boolean,
    onChoose: (Int) -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(question.prompt, style = MaterialTheme.typography.titleMedium)
            question.options.forEachIndexed { index, option ->
                val right = answered && index == question.answerIndex
                val wrong = answered && index == selected && index != question.answerIndex
                val colors = when {
                    right -> ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    wrong -> ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    else -> ButtonDefaults.buttonColors()
                }
                Button(
                    onClick = { onChoose(index) },
                    enabled = !answered,
                    colors = colors,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(option) }
            }
        }
    }
}

@Composable
private fun FinishCard(
    score: Int,
    total: Int,
    wrongs: List<WrongQuestion>,
    viewModel: QuizViewModel,
    onRestart: () -> Unit,
) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("$score / $total", style = MaterialTheme.typography.headlineMedium)
            Text("错题本里现在有 ${wrongs.size} 道题，答对一次就自动移出。")
            if (wrongs.isNotEmpty()) {
                wrongs.take(5).forEach { w ->
                    val fma = w.questionId.substringAfter(":")
                    Text("· ${viewModel.structureName(fma)} · 错过 ${w.count} 次", style = MaterialTheme.typography.bodySmall)
                }
            }
            Button(onClick = onRestart, Modifier.fillMaxWidth()) { Text("再来一组") }
        }
    }
}
