package com.yiqiu.shirohaquiz.state

import android.content.Context
import android.content.SharedPreferences
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale

internal data class BankAnalysisDraft(
    val fingerprint: String,
    val analysis: String,
    val needsReview: Boolean = false
)

internal data class BankAnalysisResult(val applied: Set<String>, val skipped: Int, val saved: Boolean)

internal const val MAX_BANK_ANALYSIS_LENGTH = 8_000

internal fun bankAnalysisSkipReason(question: Question): String? {
    if (question.analysis.isNotBlank()) return "已有解析"
    if (question.images.isNotEmpty() || question.question.contains("SHIROHA_IMAGE", ignoreCase = true) ||
        question.options.any { it.text.contains("SHIROHA_IMAGE", ignoreCase = true) ||
            com.yiqiu.shirohaquiz.importer.model.OptionPictures.has(it.text) }
    ) return "含图片"
    if (question.type == QuestionType.CLOZE) return "完形填空暂不批量处理"
    if (question.question.isBlank() || question.warnings.isNotEmpty()) return "题目信息待核对"

    val answers = question.answer.map { it.trim() }.filter { it.isNotEmpty() }
    val validAnswer = when (question.type) {
        QuestionType.SINGLE, QuestionType.MULTIPLE -> {
            val options = question.options.filter { it.text.isNotBlank() }.map { it.key.uppercase(Locale.ROOT) }.toSet()
            options.size >= 2 && question.options.size == options.size && answers.isNotEmpty() &&
                answers.all { it.uppercase(Locale.ROOT) in options } &&
                (question.type == QuestionType.MULTIPLE || answers.size == 1)
        }
        QuestionType.JUDGE -> answers.size == 1 && answers.single().lowercase(Locale.ROOT) in
            setOf("正确", "错误", "对", "错", "true", "false", "√", "×")
        QuestionType.BLANK -> if (question.blankAnswers.isEmpty()) answers.isNotEmpty()
            else question.blankAnswers.all { values -> values.any { it.isNotBlank() } }
        QuestionType.SHORT -> answers.isNotEmpty()
        QuestionType.CLOZE -> false
    }
    return if (validAnswer) null else "缺少可用答案"
}

internal fun bankAnalysisFingerprint(question: Question): String {
    val input = JSONArray().put(question.type.name).put(question.question)
        .put(JSONArray(question.options.map { option -> JSONArray(listOf(option.key, option.text)) }))
        .put(JSONArray(question.answer))
        .put(JSONArray(question.blankAnswers.map { JSONArray(it) }))
    return MessageDigest.getInstance("SHA-256").digest(input.toString().toByteArray())
        .joinToString("") { "%02x".format(it) }
}

internal object BankAnalysisDrafts {
    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences("bank_analysis_drafts", Context.MODE_PRIVATE)

    fun load(context: Context, bankId: String): Map<String, BankAnalysisDraft> {
        val stored = prefs(context).getString(bankId, null) ?: return emptyMap()
        val entries = runCatching { JSONObject(stored) }.getOrNull() ?: return emptyMap()
        return buildMap {
            entries.keys().forEach { id ->
                val item = entries.optJSONObject(id) ?: return@forEach
                val fingerprint = item.optString("fingerprint")
                val analysis = item.optString("analysis")
                if (fingerprint.isNotBlank() && analysis.isNotBlank()) {
                    put(id, BankAnalysisDraft(fingerprint, analysis, item.optBoolean("needsReview")))
                }
            }
        }
    }

    fun save(context: Context, bankId: String, drafts: Map<String, BankAnalysisDraft>): Boolean {
        val editor = prefs(context).edit()
        if (drafts.isEmpty()) return editor.remove(bankId).commit()
        val entries = JSONObject()
        drafts.forEach { (id, draft) ->
            entries.put(id, JSONObject().put("fingerprint", draft.fingerprint)
                .put("analysis", draft.analysis).put("needsReview", draft.needsReview))
        }
        return editor.putString(bankId, entries.toString()).commit()
    }

    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
    }
}
