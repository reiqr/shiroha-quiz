package com.yiqiu.shirohaquiz.state

import com.yiqiu.shirohaquiz.importer.model.Question
import java.text.Normalizer
import java.util.Locale

/** 新旧题匹配后仍需人工确认的原因。 */
enum class BankOverwriteDoubtReason {
    /** 题干不是完全一致（相似匹配或同题号兜底匹配）。 */
    STEM_CHANGED,
    /** 题干改动前后否定/正反表述不同，例如只差一个“不”。 */
    NEGATION_CHANGED,
    /** 题干相同但选项（或完形小题）内容不同。 */
    OPTIONS_CHANGED,
    /** 题干相同但题型不同。 */
    TYPE_CHANGED,
    /** 旧题库或新题库里存在多道同题干题目，可能匹配错位。 */
    DUPLICATE_STEM,
    IMAGE_REVIEW
}

/** 一道新题与旧题的匹配结果；[reasons] 非空表示存疑，需要用户逐题确认后才继承旧题 ID。 */
internal data class BankOverwriteMatch(
    val oldIndex: Int,
    val similarity: Float,
    val reasons: List<BankOverwriteDoubtReason>
) {
    val doubtful: Boolean get() = reasons.isNotEmpty()
}

/** 供覆盖前预览和逐题确认界面使用的存疑匹配。 */
internal data class BankOverwriteDoubtItem(
    val oldIndex: Int,
    val newIndex: Int,
    val oldQuestion: Question,
    val newQuestion: Question,
    val similarity: Float,
    val reasons: List<BankOverwriteDoubtReason>
)

/** 覆盖前的影响预览。存疑题未确认时按未匹配处理，因此确认前后分别提供计数。 */
internal data class BankOverwritePreview(
    val confidentCount: Int,
    val doubtfulItems: List<BankOverwriteDoubtItem>,
    val newOnlyCount: Int,
    val unmatchedOldCount: Int,
    /** 匹配上的题目里答案、填空答案或解析有更新的题数（即本次修正的内容量）。 */
    val changedContentCount: Int
) {
    fun confirmedDoubtfulCount(confirmedNewIds: Set<String>): Int =
        doubtfulItems.count { it.newQuestion.id in confirmedNewIds }

    fun effectiveMatchedCount(confirmedNewIds: Set<String>): Int =
        confidentCount + confirmedDoubtfulCount(confirmedNewIds)

    fun effectiveAddedCount(confirmedNewIds: Set<String>): Int =
        newOnlyCount + doubtfulItems.size - confirmedDoubtfulCount(confirmedNewIds)

    fun effectiveUnmatchedOldCount(confirmedNewIds: Set<String>): Int =
        unmatchedOldCount + doubtfulItems.size - confirmedDoubtfulCount(confirmedNewIds)
}

/** 覆盖更新成功后的结果摘要。 */
data class BankOverwriteSummary(
    val totalNew: Int,
    val alignedCount: Int,
    val confirmedDoubtfulCount: Int,
    val skippedDoubtfulCount: Int,
    val addedCount: Int,
    val unmatchedOldCount: Int,
    val keptWrongCount: Int,
    val removedUnmatchedWrongCount: Int,
    val keptFavoriteCount: Int,
    val removedUnmatchedFavoriteCount: Int
)

enum class BankOverwriteFailure {
    BANK_NOT_FOUND,
    EMPTY_QUESTIONS,
    SNAPSHOT_FAILED,
    SAVE_FAILED
}

sealed interface BankOverwriteOutcome {
    data class Success(val summary: BankOverwriteSummary) : BankOverwriteOutcome
    data class Failure(val reason: BankOverwriteFailure) : BankOverwriteOutcome
}

/**
 * 重导修正版题库时用于新旧题对齐的纯逻辑：
 * 1. 规范化题干精确一对一匹配（顺序打乱也能对上）；
 * 2. 同题型题干高相似度（Dice ≥ 0.80）匹配，容忍漏题错位与小改字；
 * 3. 同题号 + 题干相似度下限（≥ 0.45）兜底。
 *
 * 只有题型、题干、选项均一致（且题干唯一）的匹配可直接继承旧题 ID；
 * 题干有改动、仅差否定词、选项不同、题型不同或同题干重复的匹配都视为存疑，
 * 必须由用户在覆盖前逐题确认，未确认的按未匹配处理，避免错题和笔记关联到另一道题。
 */
