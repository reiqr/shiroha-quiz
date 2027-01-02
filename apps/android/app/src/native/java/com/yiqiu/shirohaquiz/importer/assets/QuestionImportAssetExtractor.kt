package com.yiqiu.shirohaquiz.importer.assets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.yiqiu.shirohaquiz.importer.model.QuestionImage
import com.yiqiu.shirohaquiz.importer.parser.ExcelQuestionTableParser
import com.yiqiu.shirohaquiz.importer.parser.QuestionTextNormalizer
import com.yiqiu.shirohaquiz.importer.parser.TextImportDecoder
import com.yiqiu.shirohaquiz.util.SafeZipReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.Charset
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Android-only importer helper for DOCX files that contain inline images.
 *
 * The normal parser still receives text. Images are represented in the text as stable markers,
 * then QuestionImageBinder removes those markers and attaches the extracted files to questions.
 */
object QuestionImportAssetExtractor {
    data class ImportedContent(
        val text: String,
        val images: List<ExtractedImportImage> = emptyList(),
        val warnings: List<String> = emptyList(),
        val pending: List<QuestionImage> = emptyList()
    )

    sealed class DecodeResult {
        data class Success(val content: ImportedContent) : DecodeResult()
        data class Failure(
            val userMessage: String,
            val technicalMessage: String? = null
        ) : DecodeResult()
    }

    data class ExtractedImportImage(
        val marker: String,
        val image: QuestionImage
    )

    private data class RawZipEntry(
        val name: String,
        val bytes: ByteArray
    )

    fun decode(context: Context, bytes: ByteArray, fileName: String, markerPrefix: String = "img"): ImportedContent? {
        return when (val result = decodeDetailed(context, bytes, fileName, markerPrefix)) {
            is DecodeResult.Success -> result.content
            is DecodeResult.Failure -> null
        }
    }

    fun decodeDetailed(
        context: Context,
        bytes: ByteArray,
        fileName: String,
        markerPrefix: String = "img"
    ): DecodeResult {
        if (bytes.isEmpty()) return DecodeResult.Success(ImportedContent(""))
        val safePrefix = markerPrefix.trim().ifBlank { "img" }.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val lowerName = fileName.lowercase(Locale.ROOT)
        return if (lowerName.endsWith(".zip")) {
            val parts = runCatching { readZipEntries(bytes) }.getOrElse {
                return DecodeResult.Failure("图片包解压失败，请检查路径、大小或压缩格式")
            }
            val book = parts.singleOrNull { it.name.endsWith(".xlsx", true) && !it.name.substringAfterLast('/').startsWith("~$") }
                ?: return DecodeResult.Failure("图片包需要且只能有一个 XLSX 文件。题库备份请从恢复入口打开。")
            decodeXlsxWithImagesDetailed(context, book.bytes, book.name, parts.filter {
                it.name.substringAfterLast('.').lowercase() in setOf("png", "jpg", "jpeg", "webp")
            }, markerPrefix = safePrefix)
        } else if (lowerName.endsWith(".docx") || (looksLikeDocx(bytes) && !lowerName.endsWith(".xlsx"))) {
            decodeDocxWithImagesDetailed(context, bytes, fileName, markerPrefix = safePrefix)
        } else if (lowerName.endsWith(".xlsx")) {
            decodeXlsxWithImagesDetailed(context, bytes, fileName, markerPrefix = safePrefix)
        } else {
            TextImportDecoder.decodeDetailed(bytes, fileName).toImportedContentResult()
        }
    }

