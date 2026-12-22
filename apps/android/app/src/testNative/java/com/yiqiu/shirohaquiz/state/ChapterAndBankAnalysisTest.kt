package com.yiqiu.shirohaquiz.state

import android.content.Context
import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionImage
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.importer.parser.QuizImportParser
import com.yiqiu.shirohaquiz.security.TestKeystoreRule
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ChapterAndBankAnalysisTest {
    @get:Rule val keystore = TestKeystoreRule()
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val types = setOf(QuestionType.SINGLE)

    @Before fun setUp() {
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
    }

    @After fun tearDown() {
        QuizRepository.resetForTesting()
    }

    @Test fun largeJsonBankCanBeReadSavedReopenedAndPracticed() {
        val body = "原生题库".repeat(70)
        val json = (1..1000).joinToString(",", "[", "]") { number ->
            """{"number":"$number","type":"single","question":"第$number 题 $body","options":[{"key":"A","text":"甲"},{"key":"B","text":"乙"}],"answer":["A"]}"""
        }
        assertTrue(json.length > 300_000)
        val text = com.yiqiu.shirohaquiz.importer.parser.readImportText(true) { json.byteInputStream() }
        val quiz = QuizRepository
        val bank = requireNotNull(quiz.parseImportJsonPreview(text)).banks.single()
        assertEquals(1000, bank.questions.size)
        quiz.importBank(context, "长题库", bank.questions)
        quiz.resetForTesting()
        quiz.init(context)
        assertEquals(1000, quiz.activeBank()!!.questions.size)
        assertTrue(quiz.startSequentialPracticeSession(1000, types))
        assertTrue(quiz.currentPracticeQuestion()!!.question.contains("原生题库"))
        quiz.toggleAnswer("A", multiple = false)
        assertNotNull(quiz.submitPracticeQuestion())
    }

    @Test fun chapterIsolatesCandidatesAndProgressWithoutChangingExamPool() {
        val initial = seedBank()
        assertTrue(QuizRepository.saveBankChapter(context, initial.id, null, "第一章"))
        val chapter = QuizRepository.activeBank()!!.chapters.single()
        assertTrue(QuizRepository.assignChapterQuestions(context, initial.id, chapter.id, setOf("q1", "q2")))
        val scope = ChapterPracticeScope(initial.id, chapter.id)
        assertEquals(listOf("q1", "q2"), QuizRepository.chapterPracticeSources(scope).map { it.question.id })
        assertEquals(listOf("q3"), QuizRepository.chapterPracticeSources(ChapterPracticeScope(initial.id, "")).map { it.question.id })

        assertTrue(QuizRepository.startSequentialPracticeSession(1, types, chapter = scope))
        assertEquals("q1", QuizRepository.currentPracticeQuestion()?.id)
        QuizRepository.toggleAnswer("A", multiple = false)
        assertNotNull(QuizRepository.submitPracticeQuestion())
        QuizRepository.completePracticeSession()
        assertEquals(1, QuizRepository.sequentialPracticeProgressIndex(allowedTypes = types, chapter = scope))
        assertEquals(0, QuizRepository.sequentialPracticeProgressIndex(allowedTypes = types))

        QuizRepository.resetForTesting()
        QuizRepository.init(context)
        assertEquals(1, QuizRepository.sequentialPracticeProgressIndex(allowedTypes = types, chapter = scope))
        assertTrue(QuizRepository.startExam(questionCount = 3, durationMinutes = 5))
        assertEquals(setOf("q1", "q2", "q3"), QuizRepository.examQuestions.map { it.id }.toSet())
    }

    @Test fun chapterDirectoryAndAssignmentsRoundTripAndDeleteKeepsQuestions() {
        val initial = seedBank()
        assertTrue(QuizRepository.saveBankChapter(context, initial.id, null, "第一章"))
        val chapter = QuizRepository.activeBank()!!.chapters.single()
        assertFalse(QuizRepository.saveBankChapter(context, initial.id, null, " 第一章 "))
        assertTrue(QuizRepository.assignChapterQuestions(context, initial.id, chapter.id, setOf("q2")))
        assertTrue(QuizRepository.saveBankChapter(context, initial.id, chapter.id, "重命名"))
        val exported = QuizRepository.exportBanksBackupJson(setOf(initial.id))
        val parsed = QuizRepository.parseImportJsonBank(exported)!!
        assertEquals(listOf(chapter.copy(title = "重命名")), parsed.chapters)
        assertEquals(chapter.id, parsed.questions.single { it.id == "q2" }.chapterId)
        assertTrue(QuizRepository.deleteBankChapter(context, initial.id, chapter.id))
        val updated = QuizRepository.activeBank()!!
        assertTrue(updated.chapters.isEmpty())
        assertEquals(initial.questions, updated.questions)
    }

    @Test fun combinedChapterProgressSurvivesReloadAndResetsWhenQuestionsMove() {
        val bank = seedBank()
        assertTrue(QuizRepository.saveBankChapter(context, bank.id, null, "第一章"))
        assertTrue(QuizRepository.saveBankChapter(context, bank.id, null, "第二章"))
        val (first, second) = QuizRepository.activeBank()!!.chapters
        assertTrue(QuizRepository.assignChapterQuestions(context, bank.id, first.id, setOf("q1")))
        assertTrue(QuizRepository.assignChapterQuestions(context, bank.id, second.id, setOf("q2")))
        val scope = ChapterPracticeScope(bank.id, setOf(first.id, second.id))
        val reversed = ChapterPracticeScope(bank.id, setOf(second.id, first.id))
        assertEquals(scope.progressKey, reversed.progressKey)
        assertEquals(listOf("q1", "q2"), QuizRepository.chapterPracticeSources(reversed).map { it.question.id })

        assertTrue(QuizRepository.startSequentialPracticeSession(1, types, chapter = scope))
        QuizRepository.toggleAnswer("A", multiple = false)
        assertNotNull(QuizRepository.submitPracticeQuestion())
        QuizRepository.completePracticeSession()
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
        assertEquals(1, QuizRepository.sequentialPracticeProgressIndex(allowedTypes = types, chapter = reversed))
        assertEquals(0, QuizRepository.sequentialPracticeProgressIndex(allowedTypes = types))

        assertTrue(QuizRepository.assignChapterQuestions(context, bank.id, first.id, setOf("q3")))
        assertEquals(0, QuizRepository.sequentialPracticeProgressIndex(allowedTypes = types, chapter = scope))
        assertEquals(listOf("q1", "q2", "q3"), QuizRepository.chapterPracticeSources(scope).map { it.question.id })
    }

    @Test fun explicitSpreadsheetChapterImportsSeparatelyFromCategory() {
        val parsed = QuizImportParser.parseStandardText(
            "题号\t题型\t题干\tA\tB\t答案\t分类\t章节\n" +
                "1\t单选题\t测试第一个问题\t甲\t乙\tA\t知识点甲\t第一章\n" +
                "2\t单选题\t测试第二个问题\t甲\t乙\tA\t知识点乙\t第一章\n"
        )
        QuizRepository.importBank(context, "表格章节", parsed.questions)
        val bank = QuizRepository.activeBank()!!
        assertEquals("第一章", bank.chapters.single().title)
        assertEquals(listOf("知识点甲", "知识点乙"), bank.questions.map { it.category })
        assertEquals(setOf(bank.chapters.single().id), bank.questions.map { it.chapterId }.toSet())
    }

    @Test fun recitePreferenceDoesNotChangeRunningSessionOrDirectWrongBookReview() {
        seedBank()
        QuizRepository.setPracticeReciteModeEnabled(context, true)
        assertTrue(QuizRepository.startPracticeSession(1, types, reciteMode = true))
        QuizRepository.setPreferredPracticeMode(context, QuizRepository.PRACTICE_MODE_BATCH)
        assertFalse(QuizRepository.practiceReciteModeEnabled)
        assertTrue(QuizRepository.practiceSessionReciteMode)

        assertTrue(QuizRepository.startPracticeSession(1, types, randomize = false))
        QuizRepository.toggleAnswer("B", multiple = false)
        assertNotNull(QuizRepository.submitPracticeQuestion())
        QuizRepository.setPracticeReciteModeEnabled(context, true)
        assertTrue(QuizRepository.startWrongBookPractice(QuizRepository.wrongBook.toList()))
        assertFalse(QuizRepository.practiceSessionReciteMode)
        assertTrue(QuizRepository.practiceReciteModeEnabled)
    }

    @Test fun chapterPracticeSamplePreservesActiveBankAndCanBeReopened() {
        val active = seedBank()
        val sampleId = requireNotNull(QuizRepository.loadChapterPracticeSample(context))
        assertEquals(active.id, QuizRepository.activeBank()?.id)
        assertEquals(sampleId, QuizRepository.loadChapterPracticeSample(context))
        val sample = QuizRepository.banks.single { it.id == sampleId }
        assertEquals(listOf(6, 7, 7), sample.chapters.map { chapter ->
            sample.questions.count { it.chapterId == chapter.id }
        })
        assertEquals(4, sample.questions.count { it.chapterId.isEmpty() })
        assertEquals(24, sample.questions.map { it.id }.distinct().size)
        assertTrue(QuizRepository.setPracticeBankScope(context, sampleId))
        assertEquals(13, QuizRepository.chapterPracticeSources(
            ChapterPracticeScope(sampleId, sample.chapters.take(2).map { it.id }.toSet())
        ).size)
    }

    @Test fun batchAppliesOnlyUntouchedCandidatesAndUndoKeepsManualEdits() {
        val bank = seedBank()
        val first = bank.questions[0]
        val second = bank.questions[1]
        val third = bank.questions[2]
        val stale = third.copy(question = "此前题干")
        assertTrue(QuizRepository.startPracticeSession(3, types, randomize = false))
        QuizRepository.toggleAnswer("B", multiple = false)
        assertNotNull(QuizRepository.submitPracticeQuestion())
        val answersBefore = QuizRepository.practiceQuestions.map { it.answer }

        val drafts = mapOf(
            first.id to BankAnalysisDraft(bankAnalysisFingerprint(first), "第一题解析"),
            second.id to BankAnalysisDraft(bankAnalysisFingerprint(second), "第二题解析"),
            third.id to BankAnalysisDraft(bankAnalysisFingerprint(stale), "过期解析")
        )
        val applied = QuizRepository.applyBankAnalysisDrafts(context, bank.id, drafts)
        assertTrue(applied.saved)
        assertEquals(setOf("q1", "q2"), applied.applied)
        assertEquals(1, applied.skipped)
        assertEquals(answersBefore, QuizRepository.practiceQuestions.map { it.answer })
        assertEquals("第一题解析", QuizRepository.currentPracticeQuestion()?.analysis)
        assertEquals("第一题解析", QuizRepository.wrongBook.single().question.analysis)
        assertEquals(emptySet<String>(), QuizRepository.applyBankAnalysisDrafts(context, bank.id, drafts).applied)

        assertTrue(QuizRepository.updateCurrentPracticeQuestionAnalysis("人工修改"))
        val undone = QuizRepository.undoBankAnalysisBatch(context, bank.id)
        assertEquals(setOf("q2"), undone.applied)
        assertEquals(1, undone.skipped)
        assertEquals(listOf("人工修改", "", ""), QuizRepository.activeBank()!!.questions.map { it.analysis })
    }

    @Test fun draftReopensLocallyAndInputImagesAreSkipped() {
        val bank = seedBank()
        val question = bank.questions.first()
        assertEquals("含图片", bankAnalysisSkipReason(question.copy(images = listOf(QuestionImage(localPath = "sample")))))
        assertEquals("缺少可用答案", bankAnalysisSkipReason(question.copy(answer = listOf("Z"))))
        val drafts = mapOf(question.id to BankAnalysisDraft(bankAnalysisFingerprint(question), "仅本机草稿", true))
        assertTrue(BankAnalysisDrafts.save(context, bank.id, drafts))
        assertEquals(drafts, BankAnalysisDrafts.load(context, bank.id))
        assertFalse(QuizRepository.exportFullBackupJson().contains("仅本机草稿"))
    }

    private fun seedBank(): QuizBank {
        val questions = (1..3).map { index ->
            Question(id = "q$index", number = index.toString(), type = QuestionType.SINGLE,
                question = "测试题 $index", options = listOf(Option("A", "甲"), Option("B", "乙")), answer = listOf("A"))
        }
        QuizRepository.importBank(context, "章节测试库", questions)
        return QuizRepository.activeBank()!!
    }
}
