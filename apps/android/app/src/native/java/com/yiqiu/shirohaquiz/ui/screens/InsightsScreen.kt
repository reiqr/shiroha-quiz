package com.yiqiu.shirohaquiz.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import com.yiqiu.shirohaquiz.ui.components.RootTabSections
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.state.*
import com.yiqiu.shirohaquiz.state.QuizRepository as Quiz
import com.yiqiu.shirohaquiz.ui.components.GlassCard
import com.yiqiu.shirohaquiz.ui.theme.ShirohaSpacing
import com.yiqiu.shirohaquiz.ui.theme.ShirohaColors
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.yiqiu.shirohaquiz.ui.components.ShirohaHeader

private val PracticeQuestionSource.identity get() = bankId to question.id

@Composable
internal fun InsightsScreen(
    initial: List<PracticeQuestionSource>?, practice: () -> Unit,
    settings: () -> Unit, exam: () -> Unit
) {
    var range by rememberSaveable(initial) { mutableStateOf(1) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    if (choosing) AlertDialog(
        onDismissRequest = { choosing = false }, title = { Text("指定题库") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Quiz.banks.forEach { bank ->
                    TextButton(onClick = { selectedId = bank.id; range = 0; choosing = false }) {
                        Text(com.yiqiu.shirohaquiz.ui.util.bankDisplayPath(bank), Modifier.fillMaxWidth())
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { choosing = false }) { Text("取消") } }
    )
    var useConditions by rememberSaveable(initial) { mutableStateOf(initial != null) }
    val banks = when (range) {
        0 -> Quiz.banks.filter { it.id == selectedId }
        1 -> Quiz.currentPracticeScopeBanks()
        else -> Quiz.banks.toList()
    }
    val conditional = range == 1 && useConditions && initial != null
    val pool = remember(banks, conditional, initial, Quiz.slashedQuestions.toList()) {
        val subset = initial?.map { it.identity }?.toSet().orEmpty()
        banks.flatMap { Quiz.activePracticePoolSources(it) }.filter { !conditional || it.identity in subset }
    }
    val keys = pool.map { it.identity }.toSet()
    val untried = Quiz.filterProgress(pool, 1)
    val newKeys = untried.map { it.identity }.toSet()
    val mistakes = Quiz.wrongBook.filter { (it.bankId to it.question.id) in keys }
    val status = mistakes.associate { (it.bankId to it.question.id) to it.status }
    val favorites = Quiz.favoriteQuestions.filter { (it.bankId to it.question.id) in keys }
    val stars = favorites.map { it.bankId to it.question.id }.toSet()
    val freshStars = favorites.filter { (it.bankId to it.question.id) in newKeys }
    val priority = mistakes.filter { (it.bankId to it.question.id) in stars }
    val firstReview = mistakes.filter { it.reviewed == false }
    val due = Quiz.todayWrongBookSmartReviewEntries().filter { (it.bankId to it.question.id) in keys }
    var managingRecall by rememberSaveable { mutableStateOf(false) }
    val rated = remember(pool, banks) {
        val byId = banks.associateBy { it.id }
        pool.filter { byId[it.bankId]?.recall?.get(it.question.id)?.reviews?.isNotEmpty() == true }
    }
    if (managingRecall) RecallManager(rated) { managingRecall = false }
    val scheduled = remember(pool, banks) {
        val byId = banks.associateBy { it.id }
        pool.mapNotNull { item ->
            byId[item.bankId]?.recall?.get(item.question.id)?.takeUnless { it.paused }?.card?.let { it.due to item }
        }.sortedBy { it.first }
    }
    val dueRecall by produceState(emptyList<PracticeQuestionSource>(), scheduled) {
        while (true) {
            val now = System.currentTimeMillis()
            value = scheduled.takeWhile { it.first <= now }.map { it.second }
            val next = scheduled.getOrNull(value.size) ?: break
            kotlinx.coroutines.delay(next.first - now)
        }
    }
    val groups = List(5) { mutableSetOf<StudyKey>() }
    keys.forEach { key ->
        val category = when {
            key in newKeys -> 4
            status[key] == WrongStatus.MASTERED.label -> 1
            status[key] == WrongStatus.REVIEWING.label -> 2
            status[key] == WrongStatus.NOT_MASTERED.label -> 3
            else -> 0
        }
        groups[category].add(key)
    }
    val slices = IntArray(5) { groups[it].size }
    var report by rememberSaveable(range, conditional) { mutableStateOf(-1) }
    val homeScroll = rememberScrollState()
    if (report >= 0) {
        StudyReport(report, pool, groups, banks.map { it.id }.toSet(), if (conditional) keys else null,
            range == 2, practice, exam, { report = -1 })
        return
    }
    val tasks: @Composable () -> Unit = {
        GlassCard(contentPadding = 0.dp) {
            Column(Modifier.padding(horizontal = ShirohaSpacing.Lg, vertical = ShirohaSpacing.Sm)) {
                val ready = Quiz.practiceQuestions.isEmpty()
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("今日待办", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    if (Quiz.wrongBookSmartReviewEnabled) {
                        TextButton(enabled = ready && due.isNotEmpty(), onClick = {
                            if (Quiz.startWrongBookPractice(due, true, "今日复习")) practice()
                        }) { Text("到期错题  ${due.size}  ›") }
                    } else TextButton(onClick = settings) { Text("开启智能复习 ›") }
                }
                if (!ready) TextButton(onClick = practice) { Text("继续未结束的练习 ›") }
                if (rated.isNotEmpty()) {
                    TextButton(onClick = { managingRecall = true }) { Text("管理背诵 · ${rated.size} 题") }
                }
                if (scheduled.isNotEmpty()) {
                    TaskRow(Icons.Rounded.School, "到期背诵", dueRecall.size, ready) {
                        if (Quiz.startDueRecall(dueRecall)) practice()
                    }
                }
                TaskPair(
                    first = {
                        TaskRow(Icons.Rounded.Layers, "未练新题", untried.size, ready) {
                            if (Quiz.startPracticeSession(minOf(20, untried.size), untried.map { it.question.type }.toSet(),
                                    sourceItems = untried, sourceLabel = "未练新题")) practice()
                        }
                    },
                    second = {
                        TaskRow(Icons.Rounded.Bookmark, "收藏未练", freshStars.size, ready) {
                            if (Quiz.startFavoritePractice(freshStars)) practice()
                        }
                    }
                )
                TaskPair(
                    first = {
                        TaskRow(Icons.Rounded.School, "错后未复习", firstReview.size, ready) {
                            if (Quiz.startWrongBookPractice(firstReview, true)) practice()
                        }
                    },
                    second = {
                        TaskRow(Icons.Rounded.Star, "重点错题", priority.size, ready) {
                            if (Quiz.startWrongBookPractice(priority, true)) practice()
                        }
                    }
                )
                if (mistakes.any { it.reviewed == null }) Text("旧错题中复习情况不明的题目未计入「错后从未复习」。", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 680.dp
        RootTabSections(homeScroll, sections = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShirohaHeader("Insights", "学习分析", "", Modifier.weight(1f))
                Text("${banks.size} 库 · ${keys.size} 题", color = MaterialTheme.colorScheme.primary)
            }
            com.yiqiu.shirohaquiz.ui.components.IllustrationHeroCard(
                title = when (range) {
                    0 -> banks.firstOrNull()?.name ?: "指定题库"
                    1 -> "当前练习范围"
                    else -> "全部题库"
                },
                subtitle = "已练 ${keys.size - untried.size} 题 · 未做 ${untried.size} 题",
                imageRes = com.yiqiu.shirohaquiz.R.drawable.illus_thinking_state_webp,
                modifier = Modifier.heightIn(min = 112.dp), imageSize = 72.dp
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to "练习范围", 2 to "全部题库", 0 to "指定题库").forEach { (i, name) ->
                    val selected = range == i
                    Surface(
                        selected = selected, onClick = { if (i == 0) choosing = true else range = i },
                        modifier = Modifier.weight(1f), shape = androidx.compose.foundation.shape.CircleShape,
                        color = if (selected) ShirohaColors.BrandPrimarySoft else ShirohaColors.CardSoft,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = .5f) else ShirohaColors.LineSoft)
                    ) {
                        Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                            Text(name, style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
            if (conditional) TextButton(onClick = { useConditions = false }) { Text("已按练习参数筛选 · 清除条件 ×") }
            if (wide) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.weight(1f)) { tasks() }
                Box(Modifier.weight(1f)) { Distribution(slices) { report = 10 + it } }
            } else {
                tasks()
                Distribution(slices) { report = 10 + it }
            }
        }) { remaining ->
            StudyMetrics(banks.map { it.id }.toSet(), if (conditional) keys else null, range == 2,
                remaining) { report = it }
        }
    }
}

@Composable
private fun TaskPair(first: @Composable () -> Unit, second: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth.value / androidx.compose.ui.platform.LocalDensity.current.fontScale < 300f) {
            Column { first(); second() }
        } else Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Box(Modifier.weight(1f)) { first() }
            Box(Modifier.weight(1f)) { second() }
        }
    }
}

