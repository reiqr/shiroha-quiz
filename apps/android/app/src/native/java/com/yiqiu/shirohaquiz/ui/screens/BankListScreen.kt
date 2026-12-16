package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.R
import com.yiqiu.shirohaquiz.BuildConfig
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.DEFAULT_BANK_GROUP_NAME
import com.yiqiu.shirohaquiz.state.QuizBank
import com.yiqiu.shirohaquiz.state.loadTrialBanks
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.ui.components.ActionPillButton
import com.yiqiu.shirohaquiz.ui.components.GlassCard
import com.yiqiu.shirohaquiz.ui.components.IllustrationHeroCard
import com.yiqiu.shirohaquiz.ui.components.NoticeCard
import com.yiqiu.shirohaquiz.ui.components.ShirohaDangerConfirmDialog
import com.yiqiu.shirohaquiz.ui.components.ShirohaHeader
import com.yiqiu.shirohaquiz.ui.components.shirohaNoRippleClickable
import com.yiqiu.shirohaquiz.ui.theme.ShirohaColors
import com.yiqiu.shirohaquiz.ui.theme.ShirohaDimens
import com.yiqiu.shirohaquiz.ui.theme.ShirohaSpacing
import com.yiqiu.shirohaquiz.ui.util.bankDisplayPath

