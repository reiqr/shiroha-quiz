package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.ai.ShirohaAiClient
import com.yiqiu.shirohaquiz.state.*
import com.yiqiu.shirohaquiz.ui.components.ActionPillButton
import com.yiqiu.shirohaquiz.ui.components.GlassCard
import kotlinx.coroutines.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExamGradingOptions() {
    GlassCard {
        Text("简答题评分", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("self" to "自行评分", "assist" to "AI 建议", "auto" to "AI 自动评分").forEach { (mode, label) ->
                FilterChip(selected = QuizRepository.examGradingMode == mode,
                    onClick = { QuizRepository.examGradingMode = mode }, label = { Text(label) },
                    enabled = mode == "self" || QuizRepository.isAiConfigured())
            }
        }
        val hint = when {
            !QuizRepository.isAiConfigured() -> "在「我的 → AI 设置」配置模型后，可使用 AI 阅卷。"
            QuizRepository.examGradingMode == "self" -> "交卷后对照参考答案给分，也可以稍后申请 AI 评分。"
            else -> "交卷后将简答题、参考答案、评分点和作答发送到当前模型，可能产生费用。无参考依据或有疑问时需自行确认。"
        }
        Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun Double.markText() = "%.2f".format(java.util.Locale.ROOT, this).trimEnd('0').trimEnd('.')

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExamReviewPanel(record: StudyRecord, start: Boolean = false) {
    val items = record.questionResults.withIndex().filter { it.value.reviewable }
    if (record.source != "考试" || items.isEmpty()) return
    val pending = items.filter { !it.value.autoScored }
    val todo = pending.filter { it.value.suggestedScore == null }
    var expanded by remember(record.id) { mutableStateOf(false) }
    var selected by remember(record.id) { mutableStateOf<Int?>(null) }
    var progress by remember(record.id) { mutableStateOf("") }
    var error by remember(record.id) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    suspend fun grade(batch: List<IndexedValue<StudyQuestionResult>>, auto: Boolean) {
        if (progress.isNotEmpty()) return
        val repo = QuizRepository
        val base = repo.aiApiBaseUrl
        val key = repo.aiApiKey
        val model = repo.aiModelName
        val timeout = repo.aiTimeoutSeconds
        error = ""
        var failures = 0
        try {
            for ((i, pair) in batch.withIndex()) {
                val (index, item) = pair
                progress = "正在评阅 ${i+1} / ${batch.size}"
                try {
                    val grade = withContext(Dispatchers.IO) { ShirohaAiClient.gradeExam(base, key, model, timeout, item) }
                    val score = grade.score.takeIf { auto && !grade.needsReview }
                    if (!repo.saveExamGrade(record.id, index, item, score, grade.score, grade.note, if (score == null) "" else "AI", grade.details)) break
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) {
                    failures++
                    error = "${failures} 题待重试 · 第 ${index+1} 题：" + (e.message ?: "评分失败").take(120)
                }
            }
        } finally { progress = "" }
    }
    LaunchedEffect(record.id) {
        if (start && QuizRepository.examGradingMode != "self") {
            val auto = QuizRepository.examGradingMode == "auto"
            QuizRepository.examGradingMode = "self"
            grade(todo, auto)
        }
    }
    val busy = progress.isNotEmpty()
    Column(Modifier.fillMaxWidth().padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("简答题阅卷", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text("已评 ${items.size-pending.size} / ${items.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        if (!busy) LinearProgressIndicator(progress = (items.size-pending.size).toFloat()/items.size, modifier = Modifier.fillMaxWidth())
        if (busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(progress)
        }
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionPillButton(Icons.Rounded.Edit, if (expanded) "收起明细" else "查看与自评", primary = pending.isNotEmpty(),
                onClick = { expanded = !expanded })
            if (todo.isNotEmpty() && QuizRepository.isAiConfigured()) {
                TextButton(enabled = !busy, onClick = { scope.launch { grade(todo, false) } }) {
                    Text(if (error.isEmpty()) "获取 AI 建议" else "重试未完成项")
                }
            }
        }
        if (!busy && todo.isNotEmpty() && QuizRepository.isAiConfigured()) Text("获取建议会向所选模型发送待评题目、参考和作答，可能产生费用。", style = MaterialTheme.typography.bodySmall)
        if (pending.isEmpty()) {
            val lost = record.questionResults.filter { it.autoScored && !it.correct && it.maxScore != null }
            val missed = lost.groupBy { it.question.category.ifBlank { it.sourceBankName ?: record.bankName } }
                .mapValues { (_, rows) -> rows.sumOf { (it.maxScore ?: 0.0) - (it.earnedScore ?: 0.0) } }
                .entries.sortedByDescending { it.value }.take(3)
            val earned = items.sumOf { it.value.earnedScore ?: 0.0 }
            val possible = items.sumOf { it.value.maxScore ?: 0.0 }
            Text("简答得分 ${earned.markText()} / ${possible.markText()} · 全卷失分 ${lost.size} 题",
                style = MaterialTheme.typography.bodyMedium)
            if (missed.isNotEmpty()) Text("建议复习  " + missed.joinToString("、") { "${it.key}（失 ${it.value.markText()} 分）" },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (start && lost.isNotEmpty()) {
                TextButton(onClick = {
                    val sources = lost.map { row ->
                        PracticeQuestionSource(row.sourceBankId ?: record.bankId.orEmpty(), row.sourceBankName ?: record.bankName,
                            "", row.question.copy(score = row.maxScore))
                    }
                    QuizRepository.examGradingMode = "self"
                    QuizRepository.repeatExam(sources, ((record.durationSeconds ?: 0) / 60).coerceAtLeast(10))
                }) { Text("重做失分题") }
            }
        }
        if (expanded) items.forEach { (index, item) ->
            val score = item.earnedScore?.let { "${item.reviewedBy} · ${it.markText()} 分" }
                ?: item.suggestedScore?.let { "建议 ${it.markText()} 分 · 待确认" } ?: "待评分"
            OutlinedButton(enabled = !busy, onClick = { selected = index }, modifier = Modifier.fillMaxWidth()) {
                Text("第 ${index+1} 题   $score")
            }
        }
    }
    selected?.let { index ->
        val item = record.questionResults[index]
        val max = requireNotNull(item.maxScore)
        var input by remember(index) { mutableStateOf((item.earnedScore ?: item.suggestedScore)?.let { if (it == max) max.markText() else it.markText() }.orEmpty()) }
        val score = if (input == max.markText()) max else input.toDoubleOrNull()
        AlertDialog(onDismissRequest = { selected = null }, title = { Text("第 ${index+1} 题 · ${max.markText()} 分") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(item.question.question)
                    Text("你的作答\n" + item.userAnswer.joinToString("\n"))
                    Text("参考答案\n" + item.answerText)
                    if (item.suggestedScore != null) {
                        Text("AI 建议 ${item.suggestedScore.markText()} 分", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
                        if (item.reviewPoints.isNotEmpty() && item.reviewPoints.sumOf { it.points } != max)
                            Text("以下为评分权重，按本题满分折算", style = MaterialTheme.typography.bodySmall)
                        item.reviewPoints.forEach { point ->
                            val lost = point.score < point.points
                            val tint = if (lost) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(point.description, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                    Text("${point.score.markText()} / ${point.points.markText()}", color = tint, style = MaterialTheme.typography.labelLarge)
                                }
                                LinearProgressIndicator(progress = (point.score / point.points).toFloat(), color = tint,
                                    trackColor = tint.copy(alpha = 0.13f), modifier = Modifier.fillMaxWidth())
                                Text((if (lost) "扣分原因 · " else "") + point.reason, style = MaterialTheme.typography.bodySmall,
                                    color = if (lost) tint else MaterialTheme.colorScheme.onSurfaceVariant)
                                if (point.evidence.isNotBlank()) Text("「${point.evidence}」", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (item.reviewNote.isNotBlank()) Text(item.reviewNote, style = MaterialTheme.typography.bodyMedium)
                    } else item.question.rubric.forEach { Text("${it.description} · ${it.points.markText()} 分") }
                    OutlinedTextField(value = input, onValueChange = { input = it }, label = { Text("确认分数（0–${max.markText()}）") }, singleLine = true)
                }
            }, confirmButton = {
                ActionPillButton(Icons.Rounded.Check, "确认评分", enabled = score != null && score in 0.0..max, onClick = {
                    QuizRepository.saveExamGrade(record.id, index, item, requireNotNull(score), item.suggestedScore, item.reviewNote, "自评")
                    selected = null
                })
            }, dismissButton = { TextButton(onClick = { selected = null }) { Text("返回") } })
    }
}
