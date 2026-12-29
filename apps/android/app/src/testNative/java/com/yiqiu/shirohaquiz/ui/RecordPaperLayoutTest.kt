package com.yiqiu.shirohaquiz.ui

import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.*
import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.*
import com.yiqiu.shirohaquiz.state.QuizRepository as Quiz
import com.yiqiu.shirohaquiz.ui.screens.ExamScreen
import com.yiqiu.shirohaquiz.ui.screens.RecordsScreen
import com.yiqiu.shirohaquiz.ui.screens.RecordDetailScreen
import com.yiqiu.shirohaquiz.ui.theme.ShirohaQuizTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.time.Duration

@OptIn(ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "zh-rCN-w360dp-h800dp-normal-port-mdpi")
class RecordPaperLayoutTest {
    @Test fun chapterOpensQuestionHistoryAndRetainsFilter() = verify(false, 360, 800)

    @Test fun splitStartsExamWithExactCounts() = verify(true, 360, 800)

    @Test fun deletedBankStillShowsClozeOptionsAndAnswers() = verify(false, 360, 800, history = true)

    private fun root(view: View): RootForTest? {
        if (view is RootForTest) return view
        if (view is ViewGroup) for (i in 0 until view.childCount) root(view.getChildAt(i))?.let { return it }
        return null
    }

    private fun verify(exam: Boolean, width: Int, height: Int, history: Boolean = false) {
        Quiz.resetForTesting()
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val view = ComposeView(activity.get())
        val clock = BroadcastFrameClock()
        val dispatcher = StandardTestDispatcher()
        val recomposer = Recomposer(dispatcher + clock)
        val job = CoroutineScope(dispatcher + clock).launch { recomposer.runRecomposeAndApplyChanges() }
        val looper = shadowOf(Looper.getMainLooper())
        fun layout(target: View) {
            target.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, if (target == view) View.MeasureSpec.EXACTLY else View.MeasureSpec.AT_MOST))
            target.layout(0,0,width,target.measuredHeight)
            root(target)?.measureAndLayoutForTest()
        }
        fun frame() {
            looper.idleFor(Duration.ofMillis(16))
            Snapshot.sendApplyNotifications()
            dispatcher.scheduler.runCurrent()
            clock.sendFrame(SystemClock.uptimeMillis()*1_000_000)
            dispatcher.scheduler.runCurrent()
            looper.idle()
            layout(view)
            ShadowDialog.getLatestDialog()?.takeIf { it.isShowing }?.window?.decorView?.let { layout(it) }
        }
        fun nodes(n: SemanticsNode): List<SemanticsNode> = listOf(n) + n.children.flatMap(::nodes)
        fun current(): List<SemanticsNode> {
            val target = ShadowDialog.getLatestDialog()?.takeIf { it.isShowing }?.window?.decorView ?: view
            return nodes(requireNotNull(root(target)).semanticsOwner.rootSemanticsNode)
        }
        fun SemanticsNode.labels() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
        fun click(label: String) {
            val node = current().firstOrNull { n -> n.labels().any { label in it } && n.config.getOrNull(SemanticsActions.OnClick) != null }
            assertNotNull("找不到 $label, ${current().flatMap { it.labels() }}", node)
            assertTrue(node!!.config[SemanticsActions.OnClick].action!!.invoke())
            repeat(12) { frame() }
        }
        try {
            listOf("民法","行政法").forEach { name ->
                Quiz.banks += QuizBank(name, name, (1..3).map { n -> Question(id = "q$n", type = QuestionType.SINGLE,
                    chapterId = "1", question = "$name 第$n 题", answer = listOf("A"),
                    options = listOf(Option("A","甲"),Option("B","乙"))) }, chapters = listOf(BankChapter("1","第一章")))
            }
            Quiz.activeBankId = "民法"
            Quiz.selectBanks(listOf("民法","行政法"))
            val hit = StudyQuestionResult(Quiz.banks.first().questions.first(), listOf("B"), emptyList(),
                false, "A", sourceBankId = "民法", elapsedMs = 2000L)
            Quiz.studyRecords += StudyRecord("one","民法","民法","练习","专项",1,0,1L,questionResults = listOf(hit))
            if (history) {
                val question = hit.question.copy(type = QuestionType.CLOZE, question = "历史题干 ____",
                    options = emptyList(), clozeItems = listOf(com.yiqiu.shirohaquiz.importer.model.ClozeItem(
                        1, hit.question.options, "A", "旧解析")))
                Quiz.studyRecords[0] = Quiz.studyRecords.first().copy(questionResults = listOf(hit.copy(question = question)))
                Quiz.deleteBank(activity.get(), "民法")
            }
            view.setParentCompositionContext(recomposer)
            activity.get().setContentView(view)
            view.setContent { ShirohaQuizTheme(darkTheme = exam) {
                if (history) RecordDetailScreen(focusQuestion = 1, recordId = "one", onBack = {})
                else if (exam) ExamScreen({}, {}, {}) else RecordsScreen({})
            } }
            repeat(8) { frame() }
            if (history) {
                val labels = current().flatMap { it.labels() }.joinToString(" ")
                for (part in listOf("原题库已删除", "历史题干", "A. 甲", "B. 乙", "你的答案：B", "正确答案：A", "旧解析")) {
                    assertTrue("缺少 $part，实际为 $labels", labels.contains(part))
                }
            } else if (exam) {
                click("题库分配")
                click("比例")
                assertTrue(current().any { n -> n.labels().any { "抽 3 题" in it } })
                click("确定")
                click("开始考试")
                assertEquals(6, Quiz.examQuestions.size)
            } else {
                click("按题库")
                click("民法")
                click("第一章")
                click("错题")
                click("民法 第1 题")
                assertTrue(current().any { "单题学习档案" in it.labels() })
                click("返回")
                assertTrue(current().any { "练习这 1 题" in it.labels() })
            }
        } finally {
            view.disposeComposition()
            recomposer.cancel()
            job.cancel()
            dispatcher.scheduler.runCurrent()
            activity.pause().stop().destroy()
            Quiz.resetForTesting()
        }
    }
}