@Composable
fun BankListScreen(
    onBack: () -> Unit,
    onOpenQuestionSearch: () -> Unit,
    onOpenBankDetail: (String) -> Unit
) {
    val context = LocalContext.current
    val activeBank = QuizRepository.activeBank()
    val practiceScopeType = QuizRepository.practiceScopeType
    val practiceScopeValue = QuizRepository.practiceScopeValue
    var editTarget by remember { mutableStateOf<QuizBank?>(null) }
    var editNameText by remember { mutableStateOf("") }
    var moveTarget by remember { mutableStateOf<QuizBank?>(null) }
    var moveGroupText by remember { mutableStateOf(DEFAULT_BANK_GROUP_NAME) }
    var deleteTarget by remember { mutableStateOf<QuizBank?>(null) }
    var expandedGroups by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    val chosen = QuizRepository.currentPracticeScopeBanks().map { it.id }
    var draft by rememberSaveable(chosen, practiceScopeType) { mutableStateOf<List<String>?>(null) }
    val checked = (draft ?: chosen).toSet()
    val count = QuizRepository.banks.filter { it.id in checked }.sumOf { it.questions.size }
    var samples by remember { mutableStateOf(false) }
    if (samples) AlertDialog(
        onDismissRequest = { samples = false },
        title = { Text("载入示例题库") },
        text = { Text("基础运算、生活数学共 4 库 80 题。将切换到示例练习范围，已有同一示例不会覆盖。可附带近 30 天模拟记录，旧版示例可补入历史趋势。") },
        confirmButton = { TextButton(onClick = { QuizRepository.loadTrialBanks(true); samples = false }) { Text("附带模拟记录") } },
        dismissButton = { TextButton(onClick = { QuizRepository.loadTrialBanks(false); samples = false }) { Text("仅载入题库") } }
    )
    fun toggle(ids: List<String>) {
        draft = (if (checked.containsAll(ids)) checked - ids.toSet() else checked + ids).toList()
    }
    var sampleLoadFailed by remember { mutableStateOf(false) }

    if (editTarget != null) {
        AlertDialog(
            onDismissRequest = { editTarget = null },
            title = { Text("编辑题库信息") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editNameText,
                        onValueChange = { editNameText = it },
                        label = { Text("二级题库名") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val bank = editTarget
                        if (bank != null && editNameText.isNotBlank()) {
                            QuizRepository.renameBank(
                                context = context,
                                bankId = bank.id,
                                newName = editNameText
                            )
                        }
                        editTarget = null
                    }
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { editTarget = null }) { Text("取消") }
            }
        )
    }

    if (moveTarget != null) {
        AlertDialog(
            onDismissRequest = { moveTarget = null },
            title = { Text("移动到分组") },
            text = {
                OutlinedTextField(
                    value = moveGroupText,
                    onValueChange = { moveGroupText = it },
                    label = { Text("目标一级分组") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val bank = moveTarget
                        if (bank != null && moveGroupText.isNotBlank()) {
                            QuizRepository.updateBankInfo(
                                context = context,
                                bankId = bank.id,
                                newGroupName = moveGroupText,
                                newName = bank.name
                            )
                        }
                        moveTarget = null
                    }
                ) { Text("移动") }
            },
            dismissButton = {
                TextButton(onClick = { moveTarget = null }) { Text("取消") }
            }
        )
    }

    deleteTarget?.let { bank ->
        ShirohaDangerConfirmDialog(
            title = "确认删除题库？",
            message = "将删除“${bankDisplayPath(bank)}”，并清理这份题库关联的错题、斩题和学习记录。操作不可撤销。",
            confirmText = "确认删除",
            onDismiss = { deleteTarget = null },
            onConfirm = {
                QuizRepository.deleteBank(context, bank.id)
                deleteTarget = null
            }
        )
    }

    val groupedBanks = QuizRepository.banks
        .groupBy { it.groupName.ifBlank { DEFAULT_BANK_GROUP_NAME } }
        .entries
        .sortedBy { entry -> if (entry.key == DEFAULT_BANK_GROUP_NAME) "" else entry.key }

    Column(Modifier.fillMaxWidth()) {
        if (draft != null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${checked.size} 库 · $count 题", Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
                androidx.compose.material3.TextButton(onClick = { draft = null }) { Text("取消") }
                androidx.compose.material3.Button(onClick = { QuizRepository.selectBanks(checked); draft = null }) {
                    Text(if (checked.isEmpty()) "恢复当前题库" else "应用范围")
                }
            }
        }

        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ShirohaSpacing.Xl, vertical = ShirohaSpacing.Sm),
            verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Lg)
        ) {
            ShirohaHeader(
                kicker = "Banks",
                title = "题库管理",
                subtitle = ""
            )

            IllustrationHeroCard(
                title = "整理题库",
                subtitle = "管理题库和练习范围。",
                imageRes = R.drawable.illus_bank_manage_hint_webp,
                modifier = Modifier.height(ShirohaDimens.HeroCardHeight),
                imageSize = ShirohaDimens.HeroImageSize
            )

            if (BuildConfig.PRACTICE_SAMPLE_ENABLED) {
                ActionPillButton(
                    icon = Icons.Rounded.AutoStories,
                    text = "载入章节练习示例",
                    primary = false,
                    onClick = {
                        val bankId = QuizRepository.loadChapterPracticeSample(context)
                        sampleLoadFailed = bankId == null
                        bankId?.let(onOpenBankDetail)
                    }
                )
                if (sampleLoadFailed) NoticeCard("未能保存章节练习示例。", warning = true)
            }

            GlassCard(contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "当前题库：${activeBank?.name ?: "未选择"}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (draft != null) (if (checked.isEmpty()) "应用后恢复当前题库" else "待应用：${checked.size} 库 · $count 题") else "练习范围：${QuizRepository.currentPracticeScopeLabel()} · ${QuizRepository.currentPracticeScopeSummary()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    androidx.compose.material3.TextButton(onClick = { draft = QuizRepository.banks.map { it.id } }) { Text("全选") }
                    androidx.compose.material3.TextButton(onClick = { draft = emptyList() }) { Text("清除多选") }
                    androidx.compose.material3.TextButton(onClick = {
                        expandedGroups = if (expandedGroups.isEmpty()) groupedBanks.map { it.key } else emptyList()
                    }) { Text(if (expandedGroups.isEmpty()) "展开全部" else "收起全部") }
                }
            }

            GlassCard(
                modifier = Modifier.shirohaNoRippleClickable(onClick = onOpenQuestionSearch),
                contentPadding = 18.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "搜索题目",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "搜索题目",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "搜题干、选项、答案或解析",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "进入题目搜索",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            groupedBanks.forEach { entry ->
                val groupName = entry.key
                val banksInGroup = entry.value
                val ids = banksInGroup.map { it.id }
                val picked = ids.count { it in checked }
                val isExpanded = groupName in expandedGroups
                val totalQuestions = banksInGroup.sumOf { it.questions.size }

                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .shirohaNoRippleClickable {
                                    expandedGroups = if (isExpanded) expandedGroups - groupName else expandedGroups + groupName
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ChevronRight,
                                contentDescription = if (isExpanded) "收起分组" else "展开分组",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = groupName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${banksInGroup.size} 库 · $totalQuestions 题 · 已选 $picked",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        androidx.compose.material3.TriStateCheckbox(
                            state = when (picked) {
                                0 -> androidx.compose.ui.state.ToggleableState.Off
                                ids.size -> androidx.compose.ui.state.ToggleableState.On
                                else -> androidx.compose.ui.state.ToggleableState.Indeterminate
                            }, onClick = { toggle(ids) }
                        )
                        if (draft == null) {
                            var menu by remember(groupName) { mutableStateOf(false) }
                            Box {
                                androidx.compose.material3.IconButton(onClick = { menu = true }) {
                                    Icon(Icons.Rounded.MoreVert, "分组操作")
                                }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    val current = practiceScopeType == QuizRepository.PRACTICE_SCOPE_GROUP && practiceScopeValue == groupName
                                    DropdownMenuItem(text = { Text(if (current) "当前练习组" else "练整组") },
                                        enabled = !current, onClick = {
                                            menu = false
                                            QuizRepository.setPracticeGroupScope(context, groupName)
                                        })
                                }
                            }
                        }
                    }

                    if (isExpanded) {
                        Spacer(Modifier.height(12.dp))
                        banksInGroup.forEach { bank ->
                            BankCard(
                                bank = bank,
                                selecting = draft != null,
                                isActive = bank.id == activeBank?.id,
                                isPracticeScope = bank.id in checked,
                                onToggle = { toggle(listOf(bank.id)) },
                                onOpenBankDetail = onOpenBankDetail,
                                onSetActive = { QuizRepository.setActiveBank(context, bank.id) },
                                onEdit = {
                                    editTarget = bank
                                    editNameText = bank.name
                                },
                                onMove = {
                                    moveTarget = bank
                                    moveGroupText = bank.groupName.ifBlank { DEFAULT_BANK_GROUP_NAME }
                                },
                                onDelete = {
                                    if (bank.id != "demo-bank") {
                                        deleteTarget = bank
                                    }
                                }
                            )
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                ActionPillButton(
                    icon = Icons.Rounded.ArrowBack,
                    text = "返回首页",
                    primary = false,
                    modifier = Modifier.height(44.dp),
                    onClick = onBack
                )
            }
            if (BuildConfig.DEBUG && BuildConfig.APPLICATION_ID.endsWith(".trial") && draft == null) {
                TextButton(onClick = { samples = true }) { Text("载入示例题库 · 4 库 80 题") }
            }
            Spacer(Modifier.height(ShirohaSpacing.Xl))
        }
    }
}

