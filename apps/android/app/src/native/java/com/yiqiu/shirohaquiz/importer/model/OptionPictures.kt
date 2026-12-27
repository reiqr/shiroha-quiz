package com.yiqiu.shirohaquiz.importer.model

import java.util.Base64
import org.json.JSONObject

/** The embedded image travels with the original option key, including shuffled sessions. */
object OptionPictures {
    val token = Regex("""!\[[^\]\r\n]{0,120}]\((data:image/(?:png|jpe?g|gif|webp);base64,[^)]+)\)""", RegexOption.IGNORE_CASE)
    fun has(text: String) = text.contains("data:image/", true) && token.containsMatchIn(text)
    fun plain(text: String) = token.replace(text, "").trim()
    fun forModel(text: String) = token.replace(text, "[选项图片]")
    fun sources(text: String) = token.findAll(text).map { it.groupValues[1] }.toList()
    fun compose(text: String, pictures: List<String>): String =
        (listOf(text) + pictures.distinct().map { "![选项图]($it)" }).filter { it.isNotEmpty() }.joinToString(" ")

    fun replaceWords(original: String, words: String) = compose(words, sources(original))

    fun fromJson(text: String, option: JSONObject): String {
        val array = option.optJSONArray("images")
        var invalid = false
        val sources = buildList {
            for (i in 0 until (array?.length() ?: 0)) {
                val item = array!!.opt(i)
                val value = if (item is JSONObject) dataUrl(item) else item as? String
                if (value == null || !isData(value)) invalid = true
                else if (!text.contains(value)) add(value)
            }
            dataUrl(option)?.takeUnless(text::contains)?.let { add(it) }
        }
        val content = if (invalid) "$text [选项图片无效，请重新添加]".trim() else text
        return if (sources.isEmpty()) content else compose(content, sources)
    }

    private fun dataUrl(obj: JSONObject) = listOf("dataUrl", "dataUri", "src", "localPath", "image")
        .map { obj.optString(it) }.firstOrNull(::isData)
    private fun isData(value: String) = Regex("""data:image/(png|jpe?g|gif|webp);base64,[a-zA-Z0-9+/=]+""", RegexOption.IGNORE_CASE).matches(value)
    fun encode(bytes: ByteArray, mime: String) = "data:$mime;base64," + Base64.getEncoder().encodeToString(bytes)
}
