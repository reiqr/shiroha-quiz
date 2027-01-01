package com.yiqiu.shirohaquiz.ui

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.sp
import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.ui.components.AnalysisCodeText
import com.yiqiu.shirohaquiz.ui.components.QuestionCodeText
import com.yiqiu.shirohaquiz.ui.screens.practiceCopyText
import com.yiqiu.shirohaquiz.ui.theme.ShirohaQuizTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "zh-rCN-w412dp-h880dp-normal-port-xhdpi")
class CodeHighlightUiTest {

    private lateinit var activity: ComponentActivity

    @Before
    fun setUp() {
        activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        QuizRepository.setCodeHighlightEnabled(activity, false)
        QuizRepository.setQuestionFontSizeMode(activity, "standard")
    }

    @After
    fun tearDown() {
        QuizRepository.setCodeHighlightEnabled(activity, false)
        QuizRepository.setQuestionFontSizeMode(activity, "standard")
    }

    @Test
    fun defaultDisabledAndCopyTextRemainsUntouched() {
        assertFalse(QuizRepository.codeHighlightEnabled)
        val rawStem = "阅读下列代码：public class Counter { public static int run(int n) { int s = 0; for (int i = 1; i <= n; i++) { if (i % 2 == 0) { s += i; } } return s; } } 请问 run(4) 的返回值是？"
        val rawAnalysis = "A 正确：接口方法默认 public abstract，返回字符串 \"ok\"（参见 https://example.com/java）。"
        val question = Question(
            id = "code-1",
            number = "1",
            type = QuestionType.SINGLE,
            question = rawStem,
            options = listOf(Option("A", "6"), Option("B", "4")),
            answer = listOf("A"),
            analysis = rawAnalysis
        )

        val offNodes = renderTextNodes {
            Column {
                QuestionCodeText(rawStem, style = MaterialTheme.typography.titleLarge.copy(fontSize = QuizRepository.questionFontSizeSp().sp))
                AnalysisCodeText(rawAnalysis, style = MaterialTheme.typography.bodyMedium)
            }
        }
        assertTrue("关闭时题干应保持单段原文未断行", offNodes.any { it.text == rawStem })
        val offAnalysis = offNodes.first { it.text == rawAnalysis }
        assertTrue("关闭时解析不应含着色 SpanStyle", offAnalysis.spanStyles.isEmpty())

        QuizRepository.setCodeHighlightEnabled(activity, true)
        assertTrue(QuizRepository.codeHighlightEnabled)

        val onNodes = renderTextNodes {
            Column {
                QuestionCodeText(rawStem, style = MaterialTheme.typography.titleLarge.copy(fontSize = QuizRepository.questionFontSizeSp().sp))
                AnalysisCodeText(rawAnalysis, style = MaterialTheme.typography.bodyMedium)
            }
        }
        assertTrue("开启后题干代码块应包含 4 空格缩进", onNodes.any { it.text.contains("\n    public static int run(int n) {") })
        val onAnalysis = onNodes.first { it.text == rawAnalysis }
        assertTrue("开启后解析应原位着色且不改文字", onAnalysis.spanStyles.isNotEmpty())
        val coloredWords = onAnalysis.spanStyles.map { onAnalysis.text.substring(it.start, it.end) }.toSet()
        assertTrue(coloredWords.contains("public"))
        assertTrue(coloredWords.contains("abstract"))
        assertTrue(coloredWords.contains("\"ok\""))
        assertFalse(coloredWords.any { it.contains("https://") })

        val copied = practiceCopyText(question, revealed = true)
        assertTrue("复制出的题干必须与原文完全一致", copied.contains(rawStem))
        assertTrue("复制出的解析必须与原文完全一致", copied.contains(rawAnalysis))
    }

    @Test
    fun codeBlockFollowsQuestionFontSizeMode() {
        QuizRepository.setCodeHighlightEnabled(activity, true)
        val raw = "public class Demo { int a = 1; }"
        QuizRepository.setQuestionFontSizeMode(activity, "small")
        val smallSp = QuizRepository.questionFontSizeSp()
        QuizRepository.setQuestionFontSizeMode(activity, "large")
        val largeSp = QuizRepository.questionFontSizeSp()
        assertTrue(largeSp > smallSp)

        val smallRendered = renderTextNodes {
            QuestionCodeText(raw, style = MaterialTheme.typography.titleLarge.copy(fontSize = smallSp.sp))
        }.map { it.text }
        val largeRendered = renderTextNodes {
            QuestionCodeText(raw, style = MaterialTheme.typography.titleLarge.copy(fontSize = largeSp.sp))
        }.map { it.text }
        assertEquals(smallRendered, largeRendered)
        assertTrue(largeRendered.any { it.contains("public class Demo {") })
    }

    @OptIn(ExperimentalComposeUiApi::class)
    private fun renderTextNodes(content: @androidx.compose.runtime.Composable () -> Unit): List<androidx.compose.ui.text.AnnotatedString> {
        val dispatcher = StandardTestDispatcher()
        val clock = BroadcastFrameClock()
        val recomposer = Recomposer(dispatcher + clock)
        val composeView = ComposeView(activity)
        composeView.setParentCompositionContext(recomposer)
        composeView.setContent { ShirohaQuizTheme { content() } }
        activity.setContentView(composeView)
        val scope = CoroutineScope(dispatcher)
        val job = scope.launch { recomposer.runRecomposeAndApplyChanges() }
        try {
            var time = 0L
            repeat(5) {
                Snapshot.sendApplyNotifications()
                clock.sendFrame(time)
                dispatcher.scheduler.runCurrent()
                val w = View.MeasureSpec.makeMeasureSpec(824, View.MeasureSpec.EXACTLY)
                val h = View.MeasureSpec.makeMeasureSpec(1760, View.MeasureSpec.EXACTLY)
                composeView.measure(w, h)
                composeView.layout(0, 0, 824, 1760)
                shadowOf(Looper.getMainLooper()).idle()
                time += 16_000_000L
            }
            val texts = mutableListOf<androidx.compose.ui.text.AnnotatedString>()
            fun collect(node: SemanticsNode) {
                node.config.getOrNull(SemanticsProperties.Text)?.forEach { texts.add(it) }
                node.children.forEach(::collect)
            }
            fun findRoots(view: View) {
                if (view is RootForTest) collect(view.semanticsOwner.unmergedRootSemanticsNode)
                if (view is ViewGroup) for (i in 0 until view.childCount) findRoots(view.getChildAt(i))
            }
            findRoots(composeView)
            return texts
        } finally {
            recomposer.cancel()
            job.cancel()
        }
    }
}
