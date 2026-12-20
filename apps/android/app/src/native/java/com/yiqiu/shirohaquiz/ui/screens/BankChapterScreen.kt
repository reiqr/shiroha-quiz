package com.yiqiu.shirohaquiz.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import com.yiqiu.shirohaquiz.state.BankChapter
import com.yiqiu.shirohaquiz.state.ChapterPracticeScope
import com.yiqiu.shirohaquiz.state.QuizBank
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.state.assignmentNumber
import com.yiqiu.shirohaquiz.state.chapterRangeIds
import com.yiqiu.shirohaquiz.ui.components.ActionPillButton
import com.yiqiu.shirohaquiz.ui.components.GlassCard
import com.yiqiu.shirohaquiz.ui.components.NoticeCard
import com.yiqiu.shirohaquiz.ui.components.ShirohaDangerConfirmDialog
import com.yiqiu.shirohaquiz.ui.components.ShirohaHeader
import com.yiqiu.shirohaquiz.ui.theme.ShirohaDimens
import com.yiqiu.shirohaquiz.ui.theme.ShirohaSpacing

@Composable
internal fun BankChapterScreen(
    bank: QuizBank,
    onBack: () -> Unit,
    onPractice: (ChapterPracticeScope) -> Unit
) {
    val context = LocalContext.current
    var editChapter by remember { mutableStateOf<BankChapter?>(null) }
    var chapterName by remember { mutableStateOf("") }
    var deleteChapter by remember { mutableStateOf<BankChapter?>(null) }
    var assignTo by remember { mutableStateOf<BankChapter?>(null) }
    var error by remember { mutableStateOf("") }
    val destination = assignTo
    BackHandler { if (destination != null) assignTo = null else onBack() }
    if (destination != null) {
        ChapterAssignmentScreen(bank, destination, onBack = { assignTo = null }, onSave = { ids ->
            QuizRepository.assignChapterQuestions(context, bank.id, destination.id, ids)
        })
        return
    }

    val counts = bank.questions.groupingBy { it.chapterId }.eachCount()
    val available = QuizRepository.activePracticePoolQuestions(bank).groupingBy { it.chapterId }.eachCount()
    Column(
        modifier = Modifier.fillMaxSize().padding(ShirohaDimens.PageHorizontalPadding),
        verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Md)
    ) {
        TextButton(onClick = onBack) { Text("返回题库") }
        ShirohaHeader(kicker = "", title = "章节管理", subtitle = bank.name)
        TextButton(onClick = {
            chapterName = ""
            editChapter = BankChapter("", "")
        }) { Text("新建章节") }
        if (error.isNotBlank()) NoticeCard(error)
        if (bank.chapters.isEmpty()) {
            NoticeCard("新建章节后，可把这本题库里的题目分配到不同章节。")
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Md)) {
            items(bank.chapters, key = { it.id }) { chapter ->
                val index = bank.chapters.indexOf(chapter)
                ChapterCard(
                    title = chapter.title,
                    total = counts[chapter.id] ?: 0,
                    available = available[chapter.id] ?: 0,
                    onPractice = { onPractice(ChapterPracticeScope(bank.id, chapter.id)) },
                    actions = { close ->
                        DropdownMenuItem(text = { Text("分配题目") }, onClick = {
                            close()
                            assignTo = chapter
                        })
                        DropdownMenuItem(text = { Text("重命名") }, onClick = {
                            close()
                            chapterName = chapter.title
                            editChapter = chapter
                        })
                        DropdownMenuItem(text = { Text("上移") }, enabled = index > 0, onClick = {
                            close()
                            if (!QuizRepository.reorderBankChapter(context, bank.id, chapter.id, -1)) error = "章节顺序保存失败。"
                        })
                        DropdownMenuItem(text = { Text("下移") }, enabled = index < bank.chapters.lastIndex, onClick = {
                            close()
                            if (!QuizRepository.reorderBankChapter(context, bank.id, chapter.id, 1)) error = "章节顺序保存失败。"
                        })
                        DropdownMenuItem(text = { Text("删除章节") }, onClick = {
                            close()
                            deleteChapter = chapter
                        })
                    }
                )
            }
            if (bank.chapters.isNotEmpty()) {
                item {
                    ChapterCard(
                        title = "未分章节",
                        total = counts[""] ?: 0,
                        available = available[""] ?: 0,
                        onPractice = { onPractice(ChapterPracticeScope(bank.id, "")) },
                        actions = { close ->
                            DropdownMenuItem(text = { Text("移入未分章节") }, onClick = {
                                close()
                                assignTo = BankChapter("", "未分章节")
                            })
                        }
                    )
                }
            }
        }
    }
    editChapter?.let { chapter ->
        val duplicate = bank.chapters.any { it.id != chapter.id && it.title.equals(chapterName.trim(), ignoreCase = true) }
        AlertDialog(
            onDismissRequest = { editChapter = null },
            title = { Text(if (chapter.id.isEmpty()) "新建章节" else "重命名章节") },
            text = {
                OutlinedTextField(
                    value = chapterName,
                    onValueChange = { chapterName = it },
                    label = { Text("章节名称") },
                    singleLine = true,
                    isError = duplicate,
                    supportingText = if (duplicate) ({ Text("本题库已有同名章节") }) else null
                )
            },
            confirmButton = {
                TextButton(enabled = chapterName.isNotBlank() && !duplicate, onClick = {
                    val saved = QuizRepository.saveBankChapter(context, bank.id, chapter.id.ifEmpty { null }, chapterName)
                    error = if (saved) "" else "章节保存失败，请重试。"
                    editChapter = null
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { editChapter = null }) { Text("取消") } }
        )
    }
    deleteChapter?.let { chapter ->
        ShirohaDangerConfirmDialog(
            title = "删除「${chapter.title}」？",
            message = "其中 ${counts[chapter.id] ?: 0} 道题会保留并移至未分章节。",
            confirmText = "删除章节",
            onDismiss = { deleteChapter = null },
            onConfirm = {
                error = if (QuizRepository.deleteBankChapter(context, bank.id, chapter.id)) "" else "删除失败，请重试。"
                deleteChapter = null
            }
        )
    }
}

