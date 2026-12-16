package com.yiqiu.shirohaquiz.state

internal class QuestionTime(private val now: () -> Long = { android.os.SystemClock.elapsedRealtime() }) {
    private val totals = mutableMapOf<String, Long>()
    private var active: String? = null
    private var started = 0L

    fun focus(key: String?) {
        val time = now()
        active?.let { totals[it] = (totals[it] ?: 0L) + (time - started) }
        active = key
        started = time
    }

    fun read(key: String): Long? {
        val elapsed = if (active == key) now() - started else 0L
        return ((totals[key] ?: 0L) + elapsed).takeIf { it > 0 }
    }

    fun restore(key: String, millis: Long) {
        if (millis > 0) totals[key] = millis
    }

    fun reset() {
        active = null
        totals.clear()
    }
}
