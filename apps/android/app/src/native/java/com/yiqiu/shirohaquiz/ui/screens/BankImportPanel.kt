package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.state.BankImportSelection
import com.yiqiu.shirohaquiz.state.QuizBank
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.ui.components.ActionPillButton

@Composable
internal fun BankImportPanel(
    selection: BankImportSelection,
    rows: List<Question>,
    change: (BankImportSelection) -> Unit,
    save: (List<QuizBank>) -> Unit
) {
    val counts = remember(selection.owners) { selection.owners.values.groupingBy { it }.eachCount() }
    val existing = QuizRepository.banks.toList()
    val plan = remember(selection, rows, existing) { runCatching { selection.plan(rows, existing) } }
    val banks = plan.getOrDefault(emptyList())
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("合并为一个题库", Modifier.weight(1f))
        Switch(selection.merge, { change(selection.copy(merge = it)) })
    }
    selection.sources.forEachIndexed { index, source ->
        val count = counts[index] ?: 0
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(source.selected && count > 0, { value ->
                change(selection.copy(sources = selection.sources.mapIndexed { i, item ->
                    if (i == index) item.copy(selected = value) else item
                }))
            }, enabled = count > 0)
            Column(Modifier.weight(1f)) {
                Text(source.name)
                Text("${source.group} · $count 题", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (selection.merge) {
        OutlinedTextField(selection.target, { change(selection.copy(target = it)) },
            Modifier.fillMaxWidth(), label = { Text("合并后名称") }, singleLine = true)
        OutlinedTextField(selection.targetGroup, { change(selection.copy(targetGroup = it)) },
            Modifier.fillMaxWidth(), label = { Text("合并后分组") }, singleLine = true)
        Text("同名章节合并为一章，保留全部题目。", style = MaterialTheme.typography.bodySmall)
    }
    plan.exceptionOrNull()?.let { Text(it.message.orEmpty(), color = MaterialTheme.colorScheme.error) }
    if (banks.isNotEmpty()) {
        Text("将分别保存以下题库，重名时自动加序号。", style = MaterialTheme.typography.bodySmall)
        banks.forEach { Text("${it.groupName} / ${it.name} · ${it.questions.size} 题") }
    }
    ActionPillButton(Icons.Rounded.Save, "确认导入 ${banks.sumOf { it.questions.size }} 题",
        enabled = banks.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { save(banks) }
}
