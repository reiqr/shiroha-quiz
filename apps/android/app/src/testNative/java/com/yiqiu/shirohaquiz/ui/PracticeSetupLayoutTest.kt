package com.yiqiu.shirohaquiz.ui

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.yiqiu.shirohaquiz.state.WrongQuestionEntry
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.BankChapter
import com.yiqiu.shirohaquiz.state.ChapterPracticeScope
import com.yiqiu.shirohaquiz.state.PracticeQuestionSource
import com.yiqiu.shirohaquiz.state.QuizBank
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.ui.app.ShirohaAppShell
import com.yiqiu.shirohaquiz.ui.screens.ExamScreen
import com.yiqiu.shirohaquiz.ui.screens.PracticeScreen
import com.yiqiu.shirohaquiz.ui.screens.QuestionSearchScreen
import com.yiqiu.shirohaquiz.state.SearchPracticeScope
import com.yiqiu.shirohaquiz.ui.theme.ShirohaQuizTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "mdpi")
class PracticeSetupLayoutTest {
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Config(sdk = [34], qualifiers = "zh-rCN-w412dp-h873dp-normal-port-496dpi")
    @Test fun phonePracticeKeepsProgressAndInstantSettingsOnScreen() {
        assertChapterSetupFits(
            chapter = false,
            orderMode = QuizRepository.PRACTICE_ORDER_RANDOM,
            practiceMode = QuizRepository.PRACTICE_MODE_INSTANT,
            height = 2706,
            width = 1280,
            expectedShortcut = false,
            useAppShell = true
        )
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Config(sdk = [34], qualifiers = "zh-rCN-w412dp-h881dp-normal-port-496dpi")
    @Test fun rootTabsAlignOnFirstFrameAfterLayout() {
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_RANDOM,
            QuizRepository.PRACTICE_MODE_INSTANT, width = 1280, height = 2732,
            useAppShell = true, verifyTabs = true)
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Config(sdk = [34], qualifiers = "zh-rCN-w360dp-h680dp-normal-port-xhdpi")
    @Test fun compactRootTabsScrollToLastCardAtLargeFont() {
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_RANDOM,
            QuizRepository.PRACTICE_MODE_INSTANT, width = 720, height = 1360,
            useAppShell = true, verifyTabs = true, fontScale = 1.3f)
    }

    @Test fun chapterPracticeCoreActionsAreVisibleInsideFullTwentyByNineAppShell() {
        assertChapterSetupFits(
            chapter = true,
            orderMode = QuizRepository.PRACTICE_ORDER_SEQUENTIAL,
            practiceMode = QuizRepository.PRACTICE_MODE_INSTANT,
            height = 873,
            useAppShell = true
        )
    }

    @Test fun chapterInstantSettingsCollapseOnlyWhenAvailableHeightIsInsufficient() {
        val order = QuizRepository.PRACTICE_ORDER_SEQUENTIAL
        val mode = QuizRepository.PRACTICE_MODE_INSTANT
        assertChapterSetupFits(true, order, mode, height = 732, expectedShortcut = true)
        assertChapterSetupFits(true, order, mode, height = 1050, expectedShortcut = false)
    }

    @Test fun importMeasuresBottomGapFromOuterEditorCard() {
        assertChapterSetupFits(
            chapter = false,
            orderMode = QuizRepository.PRACTICE_ORDER_RANDOM,
            practiceMode = QuizRepository.PRACTICE_MODE_INSTANT,
            height = 873,
            useAppShell = true,
            openImport = true
        )
    }

    @Test fun allPracticeSetupCombinationsKeepCoreControlsVisibleAndMeasureOverflow() {
        val heights = mutableMapOf<String, Pair<Int, Float>>()
        for (chapter in listOf(false, true)) {
            for (order in listOf(QuizRepository.PRACTICE_ORDER_RANDOM, QuizRepository.PRACTICE_ORDER_SEQUENTIAL)) {
                for (mode in listOf(QuizRepository.PRACTICE_MODE_INSTANT, QuizRepository.PRACTICE_MODE_BATCH, "recite")) {
                    heights["chapter=$chapter/$order/$mode"] = assertChapterSetupFits(chapter, order, mode)
                }
            }
        }
        println("Practice setup card height and scroll range (dp): $heights")
        assertTrue(heights.getValue("chapter=false/random/recite").first <=
            heights.getValue("chapter=false/random/${QuizRepository.PRACTICE_MODE_INSTANT}").first)
    }