internal object BankOverwriteMatcher {
    private const val MIN_EXACT_STEM_LENGTH = 1
    private const val MIN_FUZZY_STEM_LENGTH = 4
    private const val FUZZY_STEM_THRESHOLD = 0.80f
    private const val NUMBER_FALLBACK_THRESHOLD = 0.45f
    private val whitespaceRegex = Regex("""\s+""")
    private val markdownImageRegex = Regex("""!\[[^\]]*]\([^)]+\)""")
    private val shirohaImageMarkerRegex = Regex(
        """(?:\[\s*){0,2}SHIROHA_IMAGE\s*:\s*[A-Za-z0-9_-]{1,64}(?:\s*]){0,2}|(?:[【\[]\s*){1,2}SHIROHA_IMAGE\s*:\s*[A-Za-z0-9_-]{1,64}(?:\s*[】\]]){1,2}""",
        RegexOption.IGNORE_CASE
    )
    private val docxImageMarkerRegex = Regex("""\[\[\s*DOCX_IMAGE\s*:[^]]+]]""", RegexOption.IGNORE_CASE)
    private val inlineDataUriRegex = Regex(
        """data:image/[^;,\s)]+;base64,[A-Za-z0-9+/=\r\n]+""",
        RegexOption.IGNORE_CASE
    )
    private val negationRegex = Regex(
        """不|非|无|未|没|错|误|否|假|\b(?:not|no|never|false|wrong|incorrect)\b""",
        RegexOption.IGNORE_CASE
    )

    private fun hasImageToken(text: String): Boolean =
        markdownImageRegex.containsMatchIn(text) ||
            shirohaImageMarkerRegex.containsMatchIn(text) ||
            docxImageMarkerRegex.containsMatchIn(text) ||
            inlineDataUriRegex.containsMatchIn(text)

    private fun stripImageTokens(text: String): String = text
        .replace(markdownImageRegex, "")
        .replace(shirohaImageMarkerRegex, "")
        .replace(docxImageMarkerRegex, "")
        .replace(inlineDataUriRegex, "")

    private fun normalizeText(text: String): String =
        Normalizer.normalize(stripImageTokens(text), Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT)
            .replace(whitespaceRegex, "")

    private fun bigrams(normalized: String): Set<String> = when {
        normalized.isEmpty() -> emptySet()
        normalized.length == 1 -> setOf(normalized)
        else -> (0 until normalized.length - 1).mapTo(HashSet()) { normalized.substring(it, it + 2) }
    }

    private data class QuestionStructure(
        val options: List<Pair<String, String>>,
        val clozeOptions: List<List<Pair<String, String>>>
    )

    private fun structureOf(question: Question): QuestionStructure = QuestionStructure(
        options = question.options
            .map { it.key to it.text.trim() }
            .sortedBy { it.first },
        clozeOptions = question.clozeItems.map { item ->
            item.options.map { it.key to it.text.trim() }.sortedBy { it.first }
        }
    )

    private class Candidate(question: Question) {
        val normalized: String = normalizeText(question.question)
        val bigrams: Set<String> = bigrams(normalized)
        val structure: QuestionStructure = structureOf(question)
        val hasImage: Boolean = question.images.isNotEmpty() || hasImageToken(question.question)
        val negationSignature: Map<String, Int> =
            negationRegex.findAll(normalized).groupingBy { it.value }.eachCount()
    }

    private fun similarity(a: Candidate, b: Candidate): Float {
        if (a.normalized.isEmpty() || b.normalized.isEmpty()) return 0f
        val ratio = a.normalized.length.toFloat() / b.normalized.length.toFloat()
        if (ratio < 0.45f || ratio > 2.2f) return 0f
        val intersection = if (a.bigrams.size <= b.bigrams.size) {
            a.bigrams.count { it in b.bigrams }
        } else {
            b.bigrams.count { it in a.bigrams }
        }
        return (2f * intersection) / (a.bigrams.size + b.bigrams.size)
    }

    private fun reasonsFor(
        oldQuestion: Question,
        newQuestion: Question,
        oldCandidate: Candidate,
        newCandidate: Candidate,
        stemExact: Boolean,
        duplicateStem: Boolean
    ): List<BankOverwriteDoubtReason> = buildList {
        // 宽松归一化只用于找候选。大小写、上下标与词间空格都可能改变题意。
        if (!stemExact || oldQuestion.question.trim() != newQuestion.question.trim()) {
            add(BankOverwriteDoubtReason.STEM_CHANGED)
        }
        if (oldQuestion.images.isNotEmpty() || newQuestion.images.isNotEmpty() ||
            oldCandidate.hasImage || newCandidate.hasImage
        ) {
            add(BankOverwriteDoubtReason.IMAGE_REVIEW)
        }
        if (!stemExact && oldCandidate.negationSignature != newCandidate.negationSignature) {
            add(BankOverwriteDoubtReason.NEGATION_CHANGED)
        }
        if (oldCandidate.structure != newCandidate.structure) add(BankOverwriteDoubtReason.OPTIONS_CHANGED)
        if (oldQuestion.wireType != newQuestion.wireType) add(BankOverwriteDoubtReason.TYPE_CHANGED)
        if (duplicateStem) add(BankOverwriteDoubtReason.DUPLICATE_STEM)
    }

