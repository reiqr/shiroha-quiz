package com.yiqiu.shirohaquiz.importer.parser

import android.graphics.Bitmap
import com.yiqiu.shirohaquiz.ui.components.movePicture
import com.yiqiu.shirohaquiz.importer.assets.QuestionImageMarker
import com.yiqiu.shirohaquiz.importer.assets.QuestionImageBinder
import com.yiqiu.shirohaquiz.importer.assets.QuestionImportAssetExtractor
import com.yiqiu.shirohaquiz.importer.model.ImportDiagnostics
import com.yiqiu.shirohaquiz.importer.model.ImportResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class XlsxImageRowBindingTest {
    @Test fun packagedTemplateSeparatesAnalysisAndChoices() {
        val context = RuntimeEnvironment.getApplication()
        val bytes = context.assets.open("templates/excel-pictures.xlsx").use { it.readBytes() }
        val input = requireNotNull(QuestionImportAssetExtractor.decode(context, bytes, "test.xlsx"))
        try {
            val qs = ExcelQuestionTableParser.parse(input.text)
            val rows = QuestionImageBinder.attach(ImportResult(qs, "standard", emptyList(), ImportDiagnostics()), input.images).questions
            assertEquals(input.warnings.toString(), (220..224).map { it.toString() }, rows.map { it.number })
            assertEquals(input.warnings.toString(), listOf(2,1,0,0,0), rows.map { it.images.size })
            val moved = rows.first().movePicture(context.filesDir,-2,1,-1)
            assertEquals(1,moved.images.size)
            assertTrue("data:image/" in moved.analysis)
            val choice = moved.movePicture(context.filesDir,-1,0,0)
            assertFalse("data:image/" in choice.analysis)
            assertTrue("data:image/" in choice.options.first().text)
            assertEquals(rows.first().answer, choice.answer)
            val reversed = rows.first().movePicture(context.filesDir,-2,0,-2,1)
            assertEquals(rows.first().images.last().id,reversed.images.first().id)
            for (q in rows.takeLast(2)) {
                assertEquals(4,q.options.size)
                assertTrue(q.options.all { "data:image/" in it.text })
                assertTrue("data:image/" in q.analysis)
                assertFalse("data:image/" in q.question)
            }
        } finally { input.images.forEach { File(it.image.localPath).delete() } }
    }

    @Test fun wpsAndPackageFileReferencesAreLocalAndScoped() {
        fun zip(vararg entries: Pair<String,ByteArray>) = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { z -> entries.forEach { (path,bytes) ->
                z.putNextEntry(ZipEntry(path)); z.write(bytes); z.closeEntry()
            } }
        }.toByteArray()
        val png = ByteArrayOutputStream().also { Bitmap.createBitmap(4,4,Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG,100,it) }.toByteArray()
        val sheet = """<worksheet><sheetData>
            <row r="1"><c r="A1"><v>题干</v></c><c r="B1"><v>选项A</v></c><c r="C1"><v>选项B</v></c><c r="D1"><v>答案</v></c><c r="E1"><v>解析</v></c><c r="F1"><v>配图一</v></c></row>
            <row r="2"/><row r="3"><c r="A3"><v>选出图形</v></c><c r="B3"><f>_xlfn.DISPIMG("KEY",1)</f><v>#VALUE!</v></c><c r="C3"><v>pics/b.png</v></c><c r="D3"><v>B</v></c><c r="E3"><v>why.png</v></c><c r="F3"><v>a.png</v></c></row>
            <row r="4"><c r="A4"><v>另一题</v></c><c r="B4"><v>甲</v></c><c r="C4"><v>乙</v></c><c r="D4"><v>A</v></c><c r="E4"><v>../evil.png</v></c><c r="F4"><v>missing.png</v></c></row></sheetData></worksheet>"""
        val workbook = zip("xl/worksheets/sheet1.xml" to sheet.toByteArray(),
            "xl/cellimages.xml" to """<etc:cellImage><xdr:cNvPr name="KEY"/><a:blip r:embed="R"/></etc:cellImage>""".toByteArray(),
            "xl/_rels/cellimages.xml.rels" to """<Relationship Id="R" Type="x/image" Target="media/a.png"/>""".toByteArray(),
            "xl/media/a.png" to png)
        val pack = zip("table.xlsx" to workbook,"pics/b.png" to png,"why.png" to png,"x/a.png" to png,"y/a.png" to png)
        val content = requireNotNull(QuestionImportAssetExtractor.decode(RuntimeEnvironment.getApplication(),pack,"pictures.zip"))
        try {
            val qs = ExcelQuestionTableParser.parse(content.text)
            val result = QuestionImageBinder.attach(ImportResult(qs,"standard",emptyList(),ImportDiagnostics()),content.images)
            val q = result.questions.first()
            assertEquals(content.warnings.toString(),2,q.options.count { it.text.contains("data:image/") })
            assertTrue(q.images.isEmpty() && q.analysis.contains("data:image/"))
            for (ref in listOf("F3","E4","F4","x/a.png","y/a.png")) assertTrue(content.warnings.toString(),content.warnings.any { ref in it })
        } finally { content.images.forEach { File(it.image.localPath).delete() }; content.pending.forEach { File(it.localPath).delete() } }
    }

    @Test fun docxPictureStaysWithChoice() {
        val xml = """<w:document><w:body>
            <w:p><w:r><w:t>1. 选择正确的图形</w:t></w:r></w:p>
            <w:p><w:r><w:t>A. </w:t><w:drawing><a:blip r:embed="i1"/></w:drawing></w:r></w:p>
            <w:p><w:r><w:t>B. 乙</w:t><w:drawing><a:blip r:embed="i2"/></w:drawing></w:r></w:p>
            <w:p><w:r><w:t>答案：B</w:t></w:r></w:p></w:body></w:document>"""
        val rels = """<Relationships><Relationship Id="i1" Target="media/a.png"/><Relationship Id="i2" Target="media/b.png"/></Relationships>"""
        val png = ByteArrayOutputStream().also { Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        val bytes = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { zip ->
                mapOf("word/document.xml" to xml.toByteArray(), "word/_rels/document.xml.rels" to rels.toByteArray(),
                    "word/media/a.png" to png, "word/media/b.png" to png).forEach { (path, body) ->
                    zip.putNextEntry(ZipEntry(path)); zip.write(body); zip.closeEntry()
                }
            }
        }.toByteArray()
        val decoded = QuestionImportAssetExtractor.decodeDetailed(RuntimeEnvironment.getApplication(), bytes, "fixture.docx")
        val content = (decoded as QuestionImportAssetExtractor.DecodeResult.Success).content
        try {
            val parsed = QuizImportParser.parseStandardText(content.text)
            val q = QuestionImageBinder.attach(parsed, content.images).questions.single()
            assertTrue(content.text, q.images.isEmpty() && q.options.size == 2)
            assertTrue(q.options.all { it.text.contains("data:image/png;base64,") })
            assertTrue(q.options[1].text.contains("乙"))
            assertEquals(listOf("B"),q.answer)
        } finally {
            content.images.forEach { File(it.image.localPath).delete() }; content.pending.forEach { File(it.localPath).delete() }
        }
    }

    @Test fun optionAnchorFollowsColumnAcrossBlankCells() {
        val xml = """
            <worksheet><sheetData>
            <row r="1"><c r="A1" t="inlineStr"><is><t>题干</t></is></c><c r="C1" t="inlineStr"><is><t>选项A</t></is></c><c r="D1" t="inlineStr"><is><t>选项B</t></is></c><c r="E1" t="inlineStr"><is><t>答案</t></is></c></row>
            <row r="3"><c r="A3" t="inlineStr"><is><t>选出图形</t></is></c><c r="D3" t="inlineStr"><is><t>蓝色</t></is></c><c r="E3" t="inlineStr"><is><t>B</t></is></c></row>
            </sheetData></worksheet>
        """.trimIndent()
        val sheet = "xl/worksheets/sheet1.xml"
        val bytes = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry(sheet))
                zip.write(xml.toByteArray())
                zip.closeEntry()
            }
        }.toByteArray()
        val a = QuestionImageMarker.canonical("img_0001")
        val b = QuestionImageMarker.canonical("img_0002")
        val text = TextImportDecoder.decodeXlsxWithMarkers(bytes, mapOf(sheet to mapOf(3 to listOf(b, a))), mapOf(a to 2, b to 3))!!
        val q = ExcelQuestionTableParser.parse(text).single()
        assertEquals(listOf("A", "B"), q.options.map { it.key })
        assertTrue(q.options[0].text.contains(a) && q.options[1].text.contains(b))
        val dir = RuntimeEnvironment.getApplication().cacheDir
        val images = listOf(a,b).mapIndexed { index, marker ->
            val file = File.createTempFile("fixture", ".png", dir)
            file.writeBytes(byteArrayOf((index+1).toByte()))
            QuestionImportAssetExtractor.ExtractedImportImage(marker, com.yiqiu.shirohaquiz.importer.model.QuestionImage(localPath = file.path))
        }
        try {
            val bound = QuestionImageBinder.attach(ImportResult(listOf(q), "standard", emptyList(), ImportDiagnostics()), images).questions.single()
            assertTrue(bound.images.isEmpty())
            assertTrue(bound.options[0].text.contains("base64,AQ=="))
            assertTrue(bound.options[1].text.contains("蓝色") && bound.options[1].text.contains("base64,Ag=="))
            assertEquals(listOf("B"), bound.answer)
        } finally { images.forEach { File(it.image.localPath).delete() } }
    }

    @Test
    fun imageMarkerFollowsOriginalSheetRowAcrossBlankRows() {
        val xml = """
            <worksheet><sheetData>
              <row r="1"><c r="A1" t="inlineStr"><is><t>题型</t></is></c><c r="B1" t="inlineStr"><is><t>题干</t></is></c><c r="C1" t="inlineStr"><is><t>答案</t></is></c></row>
              <row r="3"><c r="A3" t="inlineStr"><is><t>判断题</t></is></c><c r="B3" t="inlineStr"><is><t>有图题</t></is></c><c r="C3" t="inlineStr"><is><t>正确</t></is></c></row>
              <row r="4"><c r="A4" t="inlineStr"><is><t>判断题</t></is></c><c r="B4" t="inlineStr"><is><t>无图题</t></is></c><c r="C4" t="inlineStr"><is><t>错误</t></is></c></row>
            </sheetData></worksheet>
        """.trimIndent()
        val bytes = ByteArrayOutputStream().also { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
                zip.write(xml.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }.toByteArray()
        val marker = QuestionImageMarker.canonical("img_0001")
        val text = TextImportDecoder.decodeXlsxWithMarkers(
            bytes, mapOf("xl/worksheets/sheet1.xml" to mapOf(3 to listOf(marker)))
        ).orEmpty()
        assertEquals(1, text.split(marker).size - 1)
        assertTrue(text.lineSequence().any { it.contains("有图题") && it.contains(marker) })
        assertFalse(text.lineSequence().any { it.contains("无图题") && it.contains(marker) })
        val questions = ExcelQuestionTableParser.parse(text)
        assertEquals(2, questions.size)
        assertTrue(questions[0].question.contains(marker))
        assertFalse(questions[1].question.contains(marker))
        val image = QuestionImportAssetExtractor.ExtractedImportImage(marker,
            com.yiqiu.shirohaquiz.importer.model.QuestionImage(id = "xlsx-image", localPath = "image.png"))
        val bound = QuestionImageBinder.attach(ImportResult(questions, "standard", emptyList(), ImportDiagnostics()), listOf(image))
        assertEquals(listOf("xlsx-image"), bound.questions[0].images.map { it.id })
        assertTrue(bound.questions[1].images.isEmpty())
        assertFalse(bound.questions[0].question.contains(marker))
    }

    @Test
    fun imageOnHeaderDoesNotChangeTableHeaders() {
        val xml = """
            <worksheet><sheetData>
              <row r="1"><c r="A1" t="inlineStr"><is><t>题型</t></is></c><c r="B1" t="inlineStr"><is><t>题干</t></is></c><c r="C1" t="inlineStr"><is><t>答案</t></is></c></row>
              <row r="2"><c r="A2" t="inlineStr"><is><t>判断题</t></is></c><c r="B2" t="inlineStr"><is><t>正常题目</t></is></c><c r="C2" t="inlineStr"><is><t>正确</t></is></c></row>
            </sheetData></worksheet>
        """.trimIndent()
        val bytes = ByteArrayOutputStream().also { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
                zip.write(xml.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }.toByteArray()
        val marker = QuestionImageMarker.canonical("img_0001")
        val text = TextImportDecoder.decodeXlsxWithMarkers(
            bytes, mapOf("xl/worksheets/sheet1.xml" to mapOf(1 to listOf(marker)))
        ).orEmpty()
        assertFalse(text.contains(marker))
        assertEquals(1, ExcelQuestionTableParser.parse(text).size)
    }

    @Test
    fun drawingImageBindsOnlyToMatchingQuestionRow() {
        val sheet = """
            <worksheet xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheetData>
              <row r="1"><c r="A1" t="inlineStr"><is><t>题型</t></is></c><c r="B1" t="inlineStr"><is><t>题干</t></is></c><c r="C1" t="inlineStr"><is><t>答案</t></is></c></row>
              <row r="3"><c r="A3" t="inlineStr"><is><t>判断题</t></is></c><c r="B3" t="inlineStr"><is><t>有图题</t></is></c><c r="C3" t="inlineStr"><is><t>正确</t></is></c></row>
              <row r="4"><c r="A4" t="inlineStr"><is><t>判断题</t></is></c><c r="B4" t="inlineStr"><is><t>无图题</t></is></c><c r="C4" t="inlineStr"><is><t>错误</t></is></c></row>
            </sheetData><drawing r:id="rId1"/></worksheet>
        """.trimIndent()
        val sheetRels = """<Relationships><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/drawing" Target="../drawings/drawing1.xml"/></Relationships>"""
        val drawing = """<xdr:wsDr xmlns:xdr="http://schemas.openxmlformats.org/drawingml/2006/spreadsheetDrawing" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
            <xdr:oneCellAnchor><xdr:from><xdr:row>0</xdr:row></xdr:from><a:blip r:embed="rId1"/></xdr:oneCellAnchor>
            <xdr:oneCellAnchor><xdr:from><xdr:row>2</xdr:row></xdr:from><a:blip r:embed="rId2"/></xdr:oneCellAnchor>
            </xdr:wsDr>"""
        val drawingRels = """<Relationships><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/header.png"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/question.png"/></Relationships>"""
        val png = ByteArrayOutputStream().also { stream ->
            Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, stream)
        }.toByteArray()
        val parts = linkedMapOf(
            "xl/worksheets/sheet1.xml" to sheet.toByteArray(),
            "xl/worksheets/_rels/sheet1.xml.rels" to sheetRels.toByteArray(),
            "xl/drawings/drawing1.xml" to drawing.toByteArray(),
            "xl/drawings/_rels/drawing1.xml.rels" to drawingRels.toByteArray(),
            "xl/media/header.png" to png,
            "xl/media/question.png" to png
        )
        val bytes = ByteArrayOutputStream().also { output ->
            ZipOutputStream(output).use { zip ->
                parts.forEach { (name, data) ->
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(data)
                    zip.closeEntry()
                }
            }
        }.toByteArray()
        val decoded = QuestionImportAssetExtractor.decodeDetailed(RuntimeEnvironment.getApplication(), bytes, "sample.xlsx")
        assertTrue(decoded is QuestionImportAssetExtractor.DecodeResult.Success)
        val content = (decoded as QuestionImportAssetExtractor.DecodeResult.Success).content
        try {
            assertEquals(1, content.images.size)
            assertEquals("img_0002", QuestionImageMarker.markerId(content.images.single().marker))
            assertTrue(File(content.images.single().image.localPath).isFile)
            assertTrue(content.warnings.any { it.contains("第 1 行") })
            val questions = ExcelQuestionTableParser.parse(content.text)
            val bound = QuestionImageBinder.attach(ImportResult(questions, "standard", emptyList(), ImportDiagnostics()), content.images)
            assertEquals(1, bound.questions[0].images.size)
            assertTrue(bound.questions[1].images.isEmpty())
        } finally {
            content.images.forEach { File(it.image.localPath).delete() }; content.pending.forEach { File(it.localPath).delete() }
        }
    }
}
