package com.yiqiu.shirohaquiz.state

import com.yiqiu.shirohaquiz.importer.model.Question

internal fun Question.assignmentNumber(index: Int): String = number.trim().ifEmpty { (index + 1).toString() }

internal fun chapterRangeIds(
    questions: List<Question>,
    targetId: String,
    selected: Set<String>,
    range: IntRange
): Set<String> = buildSet {
    questions.forEachIndexed { index, question ->
        if (question.chapterId == targetId || question.id in selected) return@forEachIndexed
        val number = question.assignmentNumber(index).toIntOrNull()
        if (number != null && number in range) add(question.id)
    }
}
