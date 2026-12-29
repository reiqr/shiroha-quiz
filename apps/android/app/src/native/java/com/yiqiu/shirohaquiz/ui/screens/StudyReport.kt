package com.yiqiu.shirohaquiz.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.state.*
import com.yiqiu.shirohaquiz.state.QuizRepository as Quiz
import com.yiqiu.shirohaquiz.ui.components.GlassCard
import java.time.*
import java.time.format.DateTimeFormatter

private fun Double?.percent() = this?.let { "%.1f%%".format(it) } ?: "—"
private fun Number?.sec() = this?.let { "%.1f 秒".format(it.toDouble()/1000) } ?: "—"
private fun Long.span(): String = when {
    this >= 3600000 -> "${this/3600000} 时 ${this/60000%60} 分"
    this >= 60000 -> "${this/60000} 分 ${this/1000%60} 秒"
    this > 0 -> sec()
    else -> "—"
}
private val shortDay = DateTimeFormatter.ofPattern("MM/dd")
private val timeStamp = DateTimeFormatter.ofPattern("MM/dd HH:mm")
private fun StudyRecord.dateLabel() = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).format(timeStamp)
private fun List<Attempt>.mean() = mapNotNull { it.ms }.takeIf { it.isNotEmpty() }?.average()
private fun Attempt.outcome() = when {
    !answered -> "未答"
    !graded -> "未判分"
    result.correct -> "答对"
    else -> "答错"
}
private val categories = listOf("普通已练","已掌握","待复习","薄弱","未做")
private val buckets = listOf("10 秒以内","10–30 秒","30–60 秒","1–2 分钟","超过 2 分钟")
private fun bucket(ms: Long) = listOf(10000,30000,60000,120000).count { ms > it }

@Composable
private fun Choices(labels: List<String>, active: Int, choose: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label -> StudyChoice(i == active, { choose(i) }) { Text(label) } }
    }
}

