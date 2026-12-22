package com.yiqiu.shirohaquiz.ai

import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.importer.parser.ParsedAnswerEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RefactorSegmentsTest {
    private fun source(count: Int) = (1..count).joinToString("\n") { "$it. 问题" + "材料".repeat(245) }
    private fun response(text: String) = AiRefactorResult(
        "direct_questions", null, null,
        text.lines().filter { it.isNotBlank() }.map { Question(number = it.substringBefore("."),
            type = QuestionType.BLANK, question = it) }, emptyList(), structuredUsable = true
    )

    @Test fun respectsConfiguredLimitAndKeepsOriginalOrder() = runBlocking {
        for (limit in listOf(5000, 30000, 80000)) {
            val raw = source(610)
            assertTrue(raw.length > 300_000)
            val plan = RefactorSegments.plan(raw, "", limit)
            assertTrue(plan.size > 1)
            val sent = StringBuilder()
            val result = plan.run({ _, _, _ -> }) { text ->
                assertTrue(text.length <= minOf(limit, 45000))
                sent.append(text)
                response(text)
            }
            assertEquals(raw, sent.toString())
            assertEquals((1..610).map { it.toString() }, result.questions.map { it.number })
        }
    }

    @Test fun atomicRegionsAndUnsafeInput() {
        val code = "```\n1. " + "a".repeat(2600) + "\n2. " + "b".repeat(1600) + "\n```"
        val plan = RefactorSegments.plan("1. 题\n$code\n2. " + "c".repeat(1200), "", 5000)
        assertTrue(plan.body(0).contains(code))
        for (text in listOf("x".repeat(5001), "完形填空\n" + source(20), "共用材料\n" + source(20), source(5500))) {
            assertThrows(IllegalArgumentException::class.java) { RefactorSegments.plan(text, "", 5000) }
        }
    }

    @Test fun failedPartOnlyIsSplitAndCancellationStopsFurtherCalls() = runBlocking {
        val plan = RefactorSegments.plan(source(30), "", 5000)
        var calls = 0
        val result = plan.run({ _, _, _ -> }) { text ->
            if (++calls == 2) throw InvalidRefactorOutput("invalid")
            response(text)
        }
        assertTrue(calls > plan.size)
        assertEquals(30, result.questions.size)
        calls = 0
        val error = runCatching {
            plan.run({ _, _, _ -> }) { text ->
                if (++calls == 2) throw CancellationException()
                response(text)
            }
        }.exceptionOrNull()
        assertTrue(error is CancellationException)
        assertEquals(2, calls)
    }

    @Test fun missingImageFailsWithoutPublishingPartialResults() {
        val plan = RefactorSegments.plan("1. 材料 [[SHIROHA_IMAGE:img_0001]]", "", 5000)
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { plan.run({ _, _, _ -> }) { response("1. 材料") } }
        }
    }

    @Test fun chapterMetadataSurvivesSegmentationAndOnlyQuestionsAreSent() = runBlocking {
        val text = "第一章\n" + source(20) + "\n参考答案\n1. A\n2. B"
        val plan = RefactorSegments.plan(text, "", 5000)
        val result = plan.run({ _, _, _ -> }) { part ->
            assertFalse(part.contains("参考答案"))
            response(part.removePrefix("第一章\n"))
        }
        assertTrue(result.questions.all { it.importChapterTitle == "第一章" })
        assertEquals(listOf("A"), result.questions.first().answer)
        assertEquals(listOf("B"), result.questions[1].answer)
    }

    @Test fun movingAnImageToAnotherQuestionFails() {
        val plan = RefactorSegments.plan("1. 甲 [[SHIROHA_IMAGE:img_0001]]\n2. 乙", "", 5000)
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { plan.run({ _, _, _ -> }) { response("1. 甲\n2. 乙 [[SHIROHA_IMAGE:img_0001]]") } }
        }
    }

    @Test fun ambiguousAnswersAndExistingAnalysisAreProtected() {
        val q = Question(number = "1", type = QuestionType.BLANK, question = "酸碱度", analysis = "旧解析")
        val entry = ParsedAnswerEntry("1", listOf("pH"), "新解析")
        val notes = mutableListOf<String>()
        val result = bindAnswers(listOf(q), listOf(entry), notes).single()
        assertEquals(listOf("pH"), result.answer)
        assertEquals("旧解析", result.analysis)
        assertTrue(notes.single().contains("解析冲突"))
        val ambiguous = bindAnswers(listOf(q, q.copy(category = "第一章")), listOf(entry), notes)
        assertTrue(ambiguous.all { it.answer.isEmpty() })
        assertTrue(notes.last().contains("归属不明确"))
    }
}
