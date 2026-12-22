package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.yiqiu.shirohaquiz.ai.PromptTask
import com.yiqiu.shirohaquiz.ai.PromptTemplates
import com.yiqiu.shirohaquiz.state.QuizRepository as Quiz
import com.yiqiu.shirohaquiz.ui.components.GlassCard
import com.yiqiu.shirohaquiz.ui.theme.ShirohaSpacing

@Composable
internal fun PromptSettings() {
    var editing by rememberSaveable { mutableStateOf<PromptTask?>(null) }
    var reset by rememberSaveable { mutableStateOf(false) }
    GlassCard {
        Text("提示词管理", style = MaterialTheme.typography.titleLarge)
        Text("保存后从下次任务生效。提示词会发送给所选 AI 服务，请勿填写密钥或个人隐私。",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PromptTask.values().forEach { task ->
            if (task == PromptTask.ASK || task == PromptTask.REVIEW) {
                Text(if (task == PromptTask.ASK) "学习辅助" else "题库导入",
                    modifier = Modifier.padding(top = ShirohaSpacing.Md),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            val custom = PromptTemplates.text(task) != task.template ||
                (task == PromptTask.ASK && (Quiz.askStyle != "默认" || Quiz.askInstruction.isNotEmpty()))
            Row(Modifier.fillMaxWidth().clickable { editing = task }.padding(vertical = ShirohaSpacing.Sm),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = ShirohaSpacing.Sm)) {
                    Text(task.title, style = MaterialTheme.typography.titleMedium)
                    Text(task.template, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(if (custom) "已自定义 ›" else "默认 ›", style = MaterialTheme.typography.labelLarge,
                    color = if (custom) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        TextButton(onClick = { reset = true }) { Text("恢复全部默认") }
    }
    editing?.let { task -> key(task) { PromptEditor(task) { editing = null } } }
    if (reset) AlertDialog(
        onDismissRequest = { reset = false }, title = { Text("恢复全部默认？") },
        text = { Text("所有自定义提示词、问答风格和补充要求都会重置。接口配置保持不变。") },
        confirmButton = { TextButton(onClick = { Quiz.resetPrompts(); reset = false }) { Text("确认恢复") } },
        dismissButton = { TextButton(onClick = { reset = false }) { Text("取消") } })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PromptEditor(task: PromptTask, close: () -> Unit) {
    val ask = task == PromptTask.ASK
    val clipboard = LocalClipboardManager.current
    var text by rememberSaveable { mutableStateOf(PromptTemplates.text(task)) }
    var style by rememberSaveable { mutableStateOf(Quiz.askStyle) }
    var extra by rememberSaveable { mutableStateOf(Quiz.askInstruction) }
    var discard by rememberSaveable { mutableStateOf(false) }
    val dirty = text != PromptTemplates.text(task) || (ask && (style != Quiz.askStyle || extra != Quiz.askInstruction))
    val dismiss = { if (dirty) discard = true else close() }
    val invalid = text.isBlank() || text.length > PromptTemplates.LIMIT
    AlertDialog(
        onDismissRequest = dismiss, title = { Text(task.title + "提示词") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)) {
                Text("默认提示词", style = MaterialTheme.typography.labelLarge)
                Text(task.template, style = MaterialTheme.typography.bodyMedium)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { clipboard.setText(AnnotatedString(task.template)) }) { Text("复制默认") }
                    TextButton(onClick = { text = task.template; style = "默认"; extra = "" }) { Text("恢复默认") }
                }
                OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text("任务要求") },
                    minLines = 4, maxLines = 8, isError = invalid,
                    supportingText = { Text(if (text.isBlank()) "请填写要求或恢复默认" else "${text.length} / ${PromptTemplates.LIMIT}") })
                Text("题目数据和输出格式由系统附加。", style = MaterialTheme.typography.bodySmall)
                if (ask) {
                    Text("回答风格", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)) {
                        Quiz.askStyles.forEach { item -> StudyChoice(style == item, { style = item }) { Text(item) } }
                    }
                    OutlinedTextField(extra, { extra = it }, Modifier.fillMaxWidth(),
                        label = { Text("补充要求（可选）") }, minLines = 2, maxLines = 5,
                        isError = extra.length > 500, supportingText = { Text("${extra.length} / 500") })
                }
            }
        },
        confirmButton = {
            TextButton(enabled = dirty && !invalid && (!ask || extra.length <= 500), onClick = {
                Quiz.savePrompt(task, text)
                if (ask) Quiz.saveAskPreferences(style, extra)
                close()
            }) { Text("保存修改") }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("取消") } })
    if (discard) AlertDialog(
        onDismissRequest = { discard = false }, title = { Text("放弃未保存的修改？") },
        confirmButton = { TextButton(onClick = close) { Text("放弃修改") } },
        dismissButton = { TextButton(onClick = { discard = false }) { Text("继续编辑") } })
}
