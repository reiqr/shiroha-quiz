package com.yiqiu.shirohaquiz.state

/** Keep only references. Edits, deletions and slashes must be reflected on the next round. */
class SearchPracticeScope(
    query: String,
    results: List<QuestionSearchResult>,
    val recite: Boolean
) {
    val label = "搜索练习 · ${query.trim().take(64)}"
    private val questionIds = results.groupBy({ it.bankId }, { it.question.id }).mapValues { it.value.toSet() }

    fun sources(banks: List<QuizBank>): List<PracticeQuestionSource> = banks.flatMap { bank ->
        val ids = questionIds[bank.id] ?: return@flatMap emptyList()
        bank.questions.mapNotNull { question ->
            if (question.id !in ids || QuizRepository.isQuestionSlashed(bank.id, question)) null
            else PracticeQuestionSource(bank.id, bank.name, bank.groupName, question)
        }
    }

    fun start(
        candidates: List<PracticeQuestionSource>,
        count: Int,
        range: IntRange?,
        randomize: Boolean,
        mode: String,
        groupSize: Int,
        reciteMode: Boolean
    ): Boolean {
        if (count <= 0 || candidates.isEmpty()) return false
        val items = if (range == null) candidates else {
            if (range.isEmpty() || range.first < 1 || range.last > candidates.size) return false
            candidates.subList(range.first - 1, range.last)
        }
        return QuizRepository.startPracticeSession(
            questionCount = count,
            allowedTypes = items.map { it.question.type }.toSet(),
            sourceLabel = label,
            sourceItems = items,
            sessionScopeType = if (items.all { it.bankId == items.first().bankId })
                QuizRepository.PRACTICE_SCOPE_BANK else QuizRepository.MULTI,
            sessionScopeName = label,
            randomize = randomize,
            practiceMode = mode,
            batchGroupSize = groupSize,
            reciteMode = reciteMode,
            searchRound = true
        )
    }
}
