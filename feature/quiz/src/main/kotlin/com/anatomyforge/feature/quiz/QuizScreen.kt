package com.anatomyforge.feature.quiz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anatomyforge.domain.BodySystem
import com.anatomyforge.domain.QuizMode
import com.anatomyforge.domain.QuizQuestion
import com.anatomyforge.domain.WrongQuestion

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizScreen(
    initialMode: String,
    initialSystem: String,
    onModeChange: (String, String) -> Unit,
    onOpenDetail: (String) -> Unit,
    viewModel: QuizViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val wrongs by viewModel.wrongs.collectAsStateWithLifecycle(emptyList())

    LaunchedEffect(initialMode, initialSystem, wrongs) {
        viewModel.load(initialMode, initialSystem, wrongs.map { it.questionId })
    }

    Scaffold(topBar = { TopAppBar(title = { Text("随堂练习") }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ModeRow(state.mode) { mode ->
                onModeChange(mode.name, if (mode == QuizMode.SYSTEM) initialSystem.ifBlank { "运动系统" } else "")
            }

            if (state.mode == QuizMode.SYSTEM) {
                SystemRow(viewModel.systems(), state.system) { system ->
                    onModeChange(QuizMode.SYSTEM.name, system.zhCn)
                }
            }

            when {
                state.questions.isEmpty() && state.mode == QuizMode.WRONGS -> {
                    EmptyWrongs(onRandom = { onModeChange(QuizMode.RANDOM.name, "") })
                }
                state.questions.isEmpty() -> {
                    Text("正在出题", style = MaterialTheme.typography.bodyMedium)
                }
                state.finished -> {
                    FinishCard(state, wrongs, viewModel, onRestart = { viewModel.restart() })
                }
                else -> {
                    Text(
                        "第 ${state.index + 1} / ${state.questions.size} 题 · 已得 ${state.score} 分",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    val question = state.questions[state.index]
                    QuestionCard(question, state.selected, state.answered, onChoose = { viewModel.choose(it) })
                    if (state.answered) {
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp)) {
                                Text(
                                    if (state.selected == question.answerIndex) "答对了" else "答错了，看一眼解析",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (state.selected == question.answerIndex)
                                        MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                )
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
}

@Composable
private fun ModeRow(current: QuizMode, onPick: (QuizMode) -> Unit) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(QuizMode.entries.toList(), key = { it.name }) { mode ->
            FilterChip(
                selected = current == mode,
                onClick = { onPick(mode) },
                label = { Text(mode.zhCn) },
            )
        }
    }
}

@Composable
private fun SystemRow(systems: List<BodySystem>, current: String, onPick: (BodySystem) -> Unit) {
    Column {
        Text("挑一个系统，题目只从这一系统出", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(systems, key = { it.name }) { system ->
                FilterChip(
                    selected = current == system.zhCn,
                    onClick = { onPick(system) },
                    label = { Text(system.zhCn) },
                )
            }
        }
    }
}

@Composable
private fun EmptyWrongs(onRandom: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("错题本是空的", style = MaterialTheme.typography.titleMedium)
            Text("答错一次就收进来，答对一次自动移出")
            Button(onClick = onRandom, Modifier.fillMaxWidth()) { Text("先做随堂十题") }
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
                // 答完题会禁用选项；M3 默认把禁用文字压到 2.18:1，几乎看不清。
                // 这里显式给禁用色，绕开 38% 衰减，选项始终读得出来。
                val colors = when {
                    right -> ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        disabledContainerColor = MaterialTheme.colorScheme.primary,
                        disabledContentColor = MaterialTheme.colorScheme.onPrimary,
                    )
                    wrong -> ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        disabledContainerColor = MaterialTheme.colorScheme.error,
                        disabledContentColor = MaterialTheme.colorScheme.onError,
                    )
                    else -> ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        disabledContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
    state: QuizUiState,
    wrongs: List<WrongQuestion>,
    viewModel: QuizViewModel,
    onRestart: () -> Unit,
) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${state.score} / ${state.questions.size}", style = MaterialTheme.typography.headlineMedium)
            Text("${state.mode.zhCn}做完，错题本里现在有 ${wrongs.size} 道题")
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
