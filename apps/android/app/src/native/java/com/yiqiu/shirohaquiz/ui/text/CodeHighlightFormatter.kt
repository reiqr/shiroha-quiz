package com.yiqiu.shirohaquiz.ui.text

import com.yiqiu.shirohaquiz.importer.assets.QuestionImageMarker
import com.yiqiu.shirohaquiz.importer.model.OptionPictures

/** 富文本切分结果：普通文本片段走原有 MathText，代码片段走等宽高亮展示。 */
sealed class CodeTextSegment {
    data class Prose(val text: String) : CodeTextSegment()
    data class Code(val code: String, val language: String = "java") : CodeTextSegment()
}

/** 语法着色 token 类别。 */
enum class CodeTokenKind { KEYWORD, STRING, CHAR, NUMBER, COMMENT, ANNOTATION }

/** 原文中的一段着色 token 区间 [start, end)。 */
data class CodeTokenSpan(val start: Int, val end: Int, val kind: CodeTokenKind)

/**
 * 高亮仅返回原文区间。语法错误与空白可能就是考点。
 */
object CodeHighlightFormatter {

    val JAVA_CPP_KEYWORDS: Set<String> = setOf(
        "abstract", "assert", "auto", "bool", "boolean", "break", "byte", "case", "catch", "char",
        "class", "const", "constexpr", "continue", "default", "delete", "do", "double", "else",
        "enum", "explicit", "extends", "extern", "false", "final", "finally", "float", "for",
        "friend", "goto", "if", "implements", "import", "inline", "instanceof", "int", "interface",
        "long", "mutable", "namespace", "native", "new", "noexcept", "null", "nullptr", "operator",
        "override", "package", "private", "protected", "public", "register", "return", "short",
        "signed", "sizeof", "static", "strictfp", "struct", "super", "switch", "template", "this",
        "throw", "throws", "transient", "true", "try", "typedef", "typename", "union", "unsigned",
        "using", "var", "virtual", "void", "volatile", "while"
    )

    val PYTHON_KEYWORDS: Set<String> = setOf(
        "and", "as", "assert", "async", "await", "break", "class", "continue", "def", "del",
        "elif", "else", "except", "False", "finally", "for", "from", "global", "if", "import",
        "in", "is", "lambda", "None", "nonlocal", "not", "or", "pass", "raise", "return", "True",
        "try", "while", "with", "yield"
    )

    val SQL_KEYWORDS: Set<String> = setOf(
        "SELECT", "FROM", "WHERE", "INSERT", "INTO", "VALUES", "UPDATE", "SET", "DELETE", "JOIN",
        "INNER", "LEFT", "RIGHT", "FULL", "OUTER", "CROSS", "ON", "GROUP", "BY", "ORDER", "ASC",
        "DESC", "HAVING", "LIMIT", "OFFSET", "AS", "AND", "OR", "NOT", "NULL", "IS", "IN", "LIKE",
        "BETWEEN", "CREATE", "TABLE", "DROP", "ALTER", "INDEX", "PRIMARY", "KEY", "FOREIGN",
        "REFERENCES", "DISTINCT", "UNION", "ALL", "CASE", "WHEN", "THEN", "ELSE", "END", "COUNT",
        "SUM", "AVG", "MIN", "MAX", "EXISTS"
    )

    private val TRAILING_CJK_PREFIXES = listOf(
        "请问", "下面", "下列", "则", "已知", "上述", "以上", "这段", "程序输出", "最终", "用该", "执行", "以下"
    )
    private val STMT_HINTS = listOf(
        "System.", "printf(", "scanf(", "std::", "cout", "cin", "public ", "private ", "class ",
        "struct ", "#include", "int ", "String ", "boolean ", "bool ", "float ", "char ", "double ",
        "long ", "short ", "byte ", "return ", "void ", "import ", "i++", "x++", "->"
    )

