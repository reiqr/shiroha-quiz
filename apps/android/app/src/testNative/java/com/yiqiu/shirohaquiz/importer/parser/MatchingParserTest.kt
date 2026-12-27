package com.yiqiu.shirohaquiz.importer.parser

import com.yiqiu.shirohaquiz.importer.validate.ImportValidator
import com.yiqiu.shirohaquiz.importer.model.WarningLevel
import org.junit.Assert.*
import org.junit.Test

class MatchingParserTest {
    @Test fun leadingOptionsWithoutTitleWorkWithInlineAndSeparateAnswers() {
        val options = "A. 甲\nB. 乙\nC. 丙\n"
        val single = QuizImportParser.parseStandardText(options + "101. 第一小题\n答案：C\n102. 第二小题\n答案：B")
        val dual = QuizImportParser.parseDualText(options + "101. 第一小题\n102. 第二小题", "101.C\n102.B")
        for (result in listOf(single, dual)) {
            assertEquals(listOf("101", "102"), result.questions.map { it.number })
            assertEquals(listOf("C", "B"), result.questions.flatMap { it.answer })
            assertTrue(result.questions.all { it.isMatching && it.options.size == 3 })
            assertEquals(1, result.questions.distinctBy { it.matchingGroupId }.size)
        }
    }

    @Test fun noGroupingForAmbiguousOrOrdinaryQuestions() {
        assertNull(MatchingQuestionParser.parse("A.甲 B.乙\n1.仅一题"))
        assertNull(MatchingQuestionParser.parse("A.甲 C.丙\n1.甲\n2.乙"))
        assertNull(MatchingQuestionParser.parse("A.甲 B.乙\n1.甲\n3.乙"))
        val ordinary = QuizImportParser.parseStandardText("1.问题一\nA.甲 B.乙\n答案:A\n2.问题二\nA.甲 B.乙\n答案:B")
        assertEquals(2, ordinary.questions.size)
        assertTrue(ordinary.questions.none { it.isMatching })
    }

    @Test fun renumberingAfterSharedCasePreservesOrdinaryQuestions() {
        val raw = "A3/A4型题\n（3~4题共用题干）\n病例共同背景\n3. 第一步\n4. 第二步\n1. 独立题目"
        val rewritten = SharedStemQuestionFallbackParser.rewrite(raw).orEmpty()
        assertEquals(2, Regex("病例共同背景").findAll(rewritten).count())
        assertTrue(rewritten.endsWith("1. 独立题目"))
        assertNotNull(SectionTitleParser.parse("A3/A4型题"))
    }

    @Test fun medicalHeadingsAndNumberedSharedCasesStaySeparate() {
        val items = QuizImportParser.parseStandardText("""
            一、A1型题
            1. 基础问题是什么？
            A. 甲 B. 乙
            答案：A
            二、A2型题
            2. 个案问题是什么？
            A. 甲 B. 乙
            答案：B
            三、A3型题
            （第3～4题共用题干）
            病例甲的共同背景。
            3. 第一步如何选择？
            A. 甲 B. 乙
            答案：A
            4. 下一步如何选择？
            A. 甲 B. 乙
            答案：B
            四、A4型题
            （5—6题共用病例）
            病例乙的共同背景。
            5. 第一步如何选择？
            A. 甲 B. 乙
            答案：B
            6. 补充信息后如何选择？
            A. 甲 B. 乙
            答案：A
            7. 独立问题如何选择？
            A. 甲 B. 乙
            答案：A
        """.trimIndent()).questions
        assertEquals((1..7).map { it.toString() }, items.map { it.number })
        assertEquals(listOf("A","B","A","B","B","A","A"), items.flatMap { it.answer })
        assertEquals(listOf("3","4"), items.filter { "病例甲" in it.question }.map { it.number })
        assertEquals(listOf("5","6"), items.filter { "病例乙" in it.question }.map { it.number })
        assertTrue(items.all { !it.isMatching && it.options.size == 2 })
        assertEquals("基础问题是什么?", items.first().question)
    }

    @Test fun numberedB1SectionWithBracketedChildrenEndsBeforeOrdinaryQuestion() {
        val items = QuizImportParser.parseStandardText("""
            五、B1型题
            （第8至9题共用备选答案）
            A. 甲 B. 乙
            【8】第一小题
            【答案】A
            【9】第二小题
            【答案】B
            六、A1型题
            10. 独立问题如何选择？
            A. 甲 B. 乙
            答案：B
        """.trimIndent()).questions
        assertEquals(listOf("8", "9", "10"), items.map { it.number })
        assertEquals(listOf(true, true, false), items.map { it.isMatching })
        assertEquals(listOf("A", "B", "B"), items.flatMap { it.answer })
    }

    @Test fun titlesInlineAndSeparateAnswers() {
        for (title in listOf("共用备选答案", "以下各题共用选项", "第137～139题共用备选答案", "B型题", "B1型题", "配伍选择题")) {
            val items = QuizImportParser.parseStandardText("""
                $title
                A. 甲 B. 乙
                137. 第一题
                答案：A
                解析：说明
                138. 第二题 答案：B
                139. 第三题 答案：A
                公共解析：共同说明
            """.trimIndent()).questions
            assertEquals(title, listOf("137","138","139"), items.map { it.number })
            assertEquals(3, items.map { it.id }.distinct().size)
            assertEquals("说明", items.first().analysis)
            assertTrue(items.all { it.isMatching && it.commonAnalysis == "共同说明" })
            assertEquals(1, items.map { it.matchingGroupId }.distinct().size)
            assertEquals(listOf("A","B","A"), items.flatMap { it.answer })
            assertTrue(ImportValidator.validate(items + items.last().copy(options = emptyList())).any { it.level == WarningLevel.ERROR })
        }
        val dual = QuizImportParser.parseDualText("B型题\nA.甲\nB.乙\n1.问题一\n2.问题二", "1.A\n2.B")
        assertEquals(listOf("A","B"), dual.questions.flatMap { it.answer })
    }
}
