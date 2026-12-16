package com.yiqiu.shirohaquiz.state

import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType

internal fun trialBanks(): List<QuizBank> {
    val topics = listOf("加减运算", "乘除运算", "百分数应用", "长方形的面积与周长")
    return topics.mapIndexed { index, name ->
        val id = "trial-math-v1-$index"
        val questions = (1..20).map { n ->
            val a = n + 12
            val b = n % 7 + 3
            val (stem, answer) = when (index) {
                0 -> if (n % 2 == 0) "$a + $b = ?" to a + b else "$a − $b = ?" to a - b
                1 -> if (n % 2 == 0) "$a × $b = ?" to a * b else "${a * b} ÷ $b = ?" to a
                2 -> "一本书共 ${a * 10} 页，已读 ${b * 10}%，读了多少页？" to a * b
                else -> if (n % 2 == 0) "长方形长 $a 米、宽 $b 米，面积是多少平方米？" to a * b
                    else "长方形长 $a 米、宽 $b 米，周长是多少米？" to 2 * (a + b)
            }
            val pos = (n * 7 + index + n / 3) % 4
            Question(id = "$id-$n", number = "$n", type = QuestionType.SINGLE, question = stem,
                options = List(4) { i -> Option("ABCD"[i].toString(), (answer + i - pos).toString()) },
                answer = listOf("ABCD"[pos].toString()))
        }
        QuizBank(id, "示例 · $name", questions, if (index < 2) "示例 · 基础运算" else "示例 · 生活数学")
    }
}

internal fun QuizRepository.loadTrialBanks(withHistory: Boolean) {
    val samples = trialBanks()
    val now = System.currentTimeMillis()
    samples.forEachIndexed { i, bank ->
        if (banks.any { it.id == bank.id }) return@forEachIndexed
        val done = bank.questions.take(if (withHistory) 6 + i else 0)
        banks.add(bank.copy(practicedIds = done.map { it.id }.toSet()))
        if (!withHistory) return@forEachIndexed
        val end = now - (i + 1) * 3600000L
        val mode = if (i % 2 == 0) "练习" else "考试"
        val results = done.mapIndexed { j, q ->
            val correct = j != 1 && j != 3
            val answer = if (correct) q.answer else listOf(if ("A" in q.answer) "B" else "A")
            if (!correct) wrongBook.add(WrongQuestionEntry(bank.id, bank.name, q, answer, mode, end,
                status = if (j == 1) "未掌握" else "复习中", reviewed = false, nextReviewAt = end))
            StudyQuestionResult(q, answer, correct = correct, answerText = q.answer.first(),
                sourceBankId = bank.id, sourceBankName = bank.name, elapsedMs = (if (j == 3) 34000L else 5000L + j * 1000) + i * 1000)
        }
        listOf(1, 14, 17).forEach { favoriteQuestions.add(FavoriteQuestionEntry(bank.id, bank.name, bank.questions[it], end)) }
        studyRecords.add(StudyRecord("sample-${bank.id}-$now", bank.id, bank.name, mode, "示例$mode",
            done.size, results.count { it.correct }, end, (results.sumOf { it.elapsedMs ?: 0L } / 1000).toInt(),
            earnedScore = if (mode == "考试") results.count { it.correct }.toDouble() else null,
            totalScore = if (mode == "考试") results.size.toDouble() else null, questionResults = results))
    }
    if (withHistory) {
        samples.forEachIndexed { index, template ->
            val bank = banks.firstOrNull { it.id == template.id && it.questions == template.questions } ?: return@forEachIndexed
            // Only extend the original demo. Never recreate history after the demo is cleared.
            if (studyRecords.none { it.id.startsWith("sample-${bank.id}-") }) return@forEachIndexed
            if (studyRecords.any { it.id.startsWith("trend-${bank.id}-") }) return@forEachIndexed
            for (week in 0..5) {
                val days = 1 + index + week * 5
                val exam = (week + index) % 2 == 0
                val kind = if (exam) "考试" else "练习"
                val end = java.time.ZonedDateTime.now().minusDays(days.toLong()).toInstant().toEpochMilli()
                val results = bank.questions.take(6 + index).mapIndexed { j, q ->
                    val ok = j != 3 && (j + week) % 5 != 0 && !(week > 3 && j == 2)
                    val seconds = if (j == 3) 32 + days * 4 else 5 + j + week * 3
                    StudyQuestionResult(q, if (ok) q.answer else listOf(if (q.answer.first() == "A") "B" else "A"),
                        correct = ok, answerText = q.answer.first(), sourceBankId = bank.id, sourceBankName = bank.name,
                        elapsedMs = seconds * 1000L, earnedScore = if (ok) 1.0 else 0.0, maxScore = 1.0)
                }
                val correct = results.count { it.correct }
                studyRecords.add(StudyRecord("trend-${bank.id}-$days",bank.id,bank.name,kind,"模拟$kind",
                    results.size,correct,end,(results.sumOf { it.elapsedMs!! }/1000).toInt(),questionResults = results,
                    earnedScore = if (exam) correct.toDouble() else null, totalScore = if (exam) results.size.toDouble() else null))
            }
        }
    }
    selectBanks(samples.map { it.id })
}
