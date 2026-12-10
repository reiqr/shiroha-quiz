package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.state.BankChapter
import com.yiqiu.shirohaquiz.state.QuizBank
import com.yiqiu.shirohaquiz.ui.theme.ShirohaSpacing

@Composable
internal fun SelectionField(label: String, value: String, detail: String? = null, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = ShirohaSpacing.Md),
            horizontalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(
                value,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
            Icon(Icons.Rounded.ExpandMore, contentDescription = null)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SelectionSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.82f).dp)
                .imePadding()
                .padding(start = ShirohaSpacing.Xl, end = ShirohaSpacing.Xl, bottom = ShirohaSpacing.Md),
            verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

@Composable
internal fun ChapterScopePicker(
    bank: QuizBank,
    selection: Set<String>?,
    counts: Map<String, Int>,
    onDismiss: () -> Unit,
    onApply: (Set<String>?) -> Unit
) {
    var draft by rememberSaveable(bank.id) { mutableStateOf(selection?.toCollection(ArrayList())) }
    val selected = draft?.toSet()
    val options = bank.chapters + listOfNotNull(
        BankChapter("", "未分章节").takeIf { "" in counts || "" in selected.orEmpty() }
    )
    val validSelected = options.filter { it.id in selected.orEmpty() }.map { it.id }.toSet()
    val total = if (selected == null) counts.values.sum() else validSelected.sumOf { counts[it] ?: 0 }
    SelectionSheet("选择章节", onDismiss) {
        Text(bank.name, style = MaterialTheme.typography.bodyMedium)
        ChapterOption("全部章节", counts.values.sum(), selected == null) { checked ->
            draft = if (checked) null else arrayListOf()
        }
        LazyColumn(Modifier.weight(1f, fill = false)) {
            items(options, key = BankChapter::id) { chapter ->
                ChapterOption(chapter.title, counts[chapter.id] ?: 0, chapter.id in validSelected) { checked ->
                    draft = (if (checked) validSelected + chapter.id else validSelected - chapter.id)
                        .toCollection(ArrayList())
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (selected != null && validSelected.isEmpty()) "请选择章节" else "$total 题",
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onDismiss) { Text("取消") }
            TextButton(
                onClick = { onApply(if (selected == null) null else validSelected) },
                enabled = selected == null || validSelected.isNotEmpty()
            ) { Text("应用") }
        }
    }
}

@Composable
private fun ChapterOption(title: String, count: Int, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(title, modifier = Modifier.weight(1f))
        Text("$count 题", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
