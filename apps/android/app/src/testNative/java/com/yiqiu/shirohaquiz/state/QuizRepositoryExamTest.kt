package com.yiqiu.shirohaquiz.state

import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34])
class QuizRepositoryExamTest {

    @After
    fun tearDown() {
        QuizRepository.resetForTesting()
    }

    @Test
    fun `start exam should select active bank questions and initialize timer`() {
        seedBank()

        val started = QuizRepository.startExam(questionCount = 2, durationMinutes = 15)

        assertTrue(started)
        assertEquals(2, QuizRepository.examQuestions.size)
        assertEquals(900, QuizRepository.examRemainingSeconds)
        assertNotNull(QuizRepository.currentExamQuestion())
    }

    @Test
    fun `submit exam should count correct objective answers`() {
        seedBank()
        QuizRepository.startExam(questionCount = 2, durationMinutes = 10)

        QuizRepository.toggleExamAnswer("A", multiple = false)
        QuizRepository.nextExamQuestion()
        QuizRepository.toggleExamAnswer("A", multiple = true)
        QuizRepository.toggleExamAnswer("B", multiple = true)
        QuizRepository.submitExam()

        val summary = QuizRepository.examSummary()
        assertTrue(QuizRepository.examFinished)
        assertEquals(2, summary.answered)
        assertEquals(2, summary.correct)
    }

    @Test
    fun `tick exam should auto submit at zero`() {
        seedBank()
        QuizRepository.startExam(questionCount = 1, durationMinutes = 1)

        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(37))
        QuizRepository.tickExam()
        assertEquals(23, QuizRepository.examRemainingSeconds)
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(24))
        QuizRepository.toggleExamAnswer("A", false)
        QuizRepository.tickExam()
        assertTrue(QuizRepository.examAnswers.isEmpty())
        assertEquals(60, QuizRepository.studyRecords.single().durationSeconds)

        assertEquals(0, QuizRepository.examRemainingSeconds)
        assertTrue(QuizRepository.examFinished)
        assertTrue(QuizRepository.examAutoSubmitted)
    }

    @Test
    fun `start exam should fail when active bank has no questions`() {
        QuizRepository.banks.clear()
        QuizRepository.banks += QuizBank("empty", "空题库", emptyList())
        QuizRepository.activeBankId = "empty"

        val started = QuizRepository.startExam(questionCount = 10, durationMinutes = 20)

        assertFalse(started)
        assertTrue(QuizRepository.examQuestions.isEmpty())
    }

    @Test
    fun `wrong answer should enter wrong book and defer practice record until finished`() {
        seedBank()
        // 先启动练习：未启动时没有当前题，submitPracticeQuestion 会直接返回 null
        QuizRepository.startPracticeSession(
            questionCount = 2,
            allowedTypes = setOf(QuestionType.SINGLE, QuestionType.MULTIPLE),
            randomize = false
        )

        QuizRepository.toggleAnswer("B", multiple = false)
        val result = QuizRepository.submitPracticeQuestion()

        assertNotNull(result)
        assertFalse(result!!.correct)
        assertEquals(1, QuizRepository.wrongBook.size)
        // 练习记录在整轮完成时产生；本轮共 2 题，仅提交 1 题不应提前生成记录
        assertEquals(0, QuizRepository.studyRecords.size)

        // 答完剩余题目后结束练习，这时才应生成记录
        QuizRepository.toggleAnswer("A", multiple = true)
        QuizRepository.toggleAnswer("B", multiple = true)
        QuizRepository.submitPracticeQuestion()
        QuizRepository.completePracticeSession()

        assertEquals(1, QuizRepository.studyRecords.size)
        assertEquals("练习", QuizRepository.studyRecords.first().source)
    }

    @Test
    fun `submitting exam should create study record and wrong entry`() {
        seedBank()
        QuizRepository.startExam(questionCount = 2, durationMinutes = 10)

        QuizRepository.toggleExamAnswer("B", multiple = false)
        QuizRepository.nextExamQuestion()
        QuizRepository.toggleExamAnswer("A", multiple = true)
        QuizRepository.submitExam()

        assertEquals(1, QuizRepository.studyRecords.size)
        assertEquals("考试", QuizRepository.studyRecords.first().source)
        assertEquals(2, QuizRepository.wrongBook.size)
    }

    private fun seedBank() {
        QuizRepository.banks.clear()
        QuizRepository.wrongBook.clear()
        QuizRepository.studyRecords.clear()
        QuizRepository.banks += QuizBank(
            id = "bank-1",
            name = "测试题库",
            questions = listOf(
                Question(
                    id = "q1",
                    number = "1",
                    type = QuestionType.SINGLE,
                    question = "安全帽的主要作用是（ ）",
                    options = listOf(
                        Option("A", "保护头部"),
                        Option("B", "装饰作用")
                    ),
                    answer = listOf("A"),
                    analysis = "安全帽用于保护头部。"
                ),
                Question(
                    id = "q2",
                    number = "2",
                    type = QuestionType.MULTIPLE,
                    question = "雨天驾驶应注意哪些事项（ ）",
                    options = listOf(
                        Option("A", "降低车速"),
                        Option("B", "加大跟车距离"),
                        Option("C", "急打方向")
                    ),
                    answer = listOf("A", "B"),
                    analysis = "雨天路滑，应控制车速并加大车距。"
                )
            )
        )
        QuizRepository.activeBankId = "bank-1"
        QuizRepository.practiceIndex = 0
        QuizRepository.selectedAnswer = emptyList()
        QuizRepository.resetExam()
    }
}
