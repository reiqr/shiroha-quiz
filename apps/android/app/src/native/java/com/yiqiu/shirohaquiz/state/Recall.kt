package com.yiqiu.shirohaquiz.state

import org.json.JSONArray
import org.json.JSONObject
import com.yiqiu.shirohaquiz.importer.model.Question
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToLong

// FSRS-6, standard weights, 90% retention, no fuzz. Keep in sync with Web.
// https://github.com/open-spaced-repetition/awesome-fsrs/wiki/The-Algorithm
private const val DAY = 86_400_000L
internal data class MemoryCard(val stability: Double, val difficulty: Double, val last: Long, val due: Long)

internal fun scheduleRecall(card: MemoryCard?, rating: Int, now: Long): MemoryCard {
    require(rating in 1..4)
    fun initial(g: Int) = 6.4133 + 1 - exp(0.8334 * (g - 1))
    val stability: Double
    val difficulty: Double
    if (card == null) {
        stability = doubleArrayOf(0.212, 1.2931, 2.3065, 8.2956)[rating - 1]
        difficulty = initial(rating)
    } else {
        val s = card.stability
        val d = card.difficulty
        val days = (now - card.last).coerceAtLeast(0) / DAY
        difficulty = 0.001 * initial(4) + 0.999 * (d - 3.0194 * (rating - 3) * (10 - d) / 9)
        if (days == 0L) {
            val factor = exp(0.5425 * (rating - 3 + 0.0912)) * s.pow(-0.0658)
            stability = s * if (rating >= 3) maxOf(1.0, factor) else factor
        } else {
            val recall = (1 + (0.9.pow(-1 / 0.1542) - 1) * days / s).pow(-0.1542)
            stability = if (rating == 1) {
                minOf(s / exp(0.5425 * 0.0912),
                    1.4835 * d.pow(-0.0614) * ((s + 1).pow(0.2629) - 1) * exp((1 - recall) * 1.6483))
            } else {
                val adjustment = when (rating) { 2 -> 0.6014; 4 -> 1.8729; else -> 1.0 }
                s * (1 + exp(1.8722) * (11 - d) * s.pow(-0.1666) * (exp((1 - recall) * 0.796) - 1) * adjustment)
            }
        }
    }
    val interval = if (rating == 1) 600_000L else stability.roundToLong().coerceIn(1, 36500) * DAY
    return MemoryCard(stability.coerceAtLeast(0.001), difficulty.coerceIn(1.0, 10.0), now, now + interval)
}

data class RecallMask(val signature: String, val ranges: List<IntRange>)

data class RecallEntry(
    val reviews: List<Pair<Long, Int>> = emptyList(),
    val masks: Map<String, RecallMask> = emptyMap(),
    val paused: Boolean = false
) {
    // Replaying the small rating log also gives exact undo and portable backups.
    internal val card: MemoryCard? by lazy {
        reviews.fold(null as MemoryCard?) { previous, (time, rating) -> scheduleRecall(previous, rating, time) }
    }
    internal fun encode() = JSONObject().apply {
        if (paused) put("paused", true)
        if (reviews.isNotEmpty()) put("reviews", JSONArray().also { log ->
            reviews.forEach { (time, rating) -> log.put(JSONArray().put(time).put(rating)) }
        })
        masks.forEach { (field, mask) ->
            put(field, JSONObject().put("signature", mask.signature).put("ranges", JSONArray().also { list ->
                mask.ranges.forEach { list.put(JSONArray().put(it.first).put(it.last + 1)) }
            }))
        }
    }
}

internal fun maskSignature(text: String) = "${text.length}:${text.hashCode()}"

internal fun QuizBank.withRecallQuestions(updated: List<Question>): QuizBank {
    if (recall.isEmpty()) return copy(questions = updated)
    val originals = questions.associateBy { it.id }
    val keep = updated.filter { q ->
        val old = originals[q.id]
        old != null && q.sameAttemptAs(old)
    }.mapTo(mutableSetOf()) { it.id }
    return copy(questions = updated, recall = recall.filterKeys { it in keep })
}

internal fun recallJson(entries: Map<String, RecallEntry>) = JSONObject().apply {
    entries.forEach { (id, entry) -> put(id, entry.encode()) }
}

internal fun recallStorage(banks: List<QuizBank>): String? {
    val data = JSONObject()
    banks.forEach { if (it.recall.isNotEmpty()) data.put(it.id, recallJson(it.recall)) }
    return data.takeIf { it.length() > 0 }?.toString()
}

internal fun readRecall(data: JSONObject?): Map<String, RecallEntry> {
    if (data == null) return emptyMap()
    return data.keys().asSequence().associateWith { id ->
        val raw = data.getJSONObject(id)
        val log = if (raw.has("reviews")) raw.getJSONArray("reviews") else JSONArray()
        val reviews = List(log.length()) { i ->
            val point = log.getJSONArray(i)
            val time = point.getLong(0)
            val rating = point.getInt(1)
            require(point.length() == 2 && time in 1..253402300799999L && rating in 1..4 &&
                point.get(0) is Number && point.get(1) is Number &&
                time.toDouble() == point.getDouble(0) && rating.toDouble() == point.getDouble(1)) { "记忆复习记录格式无效" }
            time to rating
        }
        val masks = listOf("answer", "analysis").filter(raw::has).associateWith { field ->
            val mask = raw.getJSONObject(field)
            val ranges = mask.getJSONArray("ranges")
            var last = 0
            RecallMask(mask.getString("signature"), List(ranges.length()) { i ->
                val pair = ranges.getJSONArray(i)
                val start = pair.getInt(0)
                val end = pair.getInt(1)
                require(pair.length() == 2 && start >= last && end > start &&
                    pair.get(0) is Number && pair.get(1) is Number &&
                    start.toDouble() == pair.getDouble(0) && end.toDouble() == pair.getDouble(1)) { "背题遮罩范围无效" }
                last = end
                start until end
            })
        }
        require(!raw.has("paused") || raw.opt("paused") is Boolean) { "记忆复习状态无效" }
        RecallEntry(reviews, masks, raw.optBoolean("paused") && reviews.isNotEmpty())
    }
}
