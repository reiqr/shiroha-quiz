package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.state.QuizRepository as Quiz
import com.yiqiu.shirohaquiz.state.StudyNote
import com.yiqiu.shirohaquiz.ui.components.GlassCard

@Composable
internal fun NoteButton(hasNote: Boolean, onClick: () -> Unit) {
    IconButton(onClick, Modifier.size(40.dp)) {
        Icon(if (hasNote) Icons.AutoMirrored.Rounded.StickyNote2 else Icons.AutoMirrored.Outlined.StickyNote2,
            if (hasNote) "查看学习笔记" else "添加学习笔记", Modifier.size(22.dp),
            tint = if (hasNote) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun NoteLink(bank: String?, id: String, expanded: Boolean = false) {
    val source = Quiz.banks.firstOrNull { it.id == bank } ?: return
    val question = remember(source.questions, id) { source.questions.firstOrNull { it.id == id } } ?: return
    val note = source.studyNotes[id]
    var open by rememberSaveable(bank, id) { mutableStateOf(false) }
    if (expanded) {
        TextButton({ open = true }) { Text(if (note == null) "添加笔记" else "查看笔记") }
    } else NoteButton(note != null) { open = true }
    if (open) NoteSheet(source.id, id, question.question) { open = false }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun NoteSheet(bank: String, id: String, title: String, close: () -> Unit) {
    val original = remember(bank, id) { Quiz.noteFor(bank, id) ?: StudyNote() }
    var text by rememberSaveable(bank, id) { mutableStateOf(original.text) }
    var reasons by rememberSaveable(bank, id) { mutableStateOf(original.reasons.toList()) }
    var excerpts by rememberSaveable(bank, id) { mutableStateOf(original.excerpts) }
    var confirm by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val draft = StudyNote(text, reasons.toSet(), excerpts)
    val dirty by rememberUpdatedState(draft != original)
    fun dismiss() { if (draft != original) confirm = true else close() }
    ModalBottomSheet(onDismissRequest = ::dismiss, sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { value ->
            if (value == SheetValue.Hidden && dirty) {
                confirm = true
                false
            } else true
        }
    )) {
        Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("学习笔记", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = ::dismiss) { Text("关闭") }
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("错因（可多选）", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (reason in listOf("概念混淆", "审题失误", "遗忘", "知识盲区", "其他")) {
                        StudyChoice(reason in reasons, {
                            reasons = if (reason in reasons) reasons - reason else reasons + reason
                        }) { Text(reason) }
                    }
                }
                OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), minLines = 3, maxLines = 8,
                    label = { Text("我的理解") }, placeholder = { Text("写下易错点、解题思路或待复习的概念") })
                if (excerpts.isNotEmpty()) Text("AI 摘录", style = MaterialTheme.typography.titleMedium)
                excerpts.forEachIndexed { index, excerpt ->
                    GlassCard(animated = false, contentPadding = 12.dp) {
                        var editing by remember(index) { mutableStateOf(false) }
                        if (editing) {
                            OutlinedTextField(excerpt, { value ->
                                excerpts = excerpts.toMutableList().apply { set(index, value) }
                            }, Modifier.fillMaxWidth(), maxLines = 8)
                        } else AnswerMarkdown(excerpt)
                        Row(Modifier.align(Alignment.End)) {
                            TextButton({ editing = !editing }) { Text(if (editing) "完成" else "编辑") }
                            TextButton({
                                editing = false
                                excerpts = excerpts.toMutableList().apply { removeAt(index) }
                            }) { Text("移除", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
            if (failed) Text("未能保存，请检查题目是否存在及可用存储空间。", color = MaterialTheme.colorScheme.error)
            val clean = draft.copy(text = text.trim(), excerpts = excerpts.filter { it.isNotBlank() })
            Button(onClick = {
                if (Quiz.saveNote(bank, id, clean)) close() else failed = true
            }, enabled = clean != original, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                Text(if (clean.empty && !original.empty) "删除笔记" else "保存笔记")
            }
        }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text("放弃未保存的修改？") },
        confirmButton = { TextButton(onClick = close) { Text("放弃修改") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("继续编辑") } })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AskPreferences() {
    var style by rememberSaveable { mutableStateOf(Quiz.askStyle) }
    var instruction by rememberSaveable { mutableStateOf(Quiz.askInstruction) }
    GlassCard {
        Text("问答偏好", style = MaterialTheme.typography.titleLarge)
        Text("仅用于「问 AI」，不影响题库导入、判题或补解析。", style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Quiz.askStyles.forEach { item -> StudyChoice(style == item, { style = item }) { Text(item) } }
        }
        OutlinedTextField(instruction, { instruction = it.take(500) }, Modifier.fillMaxWidth(),
            label = { Text("补充要求（可选）") }, placeholder = { Text("例如，先解释术语，再举一个生活中的例子") },
            minLines = 2, maxLines = 5, supportingText = { Text("${instruction.length} / 500 · 提问时随问题发送") })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton({ style = "默认"; instruction = ""; Quiz.saveAskPreferences(style, instruction) }) { Text("恢复默认") }
            val changed = style != Quiz.askStyle || instruction != Quiz.askInstruction
            Button({ Quiz.saveAskPreferences(style, instruction); instruction = Quiz.askInstruction }, enabled = changed) {
                Text(if (changed) "保存偏好" else "已保存")
            }
        }
    }
}