    @Test fun inputRangeInSequentialPracticeUpdatesStartingQuestionAndActualSession() {
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_SEQUENTIAL,
            QuizRepository.PRACTICE_MODE_INSTANT, height = 1050, customRangeEntry = "51~~100")
    }

    @Test fun inputRangeInRandomPracticeLimitsActualSession() {
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_RANDOM,
            QuizRepository.PRACTICE_MODE_INSTANT, height = 1050, customRangeEntry = "51-100")
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Config(sdk = [34], qualifiers = "zh-rCN-w360dp-h720dp-normal-port-mdpi")
    @Test fun searchSelectionCanStartRecitationOnCompactScreen() {
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_RANDOM,
            QuizRepository.PRACTICE_MODE_INSTANT, width = 360, height = 720, search = true)
    }

    @Test fun tabletAnalysisKeepsSummaryWithoutIllustration() {
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_RANDOM,
            QuizRepository.PRACTICE_MODE_INSTANT, width = 1180, height = 780, analysis = true)
    }

    @Test fun matchingGroupShowsSharedChoicesOnceAndKeepsDraftWhenCollapsed() {
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_RANDOM,
            QuizRepository.PRACTICE_MODE_BATCH, height = 1050, matching = true)
    }

    @Test fun tappingAnotherMatchingChildSubmitsOnlyThatChild() {
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_RANDOM,
            QuizRepository.PRACTICE_MODE_INSTANT, height = 1050, matching = true)
    }

    @Test fun fixedActionsStayVisibleAcrossScrollAndSubmission() {
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_SEQUENTIAL,
            QuizRepository.PRACTICE_MODE_INSTANT, height = 732, width = 360, fontScale = 1.25f,
            answerStem = "长题\n".repeat(55), expectAnswerScroll = true, fixed = true)
    }

    @Test fun fixedActionsKeepShortQuestionCompact() {
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_RANDOM,
            QuizRepository.PRACTICE_MODE_INSTANT, height = 1050, answerStem = "短题", fixed = true, fade = true)
    }

    @Test fun fixedBatchAndRecitationFitLandscape() {
        for (mode in listOf(QuizRepository.PRACTICE_MODE_BATCH, "recite")) {
            assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_SEQUENTIAL,
                mode, width = 740, height = 360, answerStem = "题干\n".repeat(22),
                expectAnswerScroll = true, fixed = true, fade = true)
        }
    }

    @Test fun optionalFadePreservesCancelledSwipeAndScrollRestoration() {
        for (fixed in listOf(false, true)) {
            assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_SEQUENTIAL,
                QuizRepository.PRACTICE_MODE_INSTANT, scrollScreen = ScrollScreen.PRACTICE, fixed = fixed, fade = true)
        }
    }

    @Test fun shortPracticeQuestionKeepsExitNearTheQuestion() {
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_RANDOM,
            QuizRepository.PRACTICE_MODE_INSTANT, height = 1050, answerStem = "这是一道短题。")
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Config(sdk = [34], qualifiers = "zh-rCN-w1180dp-h780dp-normal-land-mdpi")
    @Test fun widePracticeRevealsAnalysisOnlyAfterSubmission() {
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_RANDOM,
            QuizRepository.PRACTICE_MODE_INSTANT, width = 1180, height = 780,
            answerStem = "平板练习题干", verifyPanes = true)
    }

    @Test fun wideBatchKeepsAnswerHiddenWhileDraftIsSelected() {
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_RANDOM,
            QuizRepository.PRACTICE_MODE_BATCH, width = 1024, height = 768, fixed = true, fade = true,
            answerStem = "平板练习题干", verifyPanes = true)
    }

    @Test fun wideRecitationScrollsMaterialAndAnalysisIndependently() {
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_SEQUENTIAL,
            "recite", width = 1000, height = 700, verifyPanes = true,
            answerStem = "平板练习题干" + "\n长材料".repeat(42))
    }

    @Test fun narrowTabletWindowUsesSameSingleColumnAsPhone() {
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_RANDOM,
            QuizRepository.PRACTICE_MODE_INSTANT, width = 800, height = 1050, answerStem = "窄窗口题干")
    }

    @Test fun reciteNavigatorJumpsByAbsoluteNumberWithoutGrading() {
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_SEQUENTIAL,
            "recite", height = 1050, customRangeEntry = "51-100")
    }

    @Test fun maskedRecitationRevealsAndRatesWithoutGrading() {
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_SEQUENTIAL,
            "recite", height = 800, width = 360, recall = true)
    }

    @Test fun wholeSequenceShowsPreviousFiveOnTheAnswerSheet() {
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_SEQUENTIAL,
            QuizRepository.PRACTICE_MODE_INSTANT, height = 890, wholeSequence = true)
    }

    @Test fun longPracticeQuestionKeepsExitReachableByScrolling() {
        val stem = (1..55).joinToString("\n") { "第 $it 行题干，用来验证长题滚动。" }
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_RANDOM,
            QuizRepository.PRACTICE_MODE_INSTANT, height = 732, answerStem = stem, expectAnswerScroll = true)
    }

    private enum class ScrollScreen { PRACTICE, EXAM }

    @Test fun compactPracticeCopyAndConfirmedGradeAreReachable() {
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_SEQUENTIAL,
            QuizRepository.PRACTICE_MODE_INSTANT, width = 360, height = 720, practiceTools = true)
    }

    @Test fun scopeConfirmFitsTabletAndShortLandscapeAtLargeFont() {
        for ((width, height) in listOf(1728 to 1080, 1152 to 720, 864 to 540, 1280 to 752, 800 to 1200, 740 to 310, 360 to 600)) {
            val orientation = if (width > height) "land" else "port"
            org.robolectric.RuntimeEnvironment.setQualifiers("w${width}dp-h${height}dp-$orientation-mdpi")
            assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_SEQUENTIAL,
                QuizRepository.PRACTICE_MODE_INSTANT, width = width, height = height,
                fontScale = 1.3f, scopePicker = true)
        }
    }

    @Test fun practiceRestoresSameQuestionAndResetsAfterSwipe() {
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_SEQUENTIAL,
            QuizRepository.PRACTICE_MODE_INSTANT, scrollScreen = ScrollScreen.PRACTICE)
    }

    @Test fun examRestoresSameQuestionAndResetsAfterSwipe() {
        assertChapterSetupFits(false, QuizRepository.PRACTICE_ORDER_SEQUENTIAL,
            QuizRepository.PRACTICE_MODE_INSTANT, scrollScreen = ScrollScreen.EXAM)
    }

    @OptIn(ExperimentalComposeUiApi::class)
    private fun assertChapterSetupFits(
        chapter: Boolean,
        orderMode: String,
        practiceMode: String,
        height: Int = 732,
        width: Int = 393,
        expectedShortcut: Boolean? = null,
        useAppShell: Boolean = false,
        openImport: Boolean = false,
        answerStem: String? = null,
        verifyPanes: Boolean = false,
        fixed: Boolean = false,
        fade: Boolean = false,
        expectAnswerScroll: Boolean = false,
        verifyTabs: Boolean = false,
        analysis: Boolean = false,
        search: Boolean = false,
        fontScale: Float = 1f,
        scopePicker: Boolean = false,
        practiceTools: Boolean = false,
        recall: Boolean = false,
        matching: Boolean = false,
        customRangeEntry: String? = null,
        wholeSequence: Boolean = false,
        scrollScreen: ScrollScreen? = null
    ): Pair<Int, Float> {
        QuizRepository.resetForTesting()
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val composeView = ComposeView(controller.get())
        val frameClock = BroadcastFrameClock()
        val dispatcher = StandardTestDispatcher()
        val uiContext = dispatcher + frameClock
        val recomposer = Recomposer(uiContext)
        val job = CoroutineScope(uiContext).launch { recomposer.runRecomposeAndApplyChanges() }
        val looper = shadowOf(Looper.getMainLooper())
        try {
            QuizRepository.banks += QuizBank(
                id = "bank",
                name = "高等数学练习题库",
                chapters = if (chapter) listOf(BankChapter("chapter", "第二章 极限与连续")) else emptyList(),
                questions = if (customRangeEntry != null || wholeSequence) (1..(if (wholeSequence) 546 else 120)).map { index ->
                    Question(id = "range-$index", type = QuestionType.SINGLE, question = "范围测试 $index",
                        options = listOf(Option("A", "正确"), Option("B", "错误")), answer = listOf("A"))
                } else QuestionType.entries.map {
                    Question(type = it, question = "测试题", chapterId = if (chapter) "chapter" else "")
                }
            )
            QuizRepository.activeBankId = "bank"
            if (scopePicker) repeat(60) { index ->
                QuizRepository.banks += QuizRepository.banks.first().copy(id = "b$index", name = "平板长名称题库".repeat(6) + index)
            }
            val context = controller.get()
            QuizRepository.setFixedPracticeActions(context, fixed)
            QuizRepository.setPracticeQuestionFade(context, fade)
            QuizRepository.setPracticeBankScope(context, "bank")
            QuizRepository.setRememberPracticeSettingsEnabled(context, true)
            QuizRepository.rememberPracticeSettings(context, orderMode = orderMode)
            QuizRepository.setPreferredPracticeMode(context, practiceMode)
            QuizRepository.setPracticeReciteModeEnabled(context, practiceMode == "recite")
            QuizRepository.setShirohaModeEnabled(context, true)
            QuizRepository.setCardAnimationEnabled(context, false)
            QuizRepository.setPracticeBatchAutoNextEnabled(context, false)
            if (practiceTools) {
                val question = Question(id = "short", type = QuestionType.SHORT, question = "请写出一个要点",
                    score = 10.0, answer = listOf("示例答案"), analysis = "评分依据")
                QuizRepository.banks[0] = QuizRepository.banks.first().copy(questions = listOf(question))
                assertTrue(QuizRepository.startPracticeSession(1, setOf(QuestionType.SHORT), sourceQuestions = listOf(question)))
            }
            if (recall) {
                val questions = listOf(
                    Question(id = "a", type = QuestionType.SHORT, question = "简述", answer = listOf("雪山与雪山"), analysis = "解析示例"),
                    Question(id = "b", type = QuestionType.BLANK, question = "分别是 ____ 和 ____。",
                        blankAnswers = listOf(listOf("甲"), listOf("乙")))
                )
                QuizRepository.banks[0] = QuizRepository.banks.first().copy(questions = questions)
                QuizRepository.setReciteOptions(context, "mask", true)
                assertTrue(QuizRepository.saveRecallMasks("bank", "a", "answer", "雪山与雪山", listOf(3..4)))
                assertTrue(QuizRepository.startPracticeSession(2, setOf(QuestionType.SHORT, QuestionType.BLANK),
                    sourceQuestions = questions, randomize = false, reciteMode = true))
            }
            if (wholeSequence) {
                QuizRepository.rememberPracticeSettings(context, questionCountMode = "all", types = setOf(QuestionType.SINGLE))
                assertTrue(QuizRepository.startSequentialPracticeSession(546, setOf(QuestionType.SINGLE), wholeRange = true))
                repeat(5) {
                    QuizRepository.toggleAnswer(if (it == 1) "B" else "A", false)
                    QuizRepository.submitPracticeQuestion()
                    QuizRepository.nextQuestion()
                }
                QuizRepository.saveAndExitPractice()
            }
            if (matching) {
                QuizRepository.setPracticeAutoSubmitEnabled(context, true)
                QuizRepository.setPracticeAutoNextEnabled(context, false)
                QuizRepository.setPracticeOptionShuffleEnabled(context, false)
                val items = (137..139).map { n ->
                    Question(number = "$n", type = QuestionType.SINGLE, question = "小题$n", matchingGroupId = "m",
                        options = listOf(Option("A", "甲"), Option("B", "乙")), answer = listOf("A"))
                }
                assertTrue(QuizRepository.startPracticeSession(1, setOf(QuestionType.SINGLE),
                    sourceQuestions = items, practiceMode = practiceMode, batchGroupSize = 1))
            }
            val showQuestion = mutableStateOf(true)
            if (scrollScreen != null) {
                QuizRepository.setSwipeNavigationEnabled(context, true)
                QuizRepository.setPracticeNextRequiresResult(context, false)
                QuizRepository.setPhoneInkAnnotationsEnabled(context, false)
                val items = listOf(64, 39).map { lines ->
                    Question(id = "long-$lines", type = QuestionType.SINGLE, question = "长题干 $lines\n".repeat(lines),
                        options = listOf(Option("A", "正确"), Option("B", "错误")), answer = listOf("A"))
                }
                if (scrollScreen == ScrollScreen.EXAM) {
                    assertTrue(QuizRepository.repeatExam(items.map { PracticeQuestionSource("bank", "题库", "组", it) }, 30))
                } else {
                    assertTrue(QuizRepository.startPracticeSession(items.size, setOf(QuestionType.SINGLE),
                        sourceQuestions = items, randomize = false, practiceMode = practiceMode))
                }
            }
            if (answerStem != null) {
                val question = Question(type = QuestionType.SINGLE, question = answerStem,
                    analysis = "解析示例" + if (practiceMode == "recite") "\n长解析".repeat(45) else "",
                    options = listOf(Option("A", "正确"), Option("B", "错误")), answer = listOf("A"))
                val questions = if (verifyPanes) listOf(question, question.copy(id = "next", question = "下一道题"),
                    question.copy(id = "last", question = "末题")) else listOf(question)
                assertTrue(QuizRepository.startPracticeSession(questions.size, setOf(QuestionType.SINGLE),
                    sourceQuestions = questions, randomize = false, reciteMode = practiceMode == "recite",
                    practiceMode = practiceMode, batchGroupSize = 2))
            }
            if (verifyTabs) {
                val bank = QuizRepository.banks.first()
                QuizRepository.wrongBook.add(WrongQuestionEntry(bank.id, bank.name,
                    bank.questions.first(), listOf("B"), "练习", 1L, reviewed = null))
            }
            composeView.setParentCompositionContext(recomposer)
            controller.get().setContentView(composeView)
            val selection = androidx.compose.runtime.mutableStateOf<Set<String>?>(null)
            var requested: SearchPracticeScope? = null
            composeView.setContent {
                ShirohaQuizTheme(darkTheme = !useAppShell) {
                    if (scopePicker) CompositionLocalProvider(
                        LocalDensity provides Density(1f, fontScale)
                    ) {
                        com.yiqiu.shirohaquiz.ui.screens.BankListScreen({}, {}, {}, {})
                    } else if (scrollScreen != null) {
                        val holder = rememberSaveableStateHolder()
                        if (showQuestion.value) holder.SaveableStateProvider("round") {
                            if (scrollScreen == ScrollScreen.EXAM) ExamScreen({}, {}, {}) else PracticeScreen()
                        }
                    } else if (search) androidx.compose.material3.Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.background) {
                        QuestionSearchScreen({}, {}, selection.value, { selection.value = it }, { requested = it })
                    }
                    else if (verifyPanes) androidx.compose.material3.Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.background) {
                        PracticeScreen()
                    }
                    else if (analysis) com.yiqiu.shirohaquiz.ui.screens.InsightsScreen(null, {}, {}, {})
                    else if (useAppShell) CompositionLocalProvider(
                        LocalDensity provides Density(LocalDensity.current.density, fontScale)
                    ) { ShirohaAppShell() }
                    else if (fixed) CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                        PracticeScreen()
                    }
                    else Box { PracticeScreen(chapterSelection = if (chapter) ChapterPracticeScope("bank", "chapter") else null) }
                }
            }
            fun frame() {
                looper.idleFor(Duration.ofMillis(16))
                Snapshot.sendApplyNotifications()
                dispatcher.scheduler.runCurrent()
                frameClock.sendFrame(SystemClock.uptimeMillis() * 1_000_000)
                dispatcher.scheduler.runCurrent()
                looper.idle()
                composeView.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
                composeView.layout(0, 0, width, height)
                root(composeView)?.measureAndLayoutForTest()
            }
            fun nodes(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::nodes)
            fun currentNodes() = nodes(requireNotNull(root(composeView)).semanticsOwner.rootSemanticsNode)
            repeat(5) { frame() }
            if (recall) {
                fun textOf(node: SemanticsNode) = node.config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text }
                fun hasText(label: String) = currentNodes().any { textOf(it).contains(label) }
                fun press(label: String) {
                    val node = currentNodes().first { textOf(it).contains(label) && it.config.getOrNull(SemanticsActions.OnClick) != null }
                    assertTrue(node.config[SemanticsActions.OnClick].action!!.invoke())
                    repeat(6) { frame() }
                }
                assertTrue(hasText("雪山与") && !hasText("雪山与雪山") && !hasText("解析示例"))
                press("全部揭晓")
                assertTrue(hasText("解析示例"))
                press("记得")
                assertEquals(1, QuizRepository.practiceIndex)
                assertTrue(!hasText("甲") && !hasText("乙"))
                press("第1空")
                assertTrue(hasText("甲") && !hasText("乙"))
                QuizRepository.previousQuestion()
                repeat(6) { frame() }
                press("全部揭晓")
                press("移出记忆复习")
                assertTrue(QuizRepository.recallPaused("bank", "a"))
                assertFalse(hasText("回忆得怎么样"))
                press("恢复复习")
                assertFalse(QuizRepository.recallPaused("bank", "a"))
                press("撤销")
                assertTrue(hasText("回忆得怎么样"))
                assertEquals(0, QuizRepository.practiceAnsweredCount())
                return 0 to 0f
            }
            if (scopePicker) {
                fun pressLabel(scope: List<SemanticsNode>, label: String) {
                    val node = scope.single { candidate ->
                        candidate.config.getOrNull(SemanticsActions.OnClick) != null &&
                            candidate.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == label }
                    }
                    assertTrue(node.config[SemanticsActions.OnClick].action!!.invoke())
                    repeat(6) { frame() }
                }
                pressLabel(currentNodes(), "更改")
                val dialog = requireNotNull(ShadowDialog.getLatestDialog())
                val decor = requireNotNull(dialog.window?.decorView)
                val owner = requireNotNull(root(decor))
                val content = owner as View
                // Measure through the window decor. Never resize the owner or subtract a synthetic bar.
                fun checkButton(bottom: Int, keyboard: Int): SemanticsNode {
                    decor.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
                    decor.layout(0, 0, width, height)
                    val nav = android.view.WindowInsets.Type.navigationBars()
                    val ime = android.view.WindowInsets.Type.ime()
                    val insets = android.view.WindowInsets.Builder()
                        .setInsets(nav, android.graphics.Insets.of(0, 0, 0, bottom)).setVisible(nav, bottom > 0)
                        .setInsets(ime, android.graphics.Insets.of(0, 0, 0, keyboard)).setVisible(ime, keyboard > 0)
                        .build()
                    repeat(3) {
                        content.dispatchApplyWindowInsets(insets)
                        frame()
                    }
                    decor.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
                    decor.layout(0, 0, width, height)
                    assertEquals("弹窗宽度", width, content.width)
                    assertEquals("弹窗高度", height, content.height)
                    owner.measureAndLayoutForTest()
                    val button = nodes(owner.semanticsOwner.rootSemanticsNode).single { node ->
                        node.config.getOrNull(SemanticsActions.OnClick) != null &&
                            node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text.startsWith("确认选择") }
                    }
                    val bounds = button.boundsInRoot
                    val pos = IntArray(2)
                    content.getLocationInWindow(pos)
                    assertTrue("确认按钮 $width × $height ($bottom / $keyboard) owner=${content.width}x${content.height} pos=${pos.toList()} $bounds / ${button.size}",
                        bounds.top >= 0 && bounds.bottom + pos[1] <= height - maxOf(bottom, keyboard) &&
                            bounds.height >= 47f && bounds.height >= button.size.height - 1 &&
                            bounds.width >= button.size.width - 1)
                    return button
                }
                checkButton(0, 0)
                if (height >= 540) pressLabel(nodes(owner.semanticsOwner.rootSemanticsNode), "全选")
                checkButton(48, 0)
                val button = checkButton(48, minOf(height / 3, 240))
                val center = button.boundsInRoot.center
                val now = SystemClock.uptimeMillis()
                for (action in listOf(android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP)) {
                    val event = android.view.MotionEvent.obtain(now, now + action * 20L, action, center.x, center.y, 0)
                    event.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
                    assertTrue(content.dispatchTouchEvent(event))
                    event.recycle()
                    frame()
                }
                repeat(4) { frame() }
                assertFalse(dialog.isShowing)
                assertEquals(if (height >= 540) 61 else 1, QuizRepository.currentPracticeScopeBanks().size)
                return 0 to 0f
            }
            if (scrollScreen != null) {
                // 两题都要能滚动，避免短题因内容不足自动归零而掩盖回归。
                fun page() = currentNodes().first {
                    (it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.maxValue?.invoke() ?: 0f) > 240f
                }
                fun offset() = page().config[SemanticsProperties.VerticalScrollAxisRange].value()
                fun index() = if (scrollScreen == ScrollScreen.EXAM) QuizRepository.examIndex else QuizRepository.practiceIndex
                assertTrue(page().config[SemanticsActions.ScrollBy].action!!.invoke(0f, 240f))
                repeat(35) { frame() }
                val saved = offset()
                assertTrue(saved > 0f)
                showQuestion.value = false
                repeat(6) { frame() }
                showQuestion.value = true
                repeat(10) { frame() }
                assertEquals(saved, offset(), 1f)

                fun swipeLeft(distance: Float) {
                    val down = SystemClock.uptimeMillis()
                    for (step in 0..9) {
                        val action = when (step) {
                            0 -> MotionEvent.ACTION_DOWN
                            9 -> MotionEvent.ACTION_UP
                            else -> MotionEvent.ACTION_MOVE
                        }
                        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action,
                            320f - distance * minOf(step, 8) / 8f, 420f, 0)
                        event.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
                        (root(composeView) as View).dispatchTouchEvent(event)
                        event.recycle()
                        frame()
                    }
                    repeat(2) { frame() }
                }
                swipeLeft(43f)
                assertEquals(0, index())
                assertEquals(saved, offset(), 1f)
                swipeLeft(230f)
                assertEquals(1, index())
                assertEquals(0f, offset(), 1f)
                return 0 to 0f
            }
            if (search) {
                val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bitmap)
                fun clickAction(label: String) {
                    composeView.draw(canvas)
                    val button = currentNodes().first { node ->
                        node.config.getOrNull(SemanticsActions.OnClick) != null &&
                            node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == label }
                    }
                    val position = button.positionInRoot
                    assertTrue("$label $position ${button.size}", button.boundsInRoot.height >= 40 && button.size.width >= 48 &&
                        position.y >= 0 && position.y + button.size.height <= height &&
                        position.x >= 0 && position.x + button.size.width <= width)
                    val now = SystemClock.uptimeMillis()
                    for (action in listOf(android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP)) {
                        val event = android.view.MotionEvent.obtain(now, now + action * 20L, action,
                            position.x + button.size.width / 2f, position.y + button.size.height / 2f, 0)
                        event.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
                        assertTrue(label, (root(composeView) as View).dispatchTouchEvent(event))
                        event.recycle()
                        frame()
                    }
                    repeat(5) { frame() }
                }
                val input = currentNodes().single { it.config.getOrNull(SemanticsActions.SetText) != null }
                assertTrue(input.config[SemanticsActions.SetText].action!!.invoke(AnnotatedString("测试题")))
                // Search runs on Dispatchers.Default, outside the simulated Compose frame clock.
                fun awaitSearchActions() {
                    repeat(100) {
                        frame()
                        if (currentNodes().any { node ->
                            node.config.getOrNull(SemanticsActions.OnClick) != null &&
                                node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == "选择" }
                        }) return
                        Thread.sleep(12)
                    }
                    error("搜索结果未出现可点击的选择按钮")
                }
                awaitSearchActions()
                repeat(3) { frame() }
                clickAction("选择")
                assertEquals(emptySet<String>(), selection.value)
                clickAction("全选")
                clickAction("背题")
                val scope = requireNotNull(requested)
                assertTrue(scope.recite)
                assertEquals(QuestionType.entries.size, scope.sources(QuizRepository.banks).size)
                return 0 to 0f
            }
            if (matching) {
                fun labels(text: String) = currentNodes().filter { node ->
                    node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text.contains(text) }
                }
                assertEquals(3, labels("小题1").size)
                assertEquals(1, labels("甲").size)
                assertEquals(1, labels("已答 0/3").size)
                if (practiceMode == QuizRepository.PRACTICE_MODE_INSTANT) {
                    val choices = currentNodes().filter { node ->
                        node.config.getOrNull(SemanticsActions.OnClick) != null &&
                            node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == "A" }
                    }
                    assertEquals(3, choices.size)
                    assertTrue(choices[1].config[SemanticsActions.OnClick].action!!.invoke())
                    repeat(5) { frame() }
                    assertEquals(1, QuizRepository.practiceIndex)
                    assertEquals(1, QuizRepository.practiceAnswerResults.size)
                    assertEquals(true, QuizRepository.practiceResultCorrectAt(1))
                    assertEquals(null, QuizRepository.practiceResultCorrectAt(0))
                    return 0 to 0f
                }
                QuizRepository.toggleAnswer("A", false)
                repeat(4) { frame() }
                val button = labels("已答 1/3").single()
                assertTrue(button.config[SemanticsActions.OnClick].action!!.invoke())
                repeat(4) { frame() }
                assertTrue(labels("甲").isEmpty())
                assertEquals(1, labels("已答 1/3").size)
                QuizRepository.nextQuestion()
                QuizRepository.toggleAnswer("B", false)
                QuizRepository.nextQuestion()
                QuizRepository.toggleAnswer("A", false)
                assertTrue(QuizRepository.submitPracticeBatch())
                repeat(4) { frame() }
                assertTrue(labels("只看错题").single().config[SemanticsActions.OnClick].action!!.invoke())
                repeat(4) { frame() }
                assertEquals(1, labels("小题1").size)
                assertEquals(1, QuizRepository.practiceIndex)
                assertTrue(labels("看全部").single().config[SemanticsActions.OnClick].action!!.invoke())
                repeat(4) { frame() }
                assertEquals(3, labels("小题1").size)
                return 0 to 0f
            }
            if (analysis) {
                for (enabled in listOf(true, false)) {
                    QuizRepository.setShirohaModeEnabled(context, enabled)
                    repeat(5) { frame() }
                    for (label in listOf("当前练习范围", "已练 ", "今日待办", "题目分布")) {
                        val node = currentNodes().first { n ->
                            n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text.startsWith(label) }
                        }
                        assertTrue("$label visible, illustrations=$enabled", node.boundsInRoot.height > 0)
                    }
                }
                return 0 to 0f
            }
            if (verifyTabs) {
                val gaps = mutableMapOf<String, Float>()
                val density = context.resources.displayMetrics.density
                for ((label, tag) in listOf("首页" to "home_shortcuts", "练习" to "practice_setup_panel",
                    "导入" to "import_editor_card", "分析" to "study_metrics", "我的" to "me_features")) {
                    if (label != "首页") {
                        val tab = currentNodes().first { node ->
                            node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == label } &&
                                node.config.getOrNull(SemanticsActions.OnClick) != null
                        }
                        assertTrue(tab.config[SemanticsActions.OnClick].action!!.invoke())
                        repeat(28) { frame() }
                    }
                    fun tagged(id: String) = currentNodes().single { it.config.getOrNull(SemanticsProperties.TestTag) == id }
                    val bar = tagged("root_bottom_bar")
                    if (fontScale > 1f) {
                        val scroll = currentNodes().firstOrNull {
                            it.config.getOrNull(SemanticsActions.ScrollBy) != null &&
                                it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) != null
                        }
                        if (scroll != null) {
                            assertTrue(scroll.config[SemanticsActions.ScrollBy].action!!.invoke(0f, height.toFloat() * 2))
                            repeat(50) { frame() }
                        }
                    }
                    val bottom = tagged(tag)
                    gaps[label] = bar.positionInRoot.y - bottom.positionInRoot.y - bottom.size.height
                }
                println("Root gaps px (density=$density, scale=$fontScale): $gaps")
                gaps.forEach { (label, gap) -> assertEquals("$label / $gaps", 24f * density, gap, 2f) }
                fun rows(label: String) = currentNodes().filter { node ->
                    node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == label }
                }
                assertTrue(rows("答题反馈").isEmpty())
                assertTrue(rows("自动切题延迟").isEmpty())
                val preference = rows("刷题偏好").first { it.config.getOrNull(SemanticsActions.OnClick) != null }
                assertTrue(preference.config[SemanticsActions.OnClick].action!!.invoke())
                repeat(28) { frame() }
                for (title in listOf("答题反馈", "自动切题延迟")) {
                    assertTrue(title, rows(title).any { it.config.getOrNull(SemanticsActions.OnClick) != null })
                }
                return 0 to 0f
            }
            if (useAppShell) {
                val tabTitle = if (openImport) "导入" else "练习"
                val practiceTab = currentNodes().first {
                    it.config.getOrNull(SemanticsProperties.Text).orEmpty().any { text -> text.text == tabTitle } &&
                        it.config.getOrNull(SemanticsActions.OnClick) != null
                }
                assertTrue(practiceTab.config.getOrNull(SemanticsActions.OnClick)?.action?.invoke() == true)
                repeat(25) { frame() }
            }
            fun SemanticsNode.hasLabel(prefix: String) =
                (config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                    config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()).any { it.startsWith(prefix) }
            fun click(scope: List<SemanticsNode>, prefix: String) {
                val target = scope.first { it.hasLabel(prefix) && it.config.getOrNull(SemanticsActions.OnClick) != null }
                assertTrue("按钮无法点击：$prefix", target.config.getOrNull(SemanticsActions.OnClick)?.action?.invoke() == true)
            }
            if (customRangeEntry != null || wholeSequence || practiceTools) {
                fun dialogNodes(): List<SemanticsNode> {
                    val decor = requireNotNull(ShadowDialog.getLatestDialog()?.window?.decorView)
                    decor.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.AT_MOST))
                    decor.layout(0, 0, width, decor.measuredHeight)
                    val dialogRoot = requireNotNull(root(decor))
                    dialogRoot.measureAndLayoutForTest()
                    return nodes(dialogRoot.semanticsOwner.rootSemanticsNode)
                }
                if (practiceTools) {
                    fun visible(scope: List<SemanticsNode>, label: String) {
                        val node = scope.first { it.hasLabel(label) && it.config.getOrNull(SemanticsActions.OnClick) != null }
                        val rect = node.boundsInRoot
                        assertTrue("$label $rect / ${node.size}", rect.width >= node.size.width - 1 &&
                            rect.height >= node.size.height - 1 && rect.height >= 39 && rect.bottom <= height)
                    }
                    visible(currentNodes(), "选取和复制题目")
                    click(currentNodes(), "选取和复制题目")
                    repeat(10) { frame() }
                    visible(dialogNodes(), "复制全部")
                    assertTrue(dialogNodes().none { node ->
                        node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text.contains("示例答案") }
                    })
                    click(dialogNodes(), "关闭")
                    repeat(8) { frame() }
                    assertTrue(currentNodes().any { it.hasLabel("填写答案并提交后") })
                    val answer = currentNodes().single { it.config.getOrNull(SemanticsActions.SetText) != null }
                    assertTrue(answer.config[SemanticsActions.SetText].action!!.invoke(AnnotatedString("我的回答")))
                    repeat(6) { frame() }
                    click(currentNodes(), "提交答案")
                    repeat(10) { frame() }
                    val grade = currentNodes().first { it.hasLabel("自行给分") }
                    val next = currentNodes().first { it.hasLabel("上一题") }
                    assertTrue(grade.positionInRoot.y < next.positionInRoot.y)
                    val scroll = currentNodes().first { it.config.getOrNull(SemanticsActions.ScrollBy) != null }
                    scroll.config[SemanticsActions.ScrollBy].action!!.invoke(0f, (grade.positionInRoot.y - 140f).coerceAtLeast(0f))
                    repeat(44) { frame() }
                    visible(currentNodes(), "自行给分")
                    click(currentNodes(), "自行给分")
                    repeat(10) { frame() }
                    assertTrue(dialogNodes().any { it.hasLabel("示例答案") })
                    val field = dialogNodes().single { it.config.getOrNull(SemanticsActions.SetText) != null }
                    assertTrue(field.config[SemanticsActions.SetText].action!!.invoke(AnnotatedString("7")))
                    repeat(8) { frame() }
                    visible(dialogNodes(), "确认评分")
                    click(dialogNodes(), "确认评分")
                    repeat(8) { frame() }
                    assertEquals(7.0, QuizRepository.practiceAnswerResults.values.single().earnedScore)
                    return 0 to 0f
                }
                fun sheetNodes(): List<SemanticsNode> {
                    val content = android.view.inspector.WindowInspector.getGlobalWindowViews()
                        .mapNotNull { root(it) }.filter { it != root(composeView) }
                    return content.flatMap { owner ->
                        owner.measureAndLayoutForTest()
                        nodes(owner.semanticsOwner.rootSemanticsNode)
                    }
                }
                if (wholeSequence) {
                    click(currentNodes(), "继续练习")
                    repeat(8) { frame() }
                    assertTrue(currentNodes().any { it.hasLabel("第 6 / 546 题") })
                    click(currentNodes(), "打开答题卡")
                    repeat(8) { frame() }
                    assertTrue(dialogNodes().any { it.hasLabel("已提交 5 / 546 · 正确 4 · 错误 1") })
                    assertTrue(dialogNodes().any { it.hasLabel("第 1 题，正确") })
                    click(dialogNodes(), "第 2 题，错误")
                    repeat(8) { frame() }
                    assertEquals(listOf("B"), QuizRepository.selectedAnswer)
                    assertTrue(currentNodes().any { it.hasLabel("已提交") })
                    return 0 to 0f
                }
                requireNotNull(customRangeEntry)
                click(currentNodes(), "题量 ·")
                repeat(8) { frame() }
                if (dialogNodes().none { it.config.getOrNull(SemanticsActions.SetText) != null }) {
                    click(dialogNodes(), "自定义")
                    repeat(6) { frame() }
                }
                val field = dialogNodes().single { it.config.getOrNull(SemanticsActions.SetText) != null }
                assertTrue(field.config.getOrNull(SemanticsActions.SetText)?.action?.invoke(AnnotatedString(customRangeEntry)) == true)
                repeat(6) { frame() }
                click(dialogNodes(), "确定")
                repeat(6) { frame() }
                val sequential = orderMode == QuizRepository.PRACTICE_ORDER_SEQUENTIAL
                val expectedLabel = if (sequential) "从第 51 题开始" else "题量 · 51-100"
                assertTrue("范围没有同步回设置页：$expectedLabel", currentNodes().any { it.hasLabel(expectedLabel) })
                click(currentNodes(), "开始练习")
                repeat(6) { frame() }
                val actual = QuizRepository.practiceQuestions.map { it.id }
                val expected = (51..100).map { "range-$it" }
                assertEquals(50, actual.size)
                if (sequential) assertEquals(expected, actual) else assertEquals(expected.toSet(), actual.toSet())
                if (practiceMode == "recite") {
                    assertTrue(currentNodes().any { it.hasLabel("第 51 / 120 题") })
                    click(currentNodes(), "打开答题卡")
                    repeat(8) { frame() }
                    assertTrue(dialogNodes().any { it.hasLabel("背题导航") })
                    click(dialogNodes(), "第 55 题，未浏览")
                    repeat(8) { frame() }
                    assertTrue(currentNodes().any { it.hasLabel("第 55 / 120 题") })
                    assertEquals(setOf(0, 4), QuizRepository.reciteVisited.keys.toSet())
                    assertEquals(0, QuizRepository.practiceAnsweredCount())
                } else if (sequential) {
                    val answer = currentNodes().first { it.hasLabel("打开答题卡") }
                    val ask = currentNodes().first { it.hasLabel("问 AI") }
                    assertEquals(answer.size, ask.size)
                    click(currentNodes(), "添加学习笔记")
                    repeat(25) { frame() }
                    val sheet = sheetNodes()
                    assertTrue("Missing sheet: " + sheet.map { it.config.getOrNull(SemanticsProperties.Text) },
                        sheet.any { it.hasLabel("概念混淆") })
                    click(sheet, "概念混淆")
                    val input = sheetNodes().single { it.config.getOrNull(SemanticsActions.SetText) != null }
                    assertTrue(input.config[SemanticsActions.SetText].action!!.invoke(AnnotatedString("分清两个概念")))
                    repeat(8) { frame() }
                    click(sheetNodes(), "保存笔记")
                    repeat(8) { frame() }
                    val note = requireNotNull(QuizRepository.noteFor("bank", "range-51"))
                    assertEquals("分清两个概念", note.text)
                    assertEquals(setOf("概念混淆"), note.reasons)
                    assertTrue(currentNodes().any { it.hasLabel("查看学习笔记") })
                    assertTrue(QuizRepository.saveNote("bank", "range-51", note.copy(
                        excerpts = listOf("### 示例\n\n**重点**\n\n- 第一项\n- 第二项"))))
                    repeat(5) { frame() }
                    click(currentNodes(), "查看学习笔记")
                    repeat(25) { frame() }
                    assertTrue(sheetNodes().any { it.hasLabel("示例") })
                    assertTrue(sheetNodes().any { it.hasLabel("重点") })
                    assertTrue(sheetNodes().any { it.hasLabel("• 第一项") })
                    click(sheetNodes(), "关闭")
                    repeat(15) { frame() }
                    click(currentNodes(), "问 AI")
                    repeat(25) { frame() }
                    assertTrue(sheetNodes().any { it.hasLabel("仅附带题干和选项") })
                    assertEquals(0, QuizRepository.practiceAnsweredCount())
                }
                return actual.size to 0f
            }
            val all = currentNodes().filter { it.layoutInfo.isPlaced }
            if (answerStem != null) {
                if (verifyPanes) {
                    fun tagged(tag: String) = currentNodes().single { it.config.getOrNull(SemanticsProperties.TestTag) == tag }
                    fun label(prefix: String) = currentNodes().firstOrNull { node ->
                        node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text.startsWith(prefix) }
                    }
                    assertTrue(all.none { it.config.getOrNull(SemanticsProperties.TestTag) == "practice_fixed_actions" })
                    val left = tagged("practice_question_pane")
                    val right = tagged("practice_review_pane")
                    assertTrue(left.boundsInRoot.right < right.boundsInRoot.left)
                    assertTrue(requireNotNull(label("下一题")).boundsInRoot.left >= right.boundsInRoot.left)
                    if (practiceMode != "recite") {
                        assertTrue(label("解析示例") == null && label("正确答案") == null)
                        QuizRepository.toggleAnswer("A", false)
                        repeat(4) { frame() }
                        assertTrue(label("解析示例") == null && label("正确答案") == null)
                        if (practiceMode == QuizRepository.PRACTICE_MODE_BATCH) assertTrue(QuizRepository.submitPracticeBatch())
                        else QuizRepository.submitPracticeQuestion()
                        repeat(6) { frame() }
                    }
                    val stem = requireNotNull(label("平板练习题干")).boundsInRoot
                    val analysisBounds = requireNotNull(label("解析示例")).boundsInRoot
                    assertTrue("题干与解析应同时可见：$stem / $analysisBounds",
                        stem.height > 0 && analysisBounds.height > 0 && stem.right < analysisBounds.left)
                    if (practiceMode == "recite") {
                        fun offset(tag: String) = tagged(tag).config[SemanticsProperties.VerticalScrollAxisRange].value()
                        assertTrue(left.config[SemanticsActions.ScrollBy].action!!.invoke(0f, 220f))
                        repeat(40) { frame() }
                        assertTrue(offset("practice_question_pane") > 0f)
                        assertEquals(0f, offset("practice_review_pane"), 1f)
                        assertTrue(right.config[SemanticsActions.ScrollBy].action!!.invoke(0f, 150f))
                        repeat(40) { frame() }
                        assertTrue(offset("practice_review_pane") > 0f)
                        QuizRepository.nextQuestion()
                        repeat(6) { frame() }
                        assertEquals(0f, offset("practice_question_pane"), 1f)
                        assertEquals(0f, offset("practice_review_pane"), 1f)
                    }
                    return 0 to 0f
                }
                assertTrue(all.none { it.config.getOrNull(SemanticsProperties.TestTag) == "practice_review_pane" })
                val viewport = all.single { it.config.getOrNull(SemanticsProperties.TestTag) == "practice_viewport" }
                val exit = all.first { "退出练习" in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
                val scroll = all.mapNotNull { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) }.single()
                val exitBottom = exit.positionInRoot.y + exit.size.height
                val viewportBottom = viewport.positionInRoot.y + viewport.size.height
                val scrollable = scroll.maxValue()
                if (fixed) {
                    fun bar() = currentNodes().single {
                        it.config.getOrNull(SemanticsProperties.TestTag) == "practice_fixed_actions"
                    }.boundsInRoot
                    val initial = bar()
                    assertTrue(initial.height > 0 && initial.bottom <= viewportBottom)
                    assertTrue(viewportBottom - initial.bottom < 24f)
                    assertEquals(1, all.count { it.hasLabel("上一题") })
                    if (expectAnswerScroll) {
                        val pane = all.single { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) != null }
                        assertTrue(pane.boundsInRoot.bottom <= initial.top)
                        assertTrue(pane.config[SemanticsActions.ScrollBy].action!!.invoke(0f, 220f))
                        repeat(35) { frame() }
                        assertTrue(scroll.value() > 0f)
                        assertEquals(initial, bar())
                        if (practiceMode == QuizRepository.PRACTICE_MODE_INSTANT) {
                            QuizRepository.toggleAnswer("A", false)
                            repeat(4) { frame() }
                            click(currentNodes(), "提交答案")
                            repeat(6) { frame() }
                            assertTrue(currentNodes().any { it.hasLabel("已提交") })
                            assertEquals(initial, bar())
                        }
                    }
                }
                if (expectAnswerScroll) {
                    assertTrue("长题仍应可滚动", scrollable > 0f)
                    assertTrue("退出按钮应能通过滚动到达", exitBottom <= viewportBottom + scrollable + 1f)
                } else {
                    assertEquals("短题不应产生滚动", 0f, scrollable, 1f)
                    assertTrue("退出按钮不应被拉到屏幕最底端", viewportBottom - exitBottom > 100f)
                }
                return exit.size.height to scrollable
            }
            if (openImport) {
                val viewport = all.single { it.config.getOrNull(SemanticsProperties.TestTag) == "import_viewport" }
                val card = all.single { it.config.getOrNull(SemanticsProperties.TestTag) == "import_editor_card" }
                val scroll = all.mapNotNull { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) }.single()
                val gap = viewport.positionInRoot.y + viewport.size.height + scroll.maxValue() - card.positionInRoot.y - card.size.height
                assertEquals("导入页整张末卡底距", 24f * context.resources.displayMetrics.density, gap, 1f)
                return card.size.height to scroll.maxValue()
            }
            val scroll = all.mapNotNull { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) }.single()
            val card = all.single { it.config.getOrNull(SemanticsProperties.TestTag) == "practice_setup_panel" }
            val scrollable = scroll.maxValue()
            val viewport = all.single { it.config.getOrNull(SemanticsProperties.TestTag) == "practice_viewport" }
            val gap = viewport.positionInRoot.y + viewport.size.height + scrollable - card.positionInRoot.y - card.size.height
            assertEquals("练习整张末卡底距", 24f * context.resources.displayMetrics.density, gap, 1f)
            fun labels(node: SemanticsNode) =
                node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                    node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
            val visible = all.filter { it.boundsInRoot.height > 0f && it.boundsInRoot.bottom <= height }
                .flatMap(::labels)
            val reachable = all.filter { it.size.height > 0 && it.positionInRoot.y + it.size.height <= height + scrollable }
                .flatMap(::labels)
            assertTrue("未显示已练进度：$visible", visible.any { it.startsWith("已练") })
            expectedShortcut?.let {
                assertEquals("刷题设置入口与可用高度不匹配：$reachable", it, "刷题设置" in reachable)
                assertEquals(!it, "提交后才能切到下一题" in reachable)
            }
            val modeLabels = when (practiceMode) {
                "recite" -> listOf("本轮不计成绩")
                QuizRepository.PRACTICE_MODE_BATCH -> listOf("每组", "选后自动切题", "提交后默认只看错题")
                else -> if ("刷题设置" in reachable) listOf("刷题设置")
                    else listOf("选后立即判题", "答对后自动下一题", "提交后才能切到下一题")
            }
            val orderLabel = if (orderMode == QuizRepository.PRACTICE_ORDER_RANDOM) "优先未做题" else "继续上次"
            val chapterLabels = if (chapter) listOf("章节范围", if (useAppShell) "全部章节" else "第二章 极限与连续") else emptyList()
            for (label in listOf("切换考试", "开始练习", "顺序刷题", "随机抽题", "即时反馈", "批量做题", "背题",
                "题型", "题量", "记录结果") + chapterLabels) {
                assertTrue("缺少可见入口：$label，实际文案：$visible", visible.any { label in it })
            }
            for (label in modeLabels + orderLabel) {
                assertTrue("无法到达 $label，实际文案：$reachable", reachable.any { label in it })
            }
            if (practiceMode == QuizRepository.PRACTICE_MODE_BATCH) {
                assertTrue("批量做题不展示即时判题开关", visible.none { "选后立即判题" in it })
                val autoNextSwitch = all.single { node ->
                    node.config.getOrNull(SemanticsActions.OnClick) != null &&
                        node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == "选后自动切题" }
                }
                assertTrue(autoNextSwitch.config.getOrNull(SemanticsActions.OnClick)?.action?.invoke() == true)
                assertTrue(QuizRepository.practiceBatchAutoNextEnabled)
            }
            return card.size.height to scrollable
        } finally {
            composeView.disposeComposition()
            recomposer.cancel()
            job.cancel()
            dispatcher.scheduler.runCurrent()
            controller.pause().stop().destroy()
            QuizRepository.resetForTesting()
        }
    }

    private fun root(view: View): RootForTest? {
        if (view is RootForTest) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) root(view.getChildAt(index))?.let { return it }
        }
        return null
    }
}