@Composable
private fun TaskRow(icon: ImageVector, label: String, count: Int, ready: Boolean, start: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(enabled = ready && count > 0, onClick = start),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(color = accent.copy(alpha = .10f), shape = MaterialTheme.shapes.medium) {
            Icon(icon, null, Modifier.padding(7.dp).size(17.dp), tint = accent)
        }
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(count.toString(), color = if (count > 0) accent else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Distribution(counts: IntArray, open: (Int) -> Unit) {
    val total = counts.sum()
    val colors = listOf(MaterialTheme.colorScheme.primary, Color(0xff43ae91), Color(0xffe9a547), Color(0xffe86e80), MaterialTheme.colorScheme.onSurface.copy(alpha = .12f))
    GlassCard(contentPadding = ShirohaSpacing.Md) {
        Row(Modifier.padding(horizontal = ShirohaSpacing.Xs), verticalAlignment = Alignment.CenterVertically) {
            Text("题目分布", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            if (total > 0) Text("覆盖率 %.1f%%".format(100.0 * (total - counts.last()) / total), style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally)) {
            Box(Modifier.weight(1f, fill = false).widthIn(max = 124.dp).aspectRatio(1f), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize().padding(10.dp)) {
                    var start = -90f
                    counts.forEachIndexed { i, n ->
                        val sweep = 360f * n / total.coerceAtLeast(1)
                        if (n > 0) drawArc(colors[i], start, sweep, false, style = Stroke(12.dp.toPx()))
                        start += sweep
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$total", style = MaterialTheme.typography.headlineSmall)
                    Text("可练题目", style = MaterialTheme.typography.bodySmall)
                }
            }
            Column(Modifier.weight(1f, fill = false).widthIn(max = 124.dp)) {
                listOf("普通已练", "已掌握", "待复习", "薄弱", "未做").forEachIndexed { i, label ->
                    Row(Modifier.heightIn(min = 28.dp).clickable { open(i) }, verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(9.dp).background(colors[i], androidx.compose.foundation.shape.CircleShape))
                        Text(label, Modifier.padding(start = 8.dp).weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text("${counts[i]} ›", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyMetrics(ids: Set<String>, keys: Set<Pair<String, String>>?, all: Boolean, remaining: androidx.compose.ui.unit.Dp, open: (Int) -> Unit) {
    val stats = remember(ids, keys, all, Quiz.studyRecords.toList()) { studyMetrics(Quiz.studyRecords, ids, keys, all) }
    val seconds = stats.timeMs / 1000
    val time = when {
        stats.timeMs == 0L -> "—"
        seconds < 60 -> "$seconds 秒"
        seconds < 3600 -> "${seconds / 60} 分"
        else -> "${seconds / 3600}时${seconds / 60 % 60}分"
    }

    GlassCard(modifier = Modifier.testTag("study_metrics").clickable { open(0) }, contentPadding = 0.dp) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = remaining)
                .padding(horizontal = ShirohaSpacing.Md, vertical = ShirohaSpacing.Sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("累计学习" to time, "练习" to "${stats.practice} 次", "考试" to "${stats.exams} 次",
                "平均用时" to (stats.meanMs?.let { "%.1f 秒".format(it / 1000) } ?: "—")
            ).forEachIndexed { index, (label, value) ->
                Column(Modifier.weight(if (label == "累计学习") 1.35f else 1f).heightIn(min = 48.dp).clickable { open(index) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(value, style = MaterialTheme.typography.titleMedium)
                    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = { open(0) }) {
                Icon(Icons.Rounded.ChevronRight, "查看学习统计", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
