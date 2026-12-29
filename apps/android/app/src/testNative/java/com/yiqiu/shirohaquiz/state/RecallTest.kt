package com.yiqiu.shirohaquiz.state

import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionImage
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RecallTest {
    @Test fun replacingTheDiagramResetsRecallButEditingOnlyTheExplanationKeepsIt() {
        val diagram = QuestionImage(localPath = "triangle.png")
        val question = Question(id = "geometry", type = QuestionType.SHORT, question = "图（1）有几条边？",
            images = listOf(diagram), answer = listOf("3"))
        val bank = QuizBank("math", "几何", listOf(question),
            recall = mapOf(question.id to RecallEntry(reviews = listOf(1000L to 3))))

        val explained = question.copy(analysis = "数一数图形的边。")
        assertEquals(bank.recall, bank.withRecallQuestions(listOf(explained)).recall)
        val revised = question.copy(images = listOf(diagram.copy(localPath = "revised.png")))
        assertTrue(bank.withRecallQuestions(listOf(revised)).recall.isEmpty())
    }

    @Test fun reviewsDoNotGradeAndRoundTripThroughFullBackupOnly() {
        val quiz = QuizRepository
        val context = RuntimeEnvironment.getApplication()
        quiz.resetForTesting()
        val question = Question(id = "q", type = QuestionType.SHORT, question = "举例", answer = listOf("第一点、第二点"))
        val bank = QuizBank("a", "背题", listOf(question))
        quiz.banks += bank
        quiz.banks += bank.copy(id = "b", name = "另一科")
        quiz.setActiveBank(context, bank.id)
        try {
            val text = question.answer.single()
            assertTrue(quiz.saveRecallMasks("a", "q", "answer", text, listOf(0..2)))
            assertFalse(quiz.saveRecallMasks("a", "q", "answer", text, listOf(1..3, 2..4)))
            assertTrue(quiz.recallMasks("a", "q", "answer", "已更改").isEmpty())
            assertTrue(quiz.rateRecall("a", "q", 1))
            val card = quiz.banks.first().recall.getValue("q").card!!
            assertEquals(600000L, card.due - card.last)
            assertTrue(quiz.rateRecall("a", "q", 3))
            assertTrue(quiz.undoRecallRating("a", "q"))
            assertEquals(card, quiz.banks.first().recall.getValue("q").card)
            assertTrue(quiz.banks.last().recall.isEmpty())
            assertTrue(quiz.wrongBook.isEmpty() && quiz.studyRecords.isEmpty() && quiz.banks.first().practicedIds.isEmpty())
            val share = quiz.exportBanksBackupJson(setOf("a"))
            assertFalse(share.contains("recallV1"))
            val full = quiz.exportFullBackupJson()
            assertTrue(full.contains("recallV1"))
            quiz.resetForTesting()
            quiz.init(context)
            assertEquals(card, quiz.banks.first { it.id == "a" }.recall.getValue("q").card)
            quiz.deleteBank(context, "a")
            assertFalse(quiz.rateRecall("a", "q", 1))
            quiz.resetForTesting()
            quiz.init(context)
            assertTrue(quiz.banks.none { it.id == "a" } && quiz.banks.all { it.recall.isEmpty() })
            val result = quiz.replaceContentFromBackupBytes(full.toByteArray())
            assertFalse(result, result.contains("失败"))
            assertEquals(card, quiz.banks.first { it.id == "a" }.recall.getValue("q").card)
            assertEquals(listOf(0..2), quiz.recallMasks("a", "q", "answer", text))
            val invalid = JSONObject(full)
            invalid.getJSONArray("banks").getJSONObject(0).put("recallV1", "bad")
            assertTrue(quiz.replaceContentFromBackupBytes(invalid.toString().toByteArray()).contains("失败"))
            assertEquals(card, quiz.banks.first { it.id == "a" }.recall.getValue("q").card)
            assertTrue(quiz.startDueRecall(quiz.activePracticePoolSources(quiz.banks.first { it.id == "a" })))
            assertTrue(quiz.recallDueSession && quiz.practiceSessionReciteMode)
            assertTrue(quiz.rateRecall("a", "q", 3))
            quiz.saveAndExitPractice()
            assertTrue(quiz.resumeSavedRound())
            assertEquals(3, quiz.currentReciteRating("a", "q"))
            assertFalse(quiz.rateRecall("a", "q", 2))
            assertTrue(quiz.undoRecallRating("a", "q"))
            assertEquals(card, quiz.banks.first { it.id == "a" }.recall.getValue("q").card)
            assertTrue(quiz.recallDueSession && quiz.practiceSessionReciteMode)
            assertTrue(quiz.studyRecords.isEmpty())
            quiz.saveAndExitPractice()
            val clearResult = quiz.replaceContentFromBackupBytes(share.toByteArray())
            assertFalse(clearResult, clearResult.contains("失败"))
            quiz.resetForTesting()
            quiz.init(context)
            assertTrue(quiz.banks.all { it.recall.isEmpty() })
            assertFalse(quiz.resumeSavedRound())
        } finally {
            quiz.resetForTesting()
        }
    }

    @Test fun pausedReviewsSurviveRestoreAndResetDoesNotRemoveMasks() {
        val q = QuizRepository
        val context = RuntimeEnvironment.getApplication()
        q.resetForTesting()
        try {
            val item = Question(id = "same", type = QuestionType.SHORT, question = "说明理由", answer = listOf("第一点"))
            for (id in listOf("a","b")) q.banks.add(QuizBank(id, id, listOf(item)))
            q.setActiveBank(context,"a")
            assertTrue(q.rateRecall("a","same",2))
            assertTrue(q.rateRecall("b","same",4))
            assertTrue(q.saveRecallMasks("a","same","answer","第一点",listOf(0..1)))
            val ids = setOf("a" to "same")
            assertTrue(q.setRecallPaused(ids,true))
            assertFalse(q.recallPaused("b","same"))
            assertFalse(q.rateRecall("a","same",3))
            assertFalse(q.startDueRecall(q.activePracticePoolSources(q.banks[0])))
            val full = q.exportFullBackupJson()
            q.resetForTesting()
            q.init(context)
            assertTrue(q.recallPaused("a","same"))
            assertFalse(q.replaceContentFromBackupBytes(full.toByteArray()).contains("失败"))
            assertTrue(q.recallPaused("a","same"))
            assertTrue(q.setRecallPaused(ids,false))
            assertEquals(1,q.banks.single { it.id=="a" }.recall.getValue("same").reviews.size)
            assertTrue(q.resetRecall("a","same"))
            assertEquals(listOf(0..1),q.recallMasks("a","same","answer","第一点"))
            assertTrue(q.banks.single { it.id=="a" }.recall.getValue("same").reviews.isEmpty())
            assertEquals(2,q.banks.size)
        } finally { q.resetForTesting() }
    }

    @Test fun sameDayAndLongTermReviewsUseIndependentMemoryState() {
        val day = 86_400_000L
        var card = scheduleRecall(null, 3, day)
        assertEquals(2 * day, card.due - card.last)
        val easy = scheduleRecall(card, 4, 3 * day)
        val hard = scheduleRecall(card, 2, 3 * day)
        assertTrue(easy.stability > hard.stability)
        assertTrue(easy.difficulty < hard.difficulty)
        val forgotten = scheduleRecall(card, 1, 3 * day)
        assertTrue(forgotten.stability < card.stability)
        assertEquals(600000L, forgotten.due - forgotten.last)
        repeat(500) {
            card = scheduleRecall(card, (it % 4) + 1, card.due)
            assertTrue(card.stability.isFinite() && card.difficulty in 1.0..10.0 && card.due > card.last)
        }
    }
}
