package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.yiqiu.shirohaquiz.sync.webdav.*
import com.yiqiu.shirohaquiz.ui.components.GlassCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun WebDavSyncCard(
    manager: WebDavBackupManager,
    busy: Boolean,
    saved: Boolean,
    runAction: (() -> Boolean) -> Unit
) {
    val enabled by manager.syncEnabled.collectAsState()
    val rows by manager.syncRows.collectAsState()
    val results by manager.syncResults.collectAsState()
    val last by manager.syncLastSuccess.collectAsState()
    val task by manager.task.collectAsState()
    var show by rememberSaveable { mutableStateOf(false) }
    var request by rememberSaveable { mutableStateOf<String?>(null) }
    val job = task
    LaunchedEffect(request, job?.stage, rows) {
        if (request != null && job?.id == request && !busy) {
            show = job?.stage == WebDavTaskStage.SUCCEEDED && manager.syncRows.value.isNotEmpty()
            request = null
        }
    }
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()
            .toggleable(enabled, enabled = !busy, role = Role.Switch) { value ->
                show = false
                runAction { manager.setSyncEnabled(value) }
            }) {
            Text("题库同步", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            Switch(checked = enabled, onCheckedChange = null, enabled = !busy)
        }
        Text("手动同步选中的题库和图片，错题、收藏、笔记和学习记录留在本机。",
            style = MaterialTheme.typography.bodyMedium)
        if (enabled) {
            Spacer(Modifier.height(8.dp))
            Text("两端使用同一服务地址和账号。同步目录固定为 ShirohaQuiz/Sync/v1/，与备份目录分开。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!saved) Text("请先填写并保存上方的连接配置。", color = MaterialTheme.colorScheme.primary)
            if (last > 0L) Text("上次成功 · " + SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date(last)),
                style = MaterialTheme.typography.bodySmall)
            if (results.isNotEmpty() && !busy) {
                val failed = results.filterNot { it.success }
                Text("已完成 ${results.size - failed.size} 个，未完成 ${failed.size} 个")
                results.forEach { result ->
                    Text("${result.name} · ${result.message}", style = MaterialTheme.typography.bodySmall,
                        color = if (result.success) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
                }
                if (failed.isNotEmpty()) {
                    TextButton(enabled = saved, onClick = {
                        runAction {
                            manager.retrySync().also { started -> if (started) request = manager.task.value?.id }
                        }
                    }) { Text("只重试未完成的题库（${failed.size}）") }
                }
            }
            TextButton(enabled = saved && !busy, onClick = {
                runAction {
                    manager.previewSync().also { started -> if (started) request = manager.task.value?.id }
                }
            }) { Text("立即同步 · 先预览") }
        }
    }
    if (show && enabled && saved && !busy && rows.isNotEmpty()) {
        SyncBankPicker(rows, onDismiss = { show = false }, onUnlink = { id ->
            runAction { manager.unlinkSync(id).also { if (it) show = false } }
        }, onApply = { actions ->
            runAction { manager.applySync(actions).also { if (it) show = false } }
        })
    }
}

private fun SyncRow.initialAction() = when (direction) {
    SyncDirection.UPLOAD -> SyncAction.UPLOAD
    SyncDirection.DOWNLOAD -> SyncAction.DOWNLOAD
    SyncDirection.CONFLICT -> SyncAction.KEEP_BOTH
    SyncDirection.SAME -> SyncAction.ALIGN
    SyncDirection.MISSING, SyncDirection.BLOCKED -> null
}

private fun SyncAction.label() = when (this) {
    SyncAction.UPLOAD -> "用本机更新云端"
    SyncAction.DOWNLOAD -> "用云端更新本机"
    SyncAction.KEEP_BOTH -> "保留两份，云端另存为新库"
    SyncAction.ALIGN -> "内容一致，确认关联"
}

