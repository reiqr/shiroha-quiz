package com.yiqiu.shirohaquiz.ai

import kotlinx.coroutines.launch
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import okio.buffer
import okio.source
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ShirohaAiClientLocalTest {
    @Test fun bankAnalysisUsesStableIdsAndRejectsDuplicateOrUnknownItems() {
        val expected = setOf("q1", "q2", "q3")
        val ordered = ShirohaAiClient.parseAnalysisSuggestions(
            """{"items":[{"questionId":"q2","analysis":"second"},{"questionId":"q1","analysis":"first"}]}""",
            expected
        ).associate { it.questionId to it.analysis }
        assertEquals(mapOf("q1" to "first", "q2" to "second"), ordered)
        for (id in listOf("q1", "outside", "")) {
            val response = """{"items":[{"questionId":"q1","analysis":"first"},{"questionId":"$id","analysis":"invalid"}]}"""
            assertThrows(IllegalStateException::class.java) {
                ShirohaAiClient.parseAnalysisSuggestions(response, expected)
            }
        }
    }

    @Test fun realChatCompletionWithoutKeyUsesLocalEndpoint() {
        localRequest { url -> ShirohaAiClient.testConnection(url, "", "fake-local") }
    }

    @Test fun modelListParsingSupportsOpenAiAndOllamaShapes() {
        assertEquals(
            listOf("deepseek-chat", "qwen3:8b"),
            ShirohaAiClient.parseModelIds("""{"object":"list","data":[{"id":"qwen3:8b"},{"id":"deepseek-chat"},{"id":"qwen3:8b"}]}""")
        )
        assertEquals(listOf("llama3:8b"), ShirohaAiClient.parseModelIds("""{"models":[{"name":"llama3:8b"}]}"""))
        assertEquals(listOf("a", "b"), ShirohaAiClient.parseModelIds("""["b",{"model":"a"},"b"]"""))
        assertEquals(emptyList<String>(), ShirohaAiClient.parseModelIds("{}"))
    }

    @Test fun cancelledProviderCannotPublishModels() = kotlinx.coroutines.runBlocking {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            server.soTimeout = 5000
            var visible = listOf<String>()
            val old = launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                visible = ShirohaAiClient.fetchModels("http://127.0.0.1:" + server.localPort, "", 15)
            }
            server.accept().use { socket ->
                socket.soTimeout = 5000
                val input = socket.getInputStream().bufferedReader()
                while (!input.readLine().isNullOrEmpty()) { /* read headers */ }
                old.cancel()
                visible = listOf("new")
                old.join()
                assertEquals(-1, input.read())
                assertEquals(listOf("new"), visible)
            }
        }
    }

    @Test fun realModelListRequestUsesGetAndBearerKey() {
        val executor = Executors.newSingleThreadExecutor()
        try {
            ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
                server.soTimeout = 5000
                val received = executor.submit<List<String>> {
                    server.accept().use { socket ->
                        socket.soTimeout = 5000
                        val reader = socket.getInputStream().source().buffer()
                        val headers = mutableListOf<String>()
                        while (true) {
                            val line = reader.readUtf8LineStrict()
                            if (line.isEmpty()) break
                            headers += line
                        }
                        val response = """{"object":"list","data":[{"id":"qwen3:8b"},{"id":"deepseek-chat"}]}""".toByteArray()
                        socket.getOutputStream().apply {
                            write("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${response.size}\r\nConnection: close\r\n\r\n".toByteArray())
                            write(response)
                            flush()
                        }
                        headers
                    }
                }
                val models = ShirohaAiClient.listModels("http://127.0.0.1:${server.localPort}", "test-key", 15,
                    headers = mapOf("X-Api-Key" to "{{api_key}}", "x-opencode-session" to "{{session_id}}"))
                assertEquals(listOf("deepseek-chat", "qwen3:8b"), models)
                val headers = received.get(5, TimeUnit.SECONDS)
                assertEquals("GET /v1/models HTTP/1.1", headers.first())
                assertTrue(headers.any { it.equals("X-Api-Key: test-key", ignoreCase = true) })
                assertTrue(headers.any { it.startsWith("x-opencode-session: ", true) && !it.contains("{{") })
                assertTrue(headers.any { it.equals("Authorization: Bearer test-key", ignoreCase = true) })
            }
        } finally { executor.shutdownNow() }
    }

    @Test fun conceptRequestKeepsAnswerPrivateUntilSubmission() {
        val question = com.yiqiu.shirohaquiz.importer.model.Question(
            type = com.yiqiu.shirohaquiz.importer.model.QuestionType.SINGLE,
            question = "材料", answer = listOf("B"), analysis = "标准解析")
        for (submitted in listOf(false, true)) {
            val body = localRequest { url ->
                ShirohaAiClient.askConcept(url, "", "fake-local", 15, question, submitted, "", "说明",
                    "通俗", "用实例解释")
            }
            val messages = body.getJSONArray("messages")
            val system = messages.getJSONObject(0).getString("content")
            val payload = JSONObject(messages.getJSONObject(1).getString("content"))
            assertTrue(system.contains("生活中的例子"))
            assertEquals(!submitted, system.contains("不透露答案"))
            assertEquals("用实例解释", payload.getString("表达偏好"))
            assertEquals(submitted, payload.has("答案"))
            assertEquals(submitted, payload.has("解析"))
        }
    }

    private fun localRequest(call: (String) -> String): JSONObject {
        val executor = Executors.newSingleThreadExecutor()
        try {
            ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
                server.soTimeout = 5000
                val received = executor.submit<Pair<List<String>, String>> {
                    server.accept().use { socket ->
                        socket.soTimeout = 5000
                        val reader = socket.getInputStream().source().buffer()
                        val headers = mutableListOf<String>()
                        while (true) {
                            val line = reader.readUtf8LineStrict()
                            if (line.isEmpty()) break
                            headers += line
                        }
                        val length = headers.first { it.startsWith("Content-Length:", true) }.substringAfter(':').trim().toInt()
                        val body = reader.readUtf8(length.toLong())
                        val response = """{"choices":[{"message":{"content":"connected"}}]}""".toByteArray()
                        socket.getOutputStream().apply {
                            write("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${response.size}\r\nConnection: close\r\n\r\n".toByteArray())
                            write(response)
                            flush()
                        }
                        headers to body
                    }
                }
                val result = call("http://127.0.0.1:${server.localPort}")
                assertTrue(result.contains("connected"))
                val (headers, body) = received.get(5, TimeUnit.SECONDS)
                assertEquals("POST /v1/chat/completions HTTP/1.1", headers.first())
                assertFalse(headers.any { it.startsWith("Authorization:", true) })
                assertEquals("fake-local", JSONObject(body).getString("model"))
                return JSONObject(body)
            }
        } finally { executor.shutdownNow() }
    }
}
