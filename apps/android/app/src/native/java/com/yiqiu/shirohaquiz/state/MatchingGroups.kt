package com.yiqiu.shirohaquiz.state

/** 题数按小题计。遇到边界时包含末组余下的小题。 */
internal fun List<PracticeQuestionSource>.pickGroups(
    count: Int,
    randomize: Boolean,
    practiced: Map<String, Set<String>> = emptyMap()
): List<PracticeQuestionSource> {
    if (!randomize && count >= size) return this
    if (none { it.question.isMatching }) return (if (randomize) shuffled() else this).take(count)
    val groups = mutableMapOf<Pair<String, String>, MutableList<PracticeQuestionSource>>()
    val blocks = mutableListOf<List<PracticeQuestionSource>>()
    for (item in this) {
        if (!item.question.isMatching) blocks.add(listOf(item))
        else groups.getOrPut(item.bankId to item.question.matchingGroupId) {
            mutableListOf<PracticeQuestionSource>().also { blocks.add(it) }
        }.add(item)
    }
    if (randomize) {
        blocks.shuffle()
        if (practiced.isNotEmpty()) blocks.sortBy { block ->
            block.all { it.question.id in practiced[it.bankId].orEmpty() }
        }
    }
    return buildList {
        for (block in blocks) {
            if (size >= count) break
            addAll(block)
        }
    }
}
