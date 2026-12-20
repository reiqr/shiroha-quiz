package com.yiqiu.shirohaquiz.state

import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterQuestionRangeTest {
    private fun question(id: String, number: String, chapter: String = "") =
        Question(id, number, QuestionType.SINGLE, "题干", chapterId = chapter)

    @Test fun includesBothEndsAndRepeatedNumbersAcrossChapters() {
        val questions = listOf(
            question("a", "100"), question("b", "101", "other"), question("c", "0101"),
            question("d", "200"), question("e", "201"), question("f", "101-A")
        )
        assertEquals(setOf("b", "c", "d"), chapterRangeIds(questions, "target", emptySet(), 101..200))
    }

    @Test fun skipsTargetAndSelectedWithoutRenumberingBlankQuestions() {
        val questions = listOf(question("a", "3", "target"), question("b", "3"), question("c", ""))
        assertEquals(setOf("c"), chapterRangeIds(questions, "target", setOf("b"), 3..3))
        assertEquals(emptySet<String>(), chapterRangeIds(questions, "", emptySet(), 4..5))
    }
}
