package com.yiqiu.shirohaquiz.state

import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.importer.parser.AnswerTokenParser

internal fun Question.matchesJudgeAnswer(expected: String?): Boolean {
    if (expected == null || type != QuestionType.JUDGE) return true
    val value = answer.singleOrNull() ?: return false
    return when (value) {
        "正确", "A" -> expected == "正确"
        "错误", "B" -> expected == "错误"
        else -> AnswerTokenParser.parseJudgeAnswer(value).singleOrNull() == expected
    }
}
