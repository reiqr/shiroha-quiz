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
 * 纯离线代码识别、轻量缩进排版与语法着色引擎（纯 JVM，无 Android 依赖）。
 *
 * 与桌面 Web 端共用同一套显示规则：
 * 1. 只调整 C/C++/Java 代码片段内部的非字面量空白（换行与缩进），绝不改动任何非空白字符。
 * 2. 显式 Markdown 代码围栏优先；已含换行的围栏及 Python / SQL 等非大括号语言原样保留排版。
 * 3. 单行且含引号外 `//` 或 `#define` 的歧义代码放弃自动断行重排，按原文保留。
 * 4. 扫描拍平代码前先屏蔽 LaTeX 公式、图片与表格占位符，绝不跨保护区间切分。
 * 5. 解析 / AI 回复只做原位着色与显式围栏保留排版，不自动断行或误切成代码卡片。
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

    private val BRACE_LANGS = setOf("", "java", "c", "cpp", "c++", "cc", "cxx", "h", "hpp", "cs", "js", "javascript")
    private val CONTROL_KEYWORDS = setOf("if", "for", "while", "switch", "catch", "synchronized")
    private val BINARY_OPS = setOf(
        "=", "==", "!=", "+", "-", "*", "/", "%", "<", ">", "<=", ">=", "&&", "||", "&", "|", "^",
        "+=", "-=", "*=", "/=", "%=", "&=", "|=", "^=", "<<", ">>", ">>>", "?", ":"
    )
    private val MULTI_OPS = listOf(
        ">>>=", "<<=", ">>=", ">>>", "...", "==", "!=", "<=", ">=", "&&", "||", "++", "--",
        "+=", "-=", "*=", "/=", "%=", "&=", "|=", "^=", "<<", ">>", "->", "::"
    )
    private val WORD_KINDS = setOf(TokenKind.ID, TokenKind.NUM, TokenKind.STR, TokenKind.CHAR, TokenKind.TEXT)
    private val UNARY_PREV = setOf("(", "[", "{", "=", ",", ":", "?", ";")
    private val KEEP_AFTER_CLOSE = setOf("else", "catch", "finally", "while")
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

    private val FENCE_LINE_RE = Regex("""^\s*(`{3,}|~{3,})\s*([A-Za-z0-9_+#-]*)\s*$""")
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

    private enum class TokenKind { PREP, ID, NUM, STR, CHAR, COMMENT, OP, PUNCT, TEXT }
    private data class Token(val kind: TokenKind, val text: String)
    private class BlockInfo(val isSwitch: Boolean, var caseActive: Boolean = false)

    fun containsBareLatex(text: String): Boolean = BARE_LATEX_HINT_RE.containsMatchIn(text)

    /** 题干 / 选项切分：显式围栏优先；单行 C/C++/Java 围栏与高置信拍平代码按 4 空格缩进。 */
    fun splitSegments(rawText: String, autoDetect: Boolean = true): List<CodeTextSegment> =
        splitFenceSegments(rawText, autoDetect = autoDetect, formatSingleLine = true)

    /** 解析 / AI 回复切分：绝不自动识别或重排，显式围栏保留原始空白与缩进。 */
    fun splitAnalysisSegments(rawText: String): List<CodeTextSegment> =
        splitFenceSegments(rawText, autoDetect = false, formatSingleLine = false)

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
        return spans
    }

    /** 去掉所有空白字符，用于非空白字符 100% 一致性校验与运行时兜底。 */
    fun stripAllWhitespace(s: String): String = buildString(s.length) {
        for (ch in s) if (!ch.isWhitespace()) append(ch)
    }

    /** 对 C/C++/Java 代码做断行与 4 空格缩进；若存在单行歧义或一致性校验未过，直接返回原文。 */
    fun formatCStyleCode(raw: String): String {
        if (raw.isBlank() || hasAmbiguousSingleLineSyntax(raw)) return raw
        val tokens = tokenizeCStyle(raw)
        if (tokens.isEmpty()) return raw

        val n = tokens.size
        val outLines = ArrayList<String>()
        val line = StringBuilder()
        var lastTok: Token? = null
        var last2Tok: Token? = null
        var lineQ = 0
        var indent = 0
        var parenDepth = 0
        val bstack = ArrayList<BlockInfo>()

        fun curIndent(): Int = (indent + if (bstack.any { it.isSwitch && it.caseActive }) 1 else 0).coerceAtLeast(0)
        fun emitLine() {
            val txt = line.toString().trimEnd()
            if (txt.isNotEmpty()) outLines.add("    ".repeat(curIndent()) + txt)
            line.setLength(0)
            lastTok = null
            last2Tok = null
            lineQ = 0
        }
        fun appendTok(t: Token) {
            if (needsSpace(last2Tok, lastTok, t, lineQ > 0, inLabel = false)) line.append(' ')
            line.append(t.text)
            if (t.kind == TokenKind.OP && t.text == "?") lineQ++
            last2Tok = lastTok
            lastTok = t
        }
        fun keepAfterClose(t: Token?): Boolean {
            t ?: return false
            return t.text in setOf(";", ",", ")", "]", ".") || (t.kind == TokenKind.ID && t.text in KEEP_AFTER_CLOSE)
        }
        fun hasKwBefore(idx: Int, kw: String): Boolean {
            var j = idx - 1
            while (j >= 0 && j >= idx - 16) {
                val tv = tokens[j].text
                if (tv == ";" || tv == "{" || tv == "}") return false
                if (tv == kw) return true
                j--
            }
            return false
        }

        var i = 0
        while (i < n) {
            val tok = tokens[i]
            val kind = tok.kind
            val value = tok.text
            val next = tokens.getOrNull(i + 1)

            if (kind == TokenKind.PREP) {
                if (line.toString().isNotBlank()) emitLine()
                outLines.add("    ".repeat(curIndent()) + value)
                i++
                continue
            }
            if (value == "{" && next != null && next.text == "}") {
                appendTok(tok)
                line.append('}')
                last2Tok = lastTok
                lastTok = next
                val after = tokens.getOrNull(i + 2)
                if (after != null && !keepAfterClose(after)) emitLine()
                i += 2
                continue
            }
            if (value == "{") {
                val isSwitch = hasKwBefore(i, "switch")
                appendTok(tok)
                emitLine()
                bstack.add(BlockInfo(isSwitch))
                indent++
                i++
                continue
            }
            if (value == "}") {
                emitLine()
                indent = (indent - 1).coerceAtLeast(0)
                if (bstack.isNotEmpty()) bstack.removeAt(bstack.lastIndex)
                line.append('}')
                last2Tok = null
                lastTok = tok
                if (next != null && !keepAfterClose(next)) emitLine()
                i++
                continue
            }
            if (value == ";") {
                line.append(';')
                last2Tok = lastTok
                lastTok = tok
                if (parenDepth == 0) {
                    if (next != null && next.kind == TokenKind.COMMENT) {
                        outLines.add("    ".repeat(curIndent()) + line.toString().trimEnd() + " " + next.text.trim())
                        line.setLength(0)
                        lastTok = null
                        last2Tok = null
                        lineQ = 0
                        i += 2
                        continue
                    }
                    emitLine()
                } else {
                    line.append(' ')
                    lastTok = null
                    last2Tok = null
                }
                i++
                continue
            }
            if (kind == TokenKind.COMMENT) {
                appendTok(tok)
                emitLine()
                i++
                continue
            }
            if (kind == TokenKind.ID && (value == "case" || value == "default") && line.toString().isBlank()) {
                var j = i + 1
                var pd = 0
                while (j < n) {
                    val tv = tokens[j].text
                    when {
                        tv == "(" -> pd++
                        tv == ")" -> pd = (pd - 1).coerceAtLeast(0)
                        (tv == ":" || tv == ";" || tv == "{" || tv == "}") && pd == 0 -> break
                    }
                    j++
                }
                if (j < n && tokens[j].text == ":") {
                    val lbl = StringBuilder()
                    var p: Token? = null
                    var p2: Token? = null
                    for (k in i..j) {
                        if (needsSpace(p2, p, tokens[k], ternaryContext = false, inLabel = true)) lbl.append(' ')
                        lbl.append(tokens[k].text)
                        p2 = p
                        p = tokens[k]
                    }
                    outLines.add("    ".repeat(indent.coerceAtLeast(0)) + lbl.toString())
                    line.setLength(0)
                    lastTok = null
                    last2Tok = null
                    lineQ = 0
                    for (k in bstack.indices.reversed()) {
                        if (bstack[k].isSwitch) { bstack[k].caseActive = true; break }
                    }
                    i = j + 1
                    continue
                }
            }
            when (value) {
                "(" -> parenDepth++
                ")" -> parenDepth = (parenDepth - 1).coerceAtLeast(0)
            }
            appendTok(tok)
            i++
        }
        emitLine()

        val formatted = outLines.joinToString("\n").trim()
        if (formatted.isEmpty() || stripAllWhitespace(formatted) != stripAllWhitespace(raw)) {
            return raw
        }
        return formatted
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

    private fun tokenizeCStyle(src: String): List<Token> {
        val tokens = ArrayList<Token>()
        val n = src.length
        var i = 0
        while (i < n) {
            val ch = src[i]
            if (ch.isWhitespace()) { i++; continue }
            when {
                ch == '#' && src.startsWith("#include", i) -> {
                    var j = i + 8
                    while (j < n && (src[j] == ' ' || src[j] == '\t')) j++
                    if (j < n && (src[j] == '<' || src[j] == '"')) {
                        val close = if (src[j] == '<') '>' else '"'
                        var k = j + 1
                        while (k < n && src[k] != close && src[k] != '\n') k++
                        if (k < n && src[k] == close) k++
                        tokens.add(Token(TokenKind.PREP, src.substring(i, k)))
                        i = k
                    } else {
                        var k = i + 1
                        while (k < n && isIdentPart(src[k])) k++
                        tokens.add(Token(TokenKind.ID, src.substring(i, k)))
                        i = k
                    }
                }
                ch == '"' -> {
                    var j = i + 1
                    while (j < n) {
                        if (src[j] == '\\') { j += 2; continue }
                        if (src[j] == '"') { j++; break }
                        j++
                    }
                    j = j.coerceAtMost(n)
                    tokens.add(Token(TokenKind.STR, src.substring(i, j)))
                    i = j
                }
                ch == '\'' -> {
                    var j = i + 1
                    while (j < n) {
                        if (src[j] == '\\') { j += 2; continue }
                        if (src[j] == '\'') { j++; break }
                        j++
                    }
                    j = j.coerceAtMost(n)
                    tokens.add(Token(TokenKind.CHAR, src.substring(i, j)))
                    i = j
                }
                ch == '/' && i + 1 < n && src[i + 1] == '/' -> {
                    val end = src.indexOf('\n', i + 2).let { if (it < 0) n else it }
                    tokens.add(Token(TokenKind.COMMENT, src.substring(i, end).trim()))
                    i = end
                }
                ch == '/' && i + 1 < n && src[i + 1] == '*' -> {
                    val close = src.indexOf("*/", i + 2)
                    val end = if (close < 0) n else close + 2
                    tokens.add(Token(TokenKind.COMMENT, src.substring(i, end)))
                    i = end
                }
                isIdentStart(ch) -> {
                    var j = i + 1
                    while (j < n && isIdentPart(src[j])) j++
                    tokens.add(Token(TokenKind.ID, src.substring(i, j)))
                    i = j
                }
                isAsciiDigit(ch) -> {
                    var j = i + 1
                    while (j < n && (isAsciiAlnum(src[j]) || (src[j] == '.' && j + 1 < n && isAsciiDigit(src[j + 1])))) j++
                    tokens.add(Token(TokenKind.NUM, src.substring(i, j)))
                    i = j
                }
                else -> {
                    val matched = MULTI_OPS.firstOrNull { src.startsWith(it, i) }
                    if (matched != null) {
                        tokens.add(Token(TokenKind.OP, matched))
                        i += matched.length
                    } else {
                        val kind = when {
                            ch in "{}()[];,." -> TokenKind.PUNCT
                            ch.code > 127 && ch !in "，；：（）。？！" -> TokenKind.TEXT
                            else -> TokenKind.OP
                        }
                        tokens.add(Token(kind, ch.toString()))
                        i++
                    }
                }
            }
        }
        return tokens
    }

    private fun needsSpace(
        prev2: Token?,
        prev: Token?,
        cur: Token,
        ternaryContext: Boolean,
        inLabel: Boolean
    ): Boolean {
        prev ?: return false
        val pk = prev.kind
        val pv = prev.text
        val ck = cur.kind
        val cv = cur.text

        if (pk == TokenKind.COMMENT || ck == TokenKind.COMMENT) return true
        if (cv in setOf(";", ",", ")", "]", ".", "::", "->")) return false
        if (pv in setOf("(", "[", "::", "->", "@")) return false
        if (pv == ".") return prev2?.kind == TokenKind.NUM && (ck == TokenKind.ID || ck == TokenKind.TEXT)
        if (cv == "(") return pv in CONTROL_KEYWORDS || (pk == TokenKind.OP && pv !in setOf("++", "--", "!"))
        if (cv == "[") return false
        if (cv == "{") return pv != "(" && pv != "{"
        if (pv == "{") return false
        if (pv == "}") return cv !in setOf(";", ",", ")", "]", ".")
        if (cv == "++" || cv == "--") return false
        if (pv == "++" || pv == "--") return ck == TokenKind.OP && cv in BINARY_OPS
        if (cv == "!") return pv == "return" || pv == "case"
        if (pv == "!") return false
        if (cv == "-" || cv == "+") {
            if (pk == TokenKind.OP || pv in setOf("(", "[", "{", ",")) return true
        }
        if (pv == "-" || pv == "+") {
            if (prev2 == null || prev2.text in UNARY_PREV || prev2.kind == TokenKind.OP) return false
        }
        if (cv == ":") return !inLabel && ternaryContext
        if (pv == ":") return true
        if (cv == "<<" || cv == ">>" || pv == "<<" || pv == ">>") return true
        if (ck == TokenKind.OP && cv in BINARY_OPS) return true
        if (pk == TokenKind.OP && pv in BINARY_OPS) return true
        if (pv == ",") return true
        if (pv == "]" && (ck == TokenKind.ID || ck == TokenKind.NUM)) return true
        if (pv == ")" && ck == TokenKind.ID) return true
        return pk in WORD_KINDS && ck in WORD_KINDS
    }

    private fun splitFenceSegments(rawText: String, autoDetect: Boolean, formatSingleLine: Boolean): List<CodeTextSegment> {
        val text = rawText.replace("\r\n", "\n").replace('\r', '\n')
        if (text.isBlank()) return emptyList()
        val lines = text.split("\n")
        val out = ArrayList<CodeTextSegment>()
        val prose = StringBuilder()

        fun flushProse() {
            if (prose.isNotEmpty()) {
                out.addAll(parsePlainSegments(prose.toString(), autoDetect))
                prose.setLength(0)
            }
        }

        var i = 0
        while (i < lines.size) {
            val open = FENCE_LINE_RE.matchEntire(lines[i])
            if (open == null) {
                if (prose.isNotEmpty()) prose.append('\n')
                prose.append(lines[i])
                i++
                continue
            }
            flushProse()
            val marker = open.groupValues[1]
            val lang = open.groupValues[2].trim().lowercase()
            i++
            val codeLines = ArrayList<String>()
            while (i < lines.size) {
                val close = FENCE_LINE_RE.matchEntire(lines[i])
                if (close != null && close.groupValues[2].isEmpty() &&
                    close.groupValues[1][0] == marker[0] && close.groupValues[1].length >= marker.length
                ) {
                    i++
                    break
                }
                codeLines.add(lines[i])
                i++
            }
            val rawCode = codeLines.joinToString("\n").trim('\n')
            if (rawCode.isNotEmpty()) {
                val shouldFormat = formatSingleLine && rawCode.indexOf('\n') < 0 &&
                    lang in BRACE_LANGS && rawCode.contains('{') && rawCode.contains('}') &&
                    !hasAmbiguousSingleLineSyntax(rawCode)
                out.add(
                    CodeTextSegment.Code(
                        code = if (shouldFormat) formatCStyleCode(rawCode) else rawCode,
                        language = lang.ifBlank { guessLanguage(rawCode) }
                    )
                )
            }
        }
        flushProse()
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
                rawSegs.add(CodeTextSegment.Code(formatCStyleCode(code), guessLanguage(code)))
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
        return merged.filter { it is CodeTextSegment.Code || (it as CodeTextSegment.Prose).text.isNotBlank() }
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
