package com.yiqiu.shirohaquiz.state

data class BankChapter(val id: String, val title: String)

// An empty chapter ID selects unassigned questions. Null selects the entire bank.
data class ChapterPracticeScope(val bankId: String, val chapterId: String) {
    val progressKey: String get() = "CHAPTER:${bankId.length}:$bankId:$chapterId"

    fun titleIn(bank: QuizBank): String? = when {
        bank.id != bankId -> null
        chapterId.isEmpty() -> "未分章节"
        else -> bank.chapters.firstOrNull { it.id == chapterId }?.title
    }
}
