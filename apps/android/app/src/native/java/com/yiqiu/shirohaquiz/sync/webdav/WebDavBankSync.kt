package com.yiqiu.shirohaquiz.sync.webdav

import android.content.Context
import com.yiqiu.shirohaquiz.state.QuizBank
import com.yiqiu.shirohaquiz.state.QuizRepository
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal enum class SyncDirection { UPLOAD, DOWNLOAD, SAME, CONFLICT, MISSING, BLOCKED }
internal enum class SyncAction { UPLOAD, DOWNLOAD, KEEP_BOTH, ALIGN }
internal data class SyncRow(
    val id: String, val localId: String?, val name: String, val groupName: String,
    val localCount: Int?, val remoteCount: Int?, val remoteName: String?, val remoteGroupName: String?,
    val direction: SyncDirection, val selected: Boolean, val linked: Boolean, val detail: String
)
internal data class SyncResult(val id: String, val name: String, val success: Boolean, val message: String)

private data class Link(
    val localId: String, val localHash: String, val remoteHash: String, val selected: Boolean = true
)
private data class Comparison(val row: SyncRow, val hash: String?, val remote: SyncEntry?)

/** Local and remote serializers can differ. Compare each side with its own last confirmed hash. */
internal class WebDavBankSync(private val context: Context, private val owner: String) {
    private var original = QuizRepository.readBankSyncState()
    private var links = linkedMapOf<String, Link>()
    private var comparisons = emptyList<Comparison>()
    var lastSuccess = 0L
        private set

    init {
        original?.let { text ->
            try {
                val root = JSONObject(text)
                if (root.getString("owner") == owner) {
                    lastSuccess = root.getLong("time")
                    val rows = root.getJSONArray("links")
                    val assigned = mutableSetOf<String>()
                    for (i in 0 until rows.length()) {
                        val item = rows.getJSONObject(i)
                        val id = item.getString("id")
                        val link = Link(item.getString("localId"), item.getString("localHash"),
                            item.getString("remoteHash"), item.getBoolean("selected"))
                        require(id.matches(Regex("[a-f0-9]{32}")) && link.localId.isNotBlank() &&
                            assigned.add(link.localId) && links.put(id, link) == null)
                        require((link.localHash.isEmpty() && link.remoteHash.isEmpty()) ||
                            (WebDavPaths.isSha256(link.localHash) && WebDavPaths.isSha256(link.remoteHash)))
                    }
                }
            } catch (_: Exception) {
                throw WebDavException("本机同步关联损坏，无法安全判断更新方向。")
            }
        }
    }

    private fun state(current: Map<String, Link>, time: Long): String {
        val rows = JSONArray()
        current.forEach { (id, link) ->
            rows.put(JSONObject().put("id", id).put("localId", link.localId).put("localHash", link.localHash)
                .put("remoteHash", link.remoteHash).put("selected", link.selected))
        }
        return JSONObject().put("owner", owner).put("time", time).put("links", rows).toString()
    }

    private fun checkState() {
        if (QuizRepository.readBankSyncState() != original) throw WebDavException(SYNC_CHANGED)
    }

    private fun save(current: LinkedHashMap<String, Link>, time: Long = lastSuccess) {
        checkState()
        val text = state(current, time)
        if (!QuizRepository.saveBankSyncState(text)) throw WebDavException("未能保存本机同步关联，请重新检查。")
        original = text
        links = current
        lastSuccess = time
    }

    fun unlink(id: String): Boolean {
        if (id !in links) return false
        save(LinkedHashMap(links).also { it.remove(id) })
        return true
    }