    private val START_PATTERNS = listOf(
        Regex("""#include\s*(?:<[^>\r\n]+>|"[^"\r\n]+")"""),
        Regex("""(?:(?:public|private|protected|abstract|final|static)\s+)*(?:class|interface|struct)\s+[A-Za-z_${'$'}][\w${'$'}]*"""),
        Regex("""(?:(?:public|private|protected|abstract|final|static|synchronized|inline|virtual|const)\s+)+[A-Za-z_${'$'}][\w${'$'}]*(?:\s*\[\s*\])*\s+[A-Za-z_${'$'}][\w${'$'}]*\s*\("""),
        Regex("""(?:void|int|boolean|bool|double|float|char|long|short|byte|String)\s+[A-Za-z_${'$'}][\w${'$'}]*\s*\([^)]*\)\s*\{"""),
        Regex("""import\s+(?:java|javax)\."""),
        Regex("""(?:int|long|short|byte|float|double|char|boolean|bool|String|StringBuilder|StringBuffer|Object|var)\s*(?:\[\s*\]\s*)*[A-Za-z_${'$'}][\w${'$'}]*\s*(?:\[\s*\]\s*)*="""),
        Regex("""(?:for|while|switch|if)\s*\(""")
    )

    private val FENCE_LINE_RE = Regex("""(?m)^[ \t]*(`{3,}|~{3,})[ \t]*([A-Za-z0-9_.+#-]*)[ \t]*$""")
    private val BLOCK_HEAD_RE = Regex(
        """(?:class|interface|struct)\s+\w|\b(?:void|int|bool|boolean|double|float|char|long|short|byte|String)\s+\w+\s*\(|\b(?:if|for|while|switch)\s*\(|\bcatch\s*\(|\btry\s*\{"""
    )
    private val EN_PROSE_SUFFIX_RE = Regex("""(?:What|Which|How|Why|Select|Choose|The result|Please)\b""")
    private val CPP_HINT_RE = Regex("""#include\b|std::|->|printf\s*\(|scanf\s*\(""")
    private val PROTECTED_TOKEN_RE = Regex(
        """\[\[SHIROHA_IMAGE:[^\]\n]+\]\]|\[?【SHIROHA_IMAGE:[^】\n]+】\]?|!\[[^\]]{0,120}\]\(data:image/[^)]+\)|\[\[DOCX_IMAGE_\d+\]\]|【DOCX图片\d+[^】\n]*】|【DOCX表格开始】[\s\S]*?【DOCX表格结束】|【DOCX公式OMML(?::|：)?[^】\n]*】"""
    )
    private val BARE_LATEX_HINT_RE = Regex(
        """\\(?:frac|sqrt|sum|prod|int|lim|alpha|beta|gamma|delta|theta|lambda|mu|sigma|omega|pi|times|cdot|div|pm|mp|leq|geq|neq|approx|sim|to|rightarrow|leftarrow|infty|left|right|begin|end|text|overline|vec|hat|bar|partial|nabla|ldots|dots)\b|\^\{|_\{"""
    )
    private val PLAIN_WORDS_STRIP_RE = Regex(""""(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|//[^\n]*|/\*[\s\S]*?\*/""")
    private val ASCII_WORD_RE = Regex("""[A-Za-z]+""")
    private const val MAX_INLINE_STRING_LENGTH = 400

    fun containsBareLatex(text: String): Boolean = BARE_LATEX_HINT_RE.containsMatchIn(text)

    /** 题干 / 选项切分：显式围栏优先，保留代码原文。 */
    fun splitSegments(rawText: String, autoDetect: Boolean = true): List<CodeTextSegment> =
        splitFenceSegments(rawText, autoDetect = autoDetect)

    /** 解析 / AI 回复切分：绝不自动识别或重排，显式围栏保留原始空白与缩进。 */
    fun splitAnalysisSegments(rawText: String): List<CodeTextSegment> =
        splitFenceSegments(rawText, autoDetect = false)