@Composable
private fun ChapterCard(
    title: String,
    total: Int,
    available: Int,
    onPractice: () -> Unit,
    actions: @Composable (() -> Unit) -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    if (available == total) "$available 题" else "$total 题 · 可练 $available 题",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            ActionPillButton(
                icon = Icons.Rounded.PlayArrow,
                text = "练习",
                primary = false,
                enabled = available > 0,
                onClick = onPractice
            )
            Column {
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Rounded.MoreVert, "章节操作") }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    actions { menuOpen = false }
                }
            }
        }
    }
}

@Composable
private fun ChapterAssignmentScreen(
    bank: QuizBank,
    target: BankChapter,
    onBack: () -> Unit,
    onSave: (Set<String>) -> Boolean
) {
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var showRange by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val candidates = remember(bank.questions, target.id, query) {
        val term = query.trim()
        bank.questions.withIndex().filter { (index, question) ->
            question.chapterId != target.id && (term.isEmpty() ||
                question.assignmentNumber(index).contains(term, true) || question.question.contains(term, true))
        }
    }
    val titles = remember(bank.chapters) { bank.chapters.associate { it.id to it.title } }
    Column(
        modifier = Modifier.fillMaxSize().padding(ShirohaDimens.PageHorizontalPadding),
        verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Md)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onBack) { Text("返回章节") }
            TextButton(onClick = { showRange = true }, enabled = bank.questions.isNotEmpty()) {
                Text("按题号选择")
            }
        }
        ShirohaHeader(kicker = "", title = "分配题目", subtitle = target.title)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("搜索题号或题干") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (error) NoticeCard("题目章节保存失败，请重试。")
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Xs)) {
            if (candidates.isEmpty()) item { NoticeCard("没有可选题目。", warning = false) }
            items(candidates, key = { it.value.id }) { (index, question) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = question.id in selected, onCheckedChange = { checked ->
                        selected = if (checked) selected + question.id else selected - question.id
                    })
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${question.assignmentNumber(index)} · ${question.question}",
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(titles[question.chapterId] ?: "未分章节", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        ActionPillButton(
            icon = Icons.Rounded.PlayArrow,
            text = "分配 ${selected.size} 题",
            enabled = selected.isNotEmpty(),
            onClick = { showConfirm = true }
        )
    }
    if (showRange) {
        ChapterRangeDialog(bank, target.id, selected, onDismiss = { showRange = false }) { added ->
            selected = selected + added
            query = ""
            showRange = false
        }
    }
    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("分配 ${selected.size} 题") },
            text = { Text("所选题目将移至「${target.title}」。受影响章节的顺序续练位置将重新计算。") },
            confirmButton = { TextButton(onClick = {
                showConfirm = false
                if (onSave(selected)) onBack() else error = true
            }) { Text("确认分配") } },
            dismissButton = { TextButton(onClick = { showConfirm = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun ChapterRangeDialog(
    bank: QuizBank,
    targetId: String,
    selected: Set<String>,
    onDismiss: () -> Unit,
    onAdd: (Set<String>) -> Unit
) {
    var start by remember { mutableStateOf("") }
    var end by remember { mutableStateOf("") }
    val first = start.toIntOrNull()
    val last = end.toIntOrNull()
    val invalid = when {
        start.isNotEmpty() && (first == null || first < 1) -> "起始题号须为正整数"
        end.isNotEmpty() && (last == null || last < 1) -> "结束题号须为正整数"
        first != null && last != null && first > last -> "结束题号不能小于起始题号"
        else -> null
    }
    val added = remember(bank.questions, targetId, selected, first, last) {
        if (invalid == null && first != null && last != null) {
            chapterRangeIds(bank.questions, targetId, selected, first..last)
        } else emptySet()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("按题号选择") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)) {
                Text(
                    "按整库数字题号选择，包含首尾。空题号按题库顺序计算，重复题号会一起选中。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)) {
                    OutlinedTextField(
                        value = start,
                        onValueChange = { start = it },
                        label = { Text("起始题号") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = invalid != null,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = end,
                        onValueChange = { end = it },
                        label = { Text("结束题号") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = invalid != null,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    invalid ?: when {
                        first == null || last == null -> "已选 ${selected.size} 题，可多次添加范围"
                        added.isEmpty() -> "范围内没有可新增的题目"
                        else -> "新增 ${added.size} 题，共选中 ${selected.size + added.size} 题"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (invalid != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(enabled = added.isNotEmpty(), onClick = { onAdd(added) }) { Text("加入选择") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
