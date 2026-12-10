package com.yiqiu.shirohaquiz.state

import org.json.JSONArray

data class BankChapter(val id: String, val title: String)

// An empty chapter ID selects unassigned questions. Null selects the entire bank.
data class ChapterPracticeScope(val bankId: String, val chapterIds: Set<String>) {
    constructor(bankId: String, chapterId: String) : this(bankId, setOf(chapterId))

    init {
        require(chapterIds.isNotEmpty())
    }

    val progressKey: String
        get() = if (chapterIds.size == 1) {
            "CHAPTER:${bankId.length}:$bankId:${chapterIds.single()}"
        } else {
            "${combinedProgressPrefix(bankId)}${JSONArray(chapterIds.sorted())}"
        }

    fun titleIn(bank: QuizBank): String? {
        if (bank.id != bankId || chapterIds.any { id -> id.isNotEmpty() && bank.chapters.none { it.id == id } }) {
            return null
        }
        return when {
            chapterIds.size > 1 -> "已选 ${chapterIds.size} 个章节"
            chapterIds.single().isEmpty() -> "未分章节"
            else -> bank.chapters.first { it.id in chapterIds }.title
        }
    }

    companion object {
        const val COMBINED_PROGRESS_MARKER = "CHAPTERS:"

        private fun combinedProgressPrefix(bankId: String) = "$COMBINED_PROGRESS_MARKER${bankId.length}:$bankId:"

        fun combinedChapterIds(key: String, bankId: String): Set<String>? {
            val prefix = combinedProgressPrefix(bankId)
            if (!key.startsWith(prefix)) return null
            return try {
                val ids = JSONArray(key.removePrefix(prefix))
                (0 until ids.length()).map(ids::getString).toSet().takeIf { it.size > 1 }
            } catch (_: org.json.JSONException) {
                null
            }
        }
    }
}