    /** 返回代码卡片内的语法高亮区间（按语言支持 Java/C/C++、Python、SQL）。 */
    fun findCodeHighlights(code: String, language: String = "java"): List<CodeTokenSpan> {
        if (code.isEmpty()) return emptyList()
        val lang = language.trim().lowercase()
        if (lang == "text" || lang == "txt" || lang == "csv" || lang == "md" || lang == "markdown") {
            return emptyList()
        }
        val isPy = lang == "python" || lang == "py"
        val isSql = lang == "sql"
        val spans = ArrayList<CodeTokenSpan>()
        val n = code.length
        var i = 0
        while (i < n) {
            val ch = code[i]
            when {
                isPy && ch == '#' -> {
                    val end = code.indexOf('\n', i).let { if (it < 0) n else it }
                    spans.add(CodeTokenSpan(i, end, CodeTokenKind.COMMENT))
                    i = end
                }
                isSql && ch == '-' && i + 1 < n && code[i + 1] == '-' -> {
                    val end = code.indexOf('\n', i).let { if (it < 0) n else it }
                    spans.add(CodeTokenSpan(i, end, CodeTokenKind.COMMENT))
                    i = end
                }
                !isPy && ch == '/' && i + 1 < n && code[i + 1] == '/' -> {
                    val end = code.indexOf('\n', i).let { if (it < 0) n else it }
                    spans.add(CodeTokenSpan(i, end, CodeTokenKind.COMMENT))
                    i = end
                }
                !isPy && ch == '/' && i + 1 < n && code[i + 1] == '*' -> {
                    val close = code.indexOf("*/", i + 2)
                    val end = if (close < 0) n else close + 2
                    spans.add(CodeTokenSpan(i, end, CodeTokenKind.COMMENT))
                    i = end
                }
                ch == '"' || ch == '\'' -> {
                    val quote = ch
                    var j = i + 1
                    while (j < n) {
                        if (code[j] == '\\') { j += 2; continue }
                        if (code[j] == quote) { j++; break }
                        j++
                    }
                    j = j.coerceAtMost(n)
                    spans.add(CodeTokenSpan(i, j, if (quote == '"') CodeTokenKind.STRING else CodeTokenKind.CHAR))
                    i = j
                }
                !isPy && !isSql && ch == '#' && i + 1 < n && isIdentStart(code[i + 1]) -> {
                    var j = i + 2
                    while (j < n && isIdentPart(code[j])) j++
                    spans.add(CodeTokenSpan(i, j, CodeTokenKind.ANNOTATION))
                    i = j
                }
                !isSql && ch == '@' && i + 1 < n && isIdentStart(code[i + 1]) -> {
                    var j = i + 2
                    while (j < n && isIdentPart(code[j])) j++
                    spans.add(CodeTokenSpan(i, j, CodeTokenKind.ANNOTATION))
                    i = j
                }
                isAsciiDigit(ch) && (i == 0 || !isIdentPart(code[i - 1])) -> {
                    var j = i + 1
                    while (j < n && (isAsciiAlnum(code[j]) || (code[j] == '.' && j + 1 < n && isAsciiDigit(code[j + 1])))) j++
                    spans.add(CodeTokenSpan(i, j, CodeTokenKind.NUMBER))
                    i = j
                }
                isIdentStart(ch) -> {
                    var j = i + 1
                    while (j < n && isIdentPart(code[j])) j++
                    val word = code.substring(i, j)
                    val hit = when {
                        isPy -> word in PYTHON_KEYWORDS
                        isSql -> word.uppercase() in SQL_KEYWORDS
                        else -> word in JAVA_CPP_KEYWORDS
                    }
                    if (hit) spans.add(CodeTokenSpan(i, j, CodeTokenKind.KEYWORD))
                    i = j
                }
                else -> i++
            }
        }
        return spans
    }

