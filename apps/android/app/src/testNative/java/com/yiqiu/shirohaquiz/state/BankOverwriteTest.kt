package com.yiqiu.shirohaquiz.state

import android.content.Context
import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BankOverwriteTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("shiroha_quiz_native", Context.MODE_PRIVATE).edit().clear().commit()
        QuizRepository.resetForTesting()
        snapshotFile().deleteRecursively()
        QuizRepository.init(context)
    }

    @After
    fun tearDown() {
        QuizRepository.resetForTesting()
        snapshotFile().deleteRecursively()
    }

    private fun snapshotFile(): File = File(context.filesDir, "bank_overwrite_snapshot_v1.json")

    @Test
    fun strictIdentityRequiresConfirmationForImagesSymbolsAndShortDuplicates() {
        val a = q("a", "1", "计算功率 1mW")
        val b = q("b", "2", "计算 x²")
        val image = q("image", "3", "图中物体是什么").copy(images = listOf(
            com.yiqiu.shirohaquiz.importer.model.QuestionImage(localPath = "original.png")))
        val dup = q("d", "4", "选图")
        val matches = BankOverwriteMatcher.align(
            listOf(a, b, image, dup, dup.copy(id = "e")),
            listOf(a.copy(question = "计算功率 1MW"), b.copy(question = "计算 x2"), image.copy(images = emptyList()), dup)
        )
        assertTrue(matches.all { it?.doubtful == true })
        assertTrue(BankOverwriteDoubtReason.IMAGE_REVIEW in matches[2]!!.reasons)
        assertTrue(BankOverwriteDoubtReason.DUPLICATE_STEM in matches[3]!!.reasons)
    }

    @Test
    fun importedJsonIdsCannotReattachUnconfirmedNotesOrWrongEntries() {
        val old = q("kept-in-json", "1", "下列哪项说法正确")
        val other = q("other", "2", "网络设备的主要功能")
        seedBank(questions = listOf(old, other), notes = mapOf(old.id to StudyNote("旧笔记")),
            wrong = listOf(WrongQuestionEntry("bank1", "网络题库", old, listOf("B"), "练习", 1L)),
            practiced = setOf(old.id))
        val incoming = listOf(old.copy(question = "下列哪项说法不正确"), other.copy(question = "海洋的平均深度"))
        val result = QuizRepository.overwriteBankWithImportedQuestions(context, "bank1", incoming)
        assertTrue(result is BankOverwriteOutcome.Success)
        val bank = QuizRepository.banks.single()
        assertTrue(bank.questions.none { it.id in setOf(old.id, other.id) })
        assertTrue(bank.studyNotes.isEmpty())
        assertTrue(bank.practicedIds.isEmpty())
        assertEquals(old.question, QuizRepository.wrongBook.single().question.question)
    }

    @Test
    fun progressRecallAndSavedRoundSurviveUndoWithoutRollingBackOtherBanks() {
        val quiz = QuizRepository
        val a = q("a", "1", "第一道题目").copy(chapterId = "c")
        val b = q("b", "2", "第二道题目").copy(chapterId = "c")
        seedBank(questions = listOf(a, b))
        quiz.banks[0] = quiz.banks[0].copy(chapters = listOf(BankChapter("c", "第一章")))
        seedBank("bank2", "另一题库", listOf(a.copy(chapterId = "")))
        quiz.setActiveBank(context, "bank1")
        assertTrue(quiz.rateRecall("bank1", "a", 3))
        assertTrue(quiz.rateRecall("bank1", "b", 4))
        assertTrue(quiz.startSequentialPracticeSession(2, setOf(QuestionType.SINGLE), bank = quiz.banks[0]))
        quiz.toggleAnswer("A", false)
        quiz.submitPracticeQuestion()
        quiz.nextQuestion()
        quiz.saveAndExitPractice()
        val label = quiz.savedRoundLabel
        assertNotNull(label)
        val key = ChapterPracticeScope("bank1", "c").progressKey
        quiz.practiceSequentialProgress[key] = 1
        quiz.practiceSequentialProgress["BANK:bank1"] = 1
        val history = quiz.studyRecords.single().id
        val revised = listOf(b.copy(chapterId = "new"), a.copy(chapterId = "new", answer = listOf("B")))
        assertTrue(quiz.overwriteBankWithImportedQuestions(context, "bank1", revised,
            chapters = listOf(BankChapter("new", "第一章"))) is BankOverwriteOutcome.Success)
        assertEquals(0, quiz.practiceSequentialProgress[key])
        assertEquals(0, quiz.practiceSequentialProgress["BANK:bank1"])
        assertEquals(setOf("b"), quiz.banks.first().recall.keys)
        assertNull(quiz.savedRoundLabel)
        quiz.resetForTesting()
        quiz.init(context)
        assertEquals(setOf("b"), quiz.banks.first().recall.keys)
        assertTrue(quiz.rateRecall("bank2", "a", 2))
        assertTrue(quiz.undoLastBankOverwrite(context))
        assertEquals(history, quiz.studyRecords.single().id)
        assertEquals(1, quiz.practiceSequentialProgress[key])
        assertEquals(1, quiz.practiceSequentialProgress["BANK:bank1"])
        assertEquals(setOf("a", "b"), quiz.banks.first().recall.keys)
        assertEquals(2, quiz.banks.last().recall.getValue("a").reviews.single().second)
        assertEquals(label, quiz.savedRoundLabel)
        assertTrue(quiz.resumeSavedRound())
        assertEquals(1, quiz.practiceIndex)
    }

    @Test
    fun mixedBankHistoryAndSameIdWrongQuestionsRemainIndependent() {
        val quiz = QuizRepository
        val a = q("same", "1", "甲库题目")
        val b = q("same", "1", "乙库题目")
        seedBank(questions = listOf(a))
        seedBank("bank2", "另一个题库", listOf(b))
        quiz.setActiveBank(context, "bank1")
        quiz.selectBanks(listOf("bank1", "bank2"))
        assertTrue(quiz.startSequentialPracticeSession(2, setOf(QuestionType.SINGLE)))
        quiz.toggleAnswer("B", false)
        quiz.submitPracticeQuestion()
        quiz.nextQuestion()
        quiz.toggleAnswer("B", false)
        quiz.submitPracticeQuestion()
        quiz.completePracticeSession()
        val original = quiz.studyRecords.single()
        assertEquals(2, original.questionResults.size)
        assertTrue(quiz.overwriteBankWithImportedQuestions(context, "bank1", listOf(a.copy(answer = listOf("B"))))
            is BankOverwriteOutcome.Success)
        assertEquals("B", quiz.wrongBook.single { it.bankId == "bank1" }.question.answer.single())
        assertEquals("A", quiz.wrongBook.single { it.bankId == "bank2" }.question.answer.single())
        assertEquals(original, quiz.studyRecords.single())
        assertTrue(quiz.undoLastBankOverwrite(context))
        assertEquals(original, quiz.studyRecords.single())
        assertEquals(2, quiz.wrongBook.count { it.question.answer == listOf("A") })
    }

    @Test
    fun manySimilarQuestionsKeepUniqueCandidatesWithoutAutoConfirming() {
        val old = (1..1500).map { n -> q("q$n", "$n", "下列关于第${n}个网络协议的说法正确的是") }
        val revised = old.asReversed().map { it.copy(question = it.question + "？") }
        val preview = BankOverwriteMatcher.preview(old, revised)
        assertEquals(0, preview.confidentCount)
        assertEquals(old.size, preview.doubtfulItems.size)
        assertEquals(old.size, preview.doubtfulItems.map { it.oldIndex }.distinct().size)
    }

    @Test
    fun damagedSnapshotDoesNotEraseLearningDataAndDeleteInvalidatesUndo() {
        val old = q("old", "1", "网络中最常用的协议")
        seedBank(questions = listOf(old), favorites = listOf(FavoriteQuestionEntry("bank1", "网络题库", old, 1L)))
        val revised = old.copy(answer = listOf("B"))
        val quiz = QuizRepository
        assertTrue(quiz.overwriteBankWithImportedQuestions(context, "bank1", listOf(revised)) is BankOverwriteOutcome.Success)
        snapshotFile().writeText(org.json.JSONObject(snapshotFile().readText()).put("favorites", "[]").toString())
        assertFalse(quiz.undoLastBankOverwrite(context))
        assertEquals("B", quiz.favoriteQuestions.single().question.answer.single())
        quiz.deleteBank(context, "bank1")
        assertFalse(snapshotFile().exists())
        assertFalse(quiz.undoLastBankOverwrite(context))
        assertTrue(quiz.banks.isEmpty())
    }

    @Test
    fun onlyLastUpdateIsUndoableAndClearAllRemovesItsFile() {
        val a = q("a", "1", "一题多次修改")
        seedBank(questions = listOf(a))
        val quiz = QuizRepository
        for (answer in listOf("B", "C")) {
            assertTrue(quiz.overwriteBankWithImportedQuestions(context, "bank1", listOf(a.copy(answer = listOf(answer))))
                is BankOverwriteOutcome.Success)
        }
        assertTrue(quiz.undoLastBankOverwrite(context))
        assertEquals("B", quiz.banks.single().questions.single().answer.single())
        assertFalse(quiz.undoLastBankOverwrite(context))
        quiz.overwriteBankWithImportedQuestions(context, "bank1", listOf(a))
        quiz.clearAllLocalData(context)
        assertFalse(snapshotFile().exists())
        quiz.resetForTesting()
        quiz.init(context)
        assertFalse(quiz.hasBankOverwriteSnapshot)
        assertFalse(quiz.undoLastBankOverwrite(context))
    }

    private fun q(
        id: String,
        number: String,
        stem: String,
        answer: String = "A",
        options: List<String> = listOf("甲", "乙", "丙", "丁"),
        type: QuestionType = QuestionType.SINGLE
    ): Question = Question(
        id = id,
        number = number,
        type = type,
        question = stem,
        options = options.mapIndexed { index, text -> Option(('A' + index).toString(), text) },
        answer = listOf(answer)
    )

    private fun seedBank(
        id: String = "bank1",
        name: String = "网络题库",
        questions: List<Question>,
        wrong: List<WrongQuestionEntry> = emptyList(),
        favorites: List<FavoriteQuestionEntry> = emptyList(),
        notes: Map<String, StudyNote> = emptyMap(),
        practiced: Set<String> = emptySet(),
        slashed: List<SlashedQuestionEntry> = emptyList()
    ) {
        QuizRepository.banks.add(
            QuizBank(
                id = id,
                name = name,
                questions = questions,
                studyNotes = notes,
                practicedIds = practiced
            )
        )
        QuizRepository.wrongBook.addAll(wrong)
        QuizRepository.favoriteQuestions.addAll(favorites)
        QuizRepository.slashedQuestions.addAll(slashed)
    }

    @Test
    fun align_exactStemAndReorderMatchConfidentlyEvenWhenAnswerIsCorrected() {
        val old = listOf(
            q("old-1", "1", "TCP 协议提供面向连接的可靠字节流传输服务"),
            q("old-2", "2", "计算机网络中用于解析域名的协议是 DNS 协议")
        )
        val new = listOf(
            q("new-1", "1", "计算机网络中用于解析域名的协议是 DNS 协议"),
            q("new-2", "2", "TCP 协议提供面向连接的可靠字节流传输服务", answer = "B")
        )
        val aligned = BankOverwriteMatcher.align(old, new)
        assertEquals(1, aligned[0]?.oldIndex)
        assertEquals(0, aligned[1]?.oldIndex)
        assertFalse(aligned[0]!!.doubtful)
        assertFalse(aligned[1]!!.doubtful)

        val preview = BankOverwriteMatcher.preview(old, new)
        assertEquals(2, preview.confidentCount)
        assertTrue(preview.doubtfulItems.isEmpty())
        assertEquals(0, preview.newOnlyCount)
        assertEquals(0, preview.unmatchedOldCount)
        assertEquals(1, preview.changedContentCount)
    }

    @Test
    fun align_fuzzyStemAndNegationDifferenceAreDoubtful() {
        val old = listOf(
            q("old-1", "1", "下列关于面向对象三大特征的说法正确的是"),
            q("old-2", "2", "计算机网络中用于解析域名的协议是 DNS 协议")
        )
        val new = listOf(
            q("new-1", "1", "下列关于面向对象三大特征的说法不正确的是"),
            q("new-2", "2", "计算机网络中用于解析域名的协议是 DNS")
        )
        val aligned = BankOverwriteMatcher.align(old, new)
        assertEquals(0, aligned[0]?.oldIndex)
        assertEquals(1, aligned[1]?.oldIndex)
        assertTrue(aligned[0]!!.doubtful)
        assertTrue(BankOverwriteDoubtReason.STEM_CHANGED in aligned[0]!!.reasons)
        assertTrue(BankOverwriteDoubtReason.NEGATION_CHANGED in aligned[0]!!.reasons)
        assertTrue(aligned[1]!!.doubtful)
        assertTrue(BankOverwriteDoubtReason.STEM_CHANGED in aligned[1]!!.reasons)
        assertFalse(BankOverwriteDoubtReason.NEGATION_CHANGED in aligned[1]!!.reasons)

        val preview = BankOverwriteMatcher.preview(old, new)
        assertEquals(0, preview.confidentCount)
        assertEquals(2, preview.doubtfulItems.size)
        assertEquals(0, preview.newOnlyCount)
        assertEquals(0, preview.unmatchedOldCount)
    }

    @Test
    fun align_sameStemWithDifferentOptionsIsDoubtful() {
        val old = listOf(
            q("old-1", "1", "下列关于面向对象三大特征的说法正确的是", options = listOf("封装", "继承", "多态", "抽象"))
        )
        val new = listOf(
            q("new-1", "1", "下列关于面向对象三大特征的说法正确的是", options = listOf("封装", "继承", "重载", "多态"))
        )
        val aligned = BankOverwriteMatcher.align(old, new)
        assertEquals(0, aligned[0]?.oldIndex)
        assertTrue(aligned[0]!!.doubtful)
        assertTrue(BankOverwriteDoubtReason.OPTIONS_CHANGED in aligned[0]!!.reasons)
    }

    @Test
    fun align_sameStemWithDifferentTypeIsDoubtful() {
        val old = listOf(
            q("old-1", "1", "Java 中 String 类是不可变类", options = listOf("正确", "错误"))
        )
        val new = listOf(
            q("new-1", "1", "Java 中 String 类是不可变类", options = emptyList(), type = QuestionType.JUDGE)
        )
        val aligned = BankOverwriteMatcher.align(old, new)
        assertEquals(0, aligned[0]?.oldIndex)
        assertTrue(aligned[0]!!.doubtful)
        assertTrue(BankOverwriteDoubtReason.TYPE_CHANGED in aligned[0]!!.reasons)
    }

    @Test
    fun align_duplicateStemIsDoubtfulEvenWhenOptionsIdentifyTheCandidate() {
        val stem = "下列关于计算机存储器的说法正确的是"
        val old = listOf(
            q("old-1", "1", stem, options = listOf("甲", "乙", "丙", "丁")),
            q("old-2", "2", stem, options = listOf("子", "丑", "寅", "卯"))
        )
        val new = listOf(
            q("new-1", "1", stem, options = listOf("子", "丑", "寅", "卯"))
        )
        val aligned = BankOverwriteMatcher.align(old, new)
        assertEquals(1, aligned[0]?.oldIndex)
        assertTrue(aligned[0]!!.doubtful)
        assertTrue(BankOverwriteDoubtReason.DUPLICATE_STEM in aligned[0]!!.reasons)
    }

    @Test
    fun align_sameNumberFallbackMatchesModeratelyEditedStemOnlyWhenNumberIsUnique() {
        val old = listOf(
            q("old-7", "7", "数据库事务的四大特性通常简称为 ACID 特性")
        )
        val new = listOf(
            q("new-7", "7", "数据库事务的四大特性通常简称为 BASE 特性")
        )
        val aligned = BankOverwriteMatcher.align(old, new)
        assertEquals(0, aligned[0]?.oldIndex)
        assertTrue(aligned[0]!!.doubtful)
        assertTrue(BankOverwriteDoubtReason.STEM_CHANGED in aligned[0]!!.reasons)

        val duplicateNumberOld = listOf(
            q("a", "8", "光合作用是植物利用光能将二氧化碳和水转化为有机物的过程"),
            q("b", "8", "牛顿第一定律指出物体在不受外力时保持静止或匀速直线运动状态")
        )
        val duplicateNumberNew = listOf(
            q("c", "8", "光合作用将光能转化为化学能储存在有机物中")
        )
        assertNull(BankOverwriteMatcher.align(duplicateNumberOld, duplicateNumberNew)[0])
    }

    @Test
    fun preview_effectiveCountsDependOnPerQuestionConfirmations() {
        val old = listOf(
            q("old-1", "1", "TCP 协议提供面向连接的可靠字节流传输服务"),
            q("old-2", "2", "计算机网络中用于解析域名的协议是 DNS 协议")
        )
        val new = listOf(
            q("new-1", "1", "TCP 协议提供面向连接的可靠字节流传输服务"),
            q("new-2", "2", "计算机网络中用于解析域名的协议是 DNS")
        )
        val preview = BankOverwriteMatcher.preview(old, new)
        assertEquals(1, preview.confidentCount)
        assertEquals(1, preview.doubtfulItems.size)
        assertEquals("new-2", preview.doubtfulItems.single().newQuestion.id)
        assertEquals(0, preview.newOnlyCount)
        assertEquals(0, preview.unmatchedOldCount)
        assertEquals(1, preview.effectiveMatchedCount(emptySet()))
        assertEquals(1, preview.effectiveAddedCount(emptySet()))
        assertEquals(1, preview.effectiveUnmatchedOldCount(emptySet()))
        assertEquals(2, preview.effectiveMatchedCount(setOf("new-2")))
        assertEquals(0, preview.effectiveAddedCount(setOf("new-2")))
        assertEquals(0, preview.effectiveUnmatchedOldCount(setOf("new-2")))
    }

    @Test
    fun overwrite_inheritsConfidentAndConfirmedDoubtfulOnlyAndKeepsLearningData() {
        val old1 = q("old-1", "1", "TCP 协议提供面向连接的可靠字节流传输服务")
        val old2 = q("old-2", "2", "计算机网络中用于解析域名的协议是 DNS 协议")
        val old3 = q("old-3", "3", "下列关于面向对象三大特征的说法正确的是")
        seedBank(
            questions = listOf(old1, old2, old3),
            wrong = listOf(
                WrongQuestionEntry("bank1", "网络题库", old1, listOf("B"), "练习", 1000L, wrongCount = 3, status = "复习中", streakCorrectCount = 1),
                WrongQuestionEntry("bank1", "网络题库", old2, listOf("B"), "练习", 2000L),
                WrongQuestionEntry("bank1", "网络题库", old3, listOf("B"), "练习", 3000L)
            ),
            favorites = listOf(FavoriteQuestionEntry("bank1", "网络题库", old2, 4000L)),
            notes = mapOf(
                "old-1" to StudyNote("重点笔记一"),
                "old-2" to StudyNote("重点笔记二"),
                "old-3" to StudyNote("将被清理的旧题笔记")
            ),
            practiced = setOf("old-1", "old-2")
        )

        val new1 = q("new-1", "1", "TCP 协议提供面向连接的可靠字节流传输服务", answer = "B")
        val new2 = q("new-2", "2", "计算机网络中用于解析域名的协议是 DNS")
        val new3 = q("new-3", "3", "下列关于面向对象三大特征的说法正确的是", options = listOf("封装", "继承", "重载", "多态"))
        val new4 = q("new-4", "4", "HTTPS 协议默认使用的端口号是多少")

        val outcome = QuizRepository.overwriteBankWithImportedQuestions(
            context = context,
            bankId = "bank1",
            newQuestions = listOf(new1, new2, new3, new4),
            confirmedDoubtfulIds = setOf("new-2")
        )
        assertTrue(outcome is BankOverwriteOutcome.Success)
        val summary = (outcome as BankOverwriteOutcome.Success).summary
        assertEquals(4, summary.totalNew)
        assertEquals(2, summary.alignedCount)
        assertEquals(1, summary.confirmedDoubtfulCount)
        assertEquals(1, summary.skippedDoubtfulCount)
        assertEquals(2, summary.addedCount)
        assertEquals(1, summary.unmatchedOldCount)
        assertEquals(3, summary.keptWrongCount)
        assertEquals(0, summary.removedUnmatchedWrongCount)

        val bank = QuizRepository.banks.single()
        assertEquals(listOf("old-1", "old-2"), bank.questions.take(2).map { it.id })
        assertTrue(bank.questions.drop(2).none { it.id in setOf("old-3", "new-3", "new-4") })
        assertEquals(4, bank.questions.map { it.id }.distinct().size)
        assertEquals("B", bank.questions.first { it.id == "old-1" }.answer.single())
        assertEquals("计算机网络中用于解析域名的协议是 DNS", bank.questions.first { it.id == "old-2" }.question)
        assertTrue("old-1" in bank.practicedIds && "old-2" in bank.practicedIds)
        assertEquals(setOf("old-1", "old-2"), bank.studyNotes.keys)
        assertEquals("重点笔记一", bank.studyNotes["old-1"]?.text)

        // 匹配上的错题/收藏刷新为新版内容并保留学习状态
        val wrong1 = QuizRepository.wrongBook.first { it.question.id == "old-1" }
        assertEquals("B", wrong1.question.answer.single())
        assertEquals(3, wrong1.wrongCount)
        assertEquals("复习中", wrong1.status)
        assertEquals(1, wrong1.streakCorrectCount)
        assertEquals(listOf("B"), wrong1.lastAnswer)
        val wrong2 = QuizRepository.wrongBook.first { it.question.id == "old-2" }
        assertEquals("计算机网络中用于解析域名的协议是 DNS", wrong2.question.question)
        // 未确认的存疑旧题按未匹配处理：错题保留旧快照，新题使用新 ID
        val wrong3 = QuizRepository.wrongBook.first { it.question.id == "old-3" }
        assertEquals("下列关于面向对象三大特征的说法正确的是", wrong3.question.question)
        assertEquals(3, QuizRepository.wrongBook.size)
        assertEquals(1, QuizRepository.favoriteQuestions.size)
        assertEquals("old-2", QuizRepository.favoriteQuestions.single().question.id)
        assertEquals("计算机网络中用于解析域名的协议是 DNS", QuizRepository.favoriteQuestions.single().question.question)
        assertEquals(4000L, QuizRepository.favoriteQuestions.single().favoritedAt)
    }

    @Test
    fun overwrite_confirmingDoubtfulMatchesInheritsTheirIds() {
        val old1 = q("old-1", "1", "下列关于面向对象三大特征的说法正确的是")
        seedBank(questions = listOf(old1))

        val new1 = q("new-1", "1", "下列关于面向对象三大特征的说法不正确的是")
        val outcome = QuizRepository.overwriteBankWithImportedQuestions(
            context = context,
            bankId = "bank1",
            newQuestions = listOf(new1),
            confirmedDoubtfulIds = setOf("new-1")
        )
        val summary = (outcome as BankOverwriteOutcome.Success).summary
        assertEquals(1, summary.alignedCount)
        assertEquals(1, summary.confirmedDoubtfulCount)
        assertEquals(0, summary.skippedDoubtfulCount)
        assertEquals(0, summary.addedCount)
        assertEquals("old-1", QuizRepository.banks.single().questions.single().id)
        assertEquals("下列关于面向对象三大特征的说法不正确的是", QuizRepository.banks.single().questions.single().question)
    }

    @Test
    fun overwrite_keepUnmatchedFlagControlsUnmatchedWrongRemoval() {
        val old1 = q("old-1", "1", "第一道保留在错题本中的题目内容")
        val old2 = q("old-2", "2", "第二道旧文件里有但新文件中已删除的题目")
        seedBank(
            questions = listOf(old1, old2),
            wrong = listOf(
                WrongQuestionEntry("bank1", "网络题库", old1, listOf("B"), "练习", 1L),
                WrongQuestionEntry("bank1", "网络题库", old2, listOf("B"), "练习", 2L)
            )
        )

        val first = QuizRepository.overwriteBankWithImportedQuestions(
            context = context,
            bankId = "bank1",
            newQuestions = listOf(q("new-1", "1", "第一道保留在错题本中的题目内容")),
            keepUnmatchedEntries = true
        )
        assertEquals(2, (first as BankOverwriteOutcome.Success).summary.keptWrongCount)
        assertEquals(2, QuizRepository.wrongBook.size)

        val second = QuizRepository.overwriteBankWithImportedQuestions(
            context = context,
            bankId = "bank1",
            newQuestions = listOf(q("new-1b", "1", "第一道保留在错题本中的题目内容")),
            keepUnmatchedEntries = false
        )
        val summary = (second as BankOverwriteOutcome.Success).summary
        assertEquals(1, summary.keptWrongCount)
        assertEquals(1, summary.removedUnmatchedWrongCount)
        assertEquals(1, QuizRepository.wrongBook.size)
        assertEquals("old-1", QuizRepository.wrongBook.single().question.id)
    }

    @Test
    fun overwrite_undoRestoresBankWrongFavoriteAndSlashedState() {
        val old1 = q("old-1", "1", "TCP 协议提供面向连接的可靠字节流传输服务")
        val old2 = q("old-2", "2", "UDP 协议提供无连接的数据报服务")
        seedBank(
            questions = listOf(old1, old2),
            wrong = listOf(
                WrongQuestionEntry("bank1", "网络题库", old1, listOf("B"), "练习", 1000L),
                WrongQuestionEntry("bank1", "网络题库", old2, listOf("B"), "练习", 2000L)
            ),
            favorites = listOf(FavoriteQuestionEntry("bank1", "网络题库", old2, 3000L)),
            notes = mapOf("old-2" to StudyNote("旧题笔记")),
            slashed = listOf(SlashedQuestionEntry("bank1", "old-2", 4000L))
        )

        val outcome = QuizRepository.overwriteBankWithImportedQuestions(
            context = context,
            bankId = "bank1",
            newQuestions = listOf(q("new-1", "1", "TCP 协议提供面向连接的可靠字节流传输服务", answer = "B"))
        )
        assertTrue(outcome is BankOverwriteOutcome.Success)
        assertTrue(QuizRepository.hasBankOverwriteSnapshot)
        assertNotNull(QuizRepository.lastBankOverwriteSnapshotLabel)
        assertEquals(1, QuizRepository.banks.single().questions.size)
        assertEquals(2, QuizRepository.wrongBook.size)
        assertTrue(QuizRepository.slashedQuestions.isEmpty())
        assertFalse("旧题笔记" in QuizRepository.banks.single().studyNotes.values.map { it.text })

        assertTrue(QuizRepository.undoLastBankOverwrite(context))
        assertFalse(QuizRepository.hasBankOverwriteSnapshot)
        assertNull(QuizRepository.lastBankOverwriteSnapshotLabel)
        val restoredBank = QuizRepository.banks.single()
        assertEquals(listOf("old-1", "old-2"), restoredBank.questions.map { it.id })
        assertEquals("A", restoredBank.questions.first { it.id == "old-1" }.answer.single())
        assertEquals("UDP 协议提供无连接的数据报服务", restoredBank.questions.first { it.id == "old-2" }.question)
        assertEquals("旧题笔记", restoredBank.studyNotes["old-2"]?.text)
        assertEquals(2, QuizRepository.wrongBook.size)
        assertEquals(1, QuizRepository.favoriteQuestions.size)
        assertEquals("old-2", QuizRepository.favoriteQuestions.single().question.id)
        assertEquals(listOf("old-2"), QuizRepository.slashedQuestions.map { it.questionKey })
        assertFalse(snapshotFile().exists())
    }

    @Test
    fun overwrite_refusesEmptyImportAndMissingBankWithoutTouchingExistingData() {
        seedBank(questions = listOf(q("old-1", "1", "保持不变的题目内容")))

        val empty = QuizRepository.overwriteBankWithImportedQuestions(context, "bank1", emptyList())
        assertEquals(BankOverwriteOutcome.Failure(BankOverwriteFailure.EMPTY_QUESTIONS), empty)
        assertEquals("保持不变的题目内容", QuizRepository.banks.single().questions.single().question)
        assertFalse(QuizRepository.hasBankOverwriteSnapshot)
        assertFalse(snapshotFile().exists())

        val missing = QuizRepository.overwriteBankWithImportedQuestions(
            context, "missing", listOf(q("new-1", "1", "新题目内容"))
        )
        assertEquals(BankOverwriteOutcome.Failure(BankOverwriteFailure.BANK_NOT_FOUND), missing)
        assertEquals("保持不变的题目内容", QuizRepository.banks.single().questions.single().question)
    }

    @Test
    fun overwrite_abortsWithoutChangesWhenSnapshotCannotBeSaved() {
        val old1 = q("old-1", "1", "原始题目内容用于验证快照失败时不覆盖")
        seedBank(
            questions = listOf(old1),
            wrong = listOf(WrongQuestionEntry("bank1", "网络题库", old1, listOf("B"), "练习", 1000L))
        )
        // 让快照目标路径被同名目录占用，模拟快照写入失败。
        assertTrue(snapshotFile().mkdirs())

        val outcome = QuizRepository.overwriteBankWithImportedQuestions(
            context = context,
            bankId = "bank1",
            newQuestions = listOf(q("new-1", "1", "覆盖后的全新题目内容"))
        )
        assertEquals(BankOverwriteOutcome.Failure(BankOverwriteFailure.SNAPSHOT_FAILED), outcome)
        assertEquals("原始题目内容用于验证快照失败时不覆盖", QuizRepository.banks.single().questions.single().question)
        assertEquals("old-1", QuizRepository.banks.single().questions.single().id)
        assertEquals("原始题目内容用于验证快照失败时不覆盖", QuizRepository.wrongBook.single().question.question)
        assertFalse(QuizRepository.hasBankOverwriteSnapshot)
        assertNull(QuizRepository.lastBankOverwriteSnapshotLabel)
    }

    @Test
    fun overwrite_persistsAndSnapshotSurvivesReinit() {
        val old1 = q("old-1", "1", "TCP 协议提供面向连接的可靠字节流传输服务")
        seedBank(
            questions = listOf(old1),
            wrong = listOf(WrongQuestionEntry("bank1", "网络题库", old1, listOf("B"), "练习", 1000L))
        )

        val outcome = QuizRepository.overwriteBankWithImportedQuestions(
            context = context,
            bankId = "bank1",
            newQuestions = listOf(q("new-1", "1", "TCP 协议提供面向连接的可靠字节流传输服务", answer = "B"))
        )
        assertTrue(outcome is BankOverwriteOutcome.Success)
        val label = QuizRepository.lastBankOverwriteSnapshotLabel
        assertNotNull(label)

        // 模拟应用重启：清空内存状态后从持久化数据重新加载。
        QuizRepository.resetForTesting()
        QuizRepository.init(context)
        assertEquals(1, QuizRepository.banks.size)
        val reloadedBank = QuizRepository.banks.single()
        assertEquals("old-1", reloadedBank.questions.single().id)
        assertEquals("B", reloadedBank.questions.single().answer.single())
        assertEquals("B", QuizRepository.wrongBook.single().question.answer.single())
        assertTrue(QuizRepository.hasBankOverwriteSnapshot)
        assertEquals(label, QuizRepository.lastBankOverwriteSnapshotLabel)

        assertTrue(QuizRepository.undoLastBankOverwrite(context))
        assertEquals("A", QuizRepository.banks.single().questions.single().answer.single())
        assertEquals("A", QuizRepository.wrongBook.single().question.answer.single())
    }

    @Test
    fun imageMarkerRenameStillAlignsAndFlagsImageReview() {
        val old = q("old-img", "1", "根据下图分析关系模式 [[SHIROHA_IMAGE:img_0001]]")
        val revised = q("new-img", "1", "根据下图分析关系模式 [[SHIROHA_IMAGE:img_0009]]")
        val matches = BankOverwriteMatcher.align(listOf(old), listOf(revised))
        val match = matches.single()
        assertNotNull(match)
        assertEquals(0, match!!.oldIndex)
        assertEquals(1f, match.similarity)
        assertTrue(BankOverwriteDoubtReason.IMAGE_REVIEW in match.reasons)
    }

    @Test
    fun embeddedDataUriDoesNotBreakStemAlignment() {
        val fakeBase64 = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
        val old = q("old-data", "1", "请分析该E-R图并写出主码")
        val revised = q("new-data", "1", "请分析该E-R图并写出主码 ![图](data:image/png;base64,$fakeBase64)")
        val matches = BankOverwriteMatcher.align(listOf(old), listOf(revised))
        val match = matches.single()
        assertNotNull(match)
        assertEquals(0, match!!.oldIndex)
        assertEquals(1f, match.similarity)
        assertTrue(BankOverwriteDoubtReason.IMAGE_REVIEW in match.reasons)
    }

    @Test
    fun shortImageQuestionsDoNotCrossMatchByMarkerNoise() {
        val old = q("old-short", "1", "如图求值 [[SHIROHA_IMAGE:img_0001]]")
        val revised = q("new-short", "2", "如图选出 [[SHIROHA_IMAGE:img_0001]]")
        val matches = BankOverwriteMatcher.align(listOf(old), listOf(revised))
        assertNull(matches.single())
    }

    @Test
    fun pureImageOnlyQuestionMatchesByUniqueNumberAndFlagsImageReview() {
        val old = q("old-only-img", "7", "[[SHIROHA_IMAGE:img_0001]]")
        val revised = q("new-only-img", "7", "[[SHIROHA_IMAGE:img_0002]]")
        val matches = BankOverwriteMatcher.align(listOf(old), listOf(revised))
        val match = matches.single()
        assertNotNull(match)
        assertEquals(0, match!!.oldIndex)
        assertTrue(BankOverwriteDoubtReason.IMAGE_REVIEW in match.reasons)
    }
}
