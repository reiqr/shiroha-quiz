package com.yiqiu.shirohaquiz.ai

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal object PromptTemplates {
    const val LIMIT = 4000
    var overrides by mutableStateOf<Map<PromptTask, String>>(emptyMap())
        private set
    private fun key(task: PromptTask) = "prompt_template_${task.name}"

    private fun legacyKey(task: PromptTask) = "prompt_" + if (task == PromptTask.IMPORT) "REFACTOR" else task.name

    fun load(prefs: SharedPreferences) {
        overrides = PromptTask.values().mapNotNull { task ->
            val value = prefs.getString(key(task), null) ?: prefs.getString(legacyKey(task), null)
            value?.takeIf { it.isNotBlank() }?.let { task to it }
        }.toMap()
    }

    fun text(task: PromptTask) = overrides[task] ?: task.template

    fun save(prefs: SharedPreferences, task: PromptTask, value: String) {
        require(value.isNotBlank() && value.length <= LIMIT)
        val edit = prefs.edit().remove(legacyKey(task))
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
        PromptTask.values().forEach { edit.remove(key(it)).remove(legacyKey(it)) }
        edit.apply()
        overrides = emptyMap()
    }
}
