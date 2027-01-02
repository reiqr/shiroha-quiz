package com.yiqiu.shirohaquiz.ui.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeHighlightFormatterTest {

    @Test fun originalBytesSurviveHighlighting() {
        val rows = java.io.File("../../../test/fixtures/code-reading.txt").readLines()
        for (row in rows) {
            val auto = CodeHighlightFormatter.splitSegments(row)
            assertEquals(row, auto.joinToString("") {
                when (it) {
                    is CodeTextSegment.Code -> it.code
                    is CodeTextSegment.Prose -> it.text
                }
            })
            for (lang in listOf("cpp", "java", "python", "sql", "unknown")) {
                val body = "\n$row\n\t$row\n"
                val raw = "```$lang\n$body\n```"
                val code = CodeHighlightFormatter.splitSegments(raw).single() as CodeTextSegment.Code
                assertEquals(body, code.code)
            }
        }
        assertTrue(CodeHighlightFormatter.findInlineCodeHighlights("https://example.org/public/return").isEmpty())
    }

    @Test
    fun sample5_mathFormulasAndImageMarkersAreProtected() {
        val raw = "已知时间复杂度满足 \$T(n) = O(n^2)\$ 且参照结构图 [[SHIROHA_IMAGE:img_0001]]：void bubble(int[] a, int n) { for (int i = 0; i < n; i++) { for (int j = 0; j < n - 1; j++) { if (a[j] > a[j + 1]) { int t = a[j]; a[j] = a[j + 1]; a[j + 1] = t; } } } } 则最坏比较次数为 \$\\frac{n(n-1)}{2}\$。"
        val segs = CodeHighlightFormatter.splitSegments(raw, autoDetect = true)
        assertEquals(3, segs.size)
        val pre = (segs[0] as CodeTextSegment.Prose).text
        val post = (segs[2] as CodeTextSegment.Prose).text
        assertTrue(pre.contains("\$T(n) = O(n^2)\$"))
        assertTrue(pre.contains("[[SHIROHA_IMAGE:img_0001]]"))
        assertTrue(post.contains("\\frac{n(n-1)}{2}"))

        val pureFormula = "\$\\begin{cases} int x = 1; \\\\ y = 2 \\end{cases}\$"
        assertTrue(CodeHighlightFormatter.splitSegments(pureFormula).none { it is CodeTextSegment.Code })
    }

    @Test
    fun sample6_singleKeywordClassNameAndEnglishProseStayProse() {
        val samples = listOf(
            "Java 中 public 与 protected 的访问权限区别是什么？",
            "ArrayList",
            "For (a) and (b), choose the best class; otherwise return the default value; explain why."
        )
        for (s in samples) {
            val segs = CodeHighlightFormatter.splitSegments(s, autoDetect = true)
            assertTrue("Should stay prose: $s", segs.none { it is CodeTextSegment.Code })
        }
    }

    @Test
    fun sample7_pythonAndSqlFencesPreserveIndentationAndHighlight() {
        val pyBody = listOf(
            "def calc(items):",
            "    # keep indentation",
            "    total = 0",
            "    for x in items:",
            "        if x > 0:",
            "            total += x",
            "    return total"
        ).joinToString("\n")
        val pyRaw = "下列 Python 函数输出什么？\n```python\n$pyBody\n```"
        val segs = CodeHighlightFormatter.splitSegments(pyRaw, autoDetect = true)
        assertEquals(2, segs.size)
        val code = segs[1] as CodeTextSegment.Code
        assertEquals("python", code.language)
        assertEquals(pyBody, code.code)
        val pySpans = CodeHighlightFormatter.findCodeHighlights(code.code, "python")
        assertTrue(pySpans.any { it.kind == CodeTokenKind.KEYWORD && code.code.substring(it.start, it.end) == "def" })
        assertTrue(pySpans.any { it.kind == CodeTokenKind.COMMENT && code.code.substring(it.start, it.end) == "# keep indentation" })

        val sqlBody = "SELECT id, name\nFROM users\nWHERE active = 1 -- filter"
        val sqlSpans = CodeHighlightFormatter.findCodeHighlights(sqlBody, "sql")
        assertTrue(sqlSpans.any { it.kind == CodeTokenKind.KEYWORD && sqlBody.substring(it.start, it.end) == "SELECT" })
        assertTrue(sqlSpans.any { it.kind == CodeTokenKind.COMMENT && sqlBody.substring(it.start, it.end) == "-- filter" })
    }

    @Test
    fun sample8_analysisHighlightsInPlaceWithoutSplittingOrColoringUrls() {
        val text = "A 正确：接口方法默认 public abstract，返回字符串 \"ok\"（参见 https://example.com/java），复杂度为 \$O(n)\$。"
        val segs = CodeHighlightFormatter.splitAnalysisSegments(text)
        assertEquals(1, segs.size)
        assertTrue(segs[0] is CodeTextSegment.Prose)
        val spans = CodeHighlightFormatter.findInlineCodeHighlights(text)
        assertTrue(spans.any { it.kind == CodeTokenKind.KEYWORD && text.substring(it.start, it.end) == "public" })
        assertTrue(spans.any { it.kind == CodeTokenKind.KEYWORD && text.substring(it.start, it.end) == "abstract" })
        assertTrue(spans.any { it.kind == CodeTokenKind.STRING && text.substring(it.start, it.end) == "\"ok\"" })
        assertFalse(spans.any { it.kind == CodeTokenKind.COMMENT })

        val withFence = "说明如下：\n```java\nint  a = 1; // keep spaces\n    int b = 2;\n```\n结束。"
        val fenceSegs = CodeHighlightFormatter.splitAnalysisSegments(withFence)
        assertEquals(3, fenceSegs.size)
        val block = fenceSegs[1] as CodeTextSegment.Code
        assertEquals("int  a = 1; // keep spaces\n    int b = 2;", block.code)
    }
}