    /** 说明文字原位着色区间（不增删任何字符，避开 https:// 等 URL）。 */
    fun findInlineCodeHighlights(text: String): List<CodeTokenSpan> {
        val spans = ArrayList<CodeTokenSpan>()
        val n = text.length
        var i = 0
        while (i < n) {
            val ch = text[i]
            when {
                ch == '/' && i + 1 < n && text[i + 1] == '/' -> {
                    val prev = text.getOrNull(i - 1)
                    if (prev == null || prev.isWhitespace() || prev == '(' || prev == '（') {
                        val end = text.indexOf('\n', i).let { if (it < 0) n else it }
                        spans.add(CodeTokenSpan(i, end, CodeTokenKind.COMMENT))
                        i = end
                    } else {
                        i++
                    }
                }
                ch == '/' && i + 1 < n && text[i + 1] == '*' -> {
                    val close = text.indexOf("*/", i + 2)
                    if (close >= 0) {
                        spans.add(CodeTokenSpan(i, close + 2, CodeTokenKind.COMMENT))
                        i = close + 2
                    } else {
                        i++
                    }
                }
                ch == '"' -> {
                    var j = i + 1
                    while (j < n && text[j] != '\n') {
                        if (text[j] == '\\') { j += 2; continue }
                        if (text[j] == '"') break
                        j++
                    }
                    if (j < n && text[j] == '"' && j - i <= MAX_INLINE_STRING_LENGTH) {
                        spans.add(CodeTokenSpan(i, j + 1, CodeTokenKind.STRING))
                        i = j + 1
                    } else {
                        i++
                    }
                }
                ch == '\'' -> {
                    var j = i + 1
                    if (j < n && text[j] == '\\') j += 2 else if (j < n) j++
                    if (j < n && text[j] == '\'' && j - i <= 8) {
                        spans.add(CodeTokenSpan(i, j + 1, CodeTokenKind.CHAR))
                        i = j + 1
                    } else {
                        i++
                    }
                }
                ch == '@' && i + 1 < n && isIdentStart(text[i + 1]) &&
                    (i == 0 || text[i - 1].isWhitespace() || text[i - 1] in setOf('(', '（', '{')) -> {
                    var j = i + 2
                    while (j < n && isIdentPart(text[j])) j++
                    spans.add(CodeTokenSpan(i, j, CodeTokenKind.ANNOTATION))
                    i = j
                }
                ch == '#' && text.startsWith("#include", i) &&
                    (i == 0 || text[i - 1].isWhitespace() || text[i - 1] in setOf('(', '（')) -> {
                    spans.add(CodeTokenSpan(i, i + 8, CodeTokenKind.ANNOTATION))
                    i += 8
                }
                isIdentStart(ch) -> {
                    var j = i + 1
                    while (j < n && isIdentPart(text[j])) j++
                    if (text.substring(i, j) in JAVA_CPP_KEYWORDS) {
                        spans.add(CodeTokenSpan(i, j, CodeTokenKind.KEYWORD))
                    }
                    i = j
                }
                else -> i++
            }
        }
        val urls = Regex("""(?i)https?://[^\s，。；）]+""").findAll(text).map { it.range }.toList()
        return spans.filterNot { span -> urls.any { it.first < span.end && it.last >= span.start } }
    }

    private fun hasAmbiguousSingleLineSyntax(code: String): Boolean {
        if (code.indexOf('\n') >= 0) return false
        var i = 0
        val n = code.length
        while (i < n) {
            val ch = code[i]
            if (ch == '"' || ch == '\'') {
                i++
                while (i < n) {
                    if (code[i] == '\\') { i += 2; continue }
                    if (code[i] == ch) { i++; break }
                    i++
                }
                continue
            }
            if (ch == '/' && i + 1 < n && code[i + 1] == '/') {
                val prev = code.getOrNull(i - 1)
                if (prev != ':') return true
            }
            if (ch == '/' && i + 1 < n && code[i + 1] == '*') {
                val close = code.indexOf("*/", i + 2)
                if (close < 0) return true
                i = close + 2
                continue
            }
            if (ch == '#' && code.startsWith("#define", i)) return true
            i++
        }
        return false
    }

    private fun splitFenceSegments(rawText: String, autoDetect: Boolean): List<CodeTextSegment> {
        val out = mutableListOf<CodeTextSegment>()
        val lines = FENCE_LINE_RE.findAll(rawText).iterator()
        var start = 0
        while (lines.hasNext()) {
            val open = lines.next()
            val marker = open.groupValues[1]
            while (lines.hasNext()) {
                val close = lines.next()
                if (close.groupValues[2].isNotEmpty() || !close.groupValues[1].startsWith(marker)) continue
                val before = rawText.substring(start, open.range.first).removeSuffix("\n").removeSuffix("\r")
                out.addAll(parsePlainSegments(before, autoDetect))
                val code = rawText.substring(open.range.last + 1, close.range.first)
                    .removePrefix("\r").removePrefix("\n").removeSuffix("\n").removeSuffix("\r")
                out.add(CodeTextSegment.Code(code, open.groupValues[2].lowercase().ifBlank { guessLanguage(code) }))
                start = close.range.last + 1
                if (rawText.getOrNull(start) == '\r') start++
                if (rawText.getOrNull(start) == '\n') start++
                break
            }
        }
        out.addAll(parsePlainSegments(rawText.substring(start), autoDetect))
        return out
    }