    private fun decodeXlsxWithImagesDetailed(
        context: Context,
        bytes: ByteArray,
        fileName: String,
        files: List<RawZipEntry>? = null,
        markerPrefix: String = "img"
    ): DecodeResult {
        val textFallback = { TextImportDecoder.decodeDetailed(bytes, fileName).toImportedContentResult() }
        val entries = runCatching { readZipEntries(bytes) }.getOrElse { return textFallback() }
        val byPath = entries.associateBy { it.name }
        val markerColumns = mutableMapOf<String, Int>()
        val markersBySheetRow = mutableMapOf<String, MutableMap<Int, MutableList<String>>>()
        val extracted = mutableListOf<ExtractedImportImage>()
        val locations = mutableMapOf<String, String>()
        val warnings = mutableListOf<String>()
        val sessionDir = File(context.filesDir, "question_assets/import_${UUID.randomUUID()}").apply { mkdirs() }

        val paths = entries.associateBy { it.name.trimStart('/').lowercase() }
        fun xml(path: String) = paths[path.lowercase()]?.bytes?.toString(Charsets.UTF_8).orEmpty()
        val relationships = mutableMapOf<String, Map<String, Pair<String, String>>>()
        val cells = CellPictures(::xml) { part, id ->
            val rel = relationships.getOrPut(part) {
                parseXlsxRelationships(xml(part.substringBeforeLast('/') + "/_rels/" + part.substringAfterLast('/') + ".rels"))
            }[id]
            rel?.takeIf { it.first.endsWith("/image") }?.let { resolveXlsxPart(part, it.second) }
                ?.takeIf { it.startsWith("xl/media/") }
        }
        val remaining = files.orEmpty().toMutableSet()
        val byName = files.orEmpty().groupBy { it.name.substringAfterLast('/').lowercase() }
        var total = 0L
        fun attach(sheet: String, row: Int, column: Int?, media: RawZipEntry?, location: String) {
            if (extracted.size >= 80 || total + (media?.bytes?.size ?: 0) > 50L * 1024 * 1024) {
                warnings += "$location：图片超过导入限制"
                return
            }
            if (media == null || !media.name.lowercase(Locale.ROOT).matches(Regex(""".*\.(png|jpe?g|webp)"""))) {
                warnings += "$location：图片资源缺失或格式不支持"
                return
            }
            val marker = QuestionImageMarker.canonical("${markerPrefix}_${(extracted.size + 1).toString().padStart(4, '0')}")
            val image = runCatching {
                saveQuestionImage(sessionDir, File(media.name).name, extracted.size + 1, media.bytes, filePrefix = markerPrefix)
            }.getOrNull()
            if (image?.width == null || image.height == null) {
                image?.localPath?.let { File(it).delete() }
                warnings += "$location：图片无法解码"
                return
            }
            extracted += ExtractedImportImage(marker, image)
            locations[marker] = location
            total += media.bytes.size
            if (column != null) markerColumns[marker] = column
            markersBySheetRow.getOrPut(sheet) { mutableMapOf() }.getOrPut(row) { mutableListOf() }.add(marker)
        }
        entries.filter { it.name.matches(Regex("""xl/worksheets/sheet\d+\.xml""")) }.forEach { sheet ->
            markersBySheetRow[sheet.name] = mutableMapOf()
            val sheetXml = sheet.bytes.toString(Charsets.UTF_8)
            val sheetName = sheet.name.substringAfterLast('/')
            val sheetRelsPath = sheet.name.replaceAfterLast('/', "_rels/$sheetName.rels")
            val sheetRels = parseXlsxRelationships(byPath[sheetRelsPath]?.bytes?.toString(Charsets.UTF_8).orEmpty())
            val drawingIds = Regex("""<(?:\w+:)?drawing\b[^>]*\br:id="([^"]+)"""")
                .findAll(sheetXml).map { it.groupValues[1] }.toList()
            drawingIds.forEach drawingLoop@ { drawingId ->
                val relation = sheetRels[drawingId] ?: return@drawingLoop
                if (!relation.first.endsWith("/drawing")) return@drawingLoop
                val drawingPath = resolveXlsxPart(sheet.name, relation.second) ?: return@drawingLoop
                val drawingXml = byPath[drawingPath]?.bytes?.toString(Charsets.UTF_8) ?: return@drawingLoop
                val drawingName = drawingPath.substringAfterLast('/')
                val drawingRelsPath = drawingPath.replaceAfterLast('/', "_rels/$drawingName.rels")
                val mediaRels = parseXlsxRelationships(byPath[drawingRelsPath]?.bytes?.toString(Charsets.UTF_8).orEmpty())
                val anchors = Regex("""<(?:\w+:)?(?:oneCellAnchor|twoCellAnchor)\b[\s\S]*?</(?:\w+:)?(?:oneCellAnchor|twoCellAnchor)>""")
                    .findAll(drawingXml)
                anchors.forEach anchorLoop@ { match ->
                    val anchor = match.value
                    val row = Regex("""<(?:\w+:)?from>\s*[\s\S]*?<(?:\w+:)?row>(\d+)</(?:\w+:)?row>""")
                        .find(anchor)?.groupValues?.get(1)?.toIntOrNull()?.plus(1)
                    val lastRow = Regex("""<(?:\w+:)?to>\s*[\s\S]*?<(?:\w+:)?row>(\d+)</(?:\w+:)?row>""")
                        .find(anchor)?.groupValues?.get(1)?.toIntOrNull()?.plus(1)
                    val column = Regex("""<(?:\w+:)?from>[\s\S]*?<(?:\w+:)?col>(\d+)</(?:\w+:)?col>""")
                        .find(anchor)?.groupValues?.get(1)?.toIntOrNull()
                    val location = "$sheetName 第 ${row ?: "?"} 行 ${column?.let(::spreadsheetColumn).orEmpty()}${row ?: ""}"
                    val endColumn = Regex("""<(?:\w+:)?to>[\s\S]*?<(?:\w+:)?col>(\d+)</(?:\w+:)?col>""")
                        .find(anchor)?.groupValues?.get(1)?.toIntOrNull()
                    if (endColumn != null && endColumn != column) warnings += "$location：图片跨列，按左上角归属，请核对"
                    val embed = Regex("""<(?:\w+:)?blip\b[^>]*\br:embed="([^"]+)"""")
                        .find(anchor)?.groupValues?.get(1)
                    if (embed == null) {
                        warnings += "$location：图片未内嵌或使用外部链接，需人工核对"
                        return@anchorLoop
                    }
                    if (row == null || row < 1) {
                        warnings += "$location：图片锚点跨行或无效，需人工核对"
                        return@anchorLoop
                    }
                    val mediaRel = mediaRels[embed]
                    val mediaPath = mediaRel?.takeIf { it.first.endsWith("/image") }
                        ?.let { resolveXlsxPart(drawingPath, it.second) }
                    val media = mediaPath?.takeIf { it.startsWith("xl/media/") }?.let(byPath::get)
                    val crosses = lastRow != null && lastRow > row
                    if (crosses) warnings += "$location：图片跨行，待指定题目"
                    attach(sheet.name, if (crosses) -1 else row, column, media, location)
                }
            }
        }
        val text = TextImportDecoder.decodeXlsxWithMarkers(bytes, markersBySheetRow, markerColumns) { sheet, row, column, cell, raw ->
            val location = "${sheet.substringAfterLast('/')} ${spreadsheetColumn(column)}$row"
            when {
                cell.isEmpty() -> { warnings += "$location：无表头图片沿用旧版题图，请核对"; raw }
                cell.contains("DISPIMG(", true) || (cell.substringBefore('>').contains(" vm=") && cell.contains("t=\"e\"")) -> {
                    val media = cells.resolve(cell)?.let { paths[it.lowercase()] }
                    attach(sheet, row, column, media, location)
                    ""
                }
                files != null && raw.contains('.') && raw.trim().substringAfterLast('.').lowercase() in setOf("png","jpg","jpeg","webp") -> {
                    val ref = raw.trim().replace('\\','/')
                    val matches = if ('/' in ref) files.filter { it.name.equals(ref,true) } else byName[ref.lowercase()].orEmpty()
                    when {
                        ':' in ref || ref.split('/').any { it in setOf("", ".", "..") } -> warnings += "$location：无效路径 $ref"
                        matches.size != 1 -> warnings += "$location：图片缺失或重名 $ref"
                        else -> {
                            remaining.remove(matches.single())
                            attach(sheet, row, column, matches.single(), location)
                        }
                    }
                    ""
                }
                else -> raw
            }
        } ?: run {
            extracted.forEach { File(it.image.localPath).delete() }
            sessionDir.delete()
            return DecodeResult.Failure("未读取到有效工作表，请检查 XLSX 格式")
        }
        remaining.forEach { warnings += "图片未匹配：${it.name}" }
        val parsedQuestions = ExcelQuestionTableParser.parse(text)
        val attached = extracted.filter { image -> parsedQuestions.any { q -> q.question.contains(image.marker) || q.analysis.contains(image.marker) || q.options.any { it.text.contains(image.marker) } } }
        val pending = extracted.filterNot { it in attached }.map {
            warnings += "${locations[it.marker]}：图片未能对应标准表格题目，需人工核对"
            it.image.copy(sourceName = "${locations[it.marker]} · ${it.image.sourceName}")
        }
        if (extracted.isEmpty()) sessionDir.delete()
        return DecodeResult.Success(ImportedContent(text, attached, warnings, pending))
    }

    private fun parseXlsxRelationships(xml: String): Map<String, Pair<String, String>> =
        Regex("""<Relationship\b[^>]*>""").findAll(xml).mapNotNull { match ->
            val attrs = Regex("""\b([A-Za-z]+)="([^"]*)"""").findAll(match.value)
                .associate { it.groupValues[1] to it.groupValues[2] }
            val id = attrs["Id"] ?: return@mapNotNull null
            if (attrs["TargetMode"].equals("External", ignoreCase = true)) return@mapNotNull null
            id to ((attrs["Type"].orEmpty()) to (attrs["Target"].orEmpty()))
        }.toMap()

    private fun resolveXlsxPart(base: String, target: String): String? {
        if (target.isBlank() || target.contains(':') || target.startsWith("//")) return null
        val raw = if (target.startsWith('/')) target.removePrefix("/") else base.substringBeforeLast('/') + "/" + target
        val parts = mutableListOf<String>()
        raw.replace('\\', '/').split('/').forEach { part ->
            when (part) {
                "", "." -> Unit
                ".." -> if (parts.isEmpty()) return null else parts.removeAt(parts.lastIndex)
                else -> parts += part
            }
        }
        return parts.joinToString("/").takeIf { it.startsWith("xl/") }
    }

    private fun decodeDocxWithImagesDetailed(
        context: Context,
        bytes: ByteArray,
        fileName: String,
        markerPrefix: String = "img"
    ): DecodeResult {
        val entries = runCatching { readZipEntries(bytes) }.getOrElse { error ->
            return DecodeResult.Failure(
                userMessage = "文件无法读取，可能已损坏。请重新导出或另存为 docx 后再试。",
                technicalMessage = error.message
            )
        }
        val rawDocumentXml = entries.firstOrNull { it.name == "word/document.xml" }?.bytes?.toString(Charsets.UTF_8)
            ?: return TextImportDecoder.decodeDetailed(bytes, fileName).toImportedContentResult()
        val documentXml = stripAlternateContentFallbacks(rawDocumentXml)
        val relationshipsXml = entries.firstOrNull { it.name == "word/_rels/document.xml.rels" }?.bytes?.toString(Charsets.UTF_8).orEmpty()
        val relationshipTargets = parseRelationships(relationshipsXml)
        val mediaByName = entries
            .filter { it.name.startsWith("word/media/") }
            .associateBy { it.name }

        if (mediaByName.isEmpty()) {
            return TextImportDecoder.decodeDetailed(bytes, fileName).toImportedContentResult()
        }

        val sessionDir = File(context.filesDir, "question_assets/import_${UUID.randomUUID()}").apply { mkdirs() }
        val extracted = mutableListOf<ExtractedImportImage>()
        val savedByMediaName = mutableMapOf<String, QuestionImage>()
        val builder = StringBuilder()
        var order = 0

        val paragraphRegex = Regex("""<w:p\b[\s\S]*?</w:p>""")
        val paragraphMatches = paragraphRegex.findAll(documentXml).toList()
        if (paragraphMatches.isEmpty()) {
            return TextImportDecoder.decodeDetailed(bytes, fileName).toImportedContentResult()
        }

        paragraphMatches.forEach { paragraphMatch ->
            val paragraphXml = paragraphMatch.value
            val markers = mutableMapOf<String, String>()
            extractEmbedIds(paragraphXml).forEach { relationId ->
                val target = relationshipTargets[relationId] ?: return@forEach
                val mediaName = normalizeWordTarget(target)
                val imageBytes = mediaByName[mediaName]?.bytes ?: return@forEach
                order += 1
                val marker = QuestionImageMarker.canonical("${markerPrefix}_${order.toString().padStart(4, '0')}")
                val existing = savedByMediaName[mediaName]
                val image = if (existing != null) {
                    existing.copy(order = order)
                } else {
                    saveQuestionImage(
                        dir = sessionDir,
                        sourceName = File(mediaName).name,
                        order = order,
                        bytes = imageBytes,
                        filePrefix = markerPrefix
                    ).also { savedByMediaName[mediaName] = it }
                }
                extracted += ExtractedImportImage(marker = marker, image = image)
                markers[relationId] = marker
            }
            // Anchor each marker at its DrawingML or legacy VML run so adjacent images keep their original order.
            val withMarkers = docxImageTagRegex.replace(paragraphXml) { hit ->
                val relationId = hit.groupValues[1].ifBlank { hit.groupValues[2] }.ifBlank { hit.groupValues[3] }
                val marker = markers[relationId]
                if (marker == null) hit.value else hit.value + "<w:t> $marker </w:t>"
            }
            val paragraphText = extractTextFromParagraph(withMarkers).trimEnd()
            if (paragraphText.isNotBlank()) builder.append(paragraphText).append('\n')
            for (marker in markers.values) if (marker !in paragraphText) builder.append(marker).append('\n')
        }

        val normalized = QuestionTextNormalizer.normalize(builder.toString())
        return if (normalized.isBlank()) {
            TextImportDecoder.decodeDetailed(bytes, fileName).toImportedContentResult()
        } else {
            DecodeResult.Success(ImportedContent(normalized, extracted))
        }
    }

    private fun TextImportDecoder.DecodeResult.toImportedContentResult(): DecodeResult {
        return when (this) {
            is TextImportDecoder.DecodeResult.Success -> DecodeResult.Success(ImportedContent(text))
            is TextImportDecoder.DecodeResult.Failure -> DecodeResult.Failure(userMessage, technicalMessage)
        }
    }

    private fun readZipEntries(bytes: ByteArray): List<RawZipEntry> {
        val maxTotalSize = 50L * 1024 * 1024
        val maxEntrySize = 10L * 1024 * 1024
        val maxEntries = 500
        var totalSize = 0L
        return buildList {
            ZipInputStream(bytes.inputStream()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) continue
                    require(size < maxEntries) { "压缩包文件超过 500 个" }
                    val name = SafeZipReader.spreadsheetPart(entry.name)
                    val data = SafeZipReader.readEntryBytes(
                        zip = zip,
                        entry = entry,
                        maxSize = maxEntrySize,
                        maxTotalRemaining = maxTotalSize - totalSize
                    )
                    totalSize += data.size
                    add(RawZipEntry(name, data))
                }
            }
        }
    }

    private fun looksLikeDocx(bytes: ByteArray): Boolean {
        return bytes.size >= 4 &&
            bytes[0] == 'P'.code.toByte() &&
            bytes[1] == 'K'.code.toByte() &&
            bytes[2] == 3.toByte() &&
            bytes[3] == 4.toByte()
    }

    private val alternateContentRegex = Regex("""<(?:\w+:)?AlternateContent\b[\s\S]*?</(?:\w+:)?AlternateContent>""")
    private val alternateChoiceRegex = Regex("""<(?:\w+:)?Choice\b""")
    private val alternateFallbackRegex = Regex("""<(?:\w+:)?Fallback\b[\s\S]*?</(?:\w+:)?Fallback>""")
    private val docxImageTagRegex = Regex(
        """<(?:(?:\w+:)?blip\b[^>]*\br:embed="([^"]+)"|(?:\w+:)?imagedata\b[^>]*\b(?:r:id="([^"]+)"|o:relid="([^"]+)"))[^>]*>"""
    )

    internal fun stripAlternateContentFallbacks(xml: String): String {
        if (!xml.contains("AlternateContent")) return xml
        return alternateContentRegex.replace(xml) { block ->
            if (alternateChoiceRegex.containsMatchIn(block.value)) {
                alternateFallbackRegex.replace(block.value, "")
            } else {
                block.value
            }
        }
    }

    internal fun parseRelationships(xml: String): Map<String, String> {
        if (xml.isBlank()) return emptyMap()
        return Regex("""<Relationship\b[^>]*>""").findAll(xml).mapNotNull { match ->
            val attrs = Regex("""\b([A-Za-z]+)="([^"]*)"""").findAll(match.value)
                .associate { it.groupValues[1] to it.groupValues[2] }
            if (attrs["TargetMode"].equals("External", ignoreCase = true)) return@mapNotNull null
            val id = attrs["Id"]?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            val target = attrs["Target"]?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            id to target
        }.toMap()
    }

    private fun normalizeWordTarget(target: String): String {
        val clean = target.replace("\\", "/").removePrefix("/")
        return when {
            clean.startsWith("word/") -> clean
            clean.startsWith("media/") -> "word/$clean"
            clean.startsWith("../") -> "word/${clean.removePrefix("../")}".replace("word/word/", "word/")
            else -> "word/$clean"
        }
    }

    internal fun extractEmbedIds(xml: String): List<String> {
        return docxImageTagRegex.findAll(xml)
            .mapNotNull { hit -> hit.groupValues[1].ifBlank { hit.groupValues[2] }.ifBlank { hit.groupValues[3] }.takeIf(String::isNotBlank) }
            .distinct()
            .toList()
    }

    private fun extractTextFromParagraph(xml: String): String {
        return TextImportDecoder.extractTextFromWordParagraphXml(xml)
    }

    fun saveQuestionImage(
        dir: File,
        sourceName: String,
        order: Int,
        bytes: ByteArray,
        filePrefix: String = "img"
    ): QuestionImage {
        val lower = sourceName.lowercase(Locale.ROOT)
        val ext = when {
            lower.endsWith(".png") -> "png"
            lower.endsWith(".webp") -> "webp"
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "jpg"
            else -> "png"
        }
        val safePrefix = filePrefix.trim().ifBlank { "img" }.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val processed = processImageBytes(bytes, ext)
        val outFile = File(dir, "${safePrefix}_${order.toString().padStart(4, '0')}.${processed.extension}")
        outFile.writeBytes(processed.bytes)
        return QuestionImage(
            localPath = outFile.absolutePath,
            sourceName = sourceName,
            order = order,
            width = processed.width,
            height = processed.height,
            sizeBytes = outFile.length()
        )
    }

    private data class ProcessedImage(
        val bytes: ByteArray,
        val extension: String,
        val width: Int?,
        val height: Int?
    )

    private fun processImageBytes(bytes: ByteArray, ext: String): ProcessedImage {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val originalWidth = bounds.outWidth.takeIf { it > 0 }
        val originalHeight = bounds.outHeight.takeIf { it > 0 }
        val maxDimension = max(originalWidth ?: 0, originalHeight ?: 0)

        val shouldKeepOriginal = bytes.size <= 800_000 && maxDimension <= 1400
        if (shouldKeepOriginal || originalWidth == null || originalHeight == null) {
            return ProcessedImage(bytes, ext, originalWidth, originalHeight)
        }

        val targetMax = 1200
        var sampleSize = 1
        while (maxDimension / sampleSize > targetMax * 2) sampleSize *= 2
        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = try {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
        } catch (_: OutOfMemoryError) {
            null
        } ?: return ProcessedImage(bytes, ext, originalWidth, originalHeight)

        val scale = targetMax.toFloat() / max(decoded.width, decoded.height).toFloat()
        val scaled = try {
            if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).roundToInt().coerceAtLeast(1),
                    (decoded.height * scale).roundToInt().coerceAtLeast(1),
                    true
                )
            } else {
                decoded
            }
        } catch (_: OutOfMemoryError) {
            decoded.recycle()
            return ProcessedImage(bytes, ext, originalWidth, originalHeight)
        }

        val output = ByteArrayOutputStream()
        val format = if (ext == "png" && decoded.hasAlpha()) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        val extension = if (format == Bitmap.CompressFormat.PNG) "png" else "jpg"
        val quality = if (format == Bitmap.CompressFormat.PNG) 100 else 88
        scaled.compress(format, quality, output)
        val finalWidth = scaled.width
        val finalHeight = scaled.height
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()

        return ProcessedImage(
            bytes = output.toByteArray(),
            extension = extension,
            width = finalWidth,
            height = finalHeight
        )
    }
}