    fun preview(client: WebDavClient, token: WebDavCancellation, retry: List<SyncRow>? = null): List<SyncRow> {
        val remote = SyncIndex.read(client, token).entries
        val byLocal = links.entries.associate { it.value.localId to it.key }
        val retryLocal = retry?.mapNotNullTo(hashSetOf()) { links[it.id]?.localId ?: it.localId }
        val retryRemote = retry?.mapTo(hashSetOf()) { it.id }
        val banks = QuizRepository.banks.toList().filter { retryLocal == null || it.id in retryLocal }.associateBy { bank ->
            byLocal[bank.id] ?: UUID.randomUUID().toString().replace("-", "")
        }
        comparisons = (banks.keys + remote.keys.filter { retryRemote == null || it in retryRemote }).map { id ->
            token.throwIfCancelled()
            val local = banks[id]
            val cloud = remote[id]
            val link = links[id]
            var hash: String? = null
            var detail = ""
            val direction = try {
                if (local != null) {
                    checkAvailable(local)
                    hash = encoded(local, id).syncHash()
                }
                when {
                    link == null -> if (local == null) SyncDirection.DOWNLOAD else SyncDirection.UPLOAD
                    local == null -> SyncDirection.MISSING.also { detail = "本机题库已移除，不会自动恢复。" }
                    cloud == null && link.remoteHash.isEmpty() -> SyncDirection.UPLOAD
                    cloud == null -> SyncDirection.MISSING.also { detail = "云端题库已移除，不会自动重建。" }
                    hash == cloud.sha256 -> SyncDirection.SAME
                    link.remoteHash == cloud.sha256 && hash == link.localHash -> SyncDirection.SAME
                    link.remoteHash == cloud.sha256 -> SyncDirection.UPLOAD
                    hash == link.localHash -> SyncDirection.DOWNLOAD
                    else -> SyncDirection.CONFLICT
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                detail = syncError(error)
                SyncDirection.BLOCKED
            }
            val row = SyncRow(id, local?.id, local?.name ?: cloud!!.name, local?.groupName ?: cloud!!.groupName,
                local?.questions?.size, cloud?.questionCount, cloud?.name, cloud?.groupName, direction,
                (retry != null || link?.selected == true) && direction !in setOf(SyncDirection.MISSING, SyncDirection.BLOCKED),
                link != null, detail)
            Comparison(row, hash, cloud)
        }
        checkState()
        return comparisons.map { it.row }
    }

    private fun encoded(bank: QuizBank, id: String): ByteArray {
        if (bank.questions.isEmpty()) throw WebDavException("空题库不能参与同步。")
        val body = QuizRepository.encodeSyncBank(bank, id)
        if (body.size > WebDavClient.MAX_SYNC_BANK_BYTES) throw WebDavException("含图题库超过同步上限 24 MiB。")
        return body
    }

    private fun checkAvailable(bank: QuizBank) {
        if (QuizRepository.syncBankBusy(bank.id)) throw WebDavException("题库正在练习或考试，请退出后再同步。")
    }

    private fun localFor(item: Comparison): QuizBank? {
        checkState()
        val id = item.row.localId ?: return null
        val local = QuizRepository.banks.firstOrNull { it.id == id } ?: throw WebDavException(SYNC_CHANGED)
        checkAvailable(local)
        return local
    }

    suspend fun apply(
        client: WebDavClient, token: WebDavCancellation, actions: Map<String, SyncAction>,
        progress: (List<SyncResult>) -> Unit
    ): List<SyncResult> {
        val chosen = comparisons.filter { it.row.id in actions }
        if (chosen.isEmpty() || chosen.size != actions.size) throw WebDavException("请重新选择要同步的题库。")
        token.throwIfCancelled()
        checkState()
        val scope = LinkedHashMap(links)
        comparisons.forEach { (row) ->
            if (row.direction !in setOf(SyncDirection.MISSING, SyncDirection.BLOCKED)) {
                links[row.id]?.let { scope[row.id] = it.copy(selected = row.id in actions) }
            }
        }
        if (scope != links) save(scope)
        val verified by lazy {
            try {
                client.verifySyncWrites(token)
                null
            } catch (failure: WebDavException) {
                failure
            }
        }
        val results = mutableListOf<SyncResult>()
        for (item in chosen) {
            val row = item.row
            val action = actions.getValue(row.id)
            try {
                token.throwIfCancelled()
                val local = localFor(item)
                val bytes = local?.let { encoded(it, row.id) }
                if (bytes?.syncHash() != item.hash) throw WebDavException(SYNC_CHANGED)
                val index = SyncIndex.read(client, token)
                if (index.entries[row.id] != item.remote) throw WebDavException(SYNC_CHANGED)
                val message = when (action) {
                    SyncAction.UPLOAD -> {
                        require(row.direction == SyncDirection.UPLOAD || row.direction == SyncDirection.CONFLICT)
                        requireNotNull(local)
                        index.writeTag()
                        verified?.let { throw it }
                        val next = SyncEntry(row.id, local.name, local.groupName, local.questions.size,
                            requireNotNull(item.hash), requireNotNull(bytes).size)
                        // Reserve only the ID before first publication. No baseline advances until read-back.
                        if (row.id !in links) save(LinkedHashMap(links).apply { put(row.id, Link(local.id, "", "")) })
                        client.publishSyncBank(item.remote, next, bytes, token) {
                            if (localFor(item) != local) throw WebDavException(SYNC_CHANGED)
                        }
                        save(LinkedHashMap(links).apply { put(row.id, Link(local.id, next.sha256, next.sha256)) },
                            System.currentTimeMillis())
                        "已上传并校验。"
                    }
                    SyncAction.DOWNLOAD, SyncAction.KEEP_BOTH -> {
                        require(row.direction == SyncDirection.DOWNLOAD || row.direction == SyncDirection.CONFLICT)
                        val entry = requireNotNull(item.remote)
                        val body = client.downloadSyncBank(entry, token)
                        if (localFor(item) != local || SyncIndex.read(client, token).entries[row.id] != entry) {
                            throw WebDavException(SYNC_CHANGED)
                        }
                        token.throwIfCancelled()
                        val time = System.currentTimeMillis()
                        val updated = LinkedHashMap(links)
                        val keep = action == SyncAction.KEEP_BOTH
                        var committed: String? = null
                        QuizRepository.applySyncBank(context, body, row.id, if (keep) null else local) { actual ->
                            checkState()
                            token.throwIfCancelled()
                            updated[row.id] = Link(actual.id, encoded(actual, row.id).syncHash(), entry.sha256)
                            state(updated, time).also { committed = it }
                        }
                        original = checkNotNull(committed)
                        links = updated
                        lastSuccess = time
                        if (keep && local != null) "已保留原库，云端版本已另存并关联。" else "已下载并关联。"
                    }
                    SyncAction.ALIGN -> {
                        require(row.direction == SyncDirection.SAME)
                        val link = Link(requireNotNull(local).id, requireNotNull(item.hash), requireNotNull(item.remote).sha256)
                        if (localFor(item) != local) throw WebDavException(SYNC_CHANGED)
                        if (links[row.id] != link) save(LinkedHashMap(links).apply { put(row.id, link) },
                            System.currentTimeMillis())
                        "两端一致，无需传输。"
                    }
                }
                results += SyncResult(row.id, row.name, true, message)
            } catch (cancelled: CancellationException) {
                chosen.drop(results.size).forEach { pending ->
                    results += SyncResult(pending.row.id, pending.row.name, false, "已取消，请重新检查确认。")
                }
                progress(results.toList())
                throw cancelled
            } catch (error: Exception) {
                results += SyncResult(row.id, row.name, false, syncError(error))
            }
            progress(results.toList())
        }
        return results
    }

    private fun syncError(error: Exception): String = when (error) {
        is WebDavException -> error.message
        is IllegalArgumentException, is IllegalStateException ->
            error.message?.takeIf { it.any { char -> char in '一'..'龥' } && it.length < 160 }
        else -> null
    } ?: "题库同步失败，请检查题库格式和本机空间。"
}
