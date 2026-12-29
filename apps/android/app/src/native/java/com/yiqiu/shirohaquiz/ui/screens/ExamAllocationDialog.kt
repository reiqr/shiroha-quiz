package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.*
import com.yiqiu.shirohaquiz.ui.util.bankDisplayPath

// 保存分配方式和交替排列的题库 ID / 数值，旋转后也检查归属。
internal fun examBankCounts(plan: List<String>, ids: List<String>, total: Int): Map<String, Int>? {
    if (total <= 0 || plan.size != ids.size * 2 + 1) return null
    val values = ids.mapIndexed { index, id ->
        if (plan[1 + index * 2] != id) return null
        plan[2 + index * 2].toIntOrNull()?.takeIf { it >= 0 } ?: return null
    }
    val percent = plan.first() == "%"
    if (values.sum() != if (percent) 100 else total) return null
    return ids.zip(if (percent) distributeExamTotal(total, values) else values).toMap()
}

@Composable
internal fun ExamAllocationDialog(
    banks: List<QuizBank>, total: Int, types: Map<QuestionType, Int>?, plan: List<String>,
    conflict: Boolean, dismiss: () -> Unit, apply: (List<String>) -> Unit
) {
    val ids = banks.map { it.id }
    val pool = remember(banks, types, QuizRepository.slashedQuestions.toList()) {
        QuizRepository.activePracticePoolSources().filter { types == null || (types[it.question.type] ?: 0) > 0 }
    }
    val available = remember(pool) {
        val totals = pool.groupingBy { it.bankId }.eachCount()
        ids.map { totals[it] ?: 0 }
    }
    val initial = plan.drop(1).chunked(2).associate { it.first() to it.last() }
    var mode by rememberSaveable { mutableStateOf(plan.firstOrNull() ?: "") }
    var inputs by rememberSaveable { mutableStateOf(ids.map { initial[it].orEmpty() }) }
    var error by rememberSaveable { mutableStateOf(if (conflict) "题型或整组配伍题与分配冲突，请调整。" else "") }
    val percent = mode == "%"
    val draft = listOf(mode) + ids.flatMapIndexed { i, id -> listOf(id, inputs[i].ifEmpty { "0" }) }
    val counts = examBankCounts(draft, ids, total)
    val sum = inputs.sumOf { it.toIntOrNull() ?: 0 }
    val unit = if (percent) "%" else " 题"
    val invalid = when {
        mode.isEmpty() -> ""
        total == 0 -> "请先设置题型数量。"
        counts == null -> "合计 $sum$unit，需为 ${if (percent) 100 else total}$unit。"
        ids.indices.any { counts.getValue(ids[it]) > available[it] } -> "有题库题量不足，请调整或按可用题量分配。"
        else -> error
    }
    fun suggest(next: String) {
        mode = next
        val suggested = if (next == "#") suggestExamCounts(pool, ids, total, types) else distributeExamTotal(100, available)
        inputs = (suggested ?: distributeExamTotal(total, available)).map { it.toString() }
        error = if (suggested == null) "无法整组抽取指定数量，请调整考试题量。" else ""
    }
    AlertDialog(onDismissRequest = dismiss, title = { Text("题库分配 · $total 题") },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("" to "自动", "%" to "比例", "#" to "题数").forEach { (value, name) ->
                        FilterChip(mode == value, { if (value != mode) suggest(value) }, { Text(name) })
                    }
                }
                if (mode.isEmpty()) Text("在整个考试范围内抽题，不限定各题库数量。")
                else {
                    LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(banks, key = { _, b -> b.id }) { i, b ->
                            val target = counts?.get(b.id)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(bankDisplayPath(b))
                                    Text("可用 ${available[i]} 题" + (target?.let { " · 抽 $it 题" } ?: ""),
                                        style = MaterialTheme.typography.bodySmall)
                                }
                                OutlinedTextField(inputs[i], { raw ->
                                    if (raw.length <= 6 && raw.all { it in '0'..'9' }) {
                                        inputs = inputs.toMutableList().also { it[i] = raw }
                                        error = ""
                                    }
                                }, modifier = Modifier.width(94.dp), singleLine = true, label = { Text(unit) },
                                    isError = target != null && target > available[i],
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                            }
                        }
                        item { TextButton(onClick = { suggest("#") }) { Text("按可用题量分配") } }
                    }
                    Text(invalid.ifEmpty { "合计 $sum$unit · 配伍题整组抽取" },
                        color = if (invalid.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
                }
            }
        }, confirmButton = { TextButton(enabled = invalid.isEmpty(), onClick = {
            if (mode.isEmpty()) apply(emptyList())
            else if (counts != null && allocatedExamItems(pool, counts, types, false) != null) apply(draft)
            else error = "无法同时满足题型、整组配伍题和题库数量，请调整分配。"
        }) { Text("确定") } },
        dismissButton = { TextButton(onClick = dismiss) { Text("取消") } })
}
