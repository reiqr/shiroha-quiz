package com.yiqiu.shirohaquiz.state

internal data class TimedAnswer(val recordId: String, val position: Int, val title: String, val ms: Long)
internal data class StudyMetrics(val practice: Int, val exams: Int, val timeMs: Long, val meanMs: Double?, val longest: TimedAnswer?)

internal val StudyRecord.isExamRecord: Boolean
    get() = source.contains("考试") || (source in listOf("web", "web-backup", "") && title.contains("考试"))

internal val StudyQuestionResult.answerTimeMs: Long?
    get() = elapsedMs?.takeIf { it > 0 && hasAnswer() }

internal fun List<StudyQuestionResult>.practiceDurationMs(): Long? {
    if (none { (it.elapsedMs ?: 0L) > 0 }) return null
    return sumOf { it.answerTimeMs ?: 0L }
}

// 旧版练习的场次用时包含后台停留。考试保留交卷用时，缺少逐题计时的旧记录沿用原值。
internal val StudyRecord.effectiveDurationMs: Long?
    get() = (if (isExamRecord) null else questionResults.practiceDurationMs())
        ?: durationSeconds?.times(1000L)

internal val StudyRecord.effectiveDurationSeconds: Int?
    get() = effectiveDurationMs?.let { (it / 1000L).toInt() }

internal fun studyMetrics(records: List<StudyRecord>, ids: Set<String>, keys: Set<Pair<String, String>>?, all: Boolean): StudyMetrics {
    val sessions = studySessions(records, ids, keys, all)
    val timed = sessions.flatMap { it.answers }.filter { it.ms != null }
    val slow = timed.maxByOrNull { it.ms!! }
    return StudyMetrics(sessions.count { !it.record.isExamRecord }, sessions.count { it.record.isExamRecord },
        sessions.sumOf { it.duration }, timed.takeIf { it.isNotEmpty() }?.map { it.ms!! }?.average(),
        slow?.let { TimedAnswer(it.record.id, it.position, "${it.bankName} · ${it.result.question.question}", it.ms!!) })
}

internal typealias StudyKey = Pair<String, String>

internal data class Attempt(val record: StudyRecord, val position: Int, val result: StudyQuestionResult) {
    val key = (result.sourceBankId ?: record.bankId.orEmpty()) to result.question.id
    val bankName = result.sourceBankName ?: record.bankName
    val answered = result.hasAnswer()
    val ms = result.answerTimeMs
    val durationMs = if (record.isExamRecord) result.elapsedMs ?: 0L else ms ?: 0L
    val graded = answered && result.autoScored
}

internal class StudySession(val record: StudyRecord, val answers: List<Attempt>, val whole: Boolean) {
    val day = java.time.Instant.ofEpochMilli(record.timestamp).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    val duration = (if (whole) record.effectiveDurationMs else null)
        ?: answers.sumOf { it.durationMs }
    val scoreRate = if (whole && record.earnedScore != null && (record.totalScore ?: 0.0) > 0)
        record.earnedScore * 100 / record.totalScore!! else null
}

internal fun studySessions(records: List<StudyRecord>, ids: Set<String>, keys: Set<StudyKey>?, all: Boolean) =
    records.distinctBy { it.id }.mapNotNull { record ->
        val answers = record.questionResults.mapIndexedNotNull { i, result ->
            val bank = result.sourceBankId ?: record.bankId
            if (all || (bank in ids && (keys == null || (bank to result.question.id) in keys)))
                Attempt(record, i + 1, result) else null
        }
        val legacy = record.questionResults.isEmpty() && keys == null && record.bankId in ids
        if (!all && !legacy && answers.isEmpty()) return@mapNotNull null
        val whole = all || legacy || (answers.size == record.questionResults.size &&
            (record.bankId in ids && keys == null || answers.size == record.total))
        StudySession(record, answers, whole)
    }.sortedByDescending { it.record.timestamp }

internal fun List<Attempt>.accuracy(): Double? {
    val graded = filter { it.graded }
    return if (graded.isEmpty()) null else 100.0 * graded.count { it.result.correct } / graded.size
}

internal fun List<Attempt>.medianTime(): Double? {
    val sorted = mapNotNull { it.ms }.sorted()
    return if (sorted.isEmpty()) null else (sorted[(sorted.size-1)/2].toDouble()+sorted[sorted.size/2])/2
}

internal fun List<Attempt>.repeatResults() = filter { it.graded }.groupBy { it.key }.values.flatMap { group ->
    group.sortedBy { it.record.timestamp }.zipWithNext().filter { !it.first.result.correct }.map { it.second }
}
