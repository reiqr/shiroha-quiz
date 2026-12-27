package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.BankImportSelection
import java.util.UUID

// Repeated options alone cannot establish that questions share a group.
internal fun matchingCandidates(rows: List<Question>, owners: Map<String, Int>): List<IntRange> = buildList {
    var i = 0
    while (i < rows.size) {
        val start = i++
        val first = rows[start]
        if (first.isMatching || first.type != QuestionType.SINGLE || first.options.size !in 2..8 ||
            first.options.withIndex().any { (n, o) -> o.key != ('A' + n).toString() || o.text.isBlank() }) continue
        while (i < rows.size) {
            val q = rows[i]
            if (q.isMatching || q.type != QuestionType.SINGLE || q.options != first.options ||
                owners[q.id] != owners[first.id] || q.chapterId != first.chapterId ||
                q.importChapterTitle != first.importChapterTitle || q.commonAnalysis != first.commonAnalysis) break
            val previous = rows[i - 1].number.toIntOrNull()
            if (previous != null && q.number.toIntOrNull()?.let { it <= previous } == true) break
            i++
        }
        if (i - start >= 2) add(start until i)
    }
}

@Composable
internal fun MatchingImportReview(
    rows: List<Question>, selection: BankImportSelection?, enabled: Boolean, apply: (List<Question>) -> Unit
) {
    val owners = selection?.owners.orEmpty()
    val groups = remember(rows, owners) { matchingCandidates(rows, owners) }
    if (groups.isEmpty()) return
    var open by remember(rows) { mutableStateOf(false) }
    TextButton(enabled = enabled, onClick = { open = true }) {
        Text("核对配伍题（${groups.size} 组）")
    }
    if (!open) return
    var chosen by remember { mutableStateOf(emptySet<IntRange>()) }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("核对配伍题") },
        text = {
            Column {
                Text("这些单选题的选项相同。只勾选原卷中确实共用选项的组，其余保留为独立单选题。")
                LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                    items(groups) { range ->
                        val checked = range in chosen
                        val first = rows[range.first]
                        val bank = owners[first.id]?.let { selection?.sources?.get(it)?.name }
                        Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox) {
                            chosen = if (it) chosen + setOf(range) else chosen - setOf(range)
                        }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked, onCheckedChange = null)
                            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                Text(listOfNotNull(bank, "第 ${range.first + 1}–${range.last + 1} 项").joinToString(" · "),
                                    style = MaterialTheme.typography.titleSmall)
                                Text(first.options.joinToString("  ") { "${it.key}. ${it.text.take(28)}" })
                                Text("${first.question.take(38)} … ${rows[range.last].question.take(38)}",
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = { open = false }) { Text("取消") } },
        confirmButton = {
            TextButton(enabled = enabled && chosen.isNotEmpty(), onClick = {
                val next = rows.toMutableList()
                for (range in chosen) {
                    val groupId = UUID.randomUUID().toString()
                    for (index in range) next[index] = rows[index].copy(matchingGroupId = groupId)
                }
                open = false
                apply(next)
            }) { Text("确认为配伍题") }
        }
    )
}