@Composable
internal fun SyncBankPicker(
    rows: List<SyncRow>,
    onDismiss: () -> Unit,
    onUnlink: (String) -> Unit,
    onApply: (Map<String, SyncAction>) -> Unit
) {
    val choices = remember(rows) {
        mutableStateMapOf<String, SyncAction>().apply {
            for (row in rows) if (row.selected) row.initialAction()?.let { put(row.id, it) }
        }
    }
    var unlink by remember(rows) { mutableStateOf<SyncRow?>(null) }
    var confirming by remember(rows) { mutableStateOf(false) }
    val summary = remember(rows) {
        val counts = rows.groupingBy { it.direction }.eachCount()
        "待上传 ${counts[SyncDirection.UPLOAD] ?: 0} · 待下载 ${counts[SyncDirection.DOWNLOAD] ?: 0} · 冲突 ${counts[SyncDirection.CONFLICT] ?: 0}"
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.heightIn(max = 620.dp).padding(16.dp)) {
                Text("选择同步题库", style = MaterialTheme.typography.titleLarge)
                Text(summary, style = MaterialTheme.typography.bodyMedium)
                LazyColumn(Modifier.weight(1f, fill = false)) {
                    item {
                        Text("未勾选的题库会跳过。首次上传会创建目录并测试服务是否能防止覆盖。",
                            Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.bodySmall)
                    }
                    items(rows, key = { it.id }) { row ->
                        HorizontalDivider()
                        SyncBankRow(row, choices[row.id], onChoose = {
                            if (it == null) choices.remove(row.id) else choices[row.id] = it
                        }, onUnlink = { unlink = row })
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                    Button(enabled = choices.isNotEmpty(), onClick = {
                        val replacing = rows.any { row -> row.linked && choices[row.id] in
                            setOf(SyncAction.UPLOAD, SyncAction.DOWNLOAD) }
                        if (replacing) confirming = true else onApply(choices.toMap())
                    }) { Text("确认同步（${choices.size}）") }
                }
            }
        }
    }
    unlink?.let { row ->
        AlertDialog(onDismissRequest = { unlink = null }, title = { Text("解除同步关联？") },
            text = { Text("「${row.name}」的本机和云端内容均保留。以后上传或下载将作为独立题库处理。") },
            confirmButton = { TextButton(onClick = { unlink = null; onUnlink(row.id) }) { Text("解除关联") } },
            dismissButton = { TextButton(onClick = { unlink = null }) { Text("取消") } })
    }
    if (confirming) {
        AlertDialog(onDismissRequest = { confirming = false }, title = { Text("确认更新已有题库？") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                for (row in rows) {
                    val action = choices[row.id] ?: continue
                    if (row.linked && (action == SyncAction.UPLOAD || action == SyncAction.DOWNLOAD)) {
                        Text("${row.groupName} / ${row.name} · ${action.label()}", Modifier.padding(bottom = 8.dp))
                    }
                }
                Text("所列目标的题目将被替换。其余勾选项按预览执行。")
            } },
            confirmButton = { TextButton(onClick = { confirming = false; onApply(choices.toMap()) }) { Text("确认更新") } },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text("返回选择") } })
    }
}

@Composable
private fun SyncBankRow(row: SyncRow, choice: SyncAction?, onChoose: (SyncAction?) -> Unit, onUnlink: () -> Unit) {
    val action = row.initialAction()
    val direction = when (row.direction) {
        SyncDirection.UPLOAD -> "上传到云端"
        SyncDirection.DOWNLOAD -> "下载到本机"
        SyncDirection.CONFLICT -> "两端都有修改"
        SyncDirection.SAME -> "内容一致"
        SyncDirection.MISSING -> "一端缺少题库"
        SyncDirection.BLOCKED -> "暂不可同步"
    }
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(choice != null, enabled = action != null, role = Role.Checkbox) {
                onChoose(if (it) action else null)
            }, verticalAlignment = Alignment.CenterVertically) {
            Checkbox(choice != null, onCheckedChange = null, enabled = action != null)
            Column(Modifier.padding(start = 10.dp)) {
                Text("${row.groupName} / ${row.name}", style = MaterialTheme.typography.titleSmall)
                Text(direction, color = if (row.direction == SyncDirection.CONFLICT) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary)
            }
        }
        if (row.remoteName != null && (row.remoteName != row.name || row.remoteGroupName != row.groupName)) {
            Text("云端 · ${row.remoteGroupName.orEmpty()} / ${row.remoteName}", style = MaterialTheme.typography.bodySmall)
        }
        Text(listOfNotNull(row.localCount?.let { "本机 $it 题" }, row.remoteCount?.let { "云端 $it 题" })
            .joinToString(" · "), color = secondary, style = MaterialTheme.typography.bodySmall)
        if (row.detail.isNotBlank()) Text(row.detail, style = MaterialTheme.typography.bodySmall, color = secondary)
        if (choice != null && (row.direction == SyncDirection.CONFLICT ||
                row.direction == SyncDirection.DOWNLOAD && row.linked)) {
            Column(Modifier.selectableGroup()) {
                val actions = if (row.direction == SyncDirection.CONFLICT)
                    listOf(SyncAction.KEEP_BOTH, SyncAction.UPLOAD, SyncAction.DOWNLOAD)
                else listOf(SyncAction.DOWNLOAD, SyncAction.KEEP_BOTH)
                for (option in actions) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .selectable(choice == option, role = Role.RadioButton) { onChoose(option) },
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(choice == option, onClick = null)
                        Text(option.label(), Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        if (row.linked) TextButton(onClick = onUnlink) { Text("解除关联") }
    }
}
