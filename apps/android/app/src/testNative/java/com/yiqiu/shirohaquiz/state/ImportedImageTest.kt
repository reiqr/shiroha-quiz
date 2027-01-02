package com.yiqiu.shirohaquiz.state

import com.yiqiu.shirohaquiz.state.QuizRepository as quiz
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import android.graphics.BitmapFactory
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImportedImageTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val json = """{
  "name": "同名图片ID覆盖复现",
  "questions": [
    {
      "id": "q1",
      "number": "1",
      "type": "single",
      "question": "第 1 题：下方应显示 1x1 红色图（red_diagram.png），不应变成蓝色图",
      "options": [
        { "key": "A", "text": "红色" },
        { "key": "B", "text": "蓝色" }
      ],
      "answer": ["A"],
      "images": [
        {
          "id": "img_0001",
          "sourceName": "red_diagram.png",
          "dataUrl": "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR4nGP4z8DwHwAFAAH/iZk9HQAAAABJRU5ErkJggg=="
        }
      ]
    },
    {
      "id": "q2",
      "number": "2",
      "type": "single",
      "question": "第 2 题：下方应显示 2x1 蓝色图（blue_flowchart.png）",
      "options": [
        { "key": "A", "text": "红色" },
        { "key": "B", "text": "蓝色" }
      ],
      "answer": ["B"],
      "images": [
        {
          "id": "img_0001",
          "sourceName": "blue_flowchart.png",
          "dataUrl": "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAIAAAABCAYAAAD0In+KAAAADklEQVR4nGNgYPj/H4QBDfsD/Yde1YcAAAAASUVORK5CYII="
        }
      ]
    }
  ]
}"""
    private val source get() = requireNotNull(quiz.parseImportJsonBank(json))
    private fun bytes(i: Int) = Base64.getDecoder().decode(source.questions[i].images.single().localPath.substringAfter(','))

    @After fun cleanup() = quiz.resetForTesting()

    private fun verify(bank: QuizBank, id: String = "img_0001") {
        assertEquals(listOf("q1", "q2"), bank.questions.map { it.id })
        bank.questions.forEachIndexed { i, question ->
            val image = question.images.single()
            assertEquals(id, image.id)
            assertEquals(source.questions[i].images.single().sourceName, image.sourceName)
            val file = File(image.localPath)
            assertArrayEquals(bytes(i), file.readBytes())
            val bitmap = BitmapFactory.decodeFile(file.absolutePath)!!
            assertEquals(i + 1, bitmap.width)
            assertEquals(1, bitmap.height)
            assertEquals(if (i == 0) 0xffff0000.toInt() else 0xff0000ff.toInt(), bitmap.getPixel(0, 0))
        }
    }

    @Test fun sameIdsInJsonAndBackup() {
        quiz.init(context)
        quiz.banks.clear()
        source.questions.forEachIndexed { index, question ->
            val preview = quiz.decodeEmbeddedImage(question.images.single().localPath)
            assertEquals(index + 1, preview?.width)
        }
        quiz.importBank(context, source.name, source.questions.take(1))
        assertTrue(quiz.appendQuestionsToBank(context, quiz.banks.single().id, source.questions.drop(1)))
        verify(quiz.banks.single())
        quiz.overwriteBankWithImportedQuestions(context, quiz.banks.single().id, source.questions,
            confirmedDoubtfulIds = setOf("q1", "q2"))
        verify(quiz.banks.single())
        val zip = quiz.exportFullBackupZip()
        assertFalse(quiz.importBackupBytes(context, "backup.zip", zip).contains("失败"))
        verify(quiz.banks.last())
        for (id in listOf("", "../a:b", "img_0001")) {
            val bank = requireNotNull(quiz.parseImportJsonBank(json.replace("img_0001", id).replace("dataUrl", "localPath")))
            quiz.importSelectedBanks(context, listOf(bank.copy(id = "one"), bank.copy(id = "two")))
            quiz.banks.takeLast(2).forEach { verify(it, id) }
        }
        verify(quiz.banks.first())
    }

    @Test fun zipUsesFullPathAndRejectsMissingAssetsWithoutPartialImport() {
        quiz.init(context)
        quiz.banks.clear()
        val paths = listOf("assets/a/image.png", "assets/b/image.png")
        val raw = source.questions.foldIndexed(json) { i, text, row ->
            text.replace(row.images.single().localPath, paths[i])
        }
        fun restore(count: Int): String {
            val output = ByteArrayOutputStream()
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("backup.json"))
                zip.write(raw.toByteArray())
                repeat(count) {
                    zip.putNextEntry(ZipEntry(paths[it]))
                    zip.write(bytes(it))
                }
            }
            return quiz.importBackupBytes(context, "test.zip", output.toByteArray())
        }
        val root = File(context.filesDir, "question_assets")
        val before = root.list().orEmpty().toSet()
        assertTrue(restore(1).contains("失败"))
        assertTrue(quiz.banks.isEmpty())
        assertEquals(before, root.list().orEmpty().toSet())
        assertFalse(restore(2).contains("失败"))
        verify(quiz.banks.single())
    }

    @Test fun writeFailureAndTraversalLeaveNoBankOrPartialAssets() {
        quiz.init(context)
        quiz.banks.clear()
        val isolated = object : android.content.ContextWrapper(context) {
            override fun getFilesDir() = File(baseContext.filesDir, "isolated").apply { mkdirs() }
        }
        val blocked = File(isolated.filesDir, "question_assets").apply { writeText("blocked") }
        assertThrows(java.io.IOException::class.java) {
            quiz.importBank(isolated, "blocked", source.questions)
        }
        assertEquals("blocked", blocked.readText())
        assertTrue(quiz.banks.isEmpty())
        val local = File(context.filesDir, "old.png").apply { writeBytes(bytes(0)) }
        val path = File(context.filesDir, "question_assets/../old.png").absolutePath
        val raw = json.replace(source.questions.last().images.single().localPath, path.replace("\\", "\\\\"))
        assertTrue(quiz.importBackupJson(context, raw).contains("失败"))
        assertTrue(quiz.banks.isEmpty())
        assertArrayEquals(bytes(0), local.readBytes())
    }

    @Test fun snapshotsKeepDifferentBytesEvenWithSameQuestionId() {
        quiz.init(context)
        quiz.banks.clear()
        val bank = source.copy(id = "bank")
        val snapshot = bank.questions.last().copy(id = "q1")
        quiz.banks.add(bank)
        quiz.wrongBook.add(WrongQuestionEntry(bank.id, bank.name, snapshot, listOf("A"), "练习", 1000L))
        quiz.favoriteQuestions.add(FavoriteQuestionEntry(bank.id, bank.name, snapshot, 1000L))
        val detail = StudyQuestionResult(snapshot, listOf("B"), emptyList(), true, "B", sourceBankId = bank.id)
        quiz.studyRecords.add(StudyRecord("old", bank.id, bank.name, "练习", "记录", 1, 1, 1000L,
            questionResults = listOf(detail)))
        val raw = quiz.exportFullBackupJson()
        quiz.clearAllLocalData(context)
        val status = quiz.importBackupJson(context, raw)
        assertFalse(status, status.contains("失败"))
        verify(quiz.banks.single())
        listOf(quiz.wrongBook.single().question, quiz.favoriteQuestions.single().question,
            quiz.studyRecords.single().questionResults.single().question).forEach {
            assertEquals("q1", it.id)
            assertArrayEquals(bytes(1), File(it.images.single().localPath).readBytes())
        }
        val history = org.json.JSONObject(raw).put("banks", org.json.JSONArray())
        history.remove("wrongBook")
        history.remove("favoriteQuestions")
        val result = quiz.importBackupJson(context, history.toString())
        assertFalse(result, result.contains("失败"))
        val image = quiz.studyRecords.first().questionResults.single().question.images.single()
        assertArrayEquals(bytes(1), File(image.localPath).readBytes())
    }
}
