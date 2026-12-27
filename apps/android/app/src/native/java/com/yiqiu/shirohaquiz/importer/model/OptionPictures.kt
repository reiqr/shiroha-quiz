package com.yiqiu.shirohaquiz.importer.model

import java.util.Base64
import org.json.JSONObject

/** The embedded image travels with the original option key, including shuffled sessions. */
object OptionPictures {
    private val imageKeys = arrayOf("dataUrl", "dataUri", "src", "localPath", "image")
    private val imageData = Regex("""data:image/(png|jpe?g|gif|webp);base64,[a-zA-Z0-9+/=]+""", RegexOption.IGNORE_CASE)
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
        val direct = dataUrl(option)
        // Local options usually only contain key and text, including any inline Markdown.
        if (direct == null && (array == null || array.length() == 0)) return text
        var invalid = false
        val sources = buildList {
            if (array != null) for (i in 0 until array.length()) {
                val value = when (val item = array.opt(i)) {
                    is JSONObject -> dataUrl(item)
                    is String -> item.takeIf(imageData::matches)
                    else -> null
                }
                if (value == null) invalid = true
                else if (!text.contains(value)) add(value)
            }
            direct?.takeUnless(text::contains)?.let { add(it) }
        }
        val content = if (invalid) "$text [选项图片无效，请重新添加]".trim() else text
        return if (sources.isEmpty()) content else compose(content, sources)
    }

    private fun dataUrl(obj: JSONObject): String? {
        for (key in imageKeys) {
            val value = obj.opt(key) as? String ?: continue
            if (imageData.matches(value)) return value
        }
        return null
    }

    fun encode(bytes: ByteArray, mime: String) = "data:$mime;base64," + Base64.getEncoder().encodeToString(bytes)
}
