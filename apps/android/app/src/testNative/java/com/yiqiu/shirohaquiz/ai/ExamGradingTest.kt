package com.yiqiu.shirohaquiz.ai

import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ExamGradingTest {
    private val item = StudyQuestionResult(Question(type = QuestionType.SHORT, question = "读数", answer = listOf("记录数值和单位")),
        listOf("记录数值"), correct = false, answerText = "记录数值和单位", maxScore = 5.0, autoScored = false)
    private val rules = """{"rubric":[{"description":"读数","points":2},{"description":"单位","points":2}]}"""
    private val reply = """{"criteria":[{"index":0,"score":2,"evidence":"记录数值","reason":"准确"},{"index":1,"score":0,"evidence":"","reason":"缺单位"}],"needsReview":false,"feedback":"补充单位"}"""
    private fun grade(row: StudyQuestionResult, json: String) = suggestExamGrade(row) { _, input ->
        JSONObject(if (input.has("answer")) json else rules)
    }
    @Test fun separatesDraftFromConfirmedScoreAndReplacesGrades() {
        val suggestion = grade(item, reply)
        assertEquals(2.5, suggestion.score, 0.001)
        assertEquals(suggestion.details, suggestion.details.toReviewJson().readReviewPoints())
        val record = StudyRecord("r", null, "样例", "考试", "试卷", 1, 0, 1L, questionResults = listOf(item))
        val draft = record.withExamGrade(0, null, suggestion.score, suggestion.note, "")
        assertNull(draft.questionResults.single().earnedScore)
        val marked = draft.withExamGrade(0, 2.5, 2.5, "", "AI")
        assertEquals(2.5, marked.earnedScore)
        assertEquals(5.0, marked.withExamGrade(0, 5.0, 2.5, "", "自评").earnedScore)
        assertThrows(IllegalArgumentException::class.java) { marked.withExamGrade(0, 6.0, null, "", "") }
    }
    @Test fun rejectsInventedQuotesAndOverruns() {
        assertThrows(IllegalArgumentException::class.java) { grade(item, reply.replace("记录数值", "伪造")) }
        assertThrows(IllegalArgumentException::class.java) { grade(item, reply.replace("score\":2", "score\":9")) }
        assertTrue(grade(item.copy(question = item.question.copy(answer = emptyList())), reply).needsReview)
        assertEquals(0.0, suggestExamGrade(item.copy(userAnswer = emptyList())) { _,_ -> error("no request") }.score, 0.0)
    }
}
