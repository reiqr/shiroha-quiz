package com.yiqiu.shirohaquiz.importer.parser

import com.yiqiu.shirohaquiz.importer.validate.ImportValidator
import com.yiqiu.shirohaquiz.importer.model.WarningLevel
import org.junit.Assert.*
import org.junit.Test

class MatchingParserTest {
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