    /**
     * 返回与 [newQuestions] 等长的匹配列表，元素为对应旧题下标及存疑原因（未匹配为 null）。
     * 每道旧题最多被匹配一次。
     */
    fun align(oldQuestions: List<Question>, newQuestions: List<Question>): List<BankOverwriteMatch?> {
        val result = arrayOfNulls<BankOverwriteMatch>(newQuestions.size)
        if (oldQuestions.isEmpty() || newQuestions.isEmpty()) return result.toList()

        val oldCandidates = oldQuestions.map(::Candidate)
        val newCandidates = newQuestions.map(::Candidate)
        val usedOld = BooleanArray(oldQuestions.size)

        val oldStemCounts = oldCandidates
            .filter { it.normalized.length >= MIN_EXACT_STEM_LENGTH }
            .groupingBy { it.normalized }
            .eachCount()
        val newStemCounts = newCandidates
            .filter { it.normalized.length >= MIN_EXACT_STEM_LENGTH }
            .groupingBy { it.normalized }
            .eachCount()
        val oldByStem = HashMap<String, MutableList<Int>>()
        oldQuestions.indices.forEach { index ->
            val stem = oldCandidates[index].normalized
            if (stem.length >= MIN_EXACT_STEM_LENGTH) {
                oldByStem.getOrPut(stem) { mutableListOf() }.add(index)
            }
        }

        // 第一轮：规范化题干精确匹配；同题干多道旧题时优先选题型、选项、答案都一致的那一道。
        newQuestions.forEachIndexed { newIndex, newQuestion ->
            val stem = newCandidates[newIndex].normalized
            if (stem.length < MIN_EXACT_STEM_LENGTH) return@forEachIndexed
            val candidates = oldByStem[stem]?.filter { !usedOld[it] } ?: return@forEachIndexed
            if (candidates.isEmpty()) return@forEachIndexed
            val newCandidate = newCandidates[newIndex]
            var chosen = candidates.first()
            var bestScore = -1
            for (oldIndex in candidates) {
                val score = (if (oldQuestions[oldIndex].type == newQuestion.type) 4 else 0) +
                    (if (oldCandidates[oldIndex].structure == newCandidate.structure) 2 else 0) +
                    (if (oldQuestions[oldIndex].answer == newQuestion.answer &&
                            oldQuestions[oldIndex].blankAnswers == newQuestion.blankAnswers
                        ) 1 else 0
                        )
                if (score > bestScore) {
                    bestScore = score
                    chosen = oldIndex
                }
            }
            usedOld[chosen] = true
            val duplicateStem = (oldStemCounts[stem] ?: 0) > 1 || (newStemCounts[stem] ?: 0) > 1
            result[newIndex] = BankOverwriteMatch(
                oldIndex = chosen,
                similarity = 1f,
                reasons = reasonsFor(
                    oldQuestions[chosen],
                    newQuestion,
                    oldCandidates[chosen],
                    newCandidate,
                    stemExact = true,
                    duplicateStem = duplicateStem
                )
            )
        }

        // 第二轮：同题型题干高相似度匹配，处理漏题/插题导致的题号错位与题干小幅改字。
        // 只检查共享二元组的候选。每道新题只保留最佳匹配，避免构造并排序所有配对。
        val postings = HashMap<String, MutableList<Int>>()
        oldCandidates.forEachIndexed { index, candidate ->
            if (!usedOld[index] && candidate.normalized.length >= MIN_FUZZY_STEM_LENGTH) {
                candidate.bigrams.forEach { gram ->
                    postings.getOrPut(gram) { mutableListOf() }.add(index)
                }
            }
        }
        val counts = IntArray(oldQuestions.size)
        val touched = IntArray(oldQuestions.size)
        newQuestions.forEachIndexed { newIndex, newQuestion ->
            if (result[newIndex] != null) return@forEachIndexed
            val candidate = newCandidates[newIndex]
            if (candidate.normalized.length < MIN_FUZZY_STEM_LENGTH) return@forEachIndexed
            var size = 0
            for (gram in candidate.bigrams) {
                for (index in postings[gram] ?: continue) {
                    if (usedOld[index] || oldQuestions[index].type != newQuestion.type) continue
                    if (counts[index]++ == 0) touched[size++] = index
                }
            }
            var best = -1
            var score = 0f
            for (i in 0 until size) {
                val index = touched[i]
                val old = oldCandidates[index]
                val dice = 2f * counts[index] / (candidate.bigrams.size + old.bigrams.size)
                counts[index] = 0
                if (dice < FUZZY_STEM_THRESHOLD || dice < score) continue
                if (candidate.normalized.length.toFloat() / old.normalized.length !in 0.45f..2.2f) continue
                if (dice > score || index < best) {
                    best = index
                    score = dice
                }
            }
            if (best >= 0) {
                usedOld[best] = true
                result[newIndex] = BankOverwriteMatch(
                    best, score, reasonsFor(
                        oldQuestions[best], newQuestion, oldCandidates[best], candidate,
                        stemExact = false, duplicateStem = (oldStemCounts[oldCandidates[best].normalized] ?: 0) > 1 ||
                            (newStemCounts[candidate.normalized] ?: 0) > 1
                    )
                )
            }
        }

        // 第三轮：同题号 + 相似度下限兜底，处理题干改动较多但题号未变的题。
        val oldNumberCounts = oldQuestions
            .map { it.number.trim() }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
        val newNumberCounts = newQuestions
            .map { it.number.trim() }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
        val oldByNumber = HashMap<String, Int>()
        oldQuestions.forEachIndexed { index, question ->
            val number = question.number.trim()
            if (number.isNotEmpty() && oldNumberCounts[number] == 1) oldByNumber[number] = index
        }
        newQuestions.forEachIndexed { newIndex, newQuestion ->
            if (result[newIndex] != null) return@forEachIndexed
            val number = newQuestion.number.trim()
            if (number.isEmpty() || newNumberCounts[number] != 1) return@forEachIndexed
            val oldIndex = oldByNumber[number] ?: return@forEachIndexed
            if (usedOld[oldIndex] || oldQuestions[oldIndex].type != newQuestion.type) return@forEachIndexed
            val newCandidate = newCandidates[newIndex]
            val oldCandidate = oldCandidates[oldIndex]
            val sameStem = newCandidate.normalized.isNotEmpty() && newCandidate.normalized == oldCandidate.normalized
            val bothImageOnly = newCandidate.normalized.isEmpty() && oldCandidate.normalized.isEmpty() &&
                newCandidate.hasImage && oldCandidate.hasImage
            val similarity = similarity(newCandidate, oldCandidate)
            if (sameStem || bothImageOnly || similarity >= NUMBER_FALLBACK_THRESHOLD) {
                usedOld[oldIndex] = true
                result[newIndex] = BankOverwriteMatch(
                    oldIndex = oldIndex,
                    similarity = if (sameStem) 1f else similarity,
                    reasons = reasonsFor(
                        oldQuestions[oldIndex],
                        newQuestion,
                        oldCandidate,
                        newCandidate,
                        stemExact = sameStem,
                        duplicateStem = !bothImageOnly && (
                            (oldStemCounts[oldCandidate.normalized] ?: 0) > 1 ||
                                (newStemCounts[newCandidate.normalized] ?: 0) > 1
                            )
                    )
                )
            }
        }

        return result.toList()
    }