@Composable
private fun ReportLine(title: String, sub: String, value: String, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = action).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text("$value  ›", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun Values(vararg pairs: Pair<String,String>) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        pairs.forEach { (label, value) ->
            Column(Modifier.weight(1f)) {
                Text(value,style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Text(label,style = MaterialTheme.typography.bodySmall,color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun StudyCalendar(days: Map<LocalDate, Int>, picked: String, select: (String)->Unit) {
    var month by rememberSaveable { mutableStateOf((days.keys.maxOrNull() ?: LocalDate.now()).withDayOfMonth(1).toString()) }
    val start = LocalDate.parse(month)
    val peak = days.values.maxOrNull() ?: 1
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("学习日历", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        TextButton({ month = start.minusMonths(1).toString() }) { Text("‹") }
        Text("${start.year} / ${start.monthValue}")
        TextButton({ month = start.plusMonths(1).toString() },enabled = start.plusMonths(1) <= LocalDate.now()) { Text("›") }
    }
    Row { "一二三四五六日".forEach { Box(Modifier.weight(1f),contentAlignment = Alignment.Center) { Text("$it",style = MaterialTheme.typography.labelSmall) } } }
    val offset = start.dayOfWeek.value - 1
    repeat((start.lengthOfMonth()+offset+6)/7) { week ->
        Row {
            repeat(7) { weekday ->
                val day = start.plusDays((week*7+weekday-offset).toLong())
                val count = days[day] ?: 0
                val active = day.toString() == picked
                val colors = MaterialTheme.colorScheme
                Box(Modifier.weight(1f).height(40.dp).padding(2.dp).background(
                    if (active) colors.primary else colors.primary.copy(alpha = if (count == 0) 0f else .09f+.24f*count/peak),
                    RoundedCornerShape(9.dp)).clickable(enabled = count > 0 && day.month == start.month) { select(day.toString()) },
                    contentAlignment = Alignment.Center) {
                    if (day.month == start.month) Text(day.dayOfMonth.toString(),style = MaterialTheme.typography.labelMedium,
                        color = if (active) colors.onPrimary else colors.onSurface.copy(alpha = if (count>0) 1f else .48f))
                }
            }
        }
    }
}

@Composable
private fun Trend(sessions: List<StudySession>, exams: Boolean, picked: String, select: (String)->Unit) {
    var metric by rememberSaveable(exams) { mutableStateOf(0) }
    val byDay = sessions.groupBy { it.day }
    val labels = if (exams) listOf("得分率","正确率","用时","作答量","平均用时") else listOf("用时","作答量","正确率","平均用时")
    Choices(labels,metric) { metric = it }
    val series = byDay.entries.sortedBy { it.key }.map { (day, rows) ->
        val answers = rows.flatMap { it.answers }
        val v = when (labels[metric]) {
            "得分率" -> rows.mapNotNull { it.scoreRate }.takeIf { it.isNotEmpty() }?.average()
            "用时" -> rows.sumOf { it.duration }.toDouble().takeIf { it > 0 }
            "正确率" -> answers.accuracy()
            "平均用时" -> answers.mean()
            else -> answers.count { it.answered }.toDouble()
        }
        val text = when (labels[metric]) {
            "用时" -> v?.toLong()?.span() ?: "—"
            "平均用时" -> v.sec()
            "作答量" -> "${v?.toInt()} 题"
            else -> v.percent()
        }
        Triple(day,v,text)
    }
    val peak = if (labels[metric].endsWith("率")) 100.0 else (series.maxOfOrNull { it.second ?: 0.0 } ?: 0.0).coerceAtLeast(1.0)
    val scroll = rememberLazyListState()
    LaunchedEffect(series.size) { if (series.isNotEmpty()) scroll.scrollToItem((series.size-4).coerceAtLeast(0)) }
    LazyRow(Modifier.fillMaxWidth(),state = scroll,horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        items(series) { (day,value,label) ->
            val active = day.toString() == picked
            val brand = MaterialTheme.colorScheme.primary
            Column(Modifier.width(78.dp).clickable { select(day.toString()) }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label,style = MaterialTheme.typography.labelSmall)
                Box(Modifier.height(88.dp),contentAlignment = Alignment.BottomCenter) {
                    Box(Modifier.width(24.dp).height((if (value == null) 0 else 3+(value*85/peak).toInt()).dp)
                        .background(brand.copy(alpha = if (active || picked.isEmpty()) 1f else .38f), RoundedCornerShape(7.dp)))
                }
                Text(day.format(shortDay),style = MaterialTheme.typography.labelMedium,color = if (active) brand else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    Text("按有记录的日期展示 · 点选日期查看场次",style = MaterialTheme.typography.bodySmall)
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun StudyReport(entry: Int, pool: List<PracticeQuestionSource>, groups: List<Set<StudyKey>>,
    ids: Set<String>, keys: Set<StudyKey>?, all: Boolean, practice: () -> Unit, exam: () -> Unit, close: () -> Unit,
    profileEntry: StudyKey? = null) {
    val records = Quiz.studyRecords.toList()
    val sessions = remember(records,ids,keys,all) { studySessions(records,ids,keys,all) }
    val sources = remember(pool) { pool.associateBy { it.bankId to it.question.id } }
    var tab by rememberSaveable { mutableStateOf(when(entry){2 -> 2; 3 -> 1; in 10..14 -> 3; else -> 0}) }
    var mode by rememberSaveable { mutableStateOf(if(entry == 1) 1 else 0) }
    var category by rememberSaveable { mutableStateOf(entry-10) }
    var days by rememberSaveable { mutableStateOf(3) }
    var first by rememberSaveable { mutableStateOf("") }
    var last by rememberSaveable { mutableStateOf("") }
    var picked by rememberSaveable { mutableStateOf("") }
    var focusId by rememberSaveable { mutableStateOf("") }
    var position by rememberSaveable { mutableStateOf(0) }
    var profile by remember { mutableStateOf<StudyKey?>(null) }
    var sessionId by rememberSaveable { mutableStateOf("") }
    var band by rememberSaveable { mutableStateOf(-1) }
    var classification by rememberSaveable { mutableStateOf(0) }
    var sorting by rememberSaveable { mutableStateOf(0) }
    var segment by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf(0) }
    var weak by rememberSaveable { mutableStateOf(0) }
    val checked = remember { mutableStateListOf<StudyKey>() }
    fun reset() {
        picked = ""; category = -1; band = -1; segment = ""; classification = 0; weak = 0; checked.clear()
    }
    val today = LocalDate.now()
    val from = when(days) { 0 -> today; 1 -> today.minusDays(6); 2 -> today.minusDays(29); 4 -> LocalDate.parse(first); else -> LocalDate.MIN }
    val to = if (days == 4) LocalDate.parse(last) else today
    val rows = remember(sessions,from,to,mode,tab) {
        sessions.filter { it.day in from..to && when { tab == 2 -> it.record.isExamRecord
            mode == 0 -> true; else -> it.record.isExamRecord == (mode == 2) } }
    }
    val answers = remember(rows) { rows.flatMap { it.answers }.filter { it.answered } }
    val full = remember(sessions) { sessions.flatMap { it.answers }.filter { it.answered }.groupBy { it.key } }
    val session = rows.firstOrNull { it.record.id == sessionId }
    val list = rememberLazyListState()
    val nested = rememberLazyListState()
    val profileList = rememberLazyListState()
    val key = profileEntry ?: profile
    fun original(id: String, pos: Int = 0) { focusId = id; position = pos }
    fun back() {
        when {
            focusId.isNotEmpty() -> focusId = ""
            profile != null -> profile = null
            session != null -> sessionId = ""
            else -> close()
        }
    }
    BackHandler { back() }
    if (focusId.isNotEmpty()) {
        RecordDetailScreen(position,focusId) { back() }
        return
    }
    var ask by remember { mutableStateOf(false) }
    if (ask && key != null) sources[key]?.let { AskDialog(it.question, false, it.bankId) { ask = false } }
    var retry by remember { mutableStateOf(false) }
    if (retry && session != null) {
        val items = session.answers.mapNotNull { sources[it.key] }
        var minutes by remember { mutableStateOf("60") }
        AlertDialog(onDismissRequest = { retry = false },title = { Text("再次考试") },
            text = { Column {
                Text("按当前范围的 ${items.size} 道题重新组卷，采用当前题库版本和默认分值。")
                OutlinedTextField(minutes,{ minutes = it.filter(Char::isDigit).take(3) },label = { Text("考试时长（分钟）") },singleLine = true)
            } },
            confirmButton = { TextButton({
                if (Quiz.repeatExam(items,minutes.toInt())) { retry = false; exam() }
            },enabled = (minutes.toIntOrNull() ?: 0) > 0) { Text("开始考试") } },
            dismissButton = { TextButton({ retry = false }) { Text("取消") } })
    }
    val title = when { key != null -> "单题学习档案"; session != null -> if (session.record.isExamRecord) "考试复盘" else "练习复盘"; else -> "学习详情" }
    val accent = MaterialTheme.colorScheme.primary
    val context = androidx.compose.ui.platform.LocalContext.current
    fun custom() {
        fun date(start: LocalDate, done: (LocalDate)->Unit) {
            android.app.DatePickerDialog(context,{ _,y,m,d -> done(LocalDate.of(y,m+1,d)) },
                start.year,start.monthValue-1,start.dayOfMonth).also { it.datePicker.maxDate = System.currentTimeMillis() }.show()
        }
        date(if (from == LocalDate.MIN) today.minusDays(29) else from) { a ->
            date(today) { b -> first = minOf(a,b).toString(); last = maxOf(a,b).toString(); days = 4; reset() }
        }
    }
    @Composable fun train(items: List<StudyKey>, name: String) {
        val available = items.distinct().mapNotNull { sources[it] }
        if (available.isNotEmpty()) {
            val busy = Quiz.practiceQuestions.isNotEmpty()
            Button(onClick = {
                if (busy || Quiz.startPracticeSession(available.size,available.map { it.question.type }.toSet(),
                        sourceItems = available,sourceLabel = name,randomize = false)) practice()
            }) { Text(if (busy) "继续未结束的练习" else "$name · ${available.size} 题") }
        }
    }
    LaunchedEffect(tab,mode,days,first,last) { list.scrollToItem(0) }
    LaunchedEffect(sessionId) { nested.scrollToItem(0) }
    LaunchedEffect(key) { profileList.scrollToItem(0) }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { back() }) { Text("‹ 返回") }
            Text(title,Modifier.weight(1f),style = MaterialTheme.typography.titleLarge)
            Text(if (all) "全部题库" else "${ids.size} 个题库",style = MaterialTheme.typography.labelMedium,color = accent)
        }
        if (key == null && session == null) {
            Choices(listOf("学习统计","答题效率","考试分析","薄弱分析"),tab) { tab = it; reset() }
        }
        LazyColumn(state = if (key != null) profileList else if (session != null) nested else list,
            verticalArrangement = Arrangement.spacedBy(12.dp),contentPadding = PaddingValues(vertical = 12.dp)) {
            if (key != null) {
                val history = full[key].orEmpty()
                val item = sources[key]
                item { GlassCard {
                    Text(item?.bankName ?: history.firstOrNull()?.bankName.orEmpty(),color = accent)
                    Text(item?.question?.question ?: history.firstOrNull()?.result?.question?.question.orEmpty(),style = MaterialTheme.typography.titleMedium)
                    Values("历次作答" to "${history.size} 次","正确率" to history.accuracy().percent(),"平均用时" to history.mean().sec())
                    Values("最近用时" to history.firstOrNull()?.ms.sec(),"最长用时" to history.mapNotNull { it.ms }.maxOrNull().sec())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        train(listOf(key), "单题练习")
                        if (item != null) {
                            NoteLink(item.bankId, item.question.id)
                            TextButton({ ask = true }) { Text("问 AI") }
                        }
                    }
                } }
                item { Text("历次作答 · 全部日期",style = MaterialTheme.typography.titleMedium) }
                if (history.isEmpty()) item { Text("暂无保留的作答记录") }
                items(history) { hit -> GlassCard(contentPadding = 12.dp) {
                    ReportLine(hit.record.dateLabel(),"${hit.record.title} · 第 ${hit.position} 题 · ${hit.outcome()}",hit.ms.sec()) {
                        original(hit.record.id,hit.position)
                    }
                } }
                return@LazyColumn
            }
            if (session != null) {
                val r = session.record
                val hits = session.answers
                val wrong = hits.filter { it.graded && !it.result.correct }
                val slow = hits.filter { it.ms != null }.sortedByDescending { it.ms }.take(5)
                item { GlassCard {
                    Text(r.title,style = MaterialTheme.typography.titleLarge)
                    Text(r.dateLabel() + if (session.whole) "" else " · 仅当前范围",color = accent)
                    Values("用时" to session.duration.span(),"正确率" to hits.accuracy().percent(),"得分率" to session.scoreRate.percent())
                    Values("答错" to "${wrong.size} 题","未答" to "${hits.count { !it.answered }} 题","平均用时" to hits.mean().sec())
                    TextButton({ original(r.id) }) { Text("查看整场答题详情 ›") }
                } }
                item { GlassCard {
                    Text("题型表现",style = MaterialTheme.typography.titleMedium)
                    hits.groupBy { it.result.question.type }.forEach { (type, entries) ->
                        Values(typeLabelForRecord(type) to "${entries.size} 题","正确率" to entries.accuracy().percent(),"用时" to entries.sumOf { it.durationMs }.span())
                    }
                    train(wrong.map { it.key },"重练错题")
                    train(slow.map { it.key },"重练耗时题")
                    if (r.isExamRecord && hits.isNotEmpty() && hits.all { it.key in sources }) {
                        val busy = Quiz.examQuestions.isNotEmpty() && !Quiz.examFinished
                        OutlinedButton({ if (busy) exam() else retry = true }) { Text(if (busy) "继续当前考试" else "再次考试") }
                    }
                } }
                item { Text("逐题复盘 · 按用时排序",style = MaterialTheme.typography.titleMedium) }
                items(hits.sortedByDescending { it.ms }) { hit -> GlassCard(contentPadding = 12.dp) {
                    ReportLine("第 ${hit.position} 题 · ${hit.result.question.question}",hit.outcome(), hit.ms.sec()) { original(r.id,hit.position) }
                    Box(Modifier.align(Alignment.End)) { HistoryAction { profile = hit.key } }
                } }
                return@LazyColumn
            }
            item {
                Column {
                    Choices(listOf("今日","近7天","近30天","全部","自定义"),days) {
                        if (it == 4) custom() else { days = it; reset() }
                    }
                    if (days == 4) Text("$first — $last",style = MaterialTheme.typography.bodySmall)
                    if (tab != 2) Choices(listOf("全部记录","练习","考试"),mode) { mode = it; reset() }
                }
            }
            if (rows.isEmpty() && tab != 3) {
                item { GlassCard { Text("当前条件下没有记录，试试切换时间或题库范围。") } }
                return@LazyColumn
            }
            if (tab == 0 || tab == 2) {
                val exams = rows.count { it.record.isExamRecord }
                val scores = rows.mapNotNull { it.scoreRate }
                val calendar = rows.groupingBy { it.day }.eachCount()
                val streaks = calendar.keys.sorted().fold(mutableListOf<Int>()) { acc, day ->
                    if (day.minusDays(1) in calendar) acc[acc.lastIndex]++ else acc.add(1)
                    acc
                }
                item { GlassCard {
                    Text(rows.sumOf { it.duration }.span(),style = MaterialTheme.typography.headlineMedium)
                    Text("累计学习 · ${rows.size} 场",style = MaterialTheme.typography.bodySmall)
                    if (tab == 2) Values("考试" to "$exams 次","平均得分率" to scores.takeIf { it.isNotEmpty() }?.average().percent(),"最高得分率" to scores.maxOrNull().percent())
                    else Values("练习" to "${rows.size-exams} 次","考试" to "$exams 次","学习天数" to "${calendar.size} 天")
                    Values("累计作答" to "${answers.size} 次","正确率" to answers.accuracy().percent(),"平均用时" to answers.mean().sec())
                    Text("按保存记录统计，跨库仅计可归属用时。— 表示无有效数据。",style = MaterialTheme.typography.bodySmall)
                } }
                item { GlassCard {
                    Text(if (tab == 2) "考试趋势" else "学习趋势",style = MaterialTheme.typography.titleMedium)
                    Trend(rows,tab == 2,picked) { picked = if (picked == it) "" else it }
                } }
                if (tab == 0) item { GlassCard {
                    StudyCalendar(calendar,picked) { picked = if (picked == it) "" else it }
                    Values("累计学习" to "${calendar.size} 天","连续至今" to "${if(today in calendar) streaks.last() else 0} 天",
                        "最长连续" to "${streaks.maxOrNull() ?: 0} 天")
                } }
                val visible = rows.filter { picked.isEmpty() || it.day.toString() == picked }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${picked.ifEmpty { "学习记录" }} · ${visible.size} 场", Modifier.weight(1f),style = MaterialTheme.typography.titleMedium)
                        if (picked.isNotEmpty()) TextButton({ picked = "" }) { Text("显示全部") }
                    }
                }
                items(visible) { row -> GlassCard(contentPadding = 14.dp) {
                    val r = row.record
                    ReportLine(r.title.ifBlank { r.bankName } + if (row.whole) "" else " · 部分题库",
                        "${r.dateLabel()} · ${row.duration.span()} · ${row.answers.count { it.answered }} 题",
                        if (row.scoreRate != null) "得分 " + row.scoreRate.percent() else "正确 " + row.answers.accuracy().percent()) {
                        if (row.answers.isEmpty()) original(r.id) else sessionId = r.id
                    }
                } }
                return@LazyColumn
            }
            val timed = answers.filter { it.ms != null }
            val attempts = answers.groupBy { it.key }
            val misses = answers.filter { it.graded && !it.result.correct }
            val candidates: List<StudyKey>
            if (tab == 1) {
                val count = timed.groupingBy { bucket(it.ms!!) }.eachCount()
                item { GlassCard {
                    Text("单题作答用时",style = MaterialTheme.typography.titleLarge)
                    Values("平均" to timed.mean().sec(),"中位数" to timed.medianTime().sec(),"最长" to timed.maxOfOrNull { it.ms!! }.sec())
                    Text("已计时 ${timed.size} / ${answers.size} 次作答 · 仅统计有计时的已答题",style = MaterialTheme.typography.bodySmall)
                    buckets.forEachIndexed { i, label ->
                        val n = count[i] ?: 0
                        Row(Modifier.fillMaxWidth().height(42.dp).clickable { band = if (band == i) -1 else i; checked.clear() },
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(label,Modifier.width(106.dp),style = MaterialTheme.typography.bodyMedium)
                            LinearProgressIndicator(progress = { n.toFloat()/timed.size.coerceAtLeast(1) },modifier = Modifier.weight(1f).height(8.dp),
                                color = accent.copy(alpha = if (band < 0 || band == i) 1f else .32f))
                            Text("  $n 次 ›",style = MaterialTheme.typography.labelMedium)
                        }
                    }
                } }
                val medians = timed.groupBy { it.result.question.type }.mapValues { if(it.value.size >= 5) it.value.medianTime() else null }
                item { GlassCard {
                    Text("题型用时",style = MaterialTheme.typography.titleMedium)
                    timed.groupBy { it.result.question.type }.forEach { (type, entries) ->
                        Values(typeLabelForRecord(type) to "${entries.size} 次","平均" to entries.mean().sec(),"中位数" to entries.medianTime().sec())
                    }
                    Text("同题型满 5 次后，按中位用时区分快慢。",style = MaterialTheme.typography.bodySmall)
                } }
                item { Column {
                    Text("耗时排行 · ${buckets.getOrNull(band) ?: "全部用时"}",style = MaterialTheme.typography.titleMedium)
                    Choices(listOf("全部","答错","答对","慢且错","慢且对","快且错","快且对","反复耗时"),classification) { classification = it; checked.clear() }
                    Choices(listOf("单次最长","平均最长","累计最长","错误最多","最近作答"),sorting) { sorting = it }
                } }
                val filtered = timed.filter {
                    val median = medians[it.result.question.type]
                    (band < 0 || bucket(it.ms!!) == band) && when(classification) {
                        0 -> true
                        7 -> median != null && it.ms!! > median
                        else -> it.graded && it.result.correct == (classification % 2 == 0) &&
                            (classification <= 2 || median != null && (it.ms!! > median) == (classification <= 4))
                    }
                }.groupBy { it.key }.filterValues { classification != 7 || it.size >= 2 }
                fun rank(hits: List<Attempt>) = when(sorting) {
                    1 -> hits.mean()!!.toLong()
                    2 -> hits.sumOf { it.ms!! }
                    3 -> hits.count { it.graded && !it.result.correct }.toLong()
                    4 -> hits.first().record.timestamp
                    else -> hits.maxOf { it.ms!! }
                }
                candidates = filtered.keys.sortedByDescending { rank(filtered.getValue(it)) }
                item { train(candidates.take(5),"重练前 5 名".takeIf { candidates.size >= 5 } ?: "重练耗时题") }
                itemsIndexed(candidates) { i,k ->
                    val hits = filtered.getValue(k)
                    val hit = if (sorting == 4) hits.first() else hits.maxBy { it.ms!! }
                    GlassCard(contentPadding = 14.dp) {
                        ReportLine("${i+1}  ${hit.result.question.question}", "${hit.bankName} · ${hits.size} 次 · ${hit.outcome()}",
                            when(sorting) { 3 -> "${rank(hits)} 错"; 4 -> hit.ms.sec(); else -> rank(hits).sec() }) { profile = k }
                        TextButton({ original(hit.record.id,hit.position) }) { Text("查看原题 · ${hit.record.dateLabel()} ›") }
                    }
                }
            } else {
                val repeats = answers.repeatResults()
                val names = Quiz.banks.associateBy { it.id }
                fun section(k: StudyKey): String {
                    val bank = names[k.first]
                    val q = sources[k]?.question ?: attempts[k]?.firstOrNull()?.result?.question
                    val name = bank?.name ?: attempts[k]?.firstOrNull()?.bankName.orEmpty()
                    return when(group) {
                        1 -> name + " · " + (bank?.chapters?.find { it.id == q?.chapterId }?.title ?: "未分章节")
                        2 -> q?.type?.let { typeLabelForRecord(it) }.orEmpty()
                        else -> name
                    }
                }
                item { GlassCard {
                    Text("错后再答",style = MaterialTheme.typography.titleMedium)
                    Values("错题数" to "${misses.distinctBy { it.key }.size} 题","再答正确率" to repeats.accuracy().percent(),
                        "重复错误率" to repeats.accuracy()?.let { 100-it }.percent())
                    Text("统计所选时期内答错后下一次已判分的作答，共 ${repeats.size} 次。",style = MaterialTheme.typography.bodySmall)
                } }
                item { Column {
                    Text("表现对比",style = MaterialTheme.typography.titleMedium)
                    Choices(listOf("题库","章节","题型"),group) { group = it; segment = ""; checked.clear() }
                } }
                val parts = answers.groupBy { section(it.key) }.entries.sortedBy { it.value.accuracy() ?: 101.0 }
                items(parts) { (name,hits) -> GlassCard(contentPadding = 12.dp) {
                    ReportLine(if (segment == name) "✓ $name" else name,"作答 ${hits.size} 次 · 错 ${hits.count { it.graded && !it.result.correct }} 次",hits.accuracy().percent()) {
                        segment = if (segment == name) "" else name; checked.clear()
                    }
                } }
                item { Column {
                    Text(segment.ifEmpty { "题目明细" },style = MaterialTheme.typography.titleMedium)
                    Choices(listOf("高频错题","连续答错","错后仍错","收藏错题","全部题目"),if (category < 0) weak else -1) { weak = it; category = -1; checked.clear() }
                    Choices(categories,category) { category = it; checked.clear() }
                    if (category >= 0) Text("按当前题目状态列出，作答数据依照上方筛选。",style = MaterialTheme.typography.bodySmall)
                } }
                val wrongCounts = misses.groupingBy { it.key }.eachCount()
                val stars = Quiz.favoriteQuestions.map { it.bankId to it.question.id }.toSet()
                val base = if (category >= 0) groups[category] else when (weak) {
                    1 -> attempts.filterValues { hits -> hits.filter { it.graded }.take(2).count { !it.result.correct } == 2 }.keys
                    2 -> repeats.filter { !it.result.correct }.map { it.key }.toSet()
                    3 -> stars.intersect(wrongCounts.keys)
                    4 -> sources.keys
                    else -> wrongCounts.keys
                }
                candidates = base.filter { segment.isEmpty() || section(it) == segment }.sortedByDescending { wrongCounts[it] ?: 0 }
                stickyHeader {
                    Surface(Modifier.fillMaxWidth(),color = MaterialTheme.colorScheme.background) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            train(checked.ifEmpty { candidates.take(20) },if (checked.isEmpty()) "专项练习" else "练习所选")
                            if (checked.isNotEmpty()) TextButton({ checked.clear() }) { Text("清空选择") }
                        }
                    }
                }
                items(candidates) { k ->
                    val hits = attempts[k].orEmpty()
                    GlassCard(contentPadding = 12.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (k in sources) Checkbox(k in checked,{ if(it) checked.add(k) else checked.remove(k) })
                            ReportLine(sources[k]?.question?.question ?: hits.firstOrNull()?.result?.question?.question.orEmpty(),
                                "${sources[k]?.bankName.orEmpty()} · 作答 ${hits.size} 次 · 错 ${wrongCounts[k] ?: 0} 次",hits.accuracy().percent()) { profile = k }
                        }
                    }
                }
            }
            if (candidates.isEmpty()) item { GlassCard { Text("当前条件下没有匹配的题目") } }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudyCardHeader(
    bank: String?, questionId: String,
    trailing: @Composable () -> Unit = {},
    labels: @Composable () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val narrow = maxWidth.value / androidx.compose.ui.platform.LocalDensity.current.fontScale < 320f
        @Composable fun Tags(modifier: Modifier) {
            FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) { labels() }
        }
        @Composable fun Actions() {
            NoteLink(bank, questionId)
            HistoryLink(bank, questionId)
            trailing()
        }
        if (narrow) {
            Column {
                Tags(Modifier.fillMaxWidth())
                Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) { Actions() }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Tags(Modifier.weight(1f))
                Actions()
            }
        }
    }
}

