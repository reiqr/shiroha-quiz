package com.yiqiu.shirohaquiz.ui.screens

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.yiqiu.shirohaquiz.state.PracticeQuestionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.importer.model.MultiBlankSupport
import com.yiqiu.shirohaquiz.importer.model.OptionPictures
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.QuizRepository as Quiz

@Composable
internal fun RecallManager(items: List<PracticeQuestionSource>, close: () -> Unit) {
    val context = LocalContext.current
    var paused by remember { mutableStateOf(false) }
    var selection by remember(paused) { mutableStateOf(emptySet<Pair<String, String>>()) }
    var reset by remember { mutableStateOf<PracticeQuestionSource?>(null) }
    val visible = items.filter { Quiz.recallPaused(it.bankId, it.question.id) == paused }
    fun failed() = Toast.makeText(context, "未能保存，请重试", Toast.LENGTH_SHORT).show()
    StudyPickerDialog(close) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("管理背诵", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = close) { Text("完成") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val tab = Modifier.sizeIn(minWidth = 96.dp, minHeight = 48.dp)
            FilterChip(!paused, { paused = false }, { Text("复习中") }, modifier = tab)
            FilterChip(paused, { paused = true }, { Text("已移出") }, modifier = tab)
        }
        key(paused) {
            LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                if (visible.isEmpty()) item {
                    Text(if (paused) "还没有移出的题目" else "暂无复习中的题目，可在「已移出」中恢复。",
                        Modifier.padding(vertical = 12.dp))
                }
                item {
                    Text(if (paused) "恢复后沿用原复习计划。" else "移出后停止到期提醒，保留历次评价。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(visible) { row ->
                    val key = row.bankId to row.question.id
                    Row(Modifier.fillMaxWidth().clickable {
                        selection = if (key in selection) selection - key else selection + key
                    }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(key in selection, null)
                        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                            Text(row.bankName, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Text(row.question.question, maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = { reset = row }) { Text("重置") }
                    }
                }
            }
        }
        Button(modifier = Modifier.padding(vertical = 12.dp).fillMaxWidth().heightIn(min = 48.dp),
            enabled = selection.isNotEmpty(), onClick = {
            if (Quiz.setRecallPaused(selection, !paused)) {
                selection = emptySet()
                Toast.makeText(context, if (paused) "已恢复复习" else "已移出，记忆记录已保留", Toast.LENGTH_SHORT).show()
            } else failed()
        }) { Text((if (paused) "恢复复习" else "移出复习") + " · " + selection.size) }
    }
    reset?.let { row ->
        AlertDialog(onDismissRequest = { reset = null }, title = { Text("重置这道题的记忆进度？") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(row.bankName, style = MaterialTheme.typography.labelMedium)
                Text(row.question.question, maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text("清除历次记忆评价并停止提醒。原题、遮罩、笔记和作答历史会保留。")
            } },
            confirmButton = { TextButton(onClick = {
                if (Quiz.resetRecall(row.bankId, row.question.id)) selection = selection - (row.bankId to row.question.id)
                else failed()
                reset = null
            }) { Text("确认重置", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { reset = null }) { Text("取消") } })
    }
}

private val revealLabels = linkedMapOf("direct" to "直接显示", "tap" to "点击揭晓", "mask" to "局部遮罩")
private val ratings = listOf("忘记", "困难", "记得", "轻松")

@Composable
internal fun ReciteSetup() {
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    val summary = if (Quiz.reciteMemoryEnabled) "记忆复习" else revealLabels.getValue(Quiz.reciteRevealMode)
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(role = Role.Button) { open = true },
        verticalAlignment = Alignment.CenterVertically) {
        Text("本轮不计成绩", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("背题设置 · $summary  ›", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
    if (!open) return
    var mode by rememberSaveable { mutableStateOf(Quiz.reciteRevealMode) }
    var memory by rememberSaveable { mutableStateOf(Quiz.reciteMemoryEnabled) }
    AlertDialog(onDismissRequest = { open = false }, title = { Text("背题设置") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("答案与解析", style = MaterialTheme.typography.titleSmall)
                revealLabels.forEach { (key, label) ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .selectable(mode == key, role = Role.RadioButton) {
                            mode = key
                            if (key == "direct") memory = false
                        }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(mode == key, null)
                        Spacer(Modifier.width(12.dp))
                        Text(label)
                    }
                }
                if (mode == "mask") Text("多空填空可逐空揭晓。揭晓后可选中文字设置遮罩。")
                Row(Modifier.fillMaxWidth().clickable {
                    memory = !memory
                    if (memory && mode == "direct") mode = "tap"
                }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("记忆复习", Modifier.weight(1f))
                    Switch(checked = memory, onCheckedChange = null)
                }
                Text("开启后先回忆，再揭晓和自评。到期题会出现在今日待办，不计入答题成绩。", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { Quiz.setReciteOptions(context, mode, memory); open = false }) { Text("确定") } },
        dismissButton = { TextButton(onClick = { open = false }) { Text("取消") } })
}

internal data class MaskField(val name: String, val label: String, val text: String)

internal fun reciteFields(question: Question): List<MaskField> = buildList {
    val structured = MultiBlankSupport.hasStructuredAnswers(question)
    if (question.type == QuestionType.SHORT || question.type == QuestionType.BLANK && !structured) {
        val answer = question.answer.joinToString(if (question.type == QuestionType.SHORT) "\n\n" else " / ")
        if (answer.isNotBlank()) add(MaskField("answer", "答案", answer))
    }
    val analysis = OptionPictures.plain(question.analysis)
    if (analysis.isNotBlank()) add(MaskField("analysis", "解析", analysis))
}

// 选区按原文字符位置保存。同一词多次出现时只遮住所选的那一次。
internal fun addReciteRange(ranges: List<IntRange>, range: IntRange): List<IntRange> {
    if (range.isEmpty()) return ranges
    val intersecting = ranges.filter { it.first <= range.last && it.last >= range.first }
    val left = minOf(range.first, intersecting.minOfOrNull { it.first } ?: range.first)
    val right = maxOf(range.last, intersecting.maxOfOrNull { it.last } ?: range.last)
    return (ranges - intersecting.toSet() + listOf(left..right)).sortedBy { it.first }
}

@Composable
internal fun RecitePrompt(question: Question, bankId: String?, mask: Boolean, onShow: () -> Unit) {
    val structured = mask && MultiBlankSupport.hasStructuredAnswers(question)
    var partial = structured
    if (structured) {
        val shown = remember { mutableStateMapOf<Int, Boolean>() }
        question.blankAnswers.forEachIndexed { index, answers ->
            OutlinedButton(onClick = { shown[index] = true }, modifier = Modifier.fillMaxWidth()) {
                Text("第${index + 1}空 · " + if (shown[index] == true) answers.joinToString(" / ") else "点击揭晓")
            }
        }
    }
    if (mask && bankId != null) {
        remember(question) { reciteFields(question) }.forEach { field ->
            val ranges = remember(field) { Quiz.recallMasks(bankId, question.id, field.name, field.text) }
            if (ranges.isNotEmpty()) {
                partial = true
                Text(field.label, style = MaterialTheme.typography.titleSmall)
                MaskedPassage(field.text, ranges)
            }
        }
    }
    if (mask && !partial) Text(
        if (reciteFields(question).isEmpty()) "先回忆，再查看答案。" else "本题尚未设置遮罩，揭晓后可选择要隐藏的文字。",
        style = MaterialTheme.typography.bodySmall
    )
    Button(onClick = onShow, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(if (partial) "全部揭晓" else "揭晓答案与解析")
    }
}

@Composable
private fun MaskedPassage(text: String, ranges: List<IntRange>) {
    val revealed = remember(text, ranges) { mutableStateMapOf<Int, Boolean>() }
    val primary = MaterialTheme.colorScheme.primary
    val fill = MaterialTheme.colorScheme.primaryContainer
    val snippet = buildAnnotatedString {
        var pos = 0
        ranges.forEachIndexed { index, range ->
            append(text.substring(pos, range.first))
            if (revealed[index] == true) append(text.substring(range))
            else {
                pushStringAnnotation("part", index.toString())
                withStyle(SpanStyle(color = primary, background = fill, fontWeight = FontWeight.SemiBold)) {
                    append(" 〔${index + 1}〕 ")
                }
                pop()
            }
            pos = range.last + 1
        }
        append(text.substring(pos))
    }
    ClickableText(snippet, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)) { position ->
        snippet.getStringAnnotations("part", position, position).firstOrNull()?.let { revealed[it.item.toInt()] = true }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReciteReviewActions(
    question: Question, bankId: String, mask: Boolean, memory: Boolean,
    sessionKey: String, onHide: () -> Unit, onRated: () -> Unit
) {
    val context = LocalContext.current
    fun failed() = Toast.makeText(context, "未能保存，请重试", Toast.LENGTH_SHORT).show()
    if (mask) {
        val fields = remember(question) { reciteFields(question) }
        var editing by rememberSaveable { mutableStateOf("") }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            fields.forEach { field ->
                TextButton(onClick = { editing = field.name }) { Text("设置${field.label}遮罩") }
            }
            TextButton(onClick = onHide) { Text("重新遮住") }
        }
        fields.find { it.name == editing }?.let { field ->
            MaskEditor(field, bankId, question.id, { editing = "" }) {
                if (Quiz.saveRecallMasks(bankId, question.id, field.name, field.text, it)) {
                    editing = ""
                    onHide()
                } else failed()
            }
        }
    }
    val entry = Quiz.banks.firstOrNull { it.id == bankId }?.recall?.get(question.id)
    if (entry != null && entry.reviews.isNotEmpty()) {
        TextButton(onClick = {
            if (!Quiz.setRecallPaused(setOf(bankId to question.id), !entry.paused)) failed()
            else Toast.makeText(context, if (entry.paused) "已恢复复习" else "已移出到期复习，记忆记录已保留", Toast.LENGTH_SHORT).show()
        }) { Text(if (entry.paused) "恢复复习" else "移出记忆复习") }
        if (entry.paused) return
    }
    if (!memory) return
    val rating = Quiz.currentReciteRating(bankId, question.id)
    if (rating != null) {
        TextButton(onClick = {
            if (Quiz.currentPracticeSessionKey() == sessionKey && !Quiz.undoRecallRating(bankId, question.id)) failed()
        }) { Text("已评为${ratings[rating - 1]} · 撤销") }
        return
    }
    Text("回忆得怎么样？", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth.value / androidx.compose.ui.platform.LocalDensity.current.fontScale < 304) 2 else 4
        Column {
            ratings.indices.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { i ->
                        val interval = remember(bankId, question.id, i) { Quiz.recallInterval(bankId, question.id, i + 1) }
                        OutlinedButton(onClick = {
                            if (Quiz.currentPracticeSessionKey() == sessionKey && Quiz.currentReciteRating(bankId, question.id) == null) {
                                if (Quiz.rateRecall(bankId, question.id, i + 1)) {
                                    onRated()
                                } else failed()
                            }
                        }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(ratings[i])
                                Text(interval, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MaskEditor(field: MaskField, bankId: String, id: String, cancel: () -> Unit, save: (List<IntRange>) -> Unit) {
    var ranges by remember(field) { mutableStateOf(Quiz.recallMasks(bankId, id, field.name, field.text)) }
    var selected by remember(field) { mutableStateOf(TextRange.Zero) }
    val accent = MaterialTheme.colorScheme.primaryContainer
    val marked = buildAnnotatedString {
        append(field.text)
        ranges.forEach { addStyle(SpanStyle(background = accent), it.first, it.last + 1) }
    }
    AlertDialog(onDismissRequest = cancel, title = { Text("设置${field.label}遮罩") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("长按选中文字，再点添加。已标记 ${ranges.size} 处。")
            OutlinedTextField(
                value = TextFieldValue(marked, selected), onValueChange = { selected = it.selection },
                readOnly = true, minLines = 2, maxLines = 7, modifier = Modifier.fillMaxWidth()
            )
            Row {
                TextButton(onClick = {
                    ranges = addReciteRange(ranges, selected.min until selected.max)
                    selected = TextRange.Zero
                }, enabled = !selected.collapsed) { Text("添加遮罩") }
                TextButton(onClick = { ranges = emptyList() }, enabled = ranges.isNotEmpty()) { Text("清空") }
            }
            ranges.forEachIndexed { i, range ->
                TextButton(onClick = { ranges = ranges - setOf(range) }) {
                    Text("移除 ${i + 1} · ${field.text.substring(range).take(24)}")
                }
            }
        }
    }, confirmButton = { TextButton(onClick = { save(ranges) }) { Text("保存") } },
        dismissButton = { TextButton(onClick = cancel) { Text("取消") } })
}
