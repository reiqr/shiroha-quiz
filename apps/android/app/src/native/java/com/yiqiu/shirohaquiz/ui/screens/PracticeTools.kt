package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.yiqiu.shirohaquiz.ui.components.GlassCard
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
internal fun ProgressChoices(seen: Int, total: Int, filter: Int, onFilterChange: (Int) -> Unit, analysis: () -> Unit) {
    val ratio = if (total == 0) 0f else seen.toFloat() / total
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("已练 $seen / $total · 未做 ${total - seen}", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = analysis) { Text("学习分析 ›") }
    }
    LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth(), trackColor = MaterialTheme.colorScheme.primary.copy(alpha = .12f))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("全部", "只练未做", "只练已做").forEachIndexed { index, label ->
            StudyChoice(filter == index, { onFilterChange(index) }, { Text(label) })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AskDialog(question: Question, submitted: Boolean, bank: String?, round: PracticeRoundState? = null, onClose: () -> Unit) {
    val scope = round?.requests ?: rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val entry = rememberSaveable(bank, question.id) { java.util.UUID.randomUUID().toString() }
    val chat = remember(round, entry) { round?.ask(entry) ?: PracticeConversation(entry) }
    val close = {
        round?.closeChat()
        onClose()
    }
    var input by if (round == null) rememberSaveable(bank, question.id) { mutableStateOf("") } else chat.input
    val sessionId = chat.id
    var turns by chat.turns
    var loading by chat.loading
    var error by chat.error
    val scroll = rememberScrollState()
    val note = Quiz.noteFor(bank, question.id) ?: StudyNote()
    val canSave = remember(bank, question.id) {
        bank != null && Quiz.banks.any { it.id == bank && it.questions.any { q -> q.id == question.id } }
    }
    LaunchedEffect(turns.size) {
        if (turns.isNotEmpty()) {
            withFrameNanos { }
            scroll.scrollTo(scroll.maxValue)
        }
    }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.82f).imePadding().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("问 AI", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = close) { Text("关闭") }
            }
            Text(if (submitted) "附带本题、答案和解析" else "仅附带题干和选项，优先讲解概念",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (turns.isEmpty()) {
                    Text("想了解哪个概念？", style = MaterialTheme.typography.titleMedium)
                    Text(question.question, maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    Text("关闭后对话会清除，需要的回答可先复制或保存。", style = MaterialTheme.typography.bodySmall)
                }
                turns.forEach { (query, reply) ->
                    Surface(Modifier.align(Alignment.End), shape = MaterialTheme.shapes.large,
                        color = ShirohaColors.BrandPrimarySoft, contentColor = MaterialTheme.colorScheme.onSurface) {
                        SelectionContainer { Text(query, Modifier.padding(12.dp)) }
                    }
                    GlassCard(animated = false, contentPadding = 14.dp) {
                        Text("AI 回答", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(8.dp))
                        AnswerMarkdown(reply)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { clipboard.setText(AnnotatedString(reply)) }) { Text("复制") }
                            if (canSave && bank != null) {
                                val excerpt = "$query\n\n$reply"
                                val saved = excerpt in note.excerpts
                                TextButton(enabled = !saved, onClick = {
                                    error = if (Quiz.saveNote(bank, question.id, note.copy(excerpts = note.excerpts + excerpt)))
                                        null else "保存失败，请检查题目或存储空间。"
                                }) { Text(if (saved) "已保存到笔记" else "保存到笔记") }
                            }
                        }
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, maxLines = 3) }
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(input, { input = it }, Modifier.weight(1f),
                    placeholder = { Text(if (turns.isEmpty()) "输入问题" else "继续追问") }, enabled = !loading, maxLines = 3)
                Button(enabled = !loading && input.isNotBlank(), onClick = {
                    val query = input.trim()
                    val history = turns.joinToString("\n\n") { (q, a) -> "我 · $q\nAI · $a" }
                    error = null
                    loading = true
                    chat.job = scope.launch {
                        try {
                            val reply = withContext(Dispatchers.IO) {
                                ShirohaAiClient.askConcept(Quiz.aiApiBaseUrl, Quiz.aiApiKey, Quiz.aiModelName,
                                    Quiz.aiTimeoutSeconds, question, submitted, history, query, Quiz.askStyle, Quiz.askInstruction, Quiz.aiInstructions, sessionId)
                            }
                            turns = turns + (query to reply)
                            input = ""
                        } catch (cancel: CancellationException) {
                            throw cancel
                        } catch (failure: Exception) {
                            error = failure.message ?: "提问失败，请检查 AI 设置。"
                        } finally { loading = false }
                    }
                }) { Text("发送") }
            }
        }
    }
}
