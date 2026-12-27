package com.yiqiu.shirohaquiz.ui

import androidx.activity.ComponentActivity
import androidx.lifecycle.ViewModelProvider
import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.ui.screens.*
import kotlinx.coroutines.isActive
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PracticeRotationTest {
    @Test fun activityRecreationRetainsDraftsAndConversationOnlyForCurrentRound() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        fun model() = ViewModelProvider(activity.get())[PracticeRotationState::class.java]
        val round = model().forRound(42)
        val key = "bank/a"
        val question = Question(id = "a", type = QuestionType.SINGLE, question = "原题")
        round.analyses[key] = SingleQuestionAiSessionState(
            messages = listOf(SingleQuestionAiChatMessage(false, "解释")),
            followUpExpanded = true, followUpText = "没发出的追问"
        )
        round.references[key] = MissingAnswerAiReferenceState(
            status = MissingAnswerAiReferenceStatus.READY, referenceAnswer = listOf("A")
        )
        round.ask("dialog").turns.value = listOf("问题" to "答案")
        round.edit("editor", question).apply {
            text.value = "草稿"
            analysis.value = "未保存解析"
            answer.value = "B"
            options.value = listOf(Option("A", "原选项"), Option("B", "新选项"))
        }
        activity.recreate()
        val restored = model().forRound(42)
        assertEquals("解释", restored.analyses.getValue(key).messages.single().content)
        assertEquals("没发出的追问", restored.analyses.getValue(key).followUpText)
        assertEquals("A", restored.references.getValue(key).referenceAnswer.single())
        assertEquals("答案", restored.ask("dialog").turns.value.single().second)
        restored.edit("editor", question).apply {
            assertEquals("草稿", text.value)
            assertEquals("未保存解析", analysis.value)
            assertEquals("B", answer.value)
            assertEquals("新选项", options.value.last().text)
        }
        restored.closeChat()
        assertTrue(restored.ask("other").turns.value.isEmpty())
        restored.finishEditing(key, changed = false)
        assertEquals("原题", restored.edit("next", question).text.value)
        assertTrue(restored.analyses.containsKey(key))
        val next = model().forRound(43)
        assertFalse(restored.requests.isActive)
        assertTrue(next.analyses.isEmpty() && next.references.isEmpty())
        activity.pause().stop().destroy()
        assertFalse(next.requests.isActive)
    }
}
