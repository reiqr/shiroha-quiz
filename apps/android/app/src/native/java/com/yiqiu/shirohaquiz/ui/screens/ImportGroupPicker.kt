package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.state.DEFAULT_BANK_GROUP_NAME

@Composable
internal fun ImportGroupPicker(
    currentGroup: String,
    bankGroups: List<String>,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit
) {
    val groups = listOf(DEFAULT_BANK_GROUP_NAME) + bankGroups.map(String::trim)
        .filter { it.isNotEmpty() && it != DEFAULT_BANK_GROUP_NAME }
        .distinct()
        .sorted()
    val initialGroup = currentGroup.trim().ifBlank { DEFAULT_BANK_GROUP_NAME }
    var selectedGroup by rememberSaveable { mutableStateOf(initialGroup.takeIf { it in groups }) }
    var newGroupName by rememberSaveable { mutableStateOf(initialGroup.takeUnless { it in groups }.orEmpty()) }
    val resolvedGroup = selectedGroup ?: newGroupName.trim()
    SelectionSheet("选择一级分组", onDismiss) {
        LazyColumn(Modifier.weight(1f, fill = false).selectableGroup()) {
            items(groups) { group ->
                GroupOption(group, selectedGroup == group) { selectedGroup = group }
            }
            item { GroupOption("新建分组", selectedGroup == null) { selectedGroup = null } }
        }
        if (selectedGroup == null) {
            OutlinedTextField(
                value = newGroupName,
                onValueChange = { newGroupName = it },
                label = { Text("新分组名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("取消") }
            TextButton(enabled = resolvedGroup.isNotEmpty(), onClick = { onApply(resolvedGroup) }) {
                Text("使用此分组")
            }
        }
    }
}

@Composable
private fun GroupOption(title: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(title)
    }
}
