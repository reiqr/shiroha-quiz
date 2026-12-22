package com.yiqiu.shirohaquiz.state

import com.yiqiu.shirohaquiz.importer.model.Question
import java.util.UUID

internal data class BankSource(val name: String, val group: String, val selected: Boolean = true)

internal data class BankImportSelection(
    val sources: List<BankSource>,
    val owners: Map<String, Int>,
    private val excluded: Map<String, Question> = emptyMap(),
    val merge: Boolean = false,
    val target: String = "合并题库",
    val targetGroup: String = DEFAULT_BANK_GROUP_NAME
) {
    companion object {
        fun from(banks: List<QuizBank>): Pair<BankImportSelection, List<Question>> {
            val owners = mutableMapOf<String, Int>()
            val questions = mutableListOf<Question>()
            val sources = banks.mapIndexed { i, bank ->
                val titles = bank.chapters.associate { it.id to it.title }
                val name = bank.name.ifBlank { "题库${i + 1}" }
                bank.questions.forEachIndexed { index, q ->
                    require(q.question.isNotBlank()) { "「$name」第 ${index + 1} 题缺少题干。" }
                    val id = UUID.randomUUID().toString()
                    owners[id] = i
                    questions += q.copy(id = id, chapterId = "", importChapterTitle = titles[q.chapterId] ?: q.importChapterTitle)
                }
                BankSource(name, bank.groupName, bank.questions.isNotEmpty())
            }
            return BankImportSelection(sources, owners) to questions
        }
    }

    fun includes(id: String): Boolean = owners[id]?.let { sources[it].selected } == true

    fun select(next: List<BankSource>, rows: List<Question>): Pair<BankImportSelection, List<Question>> {
        // Keep the latest edits when a bank is hidden. owners follows the original JSON order.
        val all = excluded + rows.associateBy { it.id }
        val hidden = mutableMapOf<String, Question>()
        val visible = mutableListOf<Question>()
        for ((id, source) in owners) {
            val question = all.getValue(id)
            if (next[source].selected) visible += question else hidden[id] = question
        }
        return copy(sources = next, excluded = hidden) to visible
    }

    fun plan(rows: List<Question>, existing: List<QuizBank>): List<QuizBank> {
        val seen = mutableSetOf<String>()
        val groups = rows.filter { q ->
            val index = requireNotNull(owners[q.id]) { "题号 ${q.number} 缺少来源，请重新识别。" }
            sources[index].selected
        }.groupBy { q ->
            require(q.question.isNotBlank() && seen.add(q.id)) { "题号 ${q.number} 题干为空或来源重复，请重新核对。" }
            owners.getValue(q.id)
        }
        require(seen.size == owners.values.count { sources[it].selected }) { "题目数量与预览不符，请重新识别。" }
        val used = existing.map { it.groupName to it.name }.toMutableSet()
        fun bank(name: String, group: String, questions: List<Question>): QuizBank {
            val base = name.trim()
            require(base.isNotBlank()) { "请填写题库名称。" }
            val folder = group.trim().ifBlank { DEFAULT_BANK_GROUP_NAME }
            var unique = base
            var suffix = 2
            while (!used.add(folder to unique)) unique = "$base ${suffix++}"
            return QuizBank(UUID.randomUUID().toString(), unique, questions, folder)
        }
        val selected = sources.indices.filter { sources[it].selected && !groups[it].isNullOrEmpty() }
        require(selected.isNotEmpty()) { "请至少选择一个有题目的题库。" }
        return if (merge) listOf(bank(target, targetGroup, selected.flatMap { groups.getValue(it) }))
        else selected.map { bank(sources[it].name, sources[it].group, groups.getValue(it)) }
    }
}
