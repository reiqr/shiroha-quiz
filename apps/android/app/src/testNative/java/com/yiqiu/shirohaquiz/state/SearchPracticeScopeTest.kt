package com.yiqiu.shirohaquiz.state

import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SearchPracticeScopeTest {
    private val repo = QuizRepository
    private val first = Question(
        id = "duplicate", type = QuestionType.SINGLE, question = "材料题一",
        options = listOf(Option("A", "甲"), Option("B", "乙")), answer = listOf("A")
    )
    private val a = QuizBank("a", "甲库", listOf(first))
    private val b = QuizBank("b", "乙库", listOf(
        first.copy(question = "材料题二", matchingGroupId = "b1"),
        first.copy(id = "other", question = "材料题三", matchingGroupId = "b1")
    ))
    private val results = QuestionSearchEngine.search(listOf(a, b), null, "材料", QuestionSearchScope.AllBanks)

    @Before fun prepare() {
        repo.resetForTesting()
        repo.banks.addAll(listOf(a, b))
        repo.setPracticeBankScope(RuntimeEnvironment.getApplication(), a.id)
    }

    @After fun clean() {
        repo.resetForTesting()
    }

    @Test fun duplicateIdsKeepTheirBankAndResumeWithoutUnselectedMatchingSibling() {
        val original = repo.currentPracticeScopeKey()
        val scope = SearchPracticeScope("材料", results.take(2), false)
        val items = scope.sources(repo.banks)
        assertEquals(listOf("a", "b"), items.map { it.bankId })
        assertTrue(scope.start(items, 2, null, false, QuizRepository.PRACTICE_MODE_INSTANT, 2, false))
        assertNotEquals(repo.practiceSessionKeyAt(0), repo.practiceSessionKeyAt(1))
        repo.toggleAnswer("A", false)
        assertTrue(repo.submitPracticeQuestion()!!.correct)
        repo.nextQuestion()
        assertEquals("b", repo.currentPracticeSourceBank()?.id)
        repo.toggleCurrentPracticeFavorite(RuntimeEnvironment.getApplication())
        assertEquals("b", repo.favoriteQuestions.single().bankId)
        assertTrue(repo.canSaveRound())
        repo.saveAndExitPractice()
        assertTrue(repo.resumeSavedRound())
        assertEquals(2, repo.practiceQuestions.size)
        assertEquals("b", repo.currentPracticeSourceBank()?.id)
        repo.toggleAnswer("B", false)
        assertFalse(repo.submitPracticeQuestion()!!.correct)
        assertTrue(repo.repeatSearchRound())
        assertEquals(listOf("材料题一", "材料题二"), repo.practiceQuestions.map { it.question })
        assertEquals(0, repo.practiceAnsweredCount())
        assertEquals("b", repo.wrongBook.single().bankId)
        val record = repo.studyRecords.first()
        assertEquals("搜索练习 · 材料", record.scopeName)
        assertEquals(listOf("a", "b"), record.questionResults.map { it.sourceBankId })
        assertEquals(original, repo.currentPracticeScopeKey())
    }

    @Test fun partialMatchingSelectionUsesOnlyRequestedRangeAndRefreshesEditedQuestions() {
        val scope = SearchPracticeScope("材料", results, true)
        val updated = a.copy(questions = listOf(first.copy(question = "已编辑")))
        val items = scope.sources(listOf(updated, b))
        assertEquals("已编辑", items.first().question.question)
        assertFalse(scope.start(items, 1, 1..4, true, QuizRepository.PRACTICE_MODE_INSTANT, 1, true))
        assertTrue(scope.start(items, 1, 2..2, true, QuizRepository.PRACTICE_MODE_INSTANT, 1, true))
        assertTrue(repo.practiceSessionReciteMode)
        assertEquals("材料题二", repo.practiceQuestions.single().question)
        assertEquals("b", repo.currentPracticeSourceBank()?.id)
        assertTrue(scope.sources(emptyList()).isEmpty())
    }
}
