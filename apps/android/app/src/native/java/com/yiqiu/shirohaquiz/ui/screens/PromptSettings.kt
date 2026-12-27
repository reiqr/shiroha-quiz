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
import com.yiqiu.shirohaquiz.ai.PromptTemplates
import com.yiqiu.shirohaquiz.state.QuizRepository as Quiz
import com.yiqiu.shirohaquiz.ui.components.ActionPillButton
import com.yiqiu.shirohaquiz.ui.components.GlassCard

@Composable
internal fun PromptSettings() {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<PromptTask?>(null) }
    var reset by rememberSaveable { mutableStateOf(false) }
    val custom = Quiz.aiInstructions.keys + if (Quiz.askStyle != "默认" || Quiz.askInstruction.isNotBlank())
        setOf(PromptTask.ASK) else emptySet()
    GlassCard {
        ActionPillButton(Icons.Rounded.Edit, if (expanded) "收起提示词管理" else "提示词管理",
            primary = false, modifier = Modifier.fillMaxWidth()) { expanded = !expanded }
        Spacer(Modifier.height(8.dp))
        Text("已自定义 ${custom.size} 项 · 下次任务生效。提示词会发送给所选服务，请勿填写密钥或个人隐私。", style = MaterialTheme.typography.bodySmall)
        if (expanded) {
            PromptTask.entries.groupBy { it.group }.forEach { (group, tasks) ->
                Spacer(Modifier.height(14.dp))
                Text(group, style = MaterialTheme.typography.titleMedium)
                tasks.forEach { task ->
                    TextButton(onClick = { selected = task }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(task.title)
                            Text(PromptTemplates.text(task), maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(if (task in custom) "已自定义" else "默认", Modifier.padding(start = 8.dp))
                    }
                }
            }
            TextButton({ reset = true }, enabled = custom.isNotEmpty()) { Text("全部恢复默认") }
        }
    }
    selected?.let { task -> PromptEditor(task) { selected = null } }
    if (reset) AlertDialog(onDismissRequest = { reset = false }, title = { Text("恢复全部提示词和问答偏好？") },
        text = { Text("自定义提示词、问答风格和补充要求都会重置，接口配置保持不变。") },
        confirmButton = { TextButton({ Quiz.resetPrompts(); reset = false }) { Text("恢复默认") } },
        dismissButton = { TextButton({ reset = false }) { Text("取消") } })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PromptEditor(task: PromptTask, close: () -> Unit) {
    val original = PromptTemplates.text(task)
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
            Text(task.template)
            FlowRow {
                TextButton({ clipboard.setText(AnnotatedString(task.template)) }) { Text("复制默认") }
                TextButton({
                    text = task.template
                    if (ask) { style = "默认"; extra = "" }
                }) { Text("恢复默认") }
            }
            if (ask || task == PromptTask.SINGLE || task == PromptTask.BATCH) FlowRow {
                TextButton({ text = "找出题干中决定解法的条件，说明适用的概念或公式，再用一个反例解释常见误区。" }) { Text("考点分析") }
                TextButton({ text = "按原顺序逐项说明判断依据，指出容易混淆的条件。没有选项时按解题步骤或得分点说明。信息不足时列出缺少的条件。" }) { Text("逐项解析") }
            }
            OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), minLines = 4, maxLines = 9,
                label = { Text("任务说明") }, isError = text.length > PromptTemplates.LIMIT || text.isBlank(),
                supportingText = {
                    Text(when {
                        text.isBlank() -> "请填写要求或恢复默认"
                        text.length > PromptTemplates.LIMIT -> "已超出 ${text.length - PromptTemplates.LIMIT} 字，请缩短后保存"
                        else -> "${text.length} / ${PromptTemplates.LIMIT} · 题目与输出格式由程序提供"
                    })
                })
            if (ask) {
                Text("回答风格")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Quiz.askStyles.forEach { item -> StudyChoice(style == item, { style = item }) { Text(item) } }
                }
                OutlinedTextField(extra, { extra = it }, Modifier.fillMaxWidth(), minLines = 2, maxLines = 5,
                    label = { Text("补充要求（可选）") }, isError = extra.length > 500,
                    supportingText = { Text(if (extra.length > 500) "已超出 ${extra.length - 500} 字，请缩短后保存" else "${extra.length} / 500") })
            }
        }
    }, confirmButton = {
        Button({
            Quiz.savePrompt(task, text)
            if (ask) Quiz.saveAskPreferences(style, extra)
            close()
        }, enabled = changed && text.isNotBlank() && text.length <= PromptTemplates.LIMIT && (!ask || extra.length <= 500)) { Text("保存修改") }
    }, dismissButton = { TextButton(leave) { Text("取消") } })
    if (discard) AlertDialog(onDismissRequest = { discard = false }, title = { Text("放弃未保存的修改？") },
        confirmButton = { TextButton(close) { Text("放弃修改") } },
        dismissButton = { TextButton({ discard = false }) { Text("继续编辑") } })
}
