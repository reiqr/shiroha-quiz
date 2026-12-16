package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.state.*
import com.yiqiu.shirohaquiz.state.QuizRepository as Quiz
import com.yiqiu.shirohaquiz.ui.theme.ShirohaColors
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.*
import com.yiqiu.shirohaquiz.ai.ShirohaAiClient
import com.yiqiu.shirohaquiz.importer.model.Question
import kotlinx.coroutines.*

@Composable
internal fun TrackTime(timer: QuestionTime, key: String?) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(timer, key, owner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> timer.focus(key)
                Lifecycle.Event.ON_PAUSE -> timer.focus(null)
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            timer.focus(null)
        }
    }
}

@Composable
internal fun StudyChoice(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = ShirohaColors.BrandPrimarySoft,
            selectedLabelColor = MaterialTheme.colorScheme.primary
        )
    )
}

@Composable
internal fun ProgressChoices(seen: Int, total: Int, analysis: () -> Unit) {
    val ratio = if (total == 0) 0f else seen.toFloat() / total
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("已练 $seen / $total · 未做 ${total - seen}", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = analysis) { Text("学习分析 ›") }
    }
    LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth(), trackColor = MaterialTheme.colorScheme.primary.copy(alpha = .12f))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("全部", "只练未做", "只练已做").forEachIndexed { index, label ->
            StudyChoice(Quiz.progressFilter == index, { Quiz.progressFilter = index }, { Text(label) })
        }
    }
}

@Composable
internal fun AskDialog(question: Question, submitted: Boolean, close: () -> Unit) {
    val scope = rememberCoroutineScope()
    var input by rememberSaveable { mutableStateOf("") }
    var history by rememberSaveable { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scroll = rememberScrollState()
    LaunchedEffect(history) { scroll.scrollTo(scroll.maxValue) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("问 AI") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (submitted) "附带本题、答案和解析" else "仅附带题干和选项，优先讲解概念", style = MaterialTheme.typography.bodySmall)
                if (history.isNotEmpty()) Text(history, Modifier.weight(1f, fill = false).verticalScroll(scroll))
                OutlinedTextField(input, { input = it }, label = { Text("想了解哪个概念？") },
                    enabled = !loading, maxLines = 4)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        dismissButton = { TextButton(onClick = close) { Text("关闭") } },
        confirmButton = {
            Button(enabled = !loading && input.isNotBlank(), onClick = {
                error = null
                loading = true
                scope.launch {
                    try {
                        val reply = withContext(Dispatchers.IO) {
                            ShirohaAiClient.askConcept(Quiz.aiApiBaseUrl, Quiz.aiApiKey, Quiz.aiModelName,
                                Quiz.aiTimeoutSeconds, question, submitted, history, input.trim())
                        }
                        history += "我 · ${input.trim()}\n\n$reply\n\n"
                        input = ""
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (failure: Exception) {
                        error = failure.message ?: "提问失败，请检查 AI 设置。"
                    } finally { loading = false }
                }
            }) { Text("发送") }
        }
    )
}