@Composable
private fun HistoryAction(open: () -> Unit) {
    TextButton(onClick = open, contentPadding = PaddingValues(horizontal = 8.dp)) {
        Text("学习档案 ›", style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun HistoryLink(bank: String?, questionId: String) {
    if (bank.isNullOrBlank()) return
    var open by remember { mutableStateOf(false) }
    HistoryAction { open = true }
    if (!open) return
    val hits = remember(bank, questionId, Quiz.studyRecords.toList()) {
        studySessions(Quiz.studyRecords, setOf(bank), setOf(bank to questionId), false)
            .flatMap { it.answers }.filter { it.answered }
    }
    AlertDialog(onDismissRequest = { open = false }, title = { Text("单题学习档案") }, text = {
        Column {
            Values("作答" to "${hits.size} 次","正确率" to hits.accuracy().percent(),"平均" to hits.mean().sec())
            NoteLink(bank, questionId, expanded = true)
            if (hits.isEmpty()) Text("暂无保留的作答记录")
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(hits) { h ->
                    var expanded by remember { mutableStateOf(false) }
                    ReportLine(h.record.dateLabel(),"${h.record.source} · ${h.outcome()}",h.ms.sec()) { expanded = !expanded }
                    if (expanded) Text("作答  ${(h.result.userAnswer+h.result.userBlankAnswers).joinToString(" / ")}\n答案  ${h.result.answerText}")
                }
            }
        }
    }, confirmButton = { TextButton({ open = false }) { Text("关闭") } })
}
