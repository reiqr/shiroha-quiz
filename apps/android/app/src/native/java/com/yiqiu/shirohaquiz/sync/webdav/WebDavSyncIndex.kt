package com.yiqiu.shirohaquiz.sync.webdav

import com.yiqiu.shirohaquiz.state.QuizRepository
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

internal class SyncDocument(val bytes: ByteArray, val tag: String?)

internal fun ByteArray.syncHash(): String =
    WebDavPaths.digestHex(MessageDigest.getInstance("SHA-256").digest(this))

internal data class SyncEntry(
    val id: String, val name: String, val groupName: String, val questionCount: Int,
    val sha256: String, val size: Int
) {
    val fileName get() = "bank-$id-$sha256.json"

    fun encode(): JSONObject = JSONObject().put("id", id).put("name", name).put("groupName", groupName)
        .put("questionCount", questionCount).put("sha256", sha256).put("size", size)

    fun checkBody(bytes: ByteArray) {
        if (bytes.size != size || bytes.syncHash() != sha256) {
            throw WebDavIntegrityException("题库大小或内容摘要与清单不符，已停止同步。")
        }
        try {
            val root = QuizRepository.strictBackupJson(bytes, WebDavClient.MAX_SYNC_BANK_BYTES.toInt()) as JSONObject
            val bank = root.getJSONObject("bank")
            require(root.get("schemaVersion") == 1 && bank.get("id") == id && bank.get("name") == name &&
                bank.get("groupName") == groupName && bank.getJSONArray("questions").length() == questionCount)
        } catch (_: Exception) {
            throw WebDavIntegrityException("题库标识、版本或题库信息与同步清单不符。")
        }
    }

    companion object {
        fun decode(obj: JSONObject): SyncEntry {
            val entry = SyncEntry(obj.get("id") as String, obj.get("name") as String,
                obj.get("groupName") as String, obj.get("questionCount") as Int,
                obj.get("sha256") as String, obj.get("size") as Int)
            require(obj.length() == 6 && entry.id.matches(Regex("[0-9a-f]{32}")) &&
                entry.sha256.matches(Regex("[0-9a-f]{64}")) && entry.name.isNotBlank() &&
                entry.questionCount > 0 && entry.size in 1..WebDavClient.MAX_SYNC_BANK_BYTES)
            return entry
        }
    }
}

internal class SyncIndex(
    val entries: Map<String, SyncEntry> = emptyMap(),
    private val revision: Long = 0,
    private val tag: String? = null
) {
    fun writeTag(): String? {
        if (revision > 0 && tag == null) throw WebDavException(WebDavClient.UNSAFE_SYNC)
        return tag
    }

    fun updatedBytes(next: SyncEntry): ByteArray {
        val rows = JSONArray()
        (entries + (next.id to next)).values.forEach { rows.put(it.encode()) }
        return JSONObject().put("schemaVersion", 1).put("revision", revision + 1)
            .put("banks", rows).toString().toByteArray()
    }

    companion object {
        fun read(client: WebDavClient, token: WebDavCancellation): SyncIndex {
            val document = client.readSync("index.json", token) ?: return SyncIndex()
            try {
                val root = QuizRepository.strictBackupJson(document.bytes, WebDavClient.MAX_METADATA_BYTES.toInt()) as JSONObject
                val revision = root.get("revision")
                require(root.length() == 3 && root.get("schemaVersion") == 1 && (revision is Int || revision is Long))
                val number = (revision as Number).toLong()
                require(number in 1 until 9_007_199_254_740_991L)
                val rows = root.getJSONArray("banks")
                val entries = linkedMapOf<String, SyncEntry>()
                for (i in 0 until rows.length()) {
                    val entry = SyncEntry.decode(rows.getJSONObject(i))
                    require(entries.put(entry.id, entry) == null)
                }
                return SyncIndex(entries, number, document.tag)
            } catch (_: Exception) {
                throw WebDavIntegrityException("同步清单版本不支持或内容无效，未覆盖云端文件。")
            }
        }
    }
}

internal fun WebDavClient.downloadSyncBank(entry: SyncEntry, token: WebDavCancellation): ByteArray {
    val bytes = readSync(entry.fileName, token)?.bytes ?: throw WebDavException("云端缺少题库版本文件，请重新检查。")
    entry.checkBody(bytes)
    return bytes
}

/** Re-read after every ambiguous PUT. Retry only when another device changed a different bank. */
internal fun WebDavClient.publishSyncBank(
    previous: SyncEntry?, next: SyncEntry, bytes: ByteArray, token: WebDavCancellation, checkLocal: () -> Unit
) {
    checkLocal()
    try {
        putSync(next.fileName, bytes, null, token)
    } catch (failure: WebDavException) {
        // A retry can find this exact immutable body after an interrupted upload.
        if (failure.httpCode != 412 && failure.httpCode != null) throw failure
    }
    downloadSyncBank(next, token)
    var current = SyncIndex.read(this, token)
    repeat(2) { attempt ->
        if (current.entries[next.id] == next) return
        if (current.entries[next.id] != previous) throw WebDavException(SYNC_CHANGED)
        val tag = current.writeTag()
        val update = current.updatedBytes(next)
        checkLocal()
        try {
            putSync("index.json", update, tag, token)
        } catch (failure: WebDavException) {
            val fresh = SyncIndex.read(this, token)
            if (fresh.entries[next.id] == next) return
            if (failure.httpCode != 412) throw failure
            if (attempt == 1 || fresh.entries[next.id] != previous) throw WebDavException(SYNC_CHANGED)
            current = fresh
            return@repeat
        }
        val committed = SyncIndex.read(this, token)
        if (committed.entries[next.id] != next) throw WebDavException(SYNC_CHANGED)
        committed.writeTag()
        return
    }
}

internal const val SYNC_CHANGED = "题库或关联在预览后发生变化，请重新检查再确认。"
