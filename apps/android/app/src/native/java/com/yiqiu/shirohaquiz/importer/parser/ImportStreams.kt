package com.yiqiu.shirohaquiz.importer.parser

import java.io.FilterInputStream
import java.io.InputStream
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

internal const val MAX_IMPORT_BYTES = 80L * 1024 * 1024

/** Enforce the same limit for providers that omit or underreport OpenableColumns.SIZE. */
internal class LimitedImportStream(source: InputStream, private val limit: Long = MAX_IMPORT_BYTES) :
    FilterInputStream(source) {
    private var remaining = limit
    private fun count(size: Int) {
        if (size <= 0) return
        remaining -= size
        require(remaining >= 0) { "文件超过 80 MiB，请拆分后重新导入。" }
    }

    override fun read(): Int = super.read().also { if (it >= 0) count(1) }
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        super.read(buffer, offset, minOf(length.toLong(), remaining + 1).toInt()).also(::count)
}

internal fun readImportText(json: Boolean, open: () -> InputStream): String {
    fun decode(charset: Charset): String {
        val decoder = charset.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return java.io.InputStreamReader(LimitedImportStream(open()), decoder).use { it.readText() }
    }
    val text = try {
        decode(Charsets.UTF_8)
    } catch (_: CharacterCodingException) {
        decode(Charset.forName("GB18030"))
    }.removePrefix("\uFEFF")
    return if (json) text else QuestionTextNormalizer.normalize(text)
}
