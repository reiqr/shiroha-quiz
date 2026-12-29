package com.yiqiu.shirohaquiz.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.state.*
import com.yiqiu.shirohaquiz.ui.components.GlassCard
import com.yiqiu.shirohaquiz.ui.util.bankDisplayPath
import kotlin.math.roundToInt

internal data class ProgressRow(val source: PracticeQuestionSource, val seen: Boolean, val hits: List<Attempt>) {
    val wrong = hits.count { it.graded && !it.result.correct }
    val elapsed = hits.sumOf { it.ms ?: 0L }
}

// 章节归属取当前题库，跨库场次拆到逐题来源，旧记录缺少明细时不推算作答。
internal fun progressRows(pool: List<PracticeQuestionSource>, banks: List<QuizBank>, records: List<StudyRecord>): List<ProgressRow> {
    val seen = banks.associate { it.id to it.practicedIds }
    val answers = studySessions(records, seen.keys, null, false).asSequence()
        .flatMap { it.answers }.filter { it.answered }.groupBy { it.key }
    return pool.map {
        val hits = answers[it.bankId to it.question.id].orEmpty()
        ProgressRow(it, hits.isNotEmpty() || it.question.id in seen[it.bankId].orEmpty(), hits)
    }
}

@Composable
private fun ProgressCard(title: String, rows: List<ProgressRow>, onClick: () -> Unit) {
    val seen = rows.count { it.seen }
    val graded = rows.sumOf { row -> row.hits.count { it.graded } }
    val accuracy = if (graded > 0) "${((graded - rows.sumOf { it.wrong }) * 100.0 / graded).roundToInt()}%" else "—"
    val ms = rows.sumOf { it.elapsed }
    GlassCard(contentPadding = 14.dp) {
        Column(Modifier.fillMaxWidth().clickable(onClick = onClick), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("$title  ›", style = MaterialTheme.typography.titleMedium)
            LinearProgressIndicator(progress = { seen.toFloat() / rows.size.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
            Text("已练 $seen / ${rows.size} · 正确率 $accuracy" + if (ms > 0) " · ${formatDuration((ms/1000).toInt())}" else "",
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun RecordProgress(banks: List<QuizBank>, records: List<StudyRecord>, practice: () -> Unit, close: () -> Unit) {
    var bankId by rememberSaveable { mutableStateOf<String?>(null) }
    var chapterId by rememberSaveable { mutableStateOf<String?>(null) }
    var questionId by rememberSaveable { mutableStateOf<String?>(null) }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val bankRows = remember(banks, records, QuizRepository.slashedQuestions.toList()) {
        progressRows(banks.flatMap { QuizRepository.activePracticePoolSources(it) }, banks, records)
            .groupBy { it.source.bankId }
    }
    val bank = banks.find { it.id == bankId }
    val chapters = remember(bank, bankRows) {
        val names = bank?.chapters.orEmpty().associate { it.id to it.title }
        bankRows[bankId].orEmpty().groupBy { it.source.question.chapterId.takeIf(names::containsKey).orEmpty() }
            .map { (id, rows) -> Triple(id, names[id] ?: "未分章节", rows) }
    }
    val chapter = chapters.find { it.first == chapterId }
    val rows = chapter?.third.orEmpty()
    val page = rememberLazyListState()
    val sections = rememberLazyListState()
    val details = rememberLazyListState()
    fun back() {
        when {
            chapterId != null -> chapterId = null
            bankId != null -> bankId = null
            else -> close()
        }
    }
    BackHandler { back() }
    val question = questionId?.let { id -> rows.find { it.source.question.id == id }?.source }
    if (question != null) {
        val key = question.bankId to question.question.id
        StudyReport(0, listOf(question), emptyList(), setOf(question.bankId), setOf(key), false,
            practice, {}, { questionId = null }, profileEntry = key)
        return
    }
    val selected = remember(rows, filter) {
        when (filter) {
            1 -> rows.filterNot { it.seen }
            2 -> rows.filter { it.wrong > 0 }
            else -> rows
        }
    }
    LaunchedEffect(chapterId, filter) { details.scrollToItem(0) }
    LaunchedEffect(bankId) { sections.scrollToItem(0) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = ::back) { Text(if (bankId == null) "‹ 按时间" else "‹ 返回") }
            Text(chapter?.second ?: bank?.name ?: "按题库", Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        LazyColumn(state = if (chapter != null) details else if (bank != null) sections else page,
            contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (bank == null) {
                item { Text("按当前可练题目去重统计。正确率和用时来自保留的逐题记录。", style = MaterialTheme.typography.bodySmall) }
                items(banks, key = { it.id }) { b ->
                    ProgressCard(bankDisplayPath(b), bankRows[b.id].orEmpty()) { bankId = b.id }
                }
            } else if (chapter == null) {
                if (chapters.isEmpty()) item { Text("该题库暂无可练题目。") }
                items(chapters, key = { it.first }) { part ->
                    ProgressCard(part.second, part.third) { chapterId = part.first; filter = 0 }
                }
            } else {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("全部", "未做", "错题").forEachIndexed { i, text ->
                            FilterChip(filter == i, { filter = i }, { Text(text) })
                        }
                    }
                    if (selected.isEmpty()) Text("当前条件下没有题目。")
                    else Button({
                        val items = selected.map { it.source }
                        if (QuizRepository.practiceQuestions.isNotEmpty() || QuizRepository.startPracticeSession(
                                items.size, items.map { it.question.type }.toSet(), sourceItems = items,
                                sourceLabel = chapter.second, randomize = false)) practice()
                    }) { Text(if (QuizRepository.practiceQuestions.isEmpty()) "练习这 ${selected.size} 题" else "继续未结束的练习") }
                }
                items(selected) { row ->
                    val q = row.source.question
                    val recent = row.hits.firstOrNull()
                    val status = when {
                        recent == null -> if (row.seen) "已练" else "未做"
                        !recent.graded -> "待自评"
                        recent.result.correct -> "上次正确"
                        else -> "上次错误"
                    }
                    GlassCard(contentPadding = 12.dp) {
                        Column(Modifier.fillMaxWidth().clickable { questionId = q.id }.padding(vertical = 4.dp)) {
                            Text(q.question, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            Text("$status · 作答 ${row.hits.size} 次 · 错 ${row.wrong} 次" +
                                if (row.elapsed > 0) " · ${formatDuration((row.elapsed / 1000).toInt())} ›" else " ›",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
