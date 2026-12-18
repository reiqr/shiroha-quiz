package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yiqiu.shirohaquiz.state.DEFAULT_BANK_GROUP_NAME
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.ui.components.shirohaNoRippleClickable
import com.yiqiu.shirohaquiz.ui.theme.ShirohaSpacing

@Composable
internal fun PracticeScopePicker(onClose: () -> Unit) {
    val banks = QuizRepository.banks.toList()
    val counts = remember(banks, QuizRepository.slashedQuestions.toList()) {
        banks.associate { bank ->
            bank.id to bank.questions.count { !QuizRepository.isQuestionSlashed(bank.id, it) }
        }
    }
    val initial = QuizRepository.currentPracticeScopeBanks().map { it.id }
    var draft by rememberSaveable { mutableStateOf(initial) }
    var query by rememberSaveable { mutableStateOf("") }
    var collapsed by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val selected = draft.toSet()
    val count = selected.sumOf { counts.getValue(it) }
    val term = query.trim()
    val groups = banks.groupBy { it.groupName.ifBlank { DEFAULT_BANK_GROUP_NAME } }
        .mapValues { (name, group) -> group.filter { name.contains(term, true) || it.name.contains(term, true) } }
        .filterValues { it.isNotEmpty() }
    fun toggle(ids: List<String>) {
        draft = (if (selected.containsAll(ids)) selected - ids.toSet() else selected + ids).toList()
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal = ShirohaSpacing.Xl)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("选择练习范围", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = onClose) { Text("取消") }
                }
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text("搜索题库或分组") }, shape = MaterialTheme.shapes.large)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { draft = banks.map { it.id } }) { Text("全选") }
                    TextButton(onClick = { draft = emptyList() }) { Text("清空") }
                    Spacer(Modifier.weight(1f))
                    Text("${selected.size} 库 · $count 题", color = MaterialTheme.colorScheme.primary)
                }
                LazyColumn(Modifier.weight(1f)) {
                    groups.forEach { (name, visible) ->
                        val ids = visible.map { it.id }
                        val n = ids.count { it in selected }
                        val expanded = name !in collapsed || query.isNotBlank()
                        item {
                            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TriStateCheckbox(when (n) {
                                        0 -> ToggleableState.Off
                                        ids.size -> ToggleableState.On
                                        else -> ToggleableState.Indeterminate
                                    }, onClick = { toggle(ids) }, modifier = Modifier.semantics { contentDescription = "选择$name 分组中的可见题库" })
                                    Row(Modifier.weight(1f).heightIn(min = 48.dp).shirohaNoRippleClickable {
                                        if (query.isBlank()) collapsed = if (expanded) collapsed + name else collapsed - name
                                    }.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                        Text("$n/${ids.size}")
                                        if (query.isBlank()) Icon(if (expanded) Icons.Rounded.ExpandMore else Icons.Rounded.ChevronRight,
                                            if (expanded) "收起" else "展开")
                                    }
                                }
                            }
                        }
                        if (expanded) items(visible, key = { it.id }) { bank ->
                            val checked = bank.id in selected
                            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                .toggleable(checked, role = Role.Checkbox) { toggle(listOf(bank.id)) }
                                .padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked, onCheckedChange = null)
                                Text(bank.name, Modifier.weight(1f).padding(horizontal = 12.dp), maxLines = 3, overflow = TextOverflow.Ellipsis)
                                Text("${counts.getValue(bank.id)} 题", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    if (groups.isEmpty())
                        item { Text("没有匹配的题库", Modifier.padding(16.dp)) }
                }
                Button(onClick = {
                    if (selected != initial.toSet()) QuizRepository.selectBanks(selected)
                    onClose()
                }, enabled = selected.isNotEmpty(), modifier = Modifier.padding(vertical = 12.dp).fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("确认选择")
                }
            }
        }
    }
}
