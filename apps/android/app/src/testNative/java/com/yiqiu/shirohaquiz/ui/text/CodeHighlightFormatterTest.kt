package com.yiqiu.shirohaquiz.ui.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeHighlightFormatterTest {

    @Test
    fun sample1_flattenedJavaMethodBodyFormatsWithFourSpaceIndent() {
        val raw = "阅读下列代码：public class Counter { public static int run(int n) { int s = 0; for (int i = 1; i <= n; i++) { if (i % 2 == 0) { s += i; } } return s; } } 请问 run(4) 的返回值是？"
        val segs = CodeHighlightFormatter.splitSegments(raw, autoDetect = true)
        assertEquals(3, segs.size)
        val code = (segs[1] as CodeTextSegment.Code)
        assertEquals("java", code.language)
        assertTrue(code.code.contains("\n    public static int run(int n) {"))
        val joined = segs.joinToString("") {
            when (it) {
                is CodeTextSegment.Code -> it.code
                is CodeTextSegment.Prose -> it.text
            }
        }
        assertEquals(
            CodeHighlightFormatter.stripAllWhitespace(raw),
            CodeHighlightFormatter.stripAllWhitespace(joined)
        )
    }

    @Test
    fun sample2_flattenedCCppPreservesIncludeAndCompactOperators() {
        val rawC = "阅读程序：#include <stdio.h> int main() { int a = 3; int b = 5; printf(\"%d\\n\", a + b); return 0; } 程序运行结果是？"
        val segs = CodeHighlightFormatter.splitSegments(rawC, autoDetect = true)
        assertEquals(3, segs.size)
        val code = segs[1] as CodeTextSegment.Code
        assertEquals("cpp", code.language)
        assertTrue(code.code.startsWith("#include <stdio.h>\nint main() {"))
        val joined = segs.joinToString("") {
            when (it) {
                is CodeTextSegment.Code -> it.code
                is CodeTextSegment.Prose -> it.text
            }
        }
        assertEquals(
            CodeHighlightFormatter.stripAllWhitespace(rawC),
            CodeHighlightFormatter.stripAllWhitespace(joined)
        )

        val rawCpp = "struct Node { int v; Node* next; }; void show(Node* p) { if (p->next != nullptr) { std::cout << p->v << std::endl; } }"
        val formattedCpp = CodeHighlightFormatter.formatCStyleCode(rawCpp)
        assertTrue(formattedCpp.contains("p->next != nullptr"))
        assertTrue(formattedCpp.contains("std::cout << p->v << std::endl;"))
        assertEquals(
            CodeHighlightFormatter.stripAllWhitespace(rawCpp),
            CodeHighlightFormatter.stripAllWhitespace(formattedCpp)
        )
    }

    @Test
    fun sample3_brokenCodeAndStringLiteralPreservedVerbatim() {
        val raw = "找出下面代码的编译错误：public class BugDemo { public static void main(String[] args) { int x = 10 System.out.println(\"helo; world\"); } }"
        val segs = CodeHighlightFormatter.splitSegments(raw, autoDetect = true)
        assertEquals(2, segs.size)
        val code = (segs[1] as CodeTextSegment.Code).code
        assertTrue(code.contains("int x = 10 System.out.println(\"helo; world\");"))
        val joined = segs.joinToString("") {
            when (it) {
                is CodeTextSegment.Code -> it.code
                is CodeTextSegment.Prose -> it.text
            }
        }
        assertEquals(
            CodeHighlightFormatter.stripAllWhitespace(raw),
            CodeHighlightFormatter.stripAllWhitespace(joined)
        )
    }

    @Test
    fun sample4_singleLineDoubleSlashCommentAmbiguityStaysRaw() {
        val sample4a = "下面代码输出什么？ int x = 1; // int x = 2; System.out.println(x);"
        val sample4b = "public class A { void f() { int x = 1; // note System.out.println(x); } }"
        assertTrue(CodeHighlightFormatter.splitSegments(sample4a).none { it is CodeTextSegment.Code })
        assertTrue(CodeHighlightFormatter.splitSegments(sample4b).none { it is CodeTextSegment.Code })
        assertEquals(sample4b, CodeHighlightFormatter.formatCStyleCode(sample4b))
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
