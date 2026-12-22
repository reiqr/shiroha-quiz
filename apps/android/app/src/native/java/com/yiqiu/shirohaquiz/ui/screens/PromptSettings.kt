package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.ai.PromptTask
import com.yiqiu.shirohaquiz.state.QuizRepository as Quiz
import com.yiqiu.shirohaquiz.ui.components.ActionPillButton
import com.yiqiu.shirohaquiz.ui.components.GlassCard

@Composable
internal fun PromptSettings() {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<PromptTask?>(null) }
    var reset by rememberSaveable { mutableStateOf(false) }
    val custom = Quiz.aiInstructions.keys + if (Quiz.askStyle != "默认" || Quiz.askInstruction.isNotBlank())
        setOf(PromptTask.ASK.name) else emptySet()
    GlassCard {
        ActionPillButton(Icons.Rounded.Edit, if (expanded) "收起提示词管理" else "提示词管理",
            primary = false, modifier = Modifier.fillMaxWidth()) { expanded = !expanded }
        Spacer(Modifier.height(8.dp))
        Text("已自定义 ${custom.size} 项 · 提示词会随任务发送给所选服务。", style = MaterialTheme.typography.bodySmall)
        if (expanded) {
            PromptTask.entries.groupBy { it.group }.forEach { (group, tasks) ->
                Spacer(Modifier.height(14.dp))
                Text(group, style = MaterialTheme.typography.titleMedium)
                tasks.forEach { task ->
                    TextButton(onClick = { selected = task }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(task.title)
                            Text(task.defaultText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(if (task.name in custom) "已自定义" else "默认", Modifier.padding(start = 8.dp))
                    }
                }
            }
            TextButton({ reset = true }, enabled = custom.isNotEmpty()) { Text("全部恢复默认") }
        }
    }
    selected?.let { task -> PromptEditor(task) { selected = null } }
    if (reset) AlertDialog(onDismissRequest = { reset = false }, title = { Text("恢复全部提示词和问答偏好？") },
        confirmButton = { TextButton({ Quiz.savePrompts(emptyMap(), "默认", ""); reset = false }) { Text("恢复默认") } },
        dismissButton = { TextButton({ reset = false }) { Text("取消") } })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PromptEditor(task: PromptTask, close: () -> Unit) {
    val original = Quiz.aiInstructions[task.name] ?: task.defaultText
    var text by rememberSaveable { mutableStateOf(original) }
    var style by rememberSaveable { mutableStateOf(Quiz.askStyle) }
    var extra by rememberSaveable { mutableStateOf(Quiz.askInstruction) }
    var discard by rememberSaveable { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val ask = task == PromptTask.ASK
    val changed = text != original || style != Quiz.askStyle || extra != Quiz.askInstruction
    val leave = { if (changed) discard = true else close() }
    AlertDialog(onDismissRequest = leave, title = { Text(task.title) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("默认提示词", style = MaterialTheme.typography.labelLarge)
            Text(task.defaultText)
            FlowRow {
                TextButton({ clipboard.setText(AnnotatedString(task.defaultText)) }) { Text("复制默认") }
                TextButton({
                    text = task.defaultText
                    if (ask) { style = "默认"; extra = "" }
                }) { Text("恢复默认") }
            }
            if (ask || task == PromptTask.SINGLE || task == PromptTask.BATCH) FlowRow {
                TextButton({ text = "先点明考点，再解释关键依据，最后总结易错点。" }) { Text("考点分析") }
                TextButton({ text = "逐项分析判断依据，信息不足时说明缺失条件。" }) { Text("逐项解析") }
            }
            OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), minLines = 4, maxLines = 9,
                label = { Text("任务说明") }, isError = text.length > 4000 || text.isBlank(),
                supportingText = { Text("${text.length} / 4000 · 题目与输出格式由程序提供") })
            if (ask) {
                Text("回答风格")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Quiz.askStyles.forEach { item -> StudyChoice(style == item, { style = item }) { Text(item) } }
                }
                OutlinedTextField(extra, { extra = it }, Modifier.fillMaxWidth(), minLines = 2, maxLines = 5,
                    label = { Text("补充要求（可选）") }, isError = extra.length > 500,
                    supportingText = { Text("${extra.length} / 500") })
            }
        }
    }, confirmButton = {
        Button({
            val values = Quiz.aiInstructions - task.name
            Quiz.savePrompts(if (text.trim() == task.defaultText) values else values + (task.name to text.trim()), style, extra)
            close()
        }, enabled = changed && text.isNotBlank() && text.length <= 4000 && (!ask || extra.length <= 500)) { Text("保存修改") }
    }, dismissButton = { TextButton(leave) { Text("取消") } })
    if (discard) AlertDialog(onDismissRequest = { discard = false }, title = { Text("放弃未保存的修改？") },
        confirmButton = { TextButton(close) { Text("放弃修改") } },
        dismissButton = { TextButton({ discard = false }) { Text("继续编辑") } })
}
