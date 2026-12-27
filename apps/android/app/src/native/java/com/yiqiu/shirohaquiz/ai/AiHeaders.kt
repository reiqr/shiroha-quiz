package com.yiqiu.shirohaquiz.ai

import com.yiqiu.shirohaquiz.BuildConfig
import okhttp3.Request
import java.util.UUID

internal object AiHeaders {
    private val forbidden = setOf(
        "authorization", "host", "connection", "content-length", "transfer-encoding",
        "te", "trailer", "upgrade", "expect", "cookie", "set-cookie", "keep-alive",
        "accept", "accept-encoding", "content-type", "content-encoding", "forwarded",
        "x-real-ip", "x-http-method-override", "x-method-override", "x-original-url",
        "x-rewrite-url", "origin", "referer", "via"
    )
    private val token = Regex("[A-Za-z0-9!#$%&'*+.^_`|~-]+")
    // Android ICU requires escaping the closing braces too (issue #167).
    private val variable = Regex("""\{\{(api_key|session_id|app_version)\}\}""")
    fun session() = UUID.randomUUID().toString()

    fun validate(rows: List<Pair<String, String>>): Map<String, String> {
        require(rows.size <= 20) { "最多设置 20 个请求头。" }
        val seen = mutableSetOf<String>()
        for ((name, value) in rows) {
            val lower = name.lowercase()
            require(name.length <= 128 && token.matches(name)) { "请求头名称无效。" }
            require(lower !in forbidden && listOf("proxy-", "sec-", "x-forwarded-").none(lower::startsWith)) {
                "此请求头由系统管理，不能覆盖。"
            }
            require(seen.add(lower)) { "请求头名称不能重复。" }
            require(value.isNotBlank() && value.length <= 4096 && value.all { it in ' '..'~' }) {
                "请求头内容须为可打印 ASCII 字符，不能留空或换行。"
            }
            val literal = variable.replace(value, "")
            require("{{" !in literal && "}}" !in literal) { "请求头包含未知变量。" }
        }
        return rows.toMap()
    }

    fun applyTo(builder: Request.Builder, headers: Map<String, String>, key: String, sessionId: String): Request.Builder {
        for ((name, template) in validate(headers.toList())) {
            val expanded = variable.replace(template) { match ->
                when (match.groupValues[1]) {
                    "app_version" -> BuildConfig.VERSION_NAME
                    "session_id" -> sessionId
                    else -> key.trim().also { require(it.isNotEmpty()) { "请求头需要 API Key。" } }
                }
            }
            require(expanded.length <= 8192 && expanded.all { it in ' '..'~' }) { "请求头变量值无效。" }
            builder.header(name, expanded)
        }
        return builder
    }
}
