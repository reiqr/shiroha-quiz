package com.yiqiu.shirohaquiz.ai

import com.yiqiu.shirohaquiz.importer.assets.QuestionImageMarker
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.importer.parser.AnswerParser
import com.yiqiu.shirohaquiz.importer.parser.ParsedAnswerEntry
import com.yiqiu.shirohaquiz.importer.parser.QuizImportParser
import com.yiqiu.shirohaquiz.importer.parser.SectionTitleParser
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Store offsets only. The current request never contains the entire preview. */
internal class RefactorSegments private constructor(
    private val source: String,
    private val ranges: List<IntRange>,
    private val chapters: Map<Int, String>,
    private val answers: String,
    private val limit: Int
) {
    val size get() = ranges.size
    internal fun body(index: Int) = source.substring(ranges[index])

    companion object {
        private val questionStart = Regex("""^(?:第\s*)?(\d{1,6})\s*(?:题)?[.．、:：）)]|^[【\[](\d{1,6})[】\]]""")
        private val material = Regex("""^(?:[一二三四五六七八九十\d]+[.、．])?\s*(?:共用|共享|阅读(?:下列|以下|材料|理解)|根据(?:下列|以下)材料|完[形型]填空|材料题|材料[:：]|Cloze\b)""", RegexOption.IGNORE_CASE)
        private val answerHeading = Regex("""^(?:参考答案|答案区|答案|集中答案|答案与解析|参考答案与解析|答案解析)[:：]?$""")
        private val chapter = Regex("""^第[一二三四五六七八九十百\d]+[卷章节部分]""")
        private val atomicBlocks = Regex("""```[\s\S]*?(?:```|$)|~~~[\s\S]*?(?:~~~|$)|\$\$[\s\S]*?(?:\$\$|$)|\\\[[\s\S]*?(?:\\\]|$)|【DOCX表格开始】[\s\S]*?(?:【DOCX表格结束】|$)""")

        fun plan(raw: String, answerText: String, maxChars: Int): RefactorSegments {
            val limit = minOf(45_000, maxChars)
            val target = minOf(15_000, limit)
            val ranges = mutableListOf<IntRange>()
            val atoms = atomicBlocks.findAll(raw).iterator()
            var atom = if (atoms.hasNext()) atoms.next().range else null
            val titles = mutableMapOf<Int, String>()
            var start = 0
            var lastBoundary = 0
            var hasBody = false
            var shared = false
            var end = raw.length
            var answers = answerText
            fun emit(offset: Int) {
                require(offset > start && offset - start <= limit) {
                    "原文第 ${start + 1} 字附近没有安全切分点，请单独处理该题或共用材料。"
                }
                require(ranges.size < 500) { "自动分段超过 500 段，请缩小范围。" }
                ranges += start until offset
                start = offset
            }
            var offset = 0
            while (offset < raw.length) {
                val next = raw.indexOf('\n', offset).let { if (it < 0) raw.length else it + 1 }
                val line = raw.substring(offset, next).trim()
                while (atom != null && offset > atom.last) atom = if (atoms.hasNext()) atoms.next().range else null
                if (line.isNotEmpty() && (atom == null || offset < atom.first)) {
                    if (answerHeading.matches(line) && hasBody) {
                        val tail = raw.substring(next)
                        require(answerText.isBlank() && tail.isNotBlank() && !Regex("""(?m)^\s*[A-H][.、．]""").containsMatchIn(tail)) {
                            "第 ${offset + 1} 字附近答案区与题目交错，请先分开题目和答案。"
                        }
                        answers = tail
                        end = offset
                        break
                    }
                    val group = material.containsMatchIn(line)
                    val isChapter = chapter.containsMatchIn(line) && line.length <= 80
                    if (isChapter) titles[offset] = line
                    val heading = isChapter || SectionTitleParser.parse(line)?.forcedType != null
                    if (group || heading || (!shared && questionStart.containsMatchIn(line))) {
                        if (hasBody && offset > start) {
                            if (offset - start > target && lastBoundary > start) emit(lastBoundary)
                            if (heading || group || offset - start >= target) emit(offset)
                            lastBoundary = offset
                        }
                        if (heading || group) shared = group
                        hasBody = !heading || group
                    } else if (!heading) hasBody = true
                }
                offset = next
            }
            if (end - start > target && lastBoundary > start) emit(lastBoundary)
            if (end > start) emit(end)
            require(ranges.isNotEmpty()) { "没有可分段的题目。" }
            return RefactorSegments(raw, ranges, titles, answers, limit)
        }
    }

    suspend fun run(
        progress: (Int, Int, Int) -> Unit,
        request: suspend (String) -> AiRefactorResult
    ): AiRefactorResult {
        val rows = mutableListOf<Question>()
        val notes = mutableListOf<String>()
        var total = size
        var completed = 0
        var title = ""
        suspend fun parsePart(text: String, depth: Int) {
            currentCoroutineContext().ensureActive()
            progress(completed + 1, total, rows.size)
            val response = try {
                request(text)
            } catch (error: InvalidRefactorOutput) {
                null
            }
            currentCoroutineContext().ensureActive()
            val parsed = when {
                response == null -> emptyList()
                response.structuredUsable -> response.questions
                !response.cleanedText.isNullOrBlank() -> QuizImportParser.parseStandardText(response.cleanedText).questions
                else -> emptyList()
            }
            var owner = ""
            val expectedImages = mutableListOf<Pair<String, String>>()
            text.lineSequence().forEach { line ->
                val match = questionStart.find(line.trimStart())
                if (match != null) owner = match.groupValues.drop(1).first { it.isNotEmpty() }
                QuestionImageMarker.rangesIn(line).forEach { range ->
                    expectedImages += owner to QuestionImageMarker.markerId(line.substring(range)).orEmpty()
                }
            }
            val actual = parsed.flatMap { q ->
                val body = q.question + "\n" + q.options.joinToString("\n") { it.text } + "\n" + q.analysis
                QuestionImageMarker.rangesIn(body).map { q.number to QuestionImageMarker.markerId(body.substring(it)).orEmpty() }
            }
            val imagesValid = expectedImages.size == actual.size && expectedImages.zip(actual).all { (before, after) ->
                before.second == after.second && (before.first.isEmpty() || before.first == after.first)
            }
            if (parsed.isEmpty() || !imagesValid) {
                require(depth < 2 && text.length > 1000) { "第 ${completed + 1} 段题目或图片校验失败，原预览已保留。" }
                val split = plan(text, "", minOf(limit, (text.length + 1) / 2))
                require(split.size > 1 && total + split.size - 1 <= 500) { "无法继续安全分段，请人工核对。" }
                total += split.size - 1
                for (i in 0 until split.size) parsePart(split.body(i), depth + 1)
                return
            }
            for (row in parsed) {
                rows += if (title.isNotEmpty() && row.importChapterTitle.isEmpty()) row.copy(importChapterTitle = title) else row
            }
            response?.notes?.forEach { notes += "第 ${completed + 1} 段：$it" }
            completed++
        }
        for (i in ranges.indices) {
            chapters[ranges[i].first]?.let { title = it }
            parsePart(body(i), 0)
        }
        val result = if (answers.isBlank()) rows else {
            val entries = AnswerParser.parse(answers)
            if (entries.isEmpty()) notes += "独立答案区无法可靠识别，请人工核对。"
            bindAnswers(rows, entries, notes)
        }
        return AiRefactorResult("direct_questions", null, null, result,
            listOf("已完成 $completed 段，共 ${result.size} 题。") + notes, structuredUsable = true)
    }
}

