package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.ai.ExamSuggestion
import com.yiqiu.shirohaquiz.ai.ShirohaAiClient
import com.yiqiu.shirohaquiz.importer.model.*
import com.yiqiu.shirohaquiz.state.QuizRepository as Quiz
import com.yiqiu.shirohaquiz.state.StudyQuestionResult
import com.yiqiu.shirohaquiz.state.practiceMaximum
import kotlinx.coroutines.*

// Use the displayed option order. A separate text surface keeps selection gestures off draggable cards.
internal fun practiceCopyText(q: Question, revealed: Boolean, temporary: String = ""): String = buildString {
    appendLine(q.question)
    q.options.forEach { appendLine("${it.key}. ${it.text}") }
    q.clozeItems.forEach { row ->
        appendLine("第 ${row.number} 空")
        row.options.forEach { appendLine("${it.key}. ${it.text}") }
    }
    if (!revealed) return@buildString
    val answer = when {
        temporary.isNotBlank() -> temporary
        q.type == QuestionType.CLOZE -> ClozeSupport.answerSummary(q)
        MultiBlankSupport.hasStructuredAnswers(q) -> MultiBlankSupport.expectedAnswerText(q.blankAnswers)
        else -> q.answer.joinToString(if (q.type == QuestionType.SHORT) "\n" else " / ")
    }
    if (answer.isNotBlank()) {
        appendLine()
        appendLine(if (temporary.isBlank()) "参考答案" else "AI 临时参考答案")
        appendLine(answer)
    }
    val analysis = buildList {
        if (q.commonAnalysis.isNotBlank()) add(q.commonAnalysis)
        for (row in q.clozeItems) if (row.analysis.isNotBlank()) add("第 ${row.number} 空 · ${row.analysis}")
        if (q.analysis.isNotBlank()) add(q.analysis)
    }
    if (analysis.isNotEmpty()) {
        appendLine()
        appendLine("解析")
        appendLine(analysis.joinToString("\n"))
    }
}.let { OptionPictures.plain(it) }

@Composable
internal fun PracticeCopyButton(open: () -> Unit) {
    IconButton(open, Modifier.size(40.dp)) {
        Icon(Icons.Rounded.ContentCopy, "选取和复制题目", Modifier.size(21.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun PracticeTextDialog(question: Question, revealed: Boolean, temporary: String, close: () -> Unit) {
    val text = remember(question, revealed, temporary) { practiceCopyText(question, revealed, temporary) }
    val clipboard = LocalClipboardManager.current
    AlertDialog(onDismissRequest = close, title = { Text("复制题目") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("长按选取部分文字，或复制全部内容。", style = MaterialTheme.typography.bodySmall)
                SelectionContainer { Text(text, style = MaterialTheme.typography.bodyLarge) }
            }
        },
        dismissButton = { TextButton(onClick = close) { Text("关闭") } },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = {
                clipboard.setText(AnnotatedString(text))
                close()
            }) { Text("复制全部") }
        })
}

private fun Double.mark() = toString().removeSuffix(".0")

@Composable
internal fun PracticeGrade(sessionKey: String, item: StudyQuestionResult) {
    if (item.earnedScore != null && item.maxScore != null) {
        Text("简答得分 ${item.earnedScore.mark()} / ${item.maxScore.mark()}",
            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        if (item.reviewNote.isNotBlank()) Text(item.reviewNote)
        return
    }
    if (!Quiz.canGradePractice(sessionKey, item)) {
        Text(if (item.userAnswer.none { it.isNotBlank() }) "未填写答案，无法评分。"
             else "这是以前提交的作答，仅供回看。", style = MaterialTheme.typography.bodySmall)
        return
    }
    var open by remember(item) { mutableStateOf(false) }
    FilledTonalButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
        Text("自行给分 / AI 评分")
    }
    if (!open) return
    val max = item.practiceMaximum
    val q = item.question
    val hasBasis = q.answer.any { it.isNotBlank() } || q.rubric.isNotEmpty()
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var suggestion by remember { mutableStateOf<ExamSuggestion?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val score = input.toDoubleOrNull()?.takeIf { it in 0.0..max }
    AlertDialog(onDismissRequest = { open = false }, title = { Text("简答题评分") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("你的作答", style = MaterialTheme.typography.titleSmall)
                Text(item.userAnswer.joinToString("\n"))
                if (q.answer.any { it.isNotBlank() }) {
                    Text("参考答案", style = MaterialTheme.typography.titleSmall)
                    Text(q.answer.joinToString("\n"))
                }
                val grade = suggestion
                when {
                    grade != null -> {
                        Text("AI 建议 ${grade.score.mark()} / ${max.mark()}", style = MaterialTheme.typography.titleSmall)
                        grade.details.forEach { rule ->
                            Text("${rule.description}  ${rule.score.mark()}/${rule.points.mark()}\n${rule.reason}",
                                style = MaterialTheme.typography.bodyMedium)
                        }
                        if (grade.note.isNotBlank()) Text(grade.note)
                    }
                    busy -> {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text("正在评分…")
                    }
                    !hasBasis || q.images.isNotEmpty() -> Text("缺少评分依据或题目含图片，请自行给分。")
                    !Quiz.isAiConfigured() -> Text("在「我的 → AI 设置」中配置模型后可获取评分建议。")
                    else -> {
                        Text("获取建议会将本题、参考答案、评分点和作答发送至当前模型，可能产生费用。",
                            style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = {
                            if (busy) return@OutlinedButton
                            val base = Quiz.aiApiBaseUrl
                            val apiKey = Quiz.aiApiKey
                            val model = Quiz.aiModelName
                            val timeout = Quiz.aiTimeoutSeconds
                            error = ""
                            busy = true
                            scope.launch {
                                try {
                                    val result = withContext(Dispatchers.IO) {
                                        ShirohaAiClient.gradeExam(base, apiKey, model, timeout, item.copy(maxScore = max))
                                    }
                                    if (Quiz.canGradePractice(sessionKey, item)) {
                                        suggestion = result
                                        if (input.isBlank()) input = result.score.mark()
                                    }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    error = "评分失败，可重试或自行给分。" + e.message.orEmpty().take(120)
                                } finally {
                                    busy = false
                                }
                            }
                        }) { Text("获取 AI 建议") }
                    }
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                OutlinedTextField(value = input, onValueChange = { input = it }, singleLine = true,
                    isError = input.isNotBlank() && score == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = { Text("得分（0 至 ${max.mark()}）") })
                Text("满分判为正确，未满分判为错误。确认后计入练习记录和错题统计。",
                    style = MaterialTheme.typography.bodySmall)
            }
        },
        dismissButton = { TextButton(onClick = { open = false }) { Text("取消") } },
        confirmButton = {
            TextButton(enabled = !busy && score != null, onClick = {
                val result = suggestion
                if (Quiz.confirmPracticeGrade(sessionKey, item, requireNotNull(score), result?.score,
                        result?.note.orEmpty(), result?.details.orEmpty())) open = false
                else error = "作答已变化，请重新打开评分。"
            }) { Text("确认评分") }
        })
}