@Composable
private fun BankCard(
    bank: QuizBank,
    selecting: Boolean,
    isActive: Boolean,
    isPracticeScope: Boolean,
    onToggle: () -> Unit,
    onOpenBankDetail: (String) -> Unit,
    onSetActive: () -> Unit,
    onEdit: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit
) {
    var moreMenuExpanded by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().shirohaNoRippleClickable { if (selecting) onToggle() else onOpenBankDetail(bank.id) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(bank.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${bank.questions.size} 题" + if (isActive) "  ·  当前题库" else "",
                style = MaterialTheme.typography.bodySmall,
                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        androidx.compose.material3.Checkbox(checked = isPracticeScope, onCheckedChange = { onToggle() })
        if (!selecting) Box {
            androidx.compose.material3.IconButton(onClick = { moreMenuExpanded = true }) {
                Icon(Icons.Rounded.MoreVert, "更多操作")
            }
            DropdownMenu(expanded = moreMenuExpanded, onDismissRequest = { moreMenuExpanded = false }) {
                DropdownMenuItem(text = { Text("题库详情") }, onClick = { moreMenuExpanded = false; onOpenBankDetail(bank.id) })
                DropdownMenuItem(text = { Text("设为当前并单独练习") }, onClick = { moreMenuExpanded = false; onSetActive() })
                DropdownMenuItem(text = { Text("编辑名称") }, onClick = { moreMenuExpanded = false; onEdit() })
                DropdownMenuItem(text = { Text("移动到分组") }, onClick = { moreMenuExpanded = false; onMove() })
                DropdownMenuItem(text = { Text("删除题库", color = MaterialTheme.colorScheme.error) },
                    onClick = { moreMenuExpanded = false; onDelete() })
            }
        }
    }
}
