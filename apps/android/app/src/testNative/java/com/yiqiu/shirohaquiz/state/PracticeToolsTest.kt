package com.yiqiu.shirohaquiz.state

import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.QuizRepository as quiz
import com.yiqiu.shirohaquiz.ui.screens.practiceCopyText
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PracticeToolsTest {
    @After fun clear() = quiz.resetForTesting()

    @Test fun textSelectionCannotRevealAnswersOrEmbeddedImageData() {
        val q = Question(type = QuestionType.SINGLE, question = "请选择", answer = listOf("B"),
            analysis = "分析依据", options = listOf(Option("A", "甲 ![图](data:image/png;base64,AAAA)"), Option("B", "乙")))
        val before = practiceCopyText(q, false, "临时答案")
        assertTrue(before.contains("A. 甲") && before.contains("B. 乙"))
        assertFalse(before.contains("base64") || before.contains("答案") || before.contains("分析依据"))
        assertTrue(practiceCopyText(q, true).contains("参考答案\nB\n\n解析\n分析依据"))
    }

    @Test fun shortQuestionOnlyAcceptsConfirmedMarksFromCurrentAttempt() {
        val context = RuntimeEnvironment.getApplication()
        quiz.init(context)
        quiz.banks.clear()
        val items = (1..2).map {
            Question(id = "q$it", type = QuestionType.SHORT, question = "简答题 $it",
                answer = listOf("参考"), score = 10.0)
        }
        quiz.banks.add(QuizBank("bank", "测试题库", items))
        quiz.setActiveBank(context, "bank")
        assertTrue(quiz.startPracticeSession(2, setOf(QuestionType.SHORT), randomize = false))
        quiz.updatePracticeTextAnswer("我的理解")
        quiz.submitPracticeQuestion()
        val key = requireNotNull(quiz.currentPracticeSessionKey())
        val original = quiz.practiceAnswerResults.getValue(key)
        fun save(mark: Double) = quiz.confirmPracticeGrade(key, original, mark, 7.0, "建议补充", emptyList())
        assertTrue(quiz.canGradePractice(key, original))
        assertFalse(save(11.0))
        assertFalse(save(Double.NaN))
        quiz.nextQuestion()
        assertFalse(save(10.0))
        assertTrue(quiz.wrongBook.isEmpty())
        quiz.goToPracticeQuestion(0)
        assertTrue(save(8.0))
        assertFalse(save(10.0))
        assertEquals(1, quiz.wrongBook.size)
        quiz.saveAndExitPractice()
        val result = quiz.studyRecords.first().questionResults.single()
        assertEquals(8.0, result.earnedScore)
        assertEquals(7.0, result.suggestedScore)
        assertTrue(result.autoScored && !result.correct)
        assertEquals("自评", result.reviewedBy)
    }
}
