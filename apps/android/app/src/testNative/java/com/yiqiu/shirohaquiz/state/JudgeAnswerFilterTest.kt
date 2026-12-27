package com.yiqiu.shirohaquiz.state

import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.QuizRepository as quiz
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class JudgeAnswerFilterTest {
    private val types = setOf(QuestionType.JUDGE, QuestionType.SINGLE)
    private val bank = QuizBank("j", "判断", listOf(
        Question(id = "yes", type = QuestionType.JUDGE, question = "正", answer = listOf("A")),
        Question(id = "no", type = QuestionType.JUDGE, question = "误", answer = listOf("错误")),
        Question(id = "missing", type = QuestionType.JUDGE, question = "未知"),
        Question(id = "other", type = QuestionType.SINGLE, question = "其他", answer = listOf("A")),
        Question(id = "no2", type = QuestionType.JUDGE, question = "误2", answer = listOf("B"))
    ))

    @After fun cleanup() = quiz.resetForTesting()

    @Test fun filterPreservesOtherTypesAndExcludesAmbiguousAnswersOnlyWhenActive() {
        fun ids(answer: String?) = bank.questions.filter { it.matchesJudgeAnswer(answer) }.map { it.id }
        assertEquals(listOf("yes", "other"), ids("正确"))
        assertEquals(listOf("no", "other", "no2"), ids("错误"))
        assertEquals(5, ids(null).size)
    }

    @Test fun previewAndRecitationUseSameFilteredNumbersAndLeaveOrdinaryPracticeUnfiltered() {
        quiz.banks.add(bank)
        assertEquals(1 to 3, quiz.sequentialPracticeRangePreview(10, types, bank = bank,
            reciteMode = true, judgeAnswer = "错误"))
        assertTrue(quiz.startSequentialPracticeSession(10, types, bank = bank,
            reciteMode = true, judgeAnswer = "错误"))
        assertEquals(listOf("no", "other", "no2"), quiz.practiceQuestions.map { it.id })
        assertTrue(quiz.startRandomPracticeRangeSession(2..3, types, bank = bank,
            reciteMode = true, judgeAnswer = "错误"))
        assertEquals(setOf("other", "no2"), quiz.practiceQuestions.map { it.id }.toSet())
        assertFalse(quiz.startRandomPracticeRangeSession(1..4, types, bank = bank,
            reciteMode = true, judgeAnswer = "错误"))
        assertTrue(quiz.startSequentialPracticeSession(10, types, bank = bank,
            reciteMode = false, judgeAnswer = "错误"))
        assertEquals(bank.questions.map { it.id }, quiz.practiceQuestions.map { it.id })
    }
}