    fun preview(oldQuestions: List<Question>, newQuestions: List<Question>): BankOverwritePreview {
        val matches = align(oldQuestions, newQuestions)
        val doubtfulItems = matches.mapIndexedNotNull { newIndex, match ->
            if (match == null || !match.doubtful) return@mapIndexedNotNull null
            BankOverwriteDoubtItem(
                oldIndex = match.oldIndex,
                newIndex = newIndex,
                oldQuestion = oldQuestions[match.oldIndex],
                newQuestion = newQuestions[newIndex],
                similarity = match.similarity,
                reasons = match.reasons
            )
        }
        val matchedCount = matches.count { it != null }
        val matchedOldCount = matches.mapNotNull { it?.oldIndex }.toSet().size
        val changedContentCount = matches.mapIndexedNotNull { newIndex, match ->
            if (match == null) return@mapIndexedNotNull null
            oldQuestions[match.oldIndex] to newQuestions[newIndex]
        }.count { (oldQuestion, newQuestion) ->
            oldQuestion.answer != newQuestion.answer ||
                oldQuestion.blankAnswers != newQuestion.blankAnswers ||
                oldQuestion.clozeItems.map { it.answer } != newQuestion.clozeItems.map { it.answer } ||
                oldQuestion.analysis != newQuestion.analysis
        }
        return BankOverwritePreview(
            confidentCount = matches.count { it != null && !it.doubtful },
            doubtfulItems = doubtfulItems,
            newOnlyCount = newQuestions.size - matchedCount,
            unmatchedOldCount = oldQuestions.size - matchedOldCount,
            changedContentCount = changedContentCount
        )
    }
}