internal class InvalidRefactorOutput(message: String) : IllegalStateException(message)

internal fun bindAnswers(rows: List<Question>, entries: List<ParsedAnswerEntry>, notes: MutableList<String>): List<Question> {
    val byNumber = rows.indices.groupBy { rows[it].number }
    val matched = mutableMapOf<Int, MutableList<ParsedAnswerEntry>>()
    for (entry in entries) {
        val matches = byNumber[entry.number].orEmpty().filter { i ->
            val q = rows[i]
            (entry.type == null || q.type == entry.type) &&
                (entry.category.isBlank() || q.category == entry.category || q.importChapterTitle == entry.category)
        }
        if (matches.size != 1) notes += "第 ${entry.number} 题答案归属不明确，未自动填写。"
        else matched.getOrPut(matches.single()) { mutableListOf() }.add(entry)
    }
    return rows.mapIndexed { i, q ->
        val candidates = matched[i] ?: return@mapIndexed q
        val entry = candidates.singleOrNull()
        if (entry == null) {
            notes += "第 ${q.number} 题有多条答案，未自动填写。"
            return@mapIndexed q
        }
        val choice = q.type == QuestionType.SINGLE || q.type == QuestionType.MULTIPLE
        val answer = if (choice) entry.answer.map { it.uppercase() } else entry.answer
        if (choice && (answer.any { key -> q.options.none { it.key == key } } ||
                q.type == QuestionType.SINGLE && answer.size != 1)) {
            notes += "第 ${q.number} 题答案与选项不匹配，请人工核对。"
            return@mapIndexed q
        }
        if (q.answer.isNotEmpty() && answer.isNotEmpty() && q.answer != answer) {
            notes += "第 ${q.number} 题答案冲突，已保留原值。"
            return@mapIndexed q
        }
        if (q.analysis.isNotBlank() && entry.analysis.isNotBlank() && q.analysis != entry.analysis) {
            notes += "第 ${q.number} 题解析冲突，已保留原解析。"
        }
        q.copy(answer = q.answer.ifEmpty { answer }, analysis = q.analysis.ifBlank { entry.analysis })
    }
}
