package com.yiqiu.shirohaquiz.state

import android.content.Context
import android.util.Base64
import com.yiqiu.shirohaquiz.importer.model.InkPoint
import com.yiqiu.shirohaquiz.importer.model.InkStroke
import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionImage
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.importer.model.ScoreRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class BankSyncContentTest {
    private val repo = QuizRepository
    private lateinit var context: Context
    private val syncId = "0123456789abcdef0123456789abcdef"
    private val a = Question("a", "1", QuestionType.SINGLE, "选择正确的方向",
        listOf(Option("A", "向东"), Option("B", "向西")), listOf("A"), chapterId = "c")
    private val b = Question("b", "2", QuestionType.SHORT, "说明理由", answer = listOf("图示"),
        rubric = listOf(ScoreRule("方向", 1.5)), score = 1.5)
    private val bank = QuizBank("local", "地理", listOf(a, b), "必修", listOf(BankChapter("c", "第一章")))

    @Before fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("shiroha_quiz_native", Context.MODE_PRIVATE).edit().clear().commit()
        repo.resetForTesting()
        repo.init(context)
    }

    @After fun tearDown() {
        repo.resetForTesting()
        Dispatchers.resetMain()
    }

    private val png = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="

    @Test fun webFixtureKeepsTheSameBytesThroughNativeStorage() = runBlocking {
        // ShirohaSync.encodeBank on the math fixture in webdav-sync.test.cjs.
        val bytes = """{"schemaVersion":1,"bank":{"id":"0123456789abcdef0123456789abcdef","name":"数学","groupName":"理科","chapters":[{"id":"c1","title":"第一节"}],"questions":[
            {"id":"q1","number":"1","type":"SINGLE","question":"请看下图（12）\n【题图】","analysis":"说明","category":"","chapterId":"c1","options":[{"key":"A","text":"![选项](data:image/png;base64,$png)"},{"key":"B","text":"乙"}],"answer":["B"],"images":[{"id":"image_1","localPath":"data:image/png;base64,$png","order":1,"sizeBytes":68}],"version":1},
            {"id":"q2","number":"2","type":"SHORT","question":"简述","analysis":"","category":"","score":5,"options":[],"answer":["参考"],"rubric":[{"description":"要点","points":5}],"images":[],"version":1}]}}""".lines().joinToString("") { it.trimStart() }.toByteArray()
        val added = repo.applySyncBank(context, bytes, syncId, null)
        repo.resetForTesting()
        repo.init(context)
        assertEquals(added.id, repo.banks.single().id)
        assertArrayEquals(bytes, repo.encodeSyncBank(repo.banks.single(), syncId))
    }

    @Test fun imagesAndScoringRoundTripWithoutPersonalFieldsOrPaths() = runBlocking {
        val file = File(context.filesDir, "question_assets/private-name.png")
        file.parentFile!!.mkdirs()
        file.writeBytes(Base64.decode(png, Base64.DEFAULT))
        val image = QuestionImage("figure", file.absolutePath, file.name, order = 1)
        val inline = "![选项图](data:image/png;base64,$png)"
        val question = a.copy(images = listOf(image), options = listOf(Option("A", inline), a.options.last()),
            inkStrokes = listOf(InkStroke(points = listOf(InkPoint(.5f, 1f)))), sourceFileId = "private-source",
            source = file.absolutePath, warnings = listOf("private-warning"))
        val source = bank.copy(questions = listOf(question, b), practicedIds = setOf("a"),
            studyNotes = mapOf("a" to StudyNote("private-note")), recall = mapOf("a" to RecallEntry()))
        val bytes = repo.encodeSyncBank(source, syncId)
        val json = bytes.decodeToString()
        for (field in listOf("private-", "inkStrokes", "practicedIds", "studyNotes", "recallV1", "question_assets"))
            assertFalse(field, json.contains(field))
        val added = repo.applySyncBank(context, bytes, syncId, null) { it.id }
        assertNotEquals(bank.id, added.id)
        assertNotEquals(syncId, added.id)
        assertEquals(added.id, repo.readBankSyncState())
        assertEquals(added.id, repo.activeBankId)
        assertEquals(bank.chapters, added.chapters)
        assertEquals(b, added.questions.last())
        assertEquals(inline, added.questions.first().options.first().text)
        assertArrayEquals(file.readBytes(), File(added.questions.first().images.single().localPath).readBytes())
        assertArrayEquals(bytes, repo.encodeSyncBank(added, syncId))
        assertTrue(repo.rateRecall(added.id, a.id, 3))
        val withRecall = repo.banks.single()
        val renamed = repo.applySyncBank(context, repo.encodeSyncBank(source.copy(name = "改名"), syncId), syncId, withRecall)
        assertEquals(withRecall.recall, renamed.recall)
        assertEquals(added.questions.first().images, renamed.questions.first().images)
        val gif = "data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///ywAAAAAAQABAAACAUwAOw=="
        val different = question.copy(images = listOf(image.copy(localPath = gif)))
        val revised = repo.encodeSyncBank(source.copy(questions = listOf(different, b)), syncId)
        repo.applySyncBank(context, revised, syncId, renamed)
        repo.resetForTesting()
        repo.init(context)
        assertTrue(repo.banks.single().recall.isEmpty())
        assertArrayEquals(revised, repo.encodeSyncBank(repo.banks.single(), syncId))
        repo.clearAllLocalData(context)
        assertNull(repo.readBankSyncState())
    }

    @Test fun updateKeepsOnlyLocalLearningDataAndRemapsPositionsByStableId() = runBlocking {
        val pen = InkStroke(points = listOf(InkPoint(.5f, 2f), InkPoint(.6f, 4f)))
        val local = bank.copy(questions = listOf(a.copy(inkStrokes = listOf(pen)), b),
            practicedIds = setOf("a"), studyNotes = mapOf("a" to StudyNote("笔记")))
        repo.banks.add(local)
        repo.wrongBook.add(WrongQuestionEntry(local.id, local.name, a, listOf("B"), "练习", 1L, wrongCount = 3))
        repo.favoriteQuestions.add(FavoriteQuestionEntry(local.id, local.name, a, 2L))
        repo.practiceSequentialProgress["BANK:local"] = 0
        val changed = bank.copy(name = "新版", questions = listOf(b, a.copy(answer = listOf("B"))))
        val bytes = repo.encodeSyncBank(changed, syncId)
        val result = repo.applySyncBank(context, bytes, syncId, local) { "base2" }
        assertEquals(local.id, result.id)
        assertEquals(1, repo.practiceSequentialProgress["BANK:local"])
        assertEquals(local.practicedIds, result.practicedIds)
        assertEquals(local.studyNotes, result.studyNotes)
        assertEquals(listOf(pen), result.questions.last().inkStrokes)
        assertEquals(result.questions.last(), repo.wrongBook.single().question)
        assertEquals(3, repo.wrongBook.single().wrongCount)
        assertEquals("新版", repo.favoriteQuestions.single().bankName)
        assertEquals(listOf("B"), repo.favoriteQuestions.single().question.answer)
        repo.resetForTesting()
        repo.init(context)
        assertEquals("base2", repo.readBankSyncState())
        assertEquals(local.studyNotes, repo.banks.single().studyNotes)
        assertEquals("新版", repo.banks.single().name)
        assertArrayEquals(bytes, repo.encodeSyncBank(repo.banks.single(), syncId))
    }

    @Test fun staleBusyLostHistoryAndMalformedInputsCannotChangeTheLibrary() {
        repo.banks.add(bank)
        repo.saveBankSyncState("base1")
        val bytes = repo.encodeSyncBank(bank, syncId)
        fun rejected(data: ByteArray, expected: QuizBank = bank) {
            assertThrows(Exception::class.java) {
                runBlocking { repo.applySyncBank(context, data, syncId, expected) { "base2" } }
            }
            assertEquals(bank, repo.banks.single())
            assertEquals("base1", repo.readBankSyncState())
        }
        rejected(bytes, bank.copy(name = "旧预览"))
        assertTrue(repo.startSequentialPracticeSession(1, setOf(QuestionType.SINGLE), bank = bank))
        assertTrue(repo.syncBankBusy(bank.id))
        rejected(bytes)
        repo.endPracticeSession()
        assertFalse(repo.syncBankBusy(bank.id))
        val past = StudyQuestionResult(a, listOf("B"), correct = false, answerText = "A", sourceBankId = bank.id)
        repo.studyRecords.add(StudyRecord("old", null, "跨库", "练习", "历史", 1, 0, 1L, questionResults = listOf(past)))
        val removed = repo.encodeSyncBank(bank.copy(questions = listOf(b)), syncId)
        rejected(removed)
        for ((key, value) in listOf("id" to "b", "inkStrokes" to "private", "futureField" to true,
            "chapterId" to "missing", "analysis" to "![图](file:///outside)")) {
            val root = JSONObject(bytes.decodeToString())
            root.getJSONObject("bank").getJSONArray("questions").getJSONObject(0).put(key, value)
            rejected(root.toString().toByteArray())
        }
        val copy = runBlocking { repo.applySyncBank(context, removed, syncId, null) }
        assertNotEquals(bank.id, copy.id)
        assertEquals(bank, repo.banks.first())
        assertEquals(past, repo.studyRecords.single().questionResults.single())
    }
}
