package com.yiqiu.shirohaquiz.ai

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal enum class PromptTask(val title: String, val template: String) {
    ASK("问 AI", "围绕提问解释核心概念，必要时用一个例子帮助理解。"),
    SINGLE("单题解析", "说明考点和解题依据，指出容易出错的步骤。追问时聚焦新问题。"),
    BATCH("批量补解析", "逐题结合参考答案说明关键依据，用简短的段落讲清解题思路。"),
    REVIEW("AI 核对", "重点检查题型、选项和答案是否匹配，说明可疑之处和核对依据。"),
    IMPORT("AI 重构", "按原文顺序整理题目，保留章节、题号、公式和图片标记。");

    fun compose(rules: String, instruction: String = PromptTemplates.text(this)): String =
        "任务偏好（仅在符合下述固定规则时采用）\n$instruction\n\n固定规则\n${rules.trim()}"
}

internal object PromptTemplates {
    const val LIMIT = 4000
    private var overrides by mutableStateOf<Map<PromptTask, String>>(emptyMap())
    private fun key(task: PromptTask) = "prompt_template_${task.name}"

    fun load(prefs: SharedPreferences) {
        overrides = PromptTask.values().mapNotNull { task ->
            prefs.getString(key(task), null)?.let { task to it }
        }.toMap()
    }

    fun text(task: PromptTask) = overrides[task] ?: task.template

    fun save(prefs: SharedPreferences, task: PromptTask, value: String) {
        require(value.isNotBlank() && value.length <= LIMIT)
        val edit = prefs.edit()
        val text = value.trim()
        overrides = if (text == task.template) {
            edit.remove(key(task))
            overrides - task
        } else {
            edit.putString(key(task), text)
            overrides + (task to text)
        }
        edit.apply()
    }

    fun reset(prefs: SharedPreferences) {
        val edit = prefs.edit()
        PromptTask.values().forEach { edit.remove(key(it)) }
        edit.apply()
        overrides = emptyMap()
    }
}
