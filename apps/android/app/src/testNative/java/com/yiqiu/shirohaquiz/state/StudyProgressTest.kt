package com.yiqiu.shirohaquiz.state

import androidx.activity.ComponentActivity
import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.QuizRepository as quiz
import com.yiqiu.shirohaquiz.ui.screens.WrongBookSort
import com.yiqiu.shirohaquiz.ui.screens.sortedForReview
import kotlin.random.Random
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StudyProgressTest {
    @After fun cleanup() = quiz.resetForTesting()

    private fun seed() {
        val context = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        quiz.init(context)
        quiz.banks.clear()
        listOf("a", "b", "c").forEach { id ->
            val question = Question(id = "same", type = QuestionType.SINGLE, question = "题目 $id",
                options = listOf(Option("A", "甲"), Option("B", "乙")), answer = listOf("A"))
            quiz.banks.add(QuizBank(id, id, listOf(question), groupName = id))
        }
        quiz.setActiveBank(context, "c")
        quiz.selectBanks(listOf("a", "b"))
    }

    @Test fun recordMergeRefusesUnknownOrDifferentSettingsAndKeepsAllAttempts() {
        seed()
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val bank = quiz.banks.first()
        val ids = setOf("first", "second")
        val detail = StudyQuestionResult(bank.questions.first(), listOf("A"), emptyList(), true, "A",
            earnedScore = 3.0, maxScore = 3.0, sourceBankId = bank.id, elapsedMs = 3100)
        val first = StudyRecord("first", bank.id, bank.name, "练习", "首次", 1, 1, 1000L,
            questionResults = listOf(detail), practiceConfig = """["android-1",["${bank.id}"],"BANK",[],"ordered"]""")
        val second = first.copy(id = "second", title = "再次", timestamp = 2000L, correct = 0,
            questionResults = listOf(detail.copy(correct = false, userAnswer = listOf("B"), earnedScore = 0.0, elapsedMs = 6200)))
        quiz.studyRecords.addAll(listOf(first, second.copy(practiceConfig = null)))
        assertNotNull(quiz.mergePracticeRecords(ids))
        quiz.studyRecords[1] = second.copy(practiceConfig = "random")
        assertNotNull(quiz.mergePracticeRecords(ids))
        quiz.studyRecords[1] = second.copy(source = "考试")
        assertNotNull(quiz.mergePracticeRecords(ids))
        quiz.studyRecords[1] = second
        assertNull(quiz.mergePracticeRecords(ids))
        val group = requireNotNull(quiz.studyRecords.first().practiceGroupId)
        val full = quiz.exportFullBackupJson()
        quiz.resetForTesting()
        quiz.init(context)
        assertTrue(quiz.studyRecords.all { it.practiceGroupId == group })
        assertFalse(quiz.replaceContentFromBackupBytes(full.toByteArray()).contains("失败"))
        assertEquals(2, quiz.studyRecords.size)
        assertTrue(quiz.studyRecords.all { it.practiceGroupId == group })
        assertNull(quiz.splitPracticeRecords(group))
        assertTrue(quiz.studyRecords.all { it.practiceGroupId == null })
        val attempts = quiz.studyRecords.sortedBy { it.id }.map { it.questionResults.single() }
        assertEquals(listOf(3100L,6200L), attempts.map { it.elapsedMs })
        assertEquals(listOf(3.0,0.0), attempts.map { it.earnedScore })
        assertEquals(listOf("A","B"), attempts.map { it.userAnswer.single() })
        assertFalse(quiz.importBackupJson(context, full).contains("失败"))
        val copies = quiz.studyRecords.filter { it.id !in ids }
        assertEquals(2, copies.size)
        val copied = copies.first()
        assertNotEquals(bank.id, copied.bankId)
        assertEquals("""["android-1",["${copied.bankId}"],"BANK",[],"ordered"]""", copied.practiceConfig)
        assertNull(quiz.splitPracticeRecords(requireNotNull(copied.practiceGroupId)))
        assertNotNull(quiz.mergePracticeRecords(setOf("first", copied.id)))
        assertNull(quiz.mergePracticeRecords(copies.map { it.id }.toSet()))
    }

    @Test fun deletingLastBankKeepsPracticeAndExamDetailsAcrossRestartAndBackup() {
        seed()
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        quiz.selectBanks(listOf("a"))
        assertTrue(quiz.startSequentialPracticeSession(1, setOf(QuestionType.SINGLE)))
        quiz.toggleAnswer("B", false)
        quiz.submitPracticeQuestion()
        quiz.completePracticeSession()
        assertTrue(quiz.startExam(1, 10))
        quiz.toggleExamAnswer("A", false)
        quiz.submitExam()
        val ids = quiz.studyRecords.map { it.id }
        assertEquals(2, ids.size)
        assertTrue(quiz.wrongBook.isNotEmpty())
        listOf("a", "b", "c").forEach { quiz.deleteBank(context, it) }
        fun checkRecords() {
            assertTrue(quiz.banks.isEmpty())
            assertTrue(quiz.wrongBook.isEmpty())
            assertEquals(ids, quiz.studyRecords.map { it.id })
            val results = quiz.studyRecords.map { it.questionResults.single() }
            assertEquals(setOf("A","B"), results.map { it.userAnswer.single() }.toSet())
            for (result in results) {
                assertEquals("题目 a", result.question.question)
                assertEquals("乙", result.question.options.last().text)
                assertEquals(listOf("A"), result.question.answer)
            }
        }
        checkRecords()
        quiz.resetForTesting()
        quiz.init(context)
        checkRecords()
        val backup = quiz.exportFullBackupZip()
        quiz.clearAllLocalData(context)
        assertTrue(quiz.studyRecords.isEmpty())
        val status = quiz.importBackupBytes(context, "history.zip", backup)
        assertFalse(status, status.contains("失败"))
        checkRecords()
        assertTrue(quiz.deleteStudyRecord(ids.first()))
        assertEquals(ids.last(), quiz.studyRecords.single().id)
    }

    @Test fun deletingOneBankKeepsBothQuestionsOfAMixedRecordEvenWithSharedIds() {
        seed()
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        assertTrue(quiz.startSequentialPracticeSession(2, setOf(QuestionType.SINGLE)))
        quiz.toggleAnswer("B", false)
        quiz.submitPracticeQuestion()
        quiz.nextQuestion()
        quiz.toggleAnswer("B", false)
        quiz.submitPracticeQuestion()
        quiz.completePracticeSession()
        quiz.deleteBank(context, "a")
        quiz.resetForTesting()
        quiz.init(context)
        val results = quiz.studyRecords.single().questionResults
        assertEquals(listOf("题目 a", "题目 b"), results.map { it.question.question })
        assertEquals(listOf("b"), quiz.wrongBook.map { it.bankId })
        assertEquals(1, studySessions(quiz.studyRecords, setOf("b"), null, false).single().answers.size)
    }

    @Test fun randomReviewKeepsSelectedOrderAndOnlyIncludesWrongChildren() {
        seed()
        val bank = quiz.banks.first()
        val questions = (1..10).map { n ->
            bank.questions.single().copy(id = "q$n", number = "$n", matchingGroupId = "group")
        }
        quiz.banks[0] = bank.copy(questions = questions)
        val wrong = questions.take(8).map {
            WrongQuestionEntry(bank.id, bank.name, it, listOf("B"), "练习", 0)
        }
        val shuffled = wrong.sortedForReview(WrongBookSort.RANDOM, 17L)
        assertEquals(shuffled, wrong.sortedForReview(WrongBookSort.RANDOM, 17L))
        assertNotEquals(shuffled, wrong.sortedForReview(WrongBookSort.RANDOM, 25L))
        assertEquals(wrong.toSet(), shuffled.toSet())
        assertTrue(quiz.startWrongBookPractice(shuffled.take(4)))
        assertEquals(shuffled.take(4).map { it.question }, quiz.practiceQuestions)
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        quiz.setRememberWrongBookStateEnabled(context, true)
        quiz.rememberWrongBookState(context, "all", "ALL", "RANDOM", setOf(QuestionType.SINGLE), "CUSTOM", 4)
        assertEquals("RANDOM", quiz.rememberedWrongBookSort)
    }

    @Test fun matchingChildrenShuffleOnlyInRandomPracticeAndStayWithinBank() {
        seed()
        val source = quiz.banks.flatMap { bank ->
            (1..6).map { n ->
                PracticeQuestionSource(bank.id, bank.name, bank.groupName, bank.questions.single().copy(
                    id = "q$n", number = "$n", matchingGroupId = "shared-id"
                ))
            }
        }
        val first = source.take(6)
        assertEquals(first, source.pickGroups(1, randomize = false, shuffleMatchingChildren = true))
        val exam = source.pickGroups(1, randomize = true, random = Random(42))
        assertEquals(first.map { it.question.id }, exam.map { it.question.id })
        val group = source.pickGroups(1, randomize = true, shuffleMatchingChildren = true, random = Random(42))
        assertEquals(exam.toSet(), group.toSet())
        assertNotEquals(exam, group)
    }

    @Test fun matchingChildrenShareOptionsAndScoreIndependently() {
        seed()
        val base = quiz.banks.first()
        val children = (137..139).map { n -> base.questions.single().copy(id = "child$n", number = "$n",
            matchingGroupId = "m1", commonAnalysis = "公共解析", question = "题干$n") }
        quiz.banks.clear()
        quiz.banks.add(base.copy(questions = children))
        quiz.selectBanks(listOf("a"))
        assertTrue(quiz.startExam(1, 10))
        assertEquals(listOf(0, 1, 2), quiz.matchingIndexes(true))
        listOf("A", "B", "A").forEach {
            quiz.toggleExamAnswer(it, false)
            quiz.nextExamQuestion()
        }
        quiz.submitExam()
        assertEquals(listOf(true, false, true), quiz.studyRecords.single().questionResults.map { it.correct })
        assertEquals("138", quiz.wrongBook.single().question.number)
        assertEquals(2.0 / 3, quiz.examEarnedScore() / quiz.examTotalScore(), 0.00001)
        assertEquals(children.first().options, quiz.wrongBook.single().question.options)
        val backup = quiz.exportFullBackupJson()
        assertTrue(backup.contains("MATCHING"))
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        quiz.importBackupJson(context, backup)
        val restored = quiz.banks.first().questions
        assertTrue(restored.all { it.matchingGroupId == "m1" && it.commonAnalysis == "公共解析" })
        assertTrue(quiz.startPracticeSession(1, setOf(QuestionType.SINGLE), randomize = true))
        assertEquals(3, quiz.practiceQuestions.size)
        quiz.toggleAnswer("B", false)
        quiz.goToPracticeQuestion(1)
        quiz.toggleAnswer("A", false)
        quiz.goToPracticeQuestion(0)
        assertEquals(listOf("B"), quiz.selectedAnswer)
        val types = setOf(QuestionType.SINGLE)
        assertEquals(1 to 3, quiz.sequentialPracticeRangePreview(1, types, quiz.SEQUENTIAL_START_FIRST))
        assertTrue(quiz.startSequentialPracticeSession(1, types, quiz.SEQUENTIAL_START_CUSTOM, 2))
        assertEquals("138", quiz.practiceQuestions.single().number)
        val options = ('A'..'H').map { Option("$it", "选项$it") }
        val group = children.map { it.copy(options = options) }
        val practice = group.map { q ->
            com.yiqiu.shirohaquiz.ui.screens.practiceDisplayOptions(q, true, 17L, q.id).map { it.originalKey }
        }
        val exam = group.map { q ->
            com.yiqiu.shirohaquiz.ui.screens.examDisplayOptions(q, true, 17L).map { it.originalKey }
        }
        assertEquals(1, practice.distinct().size)
        assertEquals(8, practice.first().distinct().size)
        assertEquals(practice, exam)
    }

    @Test fun quickEditAnalysisKeepsDraftResultAndCopies() {
        seed()
        val bank = quiz.banks.last()
        assertTrue(quiz.startSequentialPracticeSession(1, setOf(QuestionType.SINGLE), bank = bank, sourceLabel = bank.name))
        val q = quiz.currentPracticeQuestion()!!
        quiz.toggleAnswer("B", false)
        assertTrue(quiz.updateCurrentPracticeQuestion(q.copy(analysis = "新增")))
        assertEquals(listOf("B"), quiz.selectedAnswer)
        quiz.toggleCurrentPracticeFavorite(org.robolectric.RuntimeEnvironment.getApplication())
        assertFalse(quiz.submitPracticeQuestion()!!.correct)
        for (value in listOf("修改", "修改", "")) {
            assertTrue(quiz.updateCurrentPracticeQuestion(q.copy(analysis = value)))
            assertFalse(quiz.practiceLastResult!!.correct)
            assertEquals(listOf("B"), quiz.selectedAnswer)
            assertEquals(value, quiz.practiceAnswerResults.values.single().question.analysis)
            assertEquals(value, quiz.wrongBook.single().question.analysis)
            assertEquals(value, quiz.favoriteQuestions.single().question.analysis)
        }
        assertTrue(quiz.updateCurrentPracticeQuestion(q.copy(answer = listOf("B"))))
        assertNull(quiz.practiceLastResult)
        assertTrue(quiz.selectedAnswer.isEmpty())
        assertTrue(quiz.practiceAnswerResults.isEmpty())
    }

    @Test fun temporaryPracticeAndScopeChangesKeepTheirOwnSources() {
        seed()
        val bank = quiz.banks.last()
        val types = setOf(QuestionType.SINGLE)
        assertTrue(quiz.startSequentialPracticeSession(1, types, bank = bank, sourceLabel = bank.name))
        assertEquals("c", quiz.currentPracticeSourceBank()?.id)
        assertEquals(listOf("a", "b"), quiz.currentPracticeScopeBanks().map { it.id })
        quiz.selectBanks(emptyList())
        assertEquals(2, quiz.currentPracticeScopeBanks().size)
        quiz.selectBanks(listOf("b"))
        assertEquals("BANK:b", quiz.currentPracticeScopeKey())
        assertEquals("c", quiz.currentPracticeSourceBank()?.id)
        assertEquals("b", quiz.activePracticePoolSources().single().bankId)
        assertTrue(quiz.startRandomPracticeRangeSession(1..1, types, bank = bank, sourceLabel = bank.name))
        assertEquals("c", quiz.currentPracticeSourceBank()?.id)
        assertEquals("BANK:b", quiz.currentPracticeScopeKey())
    }

    @Test fun notesArePrivatePerBankAndSurviveRestartAndFullRestore() {
        seed()
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val note = StudyNote("个人理解", setOf("概念混淆"), listOf("AI 摘录"))
        assertTrue(quiz.saveNote("b", "same", note))
        assertNull(quiz.noteFor("a", "same"))
        assertFalse(quiz.saveNote("b", "missing", note))
        quiz.saveAskPreferences("通俗", "举例")
        quiz.resetForTesting()
        quiz.init(context)
        assertEquals(note, quiz.noteFor("b", "same"))
        assertEquals("通俗", quiz.askStyle)
        assertEquals("举例", quiz.askInstruction)
        val backup = quiz.exportFullBackupZip()
        val json = quiz.exportFullBackupJson()
        assertFalse(json.contains("举例"))
        assertFalse(quiz.exportBanksBackupJson(setOf("b")).contains("studyNotes"))
        assertTrue(quiz.saveNote("b", "same", StudyNote()))
        assertNull(quiz.noteFor("b", "same"))
        quiz.replaceContentFromBackupBytes(backup)
        assertEquals(note, quiz.noteFor("b", "same"))
        assertNull(quiz.noteFor("a", "same"))
        quiz.importBackupJson(context, json)
        assertEquals(2, quiz.banks.count { it.studyNotes["same"] == note })
        assertTrue(quiz.deleteQuestion(context, "b", "same"))
        assertNull(quiz.noteFor("b", "same"))
    }

    @Test fun customMasteryAppliesToNewAnswersAndCancellationResetsTheStreak() {
        seed()
        assertEquals(2, quiz.masteryThreshold)
        quiz.updateMasteryThreshold(3)
        fun answer(value: String) {
            assertTrue(quiz.startExam(2, 10))
            quiz.toggleExamAnswer(value, false)
            quiz.nextExamQuestion()
            quiz.toggleExamAnswer("A", false)
            quiz.submitExam()
        }
        answer("B")
        repeat(2) { answer("A") }
        assertEquals("复习中", quiz.wrongBook.single().status)
        answer("A")
        assertEquals("已掌握", quiz.wrongBook.single().status)
        quiz.updateMasteryThreshold(8)
        answer("A")
        assertEquals("已掌握", quiz.wrongBook.single().status)
        quiz.markWrongQuestionMastered(quiz.wrongBook.single(), false)
        assertEquals(0, quiz.wrongBook.single().streakCorrectCount)
        quiz.updateMasteryThreshold(1)
        answer("A")
        assertEquals("已掌握", quiz.wrongBook.single().status)
    }

    @Test fun wholeSequenceRetainsTheFirstFiveAcrossBanksRestartAndReview() {
        seed()
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val types = setOf(QuestionType.SINGLE)
        for (i in 0..1) {
            val bank = quiz.banks[i]
            quiz.banks[i] = bank.copy(questions = (1..546).map { n ->
                bank.questions.single().copy(id = "q$n", question = "${bank.id} 题目 $n")
            })
        }
        fun enter(id: String, mode: String = quiz.SEQUENTIAL_START_LAST, number: Int = 1) {
            val bank = quiz.banks.first { it.id == id }
            assertTrue(quiz.startSequentialPracticeSession(546, types, mode, number, bank = bank, wholeRange = true))
        }
        enter("a")
        repeat(5) { i ->
            quiz.toggleAnswer(if (i == 1) "B" else "A", false)
            quiz.submitPracticeQuestion()
            quiz.nextQuestion()
        }
        quiz.toggleAnswer("B", false)
        quiz.saveAndExitPractice()
        enter("b")
        assertEquals(0, quiz.practiceAnsweredCount())
        quiz.toggleAnswer("A", false)
        quiz.submitPracticeQuestion()
        quiz.endPracticeSession()
        quiz.resetForTesting()
        quiz.init(context)
        enter("a")
        assertEquals(546, quiz.practiceQuestions.size)
        assertEquals(1, quiz.practiceDisplayNumber(0))
        assertEquals(5, quiz.practiceIndex)
        assertEquals(5, quiz.practiceAnsweredCount())
        assertEquals(listOf("B"), quiz.selectedAnswer)
        quiz.goToPracticeQuestion(1)
        assertEquals(listOf("B"), quiz.selectedAnswer)
        assertNull(quiz.submitPracticeQuestion())
        assertEquals(1, quiz.wrongBook.single().wrongCount)
        quiz.endPracticeSession()
        enter("a", quiz.SEQUENTIAL_START_FIRST)
        assertEquals(0, quiz.practiceIndex)
        assertEquals(5, quiz.practiceAnsweredCount())
        quiz.endPracticeSession()
        enter("a", quiz.SEQUENTIAL_START_CUSTOM, 13)
        assertEquals(12, quiz.practiceIndex)
        assertEquals(546, quiz.practiceQuestions.size)
        quiz.toggleAnswer("A", false)
        quiz.submitPracticeQuestion()
        quiz.endPracticeSession()
        enter("a")
        assertEquals(6, quiz.practiceAnsweredCount())
        assertEquals(5, quiz.practiceIndex)
        quiz.restartWholeSequence()
        assertEquals(0, quiz.practiceAnsweredCount())
        assertEquals(0, quiz.practiceIndex)
        quiz.endPracticeSession()
        enter("b")
        assertEquals(1, quiz.practiceAnsweredCount())
        assertEquals(7, quiz.studyRecords.sumOf { it.total })
    }

    @Test fun savedAnswersFollowIdsAndOnlyChangedContentIsInvalidated() {
        seed()
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val types = setOf(QuestionType.SINGLE)
        val original = quiz.banks.first()
        val rows = (1..4).map { original.questions.single().copy(id = "q$it", question = "第 $it 题") }
        quiz.banks[0] = original.copy(questions = rows)
        fun enter() = assertTrue(quiz.startSequentialPracticeSession(4, types, bank = quiz.banks.first(), wholeRange = true))
        enter()
        repeat(2) {
            quiz.toggleAnswer("A", false)
            quiz.submitPracticeQuestion()
            quiz.nextQuestion()
        }
        quiz.resetForTesting()
        quiz.init(context)
        val bank = quiz.banks.first()
        quiz.banks[0] = bank.copy(questions = listOf(rows[2], rows[1].copy(answer = listOf("B")),
            rows[0].copy(analysis = "新解析"), rows[3]))
        enter()
        assertEquals("q3", quiz.currentPracticeQuestion()?.id)
        assertEquals(1, quiz.practiceAnsweredCount())
        assertNull(quiz.practiceResultCorrectAt(1))
        assertEquals(true, quiz.practiceResultCorrectAt(2))
        quiz.endPracticeSession()
        assertEquals(2, quiz.studyRecords.single().total)
        quiz.deleteStudyRecord(quiz.studyRecords.single().id)
        enter()
        assertEquals(0, quiz.practiceAnsweredCount())
        quiz.toggleAnswer("B", false)
        quiz.saveAndExitPractice()
        quiz.deleteBank(context, original.id)
        quiz.banks.add(0, original.copy(questions = rows))
        enter()
        assertEquals(0, quiz.practiceIndex)
        assertTrue(quiz.selectedAnswer.isEmpty())
        quiz.clearAllLocalData(context)
        assertNull(quiz.sequenceCursor("BANK:a", types, emptyList()))
    }

    @Test fun oldBookmarkGivesAPositionButDoesNotInventAnswers() {
        seed()
        val types = setOf(QuestionType.SINGLE)
        quiz.practiceSequentialProgress[quiz.currentPracticeScopeKey()] = 1
        assertTrue(quiz.startSequentialPracticeSession(2, types, wholeRange = true))
        assertEquals(2, quiz.practiceQuestions.size)
        assertEquals(1, quiz.practiceIndex)
        assertEquals(0, quiz.practiceAnsweredCount())
        quiz.endPracticeSession()
        assertTrue(quiz.startSequentialPracticeSession(1, types))
        assertEquals(1, quiz.practiceQuestions.size)
        assertEquals(2, quiz.practiceDisplayNumber(0))
    }

    @Test fun savingAndResumingRetainsAnswersAndOneRecordAcrossRestart() {
        seed()
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        quiz.setPracticeOptionShuffleEnabled(context, true)
        assertTrue(quiz.startSequentialPracticeSession(2, setOf(QuestionType.SINGLE)))
        val seed = quiz.practiceOptionShuffleSeed
        quiz.practiceTime.restore("a#same", 1750)
        quiz.toggleAnswer("B", false)
        quiz.submitPracticeQuestion()
        quiz.nextQuestion()
        quiz.practiceTime.restore("b#same", 650)
        quiz.toggleAnswer("A", false)
        quiz.saveAndExitPractice()
        val id = quiz.studyRecords.single().id
        assertEquals(1, quiz.studyRecords.single().durationSeconds)
        quiz.resetForTesting()
        quiz.init(context)
        assertTrue(quiz.resumeSavedRound())
        assertEquals(seed, quiz.practiceOptionShuffleSeed)
        assertTrue(quiz.sessionShuffle)
        assertEquals(1, quiz.practiceIndex)
        assertEquals(listOf("A"), quiz.selectedAnswer)
        assertEquals(false, quiz.practiceAnswerResults["a#same"]?.correct)
        assertEquals(650L, quiz.practiceTime.read("b#same"))
        quiz.submitPracticeQuestion()
        quiz.completePracticeSession()
        assertEquals(id, quiz.studyRecords.single().id)
        assertEquals(2, quiz.studyRecords.single().total)
        assertEquals(2, quiz.studyRecords.single().durationSeconds)
        assertEquals(2400L, studyMetrics(quiz.studyRecords, emptySet(), null, true).timeMs)
        assertEquals(1, quiz.wrongBook.single().wrongCount)
        assertNull(quiz.savedRoundLabel)
    }

    @Test fun reciteUsesScopeNumbersAndRestoresVisitsWithoutCountingAnswers() {
        seed()
        assertTrue(quiz.startSequentialPracticeSession(1, setOf(QuestionType.SINGLE),
            quiz.SEQUENTIAL_START_CUSTOM, 2, reciteMode = true))
        quiz.reciteVisited[0] = true
        assertEquals(2, quiz.practiceDisplayNumber(0))
        quiz.saveAndExitPractice()
        assertTrue(quiz.resumeSavedRound())
        assertEquals(2, quiz.practiceDisplayNumber(0))
        assertEquals(2, quiz.practiceDisplayTotal)
        assertTrue(0 in quiz.reciteVisited)
        assertTrue(quiz.studyRecords.isEmpty())
        assertTrue(quiz.filterProgress(quiz.activePracticePoolSources(), 2).isEmpty())
    }

    @Test fun batchReviewFollowsRoundChoiceAcrossPerfectGroupAndResume() {
        seed()
        val bank = quiz.banks.first()
        val questions = (1..8).map { bank.questions.single().copy(id = "q$it", question = "题目 $it") }
        quiz.banks[0] = bank.copy(questions = questions)
        quiz.setActiveBank(org.robolectric.RuntimeEnvironment.getApplication(), bank.id)
        assertTrue(quiz.startPracticeSession(8, setOf(QuestionType.SINGLE),
            practiceMode = quiz.PRACTICE_MODE_BATCH, batchGroupSize = 2, randomize = false))
        fun submit(second: String) {
            quiz.toggleAnswer("A", false)
            quiz.nextQuestion()
            quiz.toggleAnswer(second, false)
            assertTrue(quiz.submitPracticeBatch())
        }
        submit("B")
        assertEquals(0, quiz.practiceIndex)
        quiz.toggleBatchReviewWrongOnly()
        assertEquals(1, quiz.practiceIndex)
        assertTrue(quiz.startNextPracticeBatchGroup())
        submit("A")
        assertTrue(quiz.practiceWrongQuestionIndexes().isEmpty())
        assertEquals(2, quiz.practiceIndex)
        assertTrue(quiz.startNextPracticeBatchGroup())
        quiz.saveAndExitPractice()
        assertTrue(quiz.resumeSavedRound())
        submit("B")
        assertEquals(5, quiz.practiceIndex)
        quiz.toggleBatchReviewWrongOnly()
        assertTrue(quiz.startNextPracticeBatchGroup())
        submit("B")
        assertEquals(6, quiz.practiceIndex)
        assertTrue(quiz.isAllPracticeBatchGroupsSubmitted())
    }

    @Test fun batchWrongOnlyDefaultSurvivesRestartAndIsIndependentOfRoundToggle() {
        seed()
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        quiz.setBatchWrongOnlyDefault(context, true)
        quiz.resetForTesting()
        quiz.init(context)
        assertTrue(quiz.startPracticeSession(2, setOf(QuestionType.SINGLE),
            practiceMode = quiz.PRACTICE_MODE_BATCH, batchGroupSize = 2))
        quiz.toggleAnswer("A", false)
        quiz.nextQuestion()
        quiz.toggleAnswer("B", false)
        assertTrue(quiz.submitPracticeBatch())
        assertEquals(1, quiz.practiceIndex)
        quiz.toggleBatchReviewWrongOnly()
        assertFalse(quiz.batchReviewWrongOnly)
        assertTrue(quiz.batchWrongOnlyDefault)
    }

    @Test fun groupDraftCanResumeAndDeletedHistoryCannotBeResurrected() {
        seed()
        assertTrue(quiz.startPracticeSession(2, setOf(QuestionType.SINGLE),
            practiceMode = quiz.PRACTICE_MODE_BATCH, batchGroupSize = 1))
        quiz.toggleAnswer("A", false)
        assertTrue(quiz.submitPracticeBatch())
        assertTrue(quiz.startNextPracticeBatchGroup())
        quiz.toggleAnswer("B", false)
        val keys = (0..1).map(quiz::practiceSessionKeyAt)
        quiz.saveAndExitPractice()
        assertTrue(quiz.resumeSavedRound())
        assertEquals(keys, (0..1).map(quiz::practiceSessionKeyAt))
        assertEquals(1, quiz.practiceCurrentBatchStartIndex())
        assertTrue(quiz.isPracticeDraftAnswered(1))
        assertFalse(quiz.practiceBatchSubmitted)
        quiz.saveAndExitPractice()
        quiz.deleteRecords(setOf(quiz.studyRecords.single().id))
        assertFalse(quiz.resumeSavedRound())
    }

    @Test fun changedAnswerInvalidatesTheSavedRound() {
        seed()
        quiz.startSequentialPracticeSession(2, setOf(QuestionType.SINGLE))
        quiz.saveAndExitPractice()
        val bank = quiz.banks.first()
        quiz.banks[0] = bank.copy(questions = listOf(bank.questions.single().copy(answer = listOf("B"))))
        assertFalse(quiz.resumeSavedRound())
        assertTrue(quiz.practiceQuestions.isEmpty())
    }

    @Test fun crossGroupAnswersStayIndependentAndSurviveHistoryDeletion() {
        seed()
        assertEquals("c", quiz.activeBankId)
        assertTrue(quiz.startExam(2, 10))
        quiz.toggleExamAnswer("A", false)
        quiz.nextExamQuestion()
        assertEquals(1, quiz.examAnsweredCount())
        quiz.toggleExamAnswer("B", false)
        quiz.submitExam()
        val record = quiz.studyRecords.single()
        assertEquals(listOf("a", "b"), record.questionResults.map { it.sourceBankId })
        assertEquals(listOf(true, false), record.questionResults.map { it.correct })
        assertEquals("b", quiz.wrongBook.single().bankId)
        quiz.deleteRecords(setOf(record.id))
        assertTrue(quiz.studyRecords.isEmpty())
        assertEquals(2, quiz.filterProgress(quiz.activePracticePoolSources(), 2).size)
        assertEquals(1, quiz.wrongBook.size)
    }

    @Test fun blankExamItemsStayUnseenAndPartialTimeIsAttributedByBank() {
        seed()
        quiz.startExam(2, 10)
        quiz.toggleExamAnswer("A", false)
        quiz.submitExam()
        assertEquals("b", quiz.filterProgress(quiz.activePracticePoolSources(), 1).single().bankId)
        val record = quiz.studyRecords.single()
        val timed = record.copy(durationSeconds = 30, questionResults = record.questionResults.map { it.copy(elapsedMs = 2200) })
        val partial = studyMetrics(listOf(timed), setOf("a"), null, false)
        assertEquals(2200L, partial.timeMs)
        assertEquals(1, partial.exams)
        assertEquals(1, partial.longest?.position)
        val full = studyMetrics(listOf(timed), setOf("a", "b"), null, true)
        assertEquals(30000L, full.timeMs)
        assertEquals(2200.0, full.meanMs!!, 0.01)
    }

    @Test fun oldPracticeWallClockDoesNotOverrideAnswerTimesOrLeakIntoFilteredStats() {
        seed()
        assertTrue(quiz.startSequentialPracticeSession(2, setOf(QuestionType.SINGLE)))
        quiz.toggleAnswer("A", false)
        quiz.submitPracticeQuestion()
        quiz.nextQuestion()
        quiz.toggleAnswer("B", false)
        quiz.submitPracticeQuestion()
        quiz.completePracticeSession()
        val legacy = quiz.studyRecords.single().copy(durationSeconds = 138060)
        val timed = legacy.copy(questionResults = legacy.questionResults.mapIndexed { i, result ->
            result.copy(elapsedMs = if (i == 0) 30000L else 31800L)
        })
        assertEquals(61, timed.effectiveDurationSeconds)
        val full = studyMetrics(listOf(timed), emptySet(), null, true)
        assertEquals(61800L, full.timeMs)
        assertEquals(30900.0, full.meanMs!!, 0.01)
        assertEquals(30000L, studyMetrics(listOf(timed), setOf("a"), null, false).timeMs)
        val skipped = timed.copy(questionResults = listOf(
            timed.questionResults.first(), timed.questionResults.last().copy(userAnswer = emptyList())
        ))
        val session = studySessions(listOf(skipped), emptySet(), null, true).single()
        assertEquals(30000L, session.duration)
        assertEquals(session.duration, session.answers.sumOf { it.durationMs })
        assertEquals(0L, studyMetrics(listOf(skipped), setOf("b"), null, false).timeMs)
        assertEquals(138060000L, studyMetrics(listOf(legacy), emptySet(), null, true).timeMs)
        assertEquals(0L, studyMetrics(listOf(legacy), setOf("a"), null, false).timeMs)
        assertNull(legacy.copy(durationSeconds = null).effectiveDurationSeconds)
    }

    @Test fun revisitingAQuestionAccumulatesOnlyForegroundTime() {
        var clock = 0L
        val timer = QuestionTime { clock }
        timer.focus("a")
        clock += 100
        timer.focus(null)
        clock += 900
        timer.focus("b")
        clock += 70
        timer.focus("a")
        clock += 20
        assertEquals(120L, timer.read("a"))
        assertEquals(70L, timer.read("b"))
    }

    @Test fun mergingSameBackupKeepsIndependentRecordsAndOriginalQuestionSnapshots() {
        seed()
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        quiz.startSequentialPracticeSession(1, setOf(QuestionType.SINGLE))
        quiz.toggleAnswer("A", false)
        quiz.submitPracticeQuestion()
        quiz.completePracticeSession()
        val first = quiz.studyRecords.single()
        val snapshot = first.questionResults.single()
        quiz.studyRecords[0] = first.copy(durationSeconds = 138060,
            questionResults = listOf(snapshot.copy(elapsedMs = 30900)))
        val bank = quiz.banks[0]
        quiz.banks[0] = bank.copy(questions = listOf(bank.questions.single().copy(question = "新版", answer = listOf("B"))))
        val backup = quiz.exportFullBackupJson()
        assertEquals(30, org.json.JSONObject(backup).getJSONArray("studyRecords").getJSONObject(0).getInt("durationSeconds"))
        quiz.importBackupJson(context, backup)
        val imported = quiz.studyRecords.first()
        assertNotEquals(first.id, imported.id)
        assertEquals(snapshot.question.question, imported.questionResults.single().question.question)
        assertEquals(listOf("A"), imported.questionResults.single().question.answer)
        quiz.previewBackupBytes(quiz.exportFullBackupJson().toByteArray())
        quiz.deleteRecords(setOf(imported.id))
        assertEquals(first.id, quiz.studyRecords.single().id)
    }

    @Test fun startupRepairsExistingDuplicateRecordIdsWithoutDroppingEitherAttempt() {
        seed()
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        quiz.startSequentialPracticeSession(1, setOf(QuestionType.SINGLE))
        quiz.toggleAnswer("A", false)
        quiz.submitPracticeQuestion()
        quiz.completePracticeSession()
        quiz.studyRecords.add(quiz.studyRecords.single().copy(title = "另一场"))
        quiz.selectBanks(listOf("a"))
        quiz.resetForTesting()
        quiz.init(context)
        val ids = quiz.studyRecords.map { it.id }
        assertEquals(2, ids.distinct().size)
        quiz.resetForTesting()
        quiz.init(context)
        assertEquals(ids, quiz.studyRecords.map { it.id })
    }

    @Test fun trialBanksAreIdempotentAndTimed() {
        seed()
        quiz.loadTrialBanks(true)
        quiz.loadTrialBanks(true)
        assertEquals(4, quiz.currentPracticeScopeBanks().size)
        assertEquals(80, quiz.activePracticePoolSources().size)
        val stats = studyMetrics(quiz.studyRecords, emptySet(), null, true)
        assertEquals(14, stats.exams)
        assertEquals(14, stats.practice)
        assertEquals(4, stats.longest?.position)
        assertEquals(148000L, stats.longest?.ms)
        val sessions = studySessions(quiz.studyRecords, emptySet(), null, true)
        assertEquals(14, sessions.count { it.scoreRate != null })
        assertTrue(sessions.map { it.day }.distinct().size >= 24)
        val answers = sessions.flatMap { it.answers }
        assertTrue(answers.repeatResults().any { it.result.correct })
        assertTrue(answers.medianTime()!! < stats.meanMs!!)
        assertEquals(30, quiz.filterProgress(quiz.activePracticePoolSources(), 2).size)
    }
}
