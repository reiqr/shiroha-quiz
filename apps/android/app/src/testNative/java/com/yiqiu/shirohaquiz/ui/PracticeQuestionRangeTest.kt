package com.yiqiu.shirohaquiz.ui

import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.QuizBank
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.ui.screens.parsePracticeQuestionRange
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PracticeQuestionRangeTest {
    private val types = setOf(QuestionType.SINGLE)

    @Before fun setUp() {
        QuizRepository.resetForTesting()
        val questions = (1..120).flatMap { index ->
            listOf(
                Question(id = "judge-$index", type = QuestionType.JUDGE, question = "Judge $index"),
                Question(id = "single-$index", type = QuestionType.SINGLE, question = "Single $index")
            )
        }
        QuizRepository.banks += QuizBank(id = "bank", name = "Range test", questions = questions)
        QuizRepository.activeBankId = "bank"
    }

    @After fun tearDown() = QuizRepository.resetForTesting()

    @Test fun rangeSupportsUserSpellingsAndRejectsInvalidInput() {
        for (text in listOf("1-50", "1~~50", " 1 ～ 50 ", "1～～50", "1－50", "1–50", "1至50")) {
            assertEquals(text, 1..50, parsePracticeQuestionRange(text, 50))
        }
        assertEquals(50..50, parsePracticeQuestionRange("50-50", 50))
        for (text in listOf("0-50", "50-1", "1-51", "50", "1-", "-50", "1~~~50", "1-5-9", "1-999999999999")) {
            assertNull(text, parsePracticeQuestionRange(text, 50))
        }
    }

    @Test fun randomUsesOnlyTheSameFilteredPositionsAsSequential() {
        val range = requireNotNull(parsePracticeQuestionRange("51~~100", 120))
        val expected = range.map { "single-$it" }
        assertEquals(51 to 100, QuizRepository.sequentialPracticeRangePreview(
            questionCount = range.count(), allowedTypes = types,
            startMode = QuizRepository.SEQUENTIAL_START_CUSTOM, customStartNumber = range.first
        ))
        assertTrue(QuizRepository.startSequentialPracticeSession(
            questionCount = range.count(), allowedTypes = types,
            startMode = QuizRepository.SEQUENTIAL_START_CUSTOM, customStartNumber = range.first
        ))
        assertEquals(expected, QuizRepository.practiceQuestions.map { it.id })
        assertTrue(QuizRepository.startRandomPracticeRangeSession(range, types))
        val actual = QuizRepository.practiceQuestions.map { it.id }
        assertEquals(50, actual.size)
        assertEquals(expected.toSet(), actual.toSet())
        assertEquals("bank", QuizRepository.currentPracticeSourceBank()?.id)
    }

    @Test fun randomRejectsInvalidRangesWithoutReplacingTheSession() {
        assertTrue(QuizRepository.startRandomPracticeRangeSession(50..50, types))
        for (invalid in listOf(0..20, 120..121, 90..50)) {
            assertFalse(QuizRepository.startRandomPracticeRangeSession(invalid, types))
            assertEquals(listOf("single-50"), QuizRepository.practiceQuestions.map { it.id })
        }
    }
}
