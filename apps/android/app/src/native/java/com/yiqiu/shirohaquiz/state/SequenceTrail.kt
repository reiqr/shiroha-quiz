package com.yiqiu.shirohaquiz.state

import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import org.json.JSONArray
import org.json.JSONObject

/** A local bookmark plus links to the sessions that contributed answers. No question copies. */
internal data class SequenceTrail(
    val records: List<String>,
    val cursor: String,
    val seed: Long,
    val shuffle: Boolean,
    val bankIds: List<String>,
    val draftKey: String = "",
    val draftSignature: String = "",
    val draft: List<String> = emptyList(),
    val elapsed: Long = 0
) {
    fun encode() = JSONObject().put("records", JSONArray(records)).put("cursor", cursor)
        .put("seed", seed).put("shuffle", shuffle).put("bankIds", JSONArray(bankIds)).put("draftKey", draftKey)
        .put("signature", draftSignature).put("draft", JSONArray(draft)).put("elapsed", elapsed)

    companion object {
        fun key(scope: String, types: Set<QuestionType>) =
            scope + "|" + types.map { it.name }.sorted().joinToString(",")

        fun decode(obj: JSONObject): SequenceTrail {
            fun strings(field: String) = obj.getJSONArray(field).let { a -> List(a.length()) { a.getString(it) } }
            return SequenceTrail(strings("records"), obj.getString("cursor"), obj.getLong("seed"),
                obj.getBoolean("shuffle"), strings("bankIds"), obj.optString("draftKey"), obj.optString("signature"),
                strings("draft"), obj.optLong("elapsed"))
        }
    }
}

// An explanation change is safe. A changed stem, option order or scoring key needs a new answer.
internal fun Question.sameAttemptAs(old: Question) =
    type == old.type && question == old.question && options == old.options && answer == old.answer &&
        blankAnswers == old.blankAnswers && clozeItems == old.clozeItems && images == old.images &&
        matchingGroupId == old.matchingGroupId && rubric == old.rubric