    private fun parsePlainSegments(text: String, autoDetect: Boolean): List<CodeTextSegment> {
        if (text.isEmpty()) return emptyList()
        if (!autoDetect || text.isBlank()) {
            return if (text.isBlank()) emptyList() else listOf(CodeTextSegment.Prose(text))
        }
        val protectedRanges = collectProtectedRanges(text)
        val gaps = ArrayList<Triple<Int, Int, Boolean>>()
        var cur = 0
        for (r in protectedRanges) {
            if (r.first > cur) gaps.add(Triple(cur, r.first, false))
            gaps.add(Triple(r.first, r.last + 1, true))
            cur = r.last + 1
        }
        if (cur < text.length) gaps.add(Triple(cur, text.length, false))

        val rawSegs = ArrayList<CodeTextSegment>()
        for ((gs, ge, isProtected) in gaps) {
            val slice = text.substring(gs, ge)
            if (isProtected) {
                rawSegs.add(CodeTextSegment.Prose(slice))
                continue
            }
            val spans = findCodeSpansInGap(slice)
            if (spans.isEmpty()) {
                rawSegs.add(CodeTextSegment.Prose(slice))
                continue
            }
            var last = 0
            for ((s, e) in spans) {
                if (s > last) rawSegs.add(CodeTextSegment.Prose(slice.substring(last, s)))
                val code = slice.substring(s, e)
                rawSegs.add(CodeTextSegment.Code(code, guessLanguage(code)))
                last = e
            }
            if (last < slice.length) rawSegs.add(CodeTextSegment.Prose(slice.substring(last)))
        }

        val merged = ArrayList<CodeTextSegment>()
        for (seg in rawSegs) {
            if (seg is CodeTextSegment.Prose && merged.isNotEmpty() && merged.last() is CodeTextSegment.Prose) {
                val prev = merged.removeAt(merged.lastIndex) as CodeTextSegment.Prose
                merged.add(CodeTextSegment.Prose(prev.text + seg.text))
            } else {
                merged.add(seg)
            }
        }
        return merged
    }

    private fun collectProtectedRanges(text: String): List<IntRange> {
        val ranges = ArrayList<IntRange>()
        PROTECTED_TOKEN_RE.findAll(text).forEach { ranges.add(it.range) }
        QuestionImageMarker.rangesIn(text).forEach { ranges.add(it) }
        OptionPictures.token.findAll(text).forEach { ranges.add(it.range) }
        var offset = 0
        for (seg in LatexSegmenter.split(text)) {
            val segText = when (seg) {
                is LatexSegment.PlainText -> seg.text
                is LatexSegment.Math -> seg.raw
            }
            if (seg is LatexSegment.Math && segText.isNotEmpty()) {
                ranges.add(offset until (offset + segText.length))
            }
            offset += segText.length
        }
        BARE_LATEX_HINT_RE.findAll(text).forEach { ranges.add(it.range) }
        if (ranges.isEmpty()) return emptyList()
        ranges.sortWith(compareBy({ it.first }, { -it.last }))
        val merged = ArrayList<IntRange>()
        var current = ranges[0]
        for (i in 1 until ranges.size) {
            val next = ranges[i]
            if (next.first <= current.last + 1) {
                current = current.first..maxOf(current.last, next.last)
            } else {
                merged.add(current)
                current = next
            }
        }
        merged.add(current)
        return merged
    }

    private fun findCodeSpansInGap(text: String): List<Pair<Int, Int>> {
        val spans = ArrayList<Pair<Int, Int>>()
        val n = text.length
        var searchFrom = 0
        while (searchFrom < n) {
            var bestStart = -1
            var bestEnd = -1
            var pos = searchFrom
            while (pos < n && bestStart < 0) {
                var earliest: MatchResult? = null
                for (pat in START_PATTERNS) {
                    val m = pat.find(text, pos) ?: continue
                    if (earliest == null || m.range.first < earliest.range.first) earliest = m
                }
                val match = earliest ?: break
                val s = match.range.first
                if (!isBoundaryBefore(text, s)) {
                    pos = s + 1
                    continue
                }
                var end = scanCodeEnd(text, s).coerceAtMost(n)
                while (end > s && text[end - 1].isWhitespace()) end--
                val cand = text.substring(s, end)
                if (isStrongCodeCandidate(cand)) {
                    bestStart = s
                    bestEnd = end
                } else {
                    pos = s + 1
                }
            }
            if (bestStart < 0 || bestEnd <= bestStart) break
            spans.add(bestStart to bestEnd)
            searchFrom = bestEnd
        }
        return spans
    }

    private fun isStrongCodeCandidate(cand: String): Boolean {
        val c = cand.trim()
        if (c.length < 8 || hasAmbiguousSingleLineSyntax(c)) return false
        if (c.contains('{') && c.contains('}') && BLOCK_HEAD_RE.containsMatchIn(c)) return true
        val semiCount = c.count { it == ';' || it == '；' }
        return semiCount >= 2 && !hasLongPlainEnglishRun(c) && STMT_HINTS.any { c.contains(it) }
    }

