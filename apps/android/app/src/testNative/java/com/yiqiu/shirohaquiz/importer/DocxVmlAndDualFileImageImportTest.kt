package com.yiqiu.shirohaquiz.importer

import android.graphics.Bitmap
import android.graphics.Color
import com.yiqiu.shirohaquiz.importer.assets.QuestionImageBinder
import com.yiqiu.shirohaquiz.importer.assets.QuestionImportAssetExtractor
import com.yiqiu.shirohaquiz.importer.model.OptionPictures
import com.yiqiu.shirohaquiz.importer.parser.AnswerParser
import com.yiqiu.shirohaquiz.importer.parser.QuizImportParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
class DocxVmlAndDualFileImageImportTest {

    private fun solidPng(color: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            bitmap.recycle()
            out.toByteArray()
        }
    }

    private fun buildDocx(
        bodyXml: String,
        relsXml: String,
        media: Map<String, ByteArray>
    ): ByteArray {
        return ByteArrayOutputStream().use { out ->
            ZipOutputStream(out).use { zip ->
                val entries = linkedMapOf(
                    "word/document.xml" to """
                        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                        <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
                                    xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
                                    xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
                                    xmlns:v="urn:schemas-microsoft-com:vml"
                                    xmlns:o="urn:schemas-microsoft-com:office:office"
                                    xmlns:mc="http://schemas.openxmlformats.org/markup-compatibility/2006">
                          <w:body>$bodyXml</w:body>
                        </w:document>
                    """.trimIndent().toByteArray(Charsets.UTF_8),
                    "word/_rels/document.xml.rels" to relsXml.toByteArray(Charsets.UTF_8)
                )
                media.forEach { (name, bytes) -> entries["word/media/$name"] = bytes }
                entries.forEach { (name, bytes) ->
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(bytes)
                    zip.closeEntry()
                }
            }
            out.toByteArray()
        }
    }

    @Test
    fun docxHandlesVmlAlternateContentReversedRelsExternalIgnoreAndMediaReuse() {
        val context = RuntimeEnvironment.getApplication()
        val pngA = solidPng(Color.RED)
        val pngB = solidPng(Color.BLUE)

        val relsXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Target="media/imgA.png" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Id="rId1"/>
              <Relationship Id="rId2" Target="media/imgB.png" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image"/>
              <Relationship Id="rId3" Target="https://example.com/ext.png" TargetMode="External" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image"/>
            </Relationships>
        """.trimIndent()

        val bodyXml = """
            <w:p>
              <w:r><w:t>1. 如图回答问题：</w:t></w:r>
              <mc:AlternateContent>
                <mc:Choice Requires="wps">
                  <w:drawing><a:blip r:embed="rId1"/></w:drawing>
                </mc:Choice>
                <mc:Fallback>
                  <w:pict><v:shape><v:imagedata r:id="rId1"/></v:shape></w:pict>
                </mc:Fallback>
              </mc:AlternateContent>
            </w:p>
            <w:p>
              <w:r><w:t>旧版 VML 图：</w:t></w:r>
              <w:pict><v:shape><v:imagedata o:relid="rId2"/></v:shape></w:pict>
              <w:pict><v:shape><v:imagedata r:id="rId3"/></v:shape></w:pict>
            </w:p>
            <w:p>
              <w:r><w:t>复用同一张图：</w:t></w:r>
              <w:drawing><a:blip r:embed="rId1"/></w:drawing>
            </w:p>
        """.trimIndent()

        val docx = buildDocx(bodyXml, relsXml, mapOf("imgA.png" to pngA, "imgB.png" to pngB))
        val result = QuestionImportAssetExtractor.decodeDetailed(context, docx, "sample.docx")
        assertTrue(result is QuestionImportAssetExtractor.DecodeResult.Success)
        val content = (result as QuestionImportAssetExtractor.DecodeResult.Success).content

        // AlternateContent fallback must be stripped, external link ignored, reused media shares file.
        assertEquals(3, content.images.size)
        assertEquals(listOf("[[SHIROHA_IMAGE:img_0001]]", "[[SHIROHA_IMAGE:img_0002]]", "[[SHIROHA_IMAGE:img_0003]]"), content.images.map { it.marker })
        assertEquals(content.images[0].image.localPath, content.images[2].image.localPath)
        assertTrue(content.text.contains("[[SHIROHA_IMAGE:img_0001]]"))
        assertTrue(content.text.contains("[[SHIROHA_IMAGE:img_0002]]"))
        assertTrue(content.text.contains("[[SHIROHA_IMAGE:img_0003]]"))
        assertFalse(content.text.contains("ext.png"))
    }

    @Test
    fun answerParserKeepsStandaloneImageLinesWithoutAnalysisPrefix() {
        val rawAnswers = """
            1. A
            [[SHIROHA_IMAGE:ans_img_0001]]
            [[SHIROHA_IMAGE:ans_img_0002]]
            2. B
            解析：文字解析
        """.trimIndent()

        val entries = AnswerParser.parse(rawAnswers)
        assertEquals(2, entries.size)
        assertEquals(listOf("A"), entries[0].answer)
        assertTrue(entries[0].analysis.contains("[[SHIROHA_IMAGE:ans_img_0001]]"))
        assertTrue(entries[0].analysis.contains("[[SHIROHA_IMAGE:ans_img_0002]]"))
        assertEquals(listOf("B"), entries[1].answer)
        assertEquals("文字解析", entries[1].analysis)
    }

    @Test
    fun dualFileDocxPreservesAndIsolatesQuestionAndAnswerImages() {
        val context = RuntimeEnvironment.getApplication()
        val stemPng = solidPng(Color.GREEN)
        val ansPng = solidPng(Color.MAGENTA)

        val relsXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Target="media/pic.png" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image"/>
            </Relationships>
        """.trimIndent()

        val qDocx = buildDocx(
            """
                <w:p><w:r><w:t>1. 请看下图：</w:t></w:r><w:drawing><a:blip r:embed="rId1"/></w:drawing></w:p>
                <w:p><w:r><w:t>A. 甲</w:t></w:r></w:p>
                <w:p><w:r><w:t>B. 乙</w:t></w:r></w:p>
            """.trimIndent(),
            relsXml,
            mapOf("pic.png" to stemPng)
        )
        val aDocx = buildDocx(
            """
                <w:p><w:r><w:t>1. A</w:t></w:r></w:p>
                <w:p><w:drawing><a:blip r:embed="rId1"/></w:drawing></w:p>
            """.trimIndent(),
            relsXml,
            mapOf("pic.png" to ansPng)
        )

        val qContent = (QuestionImportAssetExtractor.decodeDetailed(context, qDocx, "questions.docx", markerPrefix = "img")
            as QuestionImportAssetExtractor.DecodeResult.Success).content
        val aContent = (QuestionImportAssetExtractor.decodeDetailed(context, aDocx, "answers.docx", markerPrefix = "ans_img")
            as QuestionImportAssetExtractor.DecodeResult.Success).content

        assertEquals("[[SHIROHA_IMAGE:img_0001]]", qContent.images.single().marker)
        assertEquals("[[SHIROHA_IMAGE:ans_img_0001]]", aContent.images.single().marker)

        val parsed = QuizImportParser.parseDualText(qContent.text, aContent.text)
        val bound = QuestionImageBinder.attach(parsed, qContent.images + aContent.images)

        val question = bound.questions.single()
        assertEquals(1, question.images.size)
        assertEquals(qContent.images.single().image.localPath, question.images.single().localPath)
        assertEquals(1, OptionPictures.sources(question.analysis).size)
        assertTrue(bound.warnings.none { it.message.contains("未能明确绑定") })
    }
}
