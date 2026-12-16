package com.yiqiu.shirohaquiz.state

import org.json.JSONArray
import org.json.JSONObject

/** Stored with the source bank. Question snapshots in history never contain personal notes. */
data class StudyNote(
    val text: String = "",
    val reasons: Set<String> = emptySet(),
    val excerpts: List<String> = emptyList()
) {
    val empty get() = text.isBlank() && reasons.isEmpty() && excerpts.isEmpty()

    internal fun json() = JSONObject()
        .put("text", text)
        .put("reasons", JSONArray(reasons.toList()))
        .put("excerpts", JSONArray(excerpts))

    internal companion object {
        fun readAll(bank: JSONObject): Map<String, StudyNote> {
            if (!bank.has("studyNotes")) return emptyMap()
            val notes = bank.getJSONObject("studyNotes")
            fun strings(array: JSONArray) = List(array.length()) { array.getString(it) }
            return buildMap {
                for (id in notes.keys()) {
                    val obj = notes.getJSONObject(id)
                    val note = StudyNote(obj.getString("text"), strings(obj.getJSONArray("reasons")).toSet(),
                        strings(obj.getJSONArray("excerpts")))
                    if (!note.empty) put(id, note)
                }
            }
        }
    }
}
