package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.ai.PromptTask
import com.yiqiu.shirohaquiz.ai.PromptTemplates
import com.yiqiu.shirohaquiz.ai.ShirohaAiClient
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.state.BankAnalysisDraft
import com.yiqiu.shirohaquiz.state.BankAnalysisDrafts
import com.yiqiu.shirohaquiz.state.MAX_BANK_ANALYSIS_LENGTH
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.state.bankAnalysisFingerprint
import com.yiqiu.shirohaquiz.state.bankAnalysisSkipReason
import com.yiqiu.shirohaquiz.ui.components.ActionPillButton
import com.yiqiu.shirohaquiz.ui.components.GlassCard
import com.yiqiu.shirohaquiz.ui.components.MathText
import com.yiqiu.shirohaquiz.ui.components.NoticeCard
import com.yiqiu.shirohaquiz.ui.components.ShirohaHeader
import com.yiqiu.shirohaquiz.ui.theme.ShirohaDimens
import com.yiqiu.shirohaquiz.ui.theme.ShirohaSpacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible

private const val MAX_LOCAL_BANK_DRAFTS = 100

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BankBatchAnalysisScreen(bankId: String?, onBack: () -> Unit, onOpenAiSettings: () -> Unit) {
    val context = LocalContext.current
    val bank = if (bankId == null) QuizRepository.activeBank() else QuizRepository.banks.find { it.id == bankId }
    if (bank == null) {
        Column {
            NoticeCard("找不到需要处理的题库。")
            TextButton(onClick = onBack) { Text("返回") }
        }
        return
    }

    val coroutineScope = rememberCoroutineScope()
    var job by remember(bank.id) { mutableStateOf<Job?>(null) }
    var drafts by remember(bank.id) { mutableStateOf(BankAnalysisDrafts.load(context, bank.id)) }
    var failedIds by remember(bank.id) { mutableStateOf(emptySet<String>()) }
    var selectedIds by remember(bank.id) { mutableStateOf(emptySet<String>()) }
    var status by remember(bank.id) { mutableStateOf("") }
    var running by remember(bank.id) { mutableStateOf(false) }
    var total by remember(bank.id) { mutableStateOf(0) }
    var processed by remember(bank.id) { mutableStateOf(0) }
    var pendingGeneration by remember(bank.id) { mutableStateOf(emptyList<Question>()) }
    var editing by remember(bank.id) { mutableStateOf<String?>(null) }
    var showApply by remember(bank.id) { mutableStateOf(false) }
    var showUndo by remember(bank.id) { mutableStateOf(false) }
    var hasUndo by remember(bank.id) { mutableStateOf(QuizRepository.hasBankAnalysisUndo(context, bank.id)) }
    var showSkipped by remember(bank.id) { mutableStateOf(false) }
    var showPicker by remember(bank.id) { mutableStateOf(false) }
    var pickedIds by remember(bank.id) { mutableStateOf(emptySet<String>()) }
    var showClearDrafts by remember(bank.id) { mutableStateOf(false) }
    val byId = remember(bank.questions) { bank.questions.associateBy { it.id } }
    val skipReasons = remember(bank.questions) {
        bank.questions.mapNotNull(::bankAnalysisSkipReason).groupingBy { it }.eachCount()
    }
    val eligible = remember(bank.questions) { bank.questions.filter { bankAnalysisSkipReason(it) == null } }
    val reviewIds = remember(drafts, byId) {
        drafts.keys.filterTo(linkedSetOf()) { id ->
            val question = byId[id] ?: return@filterTo false
            bankAnalysisSkipReason(question) == null && bankAnalysisFingerprint(question) == drafts.getValue(id).fingerprint
        }
    }
    val generationLimit = minOf(QuizRepository.aiMaxQuestions, (MAX_LOCAL_BANK_DRAFTS - drafts.size).coerceAtLeast(0))
    val pending = eligible.filter { it.id !in reviewIds && it.id !in failedIds }
    val nextBatch = pending.take(generationLimit)
    val retry = eligible.filter { it.id in failedIds && it.id !in reviewIds }.take(generationLimit)
    val selected = selectedIds intersect reviewIds

    fun generate(questions: List<Question>) {
        if (running || questions.isEmpty()) return
        val instruction = PromptTemplates.text(PromptTask.BATCH)
        val endpoint = QuizRepository.aiApiBaseUrl
        val key = QuizRepository.aiApiKey
        val model = QuizRepository.aiModelName
        val timeout = QuizRepository.aiTimeoutSeconds
        total = questions.size
        processed = 0
        status = ""
        running = true
        job = coroutineScope.launch {
            try {
                for (batch in questions.chunked(8)) {
                    val sanitized = batch.map { question ->
                        question.copy(
                            category = "", subject = "", grade = "", difficulty = "", score = null,
                            knowledgePoints = emptyList(), tags = emptyList(), source = ""
                        )
                    }
                    val suggestions = try {
                        runInterruptible(Dispatchers.IO) {
                            ShirohaAiClient.generateAnalysis(endpoint, key, model, sanitized, timeout, strictQuestionIds = true, instruction = instruction)
                        }.associateBy { it.questionId }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        failedIds = failedIds + batch.map { it.id }
                        processed += batch.size
                        status = "本批请求未完成。请检查 AI 设置、网络或返回格式，再重试失败题。"
                        return@launch
                    }
                    val additions = buildMap {
                        batch.forEach { question ->
                            val suggestion = suggestions[question.id] ?: return@forEach
                            val analysis = suggestion.analysis.trim()
                            if (analysis.isNotEmpty() && analysis.length <= MAX_BANK_ANALYSIS_LENGTH) {
                                put(question.id, BankAnalysisDraft(
                                    bankAnalysisFingerprint(question), analysis, suggestion.needHumanReview
                                ))
                            }
                        }
                    }
                    val updated = drafts + additions
                    if (additions.isNotEmpty() && !BankAnalysisDrafts.save(context, bank.id, updated)) {
                        drafts = updated
                        status = "草稿暂存于当前页面。设备保存失败，离开后本批新增草稿可能丢失。"
                        return@launch
                    }
                    drafts = updated
                    failedIds = (failedIds - additions.keys) + batch.map { it.id }.filterNot { it in additions }
                    processed += batch.size
                }
                status = "处理完成，已生成的建议可逐题核对。"
            } finally {
                running = false
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(ShirohaDimens.PageHorizontalPadding),
        verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Md)
    ) {
        TextButton(onClick = onBack) { Text("返回题库") }
        ShirohaHeader(kicker = "", title = "批量补解析", subtitle = bank.name)
        GlassCard {
            Text(
                "可处理 ${eligible.size} 题 · 待核对 ${reviewIds.size} 题 · 跳过 ${skipReasons.values.sum()} 题",
                style = MaterialTheme.typography.bodyMedium
            )
            if (skipReasons.isNotEmpty()) TextButton(onClick = { showSkipped = true }) { Text("查看跳过原因") }
            if (running) {
                LinearProgressIndicator(
                    progress = { processed.toFloat() / total.coerceAtLeast(1) },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("已处理 $processed / $total")
                TextButton(onClick = {
                    job?.cancel()
                    status = "已停止。已保存的建议可继续核对。"
                }) { Text("停止后续处理") }
            } else if (!QuizRepository.isAiConfigured()) {
                NoticeCard("请先配置 AI 服务。已保存的建议仍可核对。")
                TextButton(onClick = onOpenAiSettings) { Text("去配置") }
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)) {
                    if (nextBatch.isNotEmpty()) {
                        ActionPillButton(
                            icon = Icons.Rounded.PlayArrow,
                            text = "生成 ${nextBatch.size} 题建议",
                            onClick = { pendingGeneration = nextBatch }
                        )
                        TextButton(onClick = {
                            pickedIds = emptySet()
                            showPicker = true
                        }) { Text("选择题目") }
                    }
                    if (retry.isNotEmpty()) {
                        TextButton(onClick = { pendingGeneration = retry }) { Text("重试失败 ${retry.size} 题") }
                    }
                }
                if (generationLimit == 0) {
                    Text("本机草稿已达上限。请先处理或清除草稿。", style = MaterialTheme.typography.bodySmall)
                } else if (pending.size > nextBatch.size) {
                    Text("默认处理前 ${nextBatch.size} 道待生成题。", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodyMedium)
        if (failedIds.isNotEmpty()) Text("${failedIds.size} 题未取得有效建议", style = MaterialTheme.typography.bodySmall)
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Xs)
        ) {
            if (drafts.isEmpty()) item { NoticeCard("生成后可在这里核对解析，确认应用才会写入题库。", warning = false) }
            items(drafts.keys.toList(), key = { it }) { id ->
                val draft = drafts.getValue(id)
                val question = byId[id]
                val ready = id in reviewIds
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = id in selected,
                        enabled = ready && !running,
                        onCheckedChange = { checked -> selectedIds = if (checked) selectedIds + id else selectedIds - id }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            question?.let { "${it.number} ${it.question}".trim() } ?: "题目已删除",
                            maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            when {
                                !ready -> "原题已变化或已有解析"
                                draft.needsReview -> "AI 提示需要复核"
                                else -> "解析草稿"
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    TextButton(onClick = { editing = id }, enabled = ready && !running) { Text("核对") }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (reviewIds.isNotEmpty()) TextButton(enabled = !running, onClick = {
                selectedIds = if (selected.isEmpty()) reviewIds.filterNot { drafts.getValue(it).needsReview }.toSet() else emptySet()
            }) { Text(if (selected.isEmpty()) "选中合格建议" else "取消全选") }
            ActionPillButton(
                icon = Icons.Rounded.Done,
                text = "应用 ${selected.size} 项",
                enabled = selected.isNotEmpty() && !running,
                onClick = { showApply = true }
            )
        }
        if (hasUndo || drafts.isNotEmpty()) {
            Row {
                if (hasUndo) TextButton(enabled = !running, onClick = { showUndo = true }) { Text("撤销上次应用") }
                if (drafts.isNotEmpty()) TextButton(enabled = !running, onClick = { showClearDrafts = true }) {
                    Text("清除草稿")
                }
            }
        }
    }

    if (showPicker) {
        AlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text("选择题目 · ${pickedIds.size}/$generationLimit") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                    items(pending, key = { it.id }) { question ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val picked = question.id in pickedIds
                            Checkbox(
                                checked = picked,
                                enabled = picked || pickedIds.size < generationLimit,
                                onCheckedChange = { checked ->
                                    pickedIds = if (checked) pickedIds + question.id else pickedIds - question.id
                                }
                            )
                            Text("${question.number} ${question.question}".trim(), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            },
            confirmButton = { TextButton(enabled = pickedIds.isNotEmpty(), onClick = {
                pendingGeneration = pending.filter { it.id in pickedIds }
                showPicker = false
            }) { Text("继续") } },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("取消") } }
        )
    }
    if (showClearDrafts) {
        AlertDialog(
            onDismissRequest = { showClearDrafts = false },
            title = { Text("清除本机草稿？") },
            text = { Text("清除这本题库的 ${drafts.size} 条未应用建议。已写入题库的解析仍保留。") },
            confirmButton = { TextButton(onClick = {
                showClearDrafts = false
                if (BankAnalysisDrafts.save(context, bank.id, emptyMap())) {
                    drafts = emptyMap()
                    selectedIds = emptySet()
                    status = "已清除草稿。"
                } else status = "草稿清除失败。"
            }) { Text("确认清除") } },
            dismissButton = { TextButton(onClick = { showClearDrafts = false }) { Text("取消") } }
        )
    }
    if (pendingGeneration.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { pendingGeneration = emptyList() },
            title = { Text("生成 ${pendingGeneration.size} 题建议") },
            text = { Text("会向当前配置的 AI 服务发送这些题的题干、选项和参考答案。生成的解析先保存为本机草稿。") },
            confirmButton = { TextButton(onClick = {
                val plan = pendingGeneration
                pendingGeneration = emptyList()
                generate(plan)
            }) { Text("开始生成") } },
            dismissButton = { TextButton(onClick = { pendingGeneration = emptyList() }) { Text("取消") } }
        )
    }
    editing?.let { id ->
        val draft = drafts[id]
        val question = byId[id]
        if (draft != null && question != null) {
            var text by remember(id) { mutableStateOf(draft.analysis) }
            AlertDialog(
                onDismissRequest = { editing = null },
                title = { Text("核对解析") },
                text = {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)) {
                        item { MathText(text = question.question, style = MaterialTheme.typography.bodyMedium) }
                        item { Text("参考答案：${question.answer.ifEmpty { question.blankAnswers.map { it.joinToString(" / ") } }.joinToString("、")}") }
                        item { MathText(text = draft.analysis, style = MaterialTheme.typography.bodyMedium) }
                        item {
                            OutlinedTextField(value = text, onValueChange = { text = it },
                                label = { Text("编辑建议") }, minLines = 3, maxLines = 6)
                        }
                    }
                },
                confirmButton = {
                    TextButton(enabled = text.isNotBlank() && text.length <= MAX_BANK_ANALYSIS_LENGTH, onClick = {
                        val updated = drafts + (id to draft.copy(analysis = text.trim(), needsReview = false))
                        if (BankAnalysisDrafts.save(context, bank.id, updated)) {
                            drafts = updated
                            selectedIds = selectedIds + id
                            editing = null
                        } else {
                            status = "草稿保存失败。"
                            editing = null
                        }
                    }) { Text("保存并选中") }
                },
                dismissButton = { TextButton(onClick = { editing = null }) { Text("返回") } }
            )
        }
    }
    if (showApply || showUndo) {
        val undo = showUndo
        AlertDialog(
            onDismissRequest = {
                showApply = false
                showUndo = false
            },
            title = { Text(if (undo) "撤销上次应用" else "应用 ${selected.size} 项解析") },
            text = { Text(if (undo) "仅撤销本批写入后未再编辑的解析。" else "只补空白解析。已修改的原题会跳过。") },
            confirmButton = { TextButton(onClick = {
                showApply = false
                showUndo = false
                val result = if (undo) QuizRepository.undoBankAnalysisBatch(context, bank.id)
                    else QuizRepository.applyBankAnalysisDrafts(context, bank.id, drafts.filterKeys { it in selected })
                if (result.saved) {
                    status = "${if (undo) "已撤销" else "已写入"} ${result.applied.size} 项，跳过 ${result.skipped} 项。"
                    if (!undo) {
                        val updated = drafts - result.applied
                        drafts = updated
                        if (!BankAnalysisDrafts.save(context, bank.id, updated)) status += " 旧草稿清理失败。"
                    }
                    selectedIds = emptySet()
                    hasUndo = QuizRepository.hasBankAnalysisUndo(context, bank.id)
                } else {
                    status = "题库保存失败，解析没有应用。"
                }
            }) { Text("确认") } },
            dismissButton = { TextButton(onClick = {
                showApply = false
                showUndo = false
            }) { Text("取消") } }
        )
    }
    if (showSkipped) AlertDialog(
        onDismissRequest = { showSkipped = false },
        title = { Text("跳过原因") },
        text = { Text(skipReasons.entries.joinToString("\n") { (reason, count) -> "$reason · $count 题" }) },
        confirmButton = { TextButton(onClick = { showSkipped = false }) { Text("知道了") } }
    )
}
