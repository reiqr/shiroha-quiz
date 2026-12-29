package com.yiqiu.shirohaquiz.state

import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.ui.screens.examBankCounts
import com.yiqiu.shirohaquiz.ui.screens.progressRows
import org.junit.Assert.*
import org.junit.Test

class RecordPaperTest {
    private fun item(bank: String, id: String, type: QuestionType = QuestionType.SINGLE, group: String = "") =
        PracticeQuestionSource(bank, bank, "组", Question(id = id, type = type, question = "题目", matchingGroupId = group))

    @Test fun summarySeparatesSameIdAcrossBanksAndKeepsPriorAttempts() {
        val a = item("a", "same")
        val b = item("b", "same")
        val seen = item("b", "seen")
        val banks = listOf(QuizBank("a", "同名", listOf(a.question)),
            QuizBank("b", "同名", listOf(b.question,seen.question), practicedIds = setOf("seen")))
        fun hit(source: PracticeQuestionSource, right: Boolean) = StudyQuestionResult(source.question,
            listOf("A"), emptyList(), right, "A", sourceBankId = source.bankId, elapsedMs = 1500L)
        val first = StudyRecord("r1", null, "全部", "练习", "", 2, 1, 1L,
            questionResults = listOf(hit(a, false), hit(b, true)))
        val second = first.copy(id = "r2", timestamp = 2L, questionResults = listOf(hit(a, true)))
        val legacy = first.copy(id = "legacy", bankId = "b", questionResults = emptyList())
        val rows = progressRows(listOf(a,b,seen), banks, listOf(first,second,legacy))
        assertEquals(listOf(2,1,0), rows.map { it.hits.size })
        assertEquals(1, rows.first().wrong)
        assertEquals(3000L, rows.first().elapsed)
        assertTrue(rows.first().hits.first().result.correct)
        assertTrue(rows.last().seen)
    }

    @Test fun percentagesAreExactAndRecheckScopeAndCount() {
        val ids = listOf("a", "b", "c")
        val plan = listOf("%","a","50","b","25","c","25")
        assertEquals(listOf(3,1,1), examBankCounts(plan, ids, 5)?.values?.toList())
        assertNull(examBankCounts(plan, ids.reversed(), 5))
        assertNull(examBankCounts(listOf("#","a","2","b","1","c","1"),ids,5))
        assertEquals(listOf(2,1),distributeExamTotal(3,listOf(1,1)))
    }

    @Test fun quotasReassignScarceTypeAndRejectInsufficientCapacity() {
        val a = item("a","one")
        val b = item("b","one")
        val judge = item("a","two",QuestionType.JUDGE)
        val pool = listOf(a,judge,b)
        val types = mapOf(QuestionType.SINGLE to 1, QuestionType.JUDGE to 1)
        val result = allocatedExamItems(pool,mapOf("a" to 1, "b" to 1),types)
        assertEquals(setOf(b,judge),result?.toSet())
        assertNull(allocatedExamItems(pool,mapOf("b" to 2),types))
        assertNull(allocatedExamItems(pool,mapOf("a" to 2),mapOf(QuestionType.JUDGE to 2)))
    }

    @Test fun exactQuotasNeverTruncateOrOverdrawMatchingBlocks() {
        val a = (1..3).map { item("a","a$it",group="same") }
        val b = (1..2).map { item("b","b$it",group="same") }
        val pool = a + b + item("a","single")
        val suggestion = requireNotNull(suggestExamCounts(pool, listOf("a","b"), 4, null))
        assertNotNull(allocatedExamItems(pool, listOf("a","b").zip(suggestion).toMap(),null))
        assertNull(allocatedExamItems(pool,mapOf("a" to 2,"b" to 2),null))
        val result = requireNotNull(allocatedExamItems(pool,mapOf("a" to 3,"b" to 2),null))
        assertEquals(a, result.filter { it.bankId == "a" })
        assertEquals(b, result.filter { it.bankId == "b" })
    }
}
