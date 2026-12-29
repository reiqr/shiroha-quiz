package com.yiqiu.shirohaquiz.state

import com.yiqiu.shirohaquiz.importer.model.QuestionType

// 最大余数法。相同余数按题库在练习范围内的顺序分配。
internal fun distributeExamTotal(total: Int, weights: List<Int>): List<Int> {
    val sum = weights.sumOf { it.toLong() }
    if (sum == 0L) return weights.map { 0 }
    val scaled = weights.map { it.toLong() * total }
    val counts = scaled.map { (it / sum).toInt() }.toMutableList()
    scaled.indices.sortedByDescending { scaled[it] % sum }.take(total - counts.sum()).forEach { counts[it]++ }
    return counts
}

/** 按小题精确取数，同时保留 B 型题整组及组内次序。 */
private fun exactBlocks(pool: List<PracticeQuestionSource>, count: Int, random: Boolean): List<PracticeQuestionSource>? {
    if (count !in 0..pool.size) return null
    if (count == 0) return emptyList()
    val groups = pool.filter { it.question.isMatching }
        .groupBy { it.bankId to it.question.matchingGroupId }.values.toList()
    if (groups.isEmpty() || count == pool.size) return pool.pickGroups(count, random)
    val singles = pool.filterNot { it.question.isMatching }
    val blocks = if (random) groups.shuffled() else groups
    // 只保留首次凑到某个数量时的末组索引，剩余名额用普通题补齐。
    val last = IntArray(count + 1) { -1 }
    last[0] = -2
    var reached = 0
    for ((index, block) in blocks.withIndex()) {
        val n = block.size
        for (i in minOf(count - n, reached) downTo 0) {
            if (last[i] != -1 && last[i + n] == -1) last[i + n] = index
        }
        reached = minOf(count, reached + n)
        if (last[count] != -1 && singles.isEmpty()) break
    }
    val valid = (maxOf(0, count - singles.size)..count).filter { last[it] != -1 }
    if (valid.isEmpty()) return null
    val ideal = count.toDouble() * (pool.size - singles.size) / pool.size
    var needed = if (random) valid.random() else valid.minBy { kotlin.math.abs(it - ideal) }
    val result = singles.pickGroups(count - needed, random).toMutableList()
    while (needed > 0) {
        val block = blocks[last[needed]]
        result.addAll(block)
        needed -= block.size
    }
    return result
}

// 按题型分别计算建议值。按库存比例无法整组抽取时，从所有库选出恰好的完整题组再倒算各库数量。
internal fun suggestExamCounts(
    pool: List<PracticeQuestionSource>, ids: List<String>, total: Int, types: Map<QuestionType, Int>?
): List<Int>? {
    val totals = MutableList(ids.size) { 0 }
    for ((type, wanted) in types ?: mapOf(null to total)) {
        if (wanted == 0) continue
        val eligible = if (type == null) pool else pool.filter { it.question.type == type }
        if (eligible.size < wanted) return null
        val byBank = eligible.groupBy { it.bankId }
        val target = distributeExamTotal(wanted, ids.map { byBank[it].orEmpty().size })
        val exact = ids.indices.all { i -> exactBlocks(byBank[ids[i]].orEmpty(), target[i], false) != null }
        val actual = if (exact) target else {
            val fallback = exactBlocks(eligible, wanted, false) ?: return null
            val counts = fallback.groupingBy { it.bankId }.eachCount()
            ids.map { counts[it] ?: 0 }
        }
        totals.indices.forEach { totals[it] += actual[it] }
    }
    return totals
}

// 用增广路在各库间交换可替代的题型，避免先处理的题库耗尽后续题库唯一可选的题型。
private fun allocateTypes(capacity: List<IntArray>, rows: List<Int>, columns: List<Int>): List<IntArray>? {
    val used = rows.map { IntArray(columns.size) }
    val left = columns.toIntArray()
    fun fill(bank: Int, wanted: Int, visited: BooleanArray): Int {
        for (t in columns.indices) {
            val space = minOf(wanted, capacity[bank][t] - used[bank][t])
            if (space <= 0 || visited[t]) continue
            visited[t] = true
            if (left[t] > 0) {
                val n = minOf(left[t], space)
                left[t] -= n
                used[bank][t] += n
                return n
            }
            for (other in rows.indices) {
                if (other == bank || used[other][t] == 0) continue
                val n = fill(other, minOf(space, used[other][t]), visited)
                if (n > 0) {
                    used[other][t] -= n
                    used[bank][t] += n
                    return n
                }
            }
        }
        return 0
    }
    for ((bank, wanted) in rows.withIndex()) {
        var remaining = wanted
        while (remaining > 0) {
            val n = fill(bank, remaining, BooleanArray(columns.size))
            if (n == 0) return null
            remaining -= n
        }
    }
    return used
}

internal fun allocatedExamItems(
    source: List<PracticeQuestionSource>,
    bankCounts: Map<String, Int>,
    typeCounts: Map<QuestionType, Int>?,
    random: Boolean = true
): List<PracticeQuestionSource>? {
    val total = bankCounts.values.sum()
    if (total !in 1..source.size || bankCounts.values.any { it < 0 }) return null
    val byBank = source.groupBy { it.bankId }
    val pools = bankCounts.keys.map { byBank[it].orEmpty() }
    val rows = bankCounts.values.toList()
    val result = mutableListOf<PracticeQuestionSource>()
    if (typeCounts == null) {
        pools.forEachIndexed { i, pool -> result += exactBlocks(pool, rows[i], random) ?: return null }
    } else {
        if (typeCounts.values.sum() != total || typeCounts.values.any { it < 0 }) return null
        val types = typeCounts.keys.toList()
        // 超出本库或本题型限额的整组不能算成可替换的单选题。
        val byType = pools.mapIndexed { i, p ->
            val sizes = p.filter { it.question.isMatching }.groupingBy { it.question.matchingGroupId }.eachCount()
            p.filter {
                val q = it.question
                !q.isMatching || sizes.getValue(q.matchingGroupId) <= minOf(rows[i], typeCounts[q.type] ?: 0)
            }.groupBy { it.question.type }
        }
        val capacities = byType.map { map -> IntArray(types.size) { map[types[it]].orEmpty().size } }
        val amounts = allocateTypes(capacities, rows, typeCounts.values.toList()) ?: return null
        for (i in rows.indices) for ((t, type) in types.withIndex()) {
            result += exactBlocks(byType[i][type].orEmpty(), amounts[i][t], random) ?: return null
        }
    }
    return result.pickGroups(total, random)
}
