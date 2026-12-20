package com.yiqiu.shirohaquiz.importer.parser

import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class SpreadsheetImportTest {
    private val rows = listOf(
        listOf("题号", "题型", "题干", "选项A", "选项B", "选项C", "选项D", "选项E", "选项F", "选项G", "正确答案", "解析", "章节"),
        listOf("", "单选题", "地球的卫星", "月球", "火星", "", "", "", "", "", "A", "月球绕地球公转", "天文"),
        listOf("", "", "最小的质数", "1", "2", "", "", "", "", "", "B", "", "数学"),
        listOf("42", "单选题", "水的化学式", "H2O", "CO2", "", "", "", "", "", "A", "", "")
    )

    @Test fun xlsxPreservesMissingCellsDuringStandardImport() {
        // Excel omits empty cells from the worksheet XML.
        val xml = buildString {
            append("<worksheet><sheetData>")
            rows.forEachIndexed { index, cells ->
                val row = index + 1
                append("<row r=\"$row\">")
                cells.forEachIndexed { column, value ->
                    if (value.isNotEmpty()) {
                        val ref = "${'A' + column}$row"
                        append("<c r=\"$ref\" t=\"inlineStr\"><is><t>$value</t></is></c>")
                    }
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use {
            it.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            it.write(xml.toByteArray())
        }
        verifyImport(output.toByteArray(), "questions.xlsx")
    }

    @Test fun csvPreservesEmptyFieldsDuringStandardImport() {
        val csv = rows.joinToString("\r\n") { it.joinToString(",") }
        verifyImport(csv.toByteArray(), "questions.csv")
    }

    private fun verifyImport(bytes: ByteArray, filename: String) {
        val text = requireNotNull(TextImportDecoder.decode(bytes, filename))
        val questions = QuizImportParser.parseStandardText(text).questions
        assertEquals(listOf("1", "2", "42"), questions.map { it.number })
        assertEquals(rows.drop(1).map { it[2] }, questions.map { it.question })
        questions.zip(rows.drop(1)).forEach { (question, row) ->
            assertEquals(QuestionType.SINGLE, question.type)
            assertEquals(listOf(Option("A", row[3]), Option("B", row[4])), question.options)
            assertEquals(listOf(row[10]), question.answer)
            assertEquals(row[11], question.analysis)
            assertEquals(row[12], question.importChapterTitle)
        }
    }
}
