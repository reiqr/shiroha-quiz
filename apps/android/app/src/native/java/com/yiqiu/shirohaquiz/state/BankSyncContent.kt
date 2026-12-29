package com.yiqiu.shirohaquiz.state

import android.graphics.BitmapFactory
import android.util.Base64
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionImage
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.sync.webdav.WebDavClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** A sync file contains one bank, never a backup or a device's practice state. */
internal object BankSyncContent {
    private val idPattern = Regex("[0-9a-f]{32}")
    private const val tooLarge = "题库含图片超过 24 MiB，请拆分后再同步。"

    fun validate(bank: QuizBank, syncId: String) {
        require(idPattern.matches(syncId) && bank.name.isNotBlank() && bank.questions.isNotEmpty()) {
            "题库标识、名称或题目为空，无法同步。"
        }
        val chapters = bank.chapters.mapTo(hashSetOf()) { it.id }
        require(chapters.size == bank.chapters.size && bank.chapters.all { it.id.isNotBlank() && it.title.isNotBlank() }) {
            "章节标识重复或缺少章节名称。"
        }
        val ids = hashSetOf<String>()
        for (q in bank.questions) {
            require(q.id.isNotBlank() && ids.add(q.id)) { "题目标识为空或重复，无法关联学习记录。" }
            require(q.chapterId.isEmpty() || q.chapterId in chapters) { "题目引用了不存在的章节。" }
            require(q.question.isNotBlank() || q.images.isNotEmpty()) { "空题目无法同步。" }
            require(q.images.all { it.id.isNotBlank() && it.order >= 0 } &&
                q.images.distinctBy { it.id }.size == q.images.size) { "题图标识缺失或重复，请重新添加图片。" }
            require(q.options.distinctBy { it.key }.size == q.options.size && q.options.all { it.key.isNotBlank() } &&
                (q.rubric.isEmpty() || q.type == QuestionType.SHORT)) {
                "题目选项或评分信息不完整，无法同步。"
            }
        }
    }

    // Compare what the sender actually supplied, including nested options and grading rules.
    // Unknown fields or values changed by the legacy importer must not silently disappear.
    fun preserved(sent: Any?, decoded: Any?): Boolean = when {
        sent is JSONObject && decoded is JSONObject ->
            sent.keys().asSequence().all { key -> decoded.has(key) && preserved(sent.get(key), decoded.get(key)) }
        sent is JSONArray && decoded is JSONArray ->
            sent.length() == decoded.length() && (0 until sent.length()).all { preserved(sent.get(it), decoded.get(it)) }
        sent is Number && decoded is Number -> sent.toDouble() == decoded.toDouble()
        else -> sent == decoded
    }

    fun mime(bytes: ByteArray): String {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val mime = bounds.outMimeType
        require(bounds.outWidth > 0 && bounds.outHeight > 0 &&
            mime in setOf("image/jpeg", "image/png", "image/webp", "image/gif", "image/bmp")) {
            "图片已损坏或格式不支持，未同步题库。"
        }
        return requireNotNull(mime)
    }

    fun publicFields(q: Question): Question = q.copy(
        inkStrokes = emptyList(), warnings = emptyList(), aiConfidence = null, sourceFileId = "",
        source = q.source.takeUnless { '/' in it || '\\' in it || ':' in it }.orEmpty(),
        images = q.images.map { it.copy(sourceName = "") }
    )

    fun localImage(filesDir: File, path: String): File? {
        val file = File(path).canonicalFile
        return file.takeIf { file.isFile && listOf("question_assets", "review_images").any { root ->
            file.toPath().startsWith(File(filesDir, root).canonicalFile.toPath())
        } }
    }

    fun encode(bank: QuizBank, syncId: String, filesDir: File, dataSize: (String) -> Int,
               serialize: (Question) -> JSONObject): ByteArray {
        validate(bank, syncId)
        val limit = WebDavClient.MAX_SYNC_BANK_BYTES.toInt()
        var remaining = limit
        fun imageData(image: QuestionImage): QuestionImage {
            if (image.localPath.startsWith("data:image/")) {
                remaining -= image.localPath.length
                require(remaining >= 0) { tooLarge }
                return image.copy(sizeBytes = dataSize(image.localPath).toLong())
            }
            val file = requireNotNull(localImage(filesDir, image.localPath)) {
                "题图缺失或不在应用的题目图片目录内，请重新添加图片。"
            }
            require(file.length() in 1..remaining.toLong()) { tooLarge }
            val bytes = file.readBytes()
            val uri = "data:" + mime(bytes) + ";base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
            remaining -= uri.length
            require(remaining >= 0) { tooLarge }
            return image.copy(localPath = uri, sizeBytes = bytes.size.toLong())
        }
        val body = JSONObject().put("id", syncId).put("name", bank.name).put("groupName", bank.groupName)
        val chapters = JSONArray()
        for (chapter in bank.chapters) chapters.put(JSONObject().put("id", chapter.id).put("title", chapter.title))
        body.put("chapters", chapters)
        val questions = JSONArray()
        for (q in bank.questions) {
            val entry = serialize(q.copy(images = q.images.map(::imageData)))
            questions.put(entry)
        }
        body.put("questions", questions)
        // Android escapes slashes in JSON. Match JSON.stringify so equal images have the same digest.
        return JSONObject().put("schemaVersion", 1).put("bank", body).toString().replace("\\/", "/").toByteArray().also {
            require(it.size <= limit) { tooLarge }
        }
    }
}
