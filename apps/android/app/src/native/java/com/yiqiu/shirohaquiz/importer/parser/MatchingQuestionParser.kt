package com.yiqiu.shirohaquiz.importer.parser

import com.yiqiu.shirohaquiz.importer.model.*
import java.util.UUID

internal object MatchingQuestionParser {
    private val heading = Regex("""^(?:[一二三四五六七八九十]+[、.]\s*)?[\[(]?\s*(?:第?\s*\d+\s*[-~至—]\s*(\d+)\s*题\s*)?(?:共用备选答案|(?:以下各题)?共用选项|B\s*1?\s*型题|配伍选择题)\s*[]):.]?$""", RegexOption.IGNORE_CASE)
    private val choice = Regex("""(?:^|\s)([A-H])[.、)]\s*""")
    private val child = Regex("""^(?:(\d+)\s*[.、)]|\[(\d+)])\s*(.*)$""")
    private val answer = Regex("""\[?(?:正确|参考)?答案]?\s*:?\s*([A-H])\b""", RegexOption.IGNORE_CASE)
    private val explanation = Regex("""(?:\[(?:答案解析|解析)]\s*:?|(?:答案解析|解析)\s*:)\s*""")
    private val common = Regex("""^\[?(?:共用|公共)解析]?\s*:?\s*""")

    // Only a leading option block is unowned. Never borrow an ordinary question's options.
    fun startsWithOptions(text: String) = text.trimStart().let {
        it.length >= 2 && it[0] == 'A' && it[1] in ".、)"
    }

    fun parse(text: String): List<Question>? {
        val lines = text.lines().map { it.trim() }
        val implicitStart = if (startsWithOptions(text)) lines.indexOfFirst { it.isNotBlank() } else -1
        if (implicitStart < 0 && lines.none { heading.matches(it) }) return null
        val output = mutableListOf<Question>()
        var start = 0
        var i = 0
        fun ordinary(end: Int) {
            val raw = lines.subList(start, end).joinToString("\n")
            if (raw.isNotBlank()) output += QuizImportParser.parseOrdinary(raw).questions
        }
        while (i < lines.size) {
            val title = heading.matchEntire(lines[i])
            val implicit = i == implicitStart
            if (title == null && !implicit) { i++; continue }
            ordinary(i)
            var last = title?.groupValues?.get(1)?.toIntOrNull()
            if (!implicit) i++
            while (i < lines.size && (lines[i].isBlank() || heading.matches(lines[i]))) {
                last = heading.matchEntire(lines[i])?.groupValues?.get(1)?.toIntOrNull() ?: last
                i++
            }
            val options = mutableListOf<Option>()
            while (i < lines.size) {
                val line = lines[i]
                if (line.isBlank()) { i++; continue }
                val marks = choice.findAll(line).toList()
                if (marks.firstOrNull()?.range?.first != 0) break
                marks.forEachIndexed { n, m ->
                    options += Option(m.groupValues[1], line.substring(m.range.last + 1,
                        marks.getOrNull(n + 1)?.range?.first ?: line.length).trim())
                }
                i++
            }
            val id = UUID.randomUUID().toString()
            val group = mutableListOf<Question>()
            var shared = ""
            while (i < lines.size) {
                if (lines[i].isBlank()) { i++; continue }
                if (common.containsMatchIn(lines[i])) {
                    shared = common.replaceFirst(lines[i++], "").trim()
                    continue
                }
                val m = child.matchEntire(lines[i]) ?: break
                val number = m.groupValues[1].ifEmpty { m.groupValues[2] }
                if (last != null && (number.toIntOrNull() ?: break) > last) break
                val body = StringBuilder(m.groupValues[3])
                var j = i + 1
                while (j < lines.size && !child.matches(lines[j]) && !heading.matches(lines[j]) &&
                    !common.containsMatchIn(lines[j]) && choice.find(lines[j])?.range?.first != 0 &&
                    !lines[j].endsWith("题型") && !lines[j].endsWith("选择题") &&
                    SectionTitleParser.parse(lines[j])?.forcedType == null) {
                    body.append('\n').append(lines[j++])
                }
                if (j < lines.size && choice.find(lines[j])?.range?.first == 0) break
                val parts = explanation.split(body, 2)
                val key = answer.find(parts.first())
                group += Question(number = number, type = QuestionType.SINGLE,
                    question = parts.first().take(key?.range?.first ?: parts.first().length).trim(),
                    options = options, answer = listOfNotNull(key?.groupValues?.get(1)?.uppercase()),
                    analysis = parts.getOrNull(1).orEmpty().trim(), matchingGroupId = id)
                i = j
            }
            if (group.isEmpty()) return null
            if (implicit) {
                if (options.size !in 2..8 || options.withIndex().any { (index, option) ->
                        option.key != ('A' + index).toString() || option.text.isBlank()
                    } || group.size < 2 || group.any { it.question.isBlank() } ||
                    group.zipWithNext().any { (a, b) ->
                        val n = a.number.toIntOrNull()
                        n == null || b.number.toIntOrNull() != n + 1
                    }) return null
            }
            output += group.map { it.copy(commonAnalysis = shared) }
            start = i
        }
        ordinary(lines.size)
        return output
    }
}
