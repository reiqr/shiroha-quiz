package com.yiqiu.shirohaquiz.sync.webdav

import com.yiqiu.shirohaquiz.importer.model.Option
import com.yiqiu.shirohaquiz.importer.model.Question
import com.yiqiu.shirohaquiz.importer.model.QuestionType
import com.yiqiu.shirohaquiz.state.QuizBank
import com.yiqiu.shirohaquiz.state.QuizRepository as quiz
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@OptIn(ExperimentalCoroutinesApi::class)
class WebDavBankSyncTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val token = WebDavCancellation()
    private val files = mutableMapOf<String, ByteArray>()
    private val requests = mutableListOf<Request>()
    private var ignoreHeader: String? = null
    private var beforePublish: (() -> Unit)? = null
    private var loseReply = false
    private var weak = false
    private val client = WebDavClient("https://dav.example.test/dav/", WebDavClient.BANK_SYNC_DIRECTORY,
        WebDavCredentials("demo", "secret"), httpClient = OkHttpClient.Builder()
            .addInterceptor { serve(it.request()) }.build(), xmlParserFactory = { org.kxml2.io.KXmlParser() })

    // An application interceptor consumes every request. No DNS, socket or real server is used.
    private fun serve(request: Request): Response {
        requests += request
        val path = request.url.encodedPath
        val name = path.substringAfterLast('/')
        if (request.method == "PUT" && name == "index.json") {
            beforePublish?.invoke()
            beforePublish = null
        }
        val old = files[name]
        val tag = old?.let { "\"${it.syncHash()}\"" }
        fun response(code: Int, bytes: ByteArray = byteArrayOf()) = Response.Builder()
            .protocol(Protocol.HTTP_1_1).request(request).message("test").code(code)
            .apply { if (tag != null) header("ETag", if (weak) "W/$tag" else tag) }
            .body(bytes.toResponseBody()).build()
        return when (request.method) {
            "PROPFIND" -> response(207, """<d:multistatus xmlns:d="DAV:"><d:response><d:href>$path</d:href>
                <d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop>
                <d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response></d:multistatus>""".toByteArray())
            "GET" -> if (old == null) response(404) else response(200, old)
            "PUT" -> {
                val match = request.header("If-Match")
                val create = request.header("If-None-Match") == "*"
                check(create != (match != null))
                if (create && old != null && ignoreHeader != "If-None-Match") return response(412)
                if (match != null && match != tag && ignoreHeader != "If-Match") return response(412)
                files[name] = Buffer().also { request.body!!.writeTo(it) }.readByteArray()
                if (name == "index.json" && loseReply) throw IOException("reply lost")
                response(if (old == null) 201 else 204)
            }
            "DELETE" -> { check(name.startsWith("probe-")); files.remove(name); response(204) }
            else -> error(request.method)
        }
    }

    private fun bank(id: String, name: String) = QuizBank(id, name, listOf(
        Question(id = "q1", number = "1", type = QuestionType.SINGLE, question = "$name 题目",
            options = listOf(Option("A", "甲"), Option("B", "乙")), answer = listOf("B"))
    ), groupName = "练习")

    @Before fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        quiz.init(context)
        quiz.banks.clear()
        quiz.banks.add(bank("a", "数学"))
        quiz.banks.add(bank("b", "英语"))
    }

    @After fun reset() {
        quiz.resetForTesting()
        Dispatchers.resetMain()
    }

    private fun plan() = WebDavBankSync(context, "account-1")
    private fun WebDavBankSync.math() = preview(client, token).single { it.localId == "a" }
    private suspend fun WebDavBankSync.confirm(row: SyncRow, action: SyncAction) =
        apply(client, token, mapOf(row.id to action)) {}.single()

    @Test fun selectedUploadReadbackHandlesLostResponseAndDoesNotExposeOtherBank() = runBlocking {
        val first = plan()
        val math = first.math()
        assertFalse(math.selected)
        assertNull(quiz.readBankSyncState())
        assertEquals(listOf("GET"), requests.map { it.method })
        loseReply = true
        assertTrue(first.confirm(math, SyncAction.UPLOAD).success)
        assertEquals(2, files.size)
        assertTrue(files.values.none { it.decodeToString().contains("英语") || it.decodeToString().contains("secret") })
        assertTrue(requests.filter { it.method != "PROPFIND" }.all {
            it.url.encodedPath.startsWith("/dav/ShirohaQuiz/Sync/v1/")
        })
        val same = plan().math()
        assertEquals(math.id, same.id)
        assertTrue(same.selected)
        assertEquals(SyncDirection.SAME, same.direction)
        assertFalse(WebDavBankSync(context, "other-account").math().linked)
        quiz.banks[0] = quiz.banks.first().copy(name = "数学新版")
        assertEquals(SyncDirection.UPLOAD, plan().math().direction)
        files.remove("index.json")
        val missing = plan()
        assertEquals(SyncDirection.MISSING, missing.math().direction)
        assertTrue(missing.unlink(math.id))
        assertFalse(plan().math().linked)
    }

    @Test fun ignoresNeitherConditionalHeaderAndRequiresStrongTags() = runBlocking {
        for (ignored in listOf("If-None-Match", "If-Match", null)) {
            ignoreHeader = ignored
            weak = ignored == null
            val sync = plan()
            val result = sync.confirm(sync.math(), SyncAction.UPLOAD)
            assertFalse(result.success)
            assertTrue(result.message, result.message.contains("条件写入"))
            assertTrue(files.isEmpty())
            assertNull(quiz.readBankSyncState())
        }
    }

    @Test fun concurrentUnrelatedCreationPreservesBothAndSameBankEditStops() = runBlocking {
        val initial = plan()
        val math = initial.math()
        val other = SyncEntry("b".repeat(32), "他库", "外部", 1, "c".repeat(64), 100)
        beforePublish = { files["index.json"] = SyncIndex().updatedBytes(other) }
        assertTrue(initial.confirm(math, SyncAction.UPLOAD).success)
        val both = SyncIndex.read(client, token)
        assertEquals(setOf(other.id, math.id), both.entries.keys)
        quiz.banks[0] = quiz.banks.first().copy(name = "本机修改")
        val sync = plan()
        val row = sync.math()
        val concurrent = both.entries.getValue(math.id).copy(name = "另一台设备", sha256 = "d".repeat(64))
        beforePublish = { files["index.json"] = both.updatedBytes(concurrent) }
        assertFalse(sync.confirm(row, SyncAction.UPLOAD).success)
        assertEquals(concurrent, SyncIndex.read(client, token).entries[math.id])
        assertEquals(SyncDirection.CONFLICT, plan().math().direction)
    }

    @Test fun corruptDownloadRejectedThenConflictCanKeepBothWithoutDuplicatingOnRetry() = runBlocking {
        val initial = plan()
        val math = initial.math()
        assertTrue(initial.confirm(math, SyncAction.UPLOAD).success)
        val index = SyncIndex.read(client, token)
        val remote = bank("unused", "云端数学")
        val bytes = quiz.encodeSyncBank(remote, math.id)
        val change = index.entries.getValue(math.id).copy(name = remote.name, sha256 = bytes.syncHash(), size = bytes.size)
        files["index.json"] = index.updatedBytes(change)
        files[change.fileName] = ByteArray(bytes.size)
        val previous = quiz.readBankSyncState()
        val download = plan()
        val row = download.math()
        assertEquals(SyncDirection.DOWNLOAD, row.direction)
        assertFalse(download.confirm(row, SyncAction.DOWNLOAD).success)
        assertEquals(previous, quiz.readBankSyncState())
        assertEquals("数学", quiz.banks.first().name)
        files[change.fileName] = bytes
        quiz.banks[0] = quiz.banks.first().copy(name = "本机数学")
        val conflict = plan()
        val clash = conflict.math()
        assertEquals(SyncDirection.CONFLICT, clash.direction)
        val kept = conflict.confirm(clash, SyncAction.KEEP_BOTH)
        assertTrue(kept.message, kept.success)
        assertEquals(3, quiz.banks.size)
        assertEquals("本机数学", quiz.banks.single { it.id == "a" }.name)
        val retry = plan().preview(client, token)
        assertEquals(SyncDirection.SAME, retry.single { it.id == math.id }.direction)
        assertFalse(retry.single { it.localId == "a" }.linked)
    }

    @Test fun stalePreviewAndUnsafeIdentifierDoNotPublish() = runBlocking {
        val sync = plan()
        val row = sync.math()
        quiz.banks[0] = quiz.banks.first().copy(name = "预览后编辑")
        assertFalse(sync.confirm(row, SyncAction.UPLOAD).success)
        assertTrue(files.isEmpty())
        files["index.json"] = SyncIndex().updatedBytes(SyncEntry("../other", "坏路径", "", 1, "0".repeat(64), 1))
        assertThrows(WebDavIntegrityException::class.java) { plan().preview(client, token) }
        assertTrue(requests.all { it.method == "GET" && it.url.encodedPath.endsWith("/index.json") })
        Unit
    }

    @Test fun interruptedFirstCommitReusesReservedIdAndRetryOnlyChecksUnfinishedRows() = runBlocking {
        val sync = plan()
        val rows = sync.preview(client, token)
        val math = rows.single { it.localId == "a" }
        val english = rows.single { it.localId == "b" }
        var results = emptyList<SyncResult>()
        try {
            sync.apply(client, token, rows.associate { it.id to SyncAction.UPLOAD }) {
                results = it
                if (it.size == 1) beforePublish = { token.cancel() }
            }
            fail("应报告已取消")
        } catch (_: java.util.concurrent.CancellationException) {
            assertEquals(listOf(true, false), results.map { it.success })
        }
        val retry = plan()
        val fresh = WebDavCancellation()
        val only = retry.preview(client, fresh, listOf(english)).single()
        assertEquals(english.id, only.id)
        assertEquals(SyncDirection.SAME, only.direction)
        val writes = requests.count { it.method == "PUT" }
        assertTrue(retry.apply(client, fresh, mapOf(only.id to SyncAction.ALIGN)) {}.single().success)
        assertEquals(writes, requests.count { it.method == "PUT" })
        assertEquals(setOf(math.id, english.id), plan().preview(client, fresh).filter { it.selected }.map { it.id }.toSet())
    }
}