    private fun hasLongPlainEnglishRun(cand: String): Boolean {
        val stripped = PLAIN_WORDS_STRIP_RE.replace(cand, " ")
        var run = 0
        for (m in ASCII_WORD_RE.findAll(stripped)) {
            if (m.value in JAVA_CPP_KEYWORDS) {
                run = 0
            } else {
                run++
                if (run >= 5) return true
            }
        }
        return false
    }

    private fun scanCodeEnd(text: String, start: Int): Int {
        var i = start
        val n = text.length
        var pd = 0
        var bd = 0
        val hasNl = text.indexOf('\n') >= 0
        while (i < n) {
            val ch = text[i]
            if (ch == '"' || ch == '\'') {
                i++
                while (i < n) {
                    if (text[i] == '\\') { i += 2; continue }
                    if (text[i] == ch) { i++; break }
                    i++
                }
                continue
            }
            if (ch == '/' && i + 1 < n && text[i + 1] == '*') {
                val close = text.indexOf("*/", i + 2)
                i = if (close < 0) n else close + 2
                continue
            }
            if (ch == '/' && i + 1 < n && text[i + 1] == '/') {
                if (hasNl) {
                    val nl = text.indexOf('\n', i + 2)
                    i = if (nl < 0) n else nl
                    continue
                }
                return n
            }
            when (ch) {
                '(' -> pd++
                ')' -> pd = (pd - 1).coerceAtLeast(0)
                '{' -> bd++
                '}' -> {
                    if (bd == 0) return i
                    bd--
                }
            }
            if (ch == '\n' && pd == 0 && bd == 0) {
                var jn = i + 1
                while (jn < n && (text[jn] == ' ' || text[jn] == '\t')) jn++
                if (jn < n && (text[jn] == '\n' || isCjk(text[jn]))) return i
            }
            if (pd == 0 && bd <= 1 && isCjk(ch)) {
                var j = i - 1
                while (j >= start && text[j].isWhitespace()) j--
                val prev = if (j >= start) text[j] else '\u0000'
                val tail = text.substring(i, (i + 18).coerceAtMost(n))
                if (prev == ';' || prev == '；' || prev == '}' || (bd == 1 && prev == ')')) return i
                if (TRAILING_CJK_PREFIXES.any { tail.startsWith(it) }) return i
            }
            if (pd == 0 && bd == 0 && isAsciiLetter(ch)) {
                var j = i - 1
                while (j >= start && text[j].isWhitespace()) j--
                val prev = if (j >= start) text[j] else '\u0000'
                if ((prev == '}' || prev == ';') && EN_PROSE_SUFFIX_RE.find(text, i)?.range?.first == i) return i
            }
            i++
        }
        return n
    }

    private fun guessLanguage(code: String): String =
        if (CPP_HINT_RE.containsMatchIn(code)) "cpp" else "java"

    private fun isBoundaryBefore(text: String, pos: Int): Boolean {
        if (pos <= 0) return true
        val prev = text[pos - 1]
        if (isAsciiAlnum(prev) || prev in "._$") return false
        if (prev == ' ' || prev == '\t' || prev == '\n') {
            var j = pos - 1
            while (j >= 0 && (text[j] == ' ' || text[j] == '\t' || text[j] == '\n')) j--
            if (j < 0) return true
            val c = text[j]
            return isCjk(c) || c in ":：;；?？。!！.\n({})])"
        }
        return isCjk(prev) || prev in ":：;；?？。!！.\n({})])"
    }

    private fun isAsciiLetter(ch: Char): Boolean = ch in 'a'..'z' || ch in 'A'..'Z'
    private fun isAsciiDigit(ch: Char): Boolean = ch in '0'..'9'
    private fun isAsciiAlnum(ch: Char): Boolean = isAsciiLetter(ch) || isAsciiDigit(ch)
    private fun isIdentStart(ch: Char): Boolean = isAsciiLetter(ch) || ch == '_' || ch == '$'
    private fun isIdentPart(ch: Char): Boolean = isIdentStart(ch) || isAsciiDigit(ch)
    private fun isCjk(ch: Char): Boolean = ch in '\u4e00'..'\u9fff' || ch in "；。，：？！（）【】"
}
