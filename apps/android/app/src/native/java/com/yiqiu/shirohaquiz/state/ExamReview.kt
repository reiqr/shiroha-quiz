package com.yiqiu.shirohaquiz.state

import com.yiqiu.shirohaquiz.importer.model.QuestionType
import org.json.JSONArray
import org.json.JSONObject

data class ReviewPoint(val description: String, val score: Double, val points: Double, val evidence: String, val reason: String)

internal fun List<ReviewPoint>.toReviewJson() = JSONArray().apply {
    for (p in this@toReviewJson) put(JSONObject().put("description", p.description).put("score", p.score)
        .put("points", p.points).put("evidence", p.evidence).put("reason", p.reason))
}

internal fun JSONArray?.readReviewPoints(): List<ReviewPoint> = buildList {
    val rows = this@readReviewPoints ?: return@buildList
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        val max = row.optDouble("points")
        val score = row.optDouble("score")
        if (max.isFinite() && max > 0 && score in 0.0..max)
            add(ReviewPoint(row.optString("description"), score, max, row.optString("evidence"), row.optString("reason")))
    }
}

internal val StudyQuestionResult.practiceMaximum: Double
    get() = question.score?.takeIf { it.isFinite() && it > 0.0 } ?: 5.0

internal val StudyQuestionResult.reviewable: Boolean
    get() = question.type == QuestionType.SHORT && maxScore != null && userAnswer.any { it.isNotBlank() }

internal fun StudyRecord.withExamGrade(index: Int, score: Double?, suggestion: Double?, note: String, by: String,
                                      points: List<ReviewPoint> = questionResults[index].reviewPoints): StudyRecord {
    val item = questionResults[index]
    val max = requireNotNull(item.maxScore)
    require(source == "考试" && item.reviewable && listOfNotNull(score, suggestion).all { it in 0.0..max })
    val updated = questionResults.toMutableList()
    updated[index] = item.copy(earnedScore = score, correct = score == max, autoScored = score != null,
        reviewedBy = by, suggestedScore = suggestion, reviewNote = note, reviewPoints = points)
    return copy(questionResults = updated, earnedScore = updated.sumOf { it.earnedScore ?: 0.0 },
        totalScore = updated.sumOf { it.maxScore ?: 0.0 }, correct = updated.count { it.autoScored && it.correct })
}
