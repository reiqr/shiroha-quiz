package com.yiqiu.shirohaquiz.ai

import org.junit.Assert.*
import org.junit.Test

class AiHeadersTest {
    @Test fun defaultsAndAdjacentVariables() {
        assertTrue(AiHeaders.validate(emptyList()).isEmpty())
        val url = AiEndpointPolicy.endpoint("https://example.org/v1")
        val request = AiHeaders.applyTo(AiEndpointPolicy.request(url, "fake"),
            mapOf("X-Example" to "{{session_id}}{{api_key}}/{{app_version}}"), "fake", "id").build()
        assertEquals("idfake/" + com.yiqiu.shirohaquiz.BuildConfig.VERSION_NAME, request.header("X-Example"))
    }

    @Test fun expandsPerConversation() {
        val url = AiEndpointPolicy.endpoint("https://example.org/v1")
        fun request(id: String) = AiHeaders.applyTo(AiEndpointPolicy.request(url, "fake"), mapOf(
            "User-Agent" to "ShirohaQuiz/{{app_version}}",
            "x-opencode-session" to "{{session_id}}", "X-Api-Key" to "{{api_key}}"
        ), "fake", id).build()
        val id = AiHeaders.session()
        assertEquals(id, request(id).header("x-opencode-session"))
        assertEquals(id, request(id).header("x-opencode-session"))
        assertNotEquals(id, request(AiHeaders.session()).header("x-opencode-session"))
        assertEquals("fake", request(id).header("X-Api-Key"))
        assertEquals("Bearer fake", request(id).header("Authorization"))
        assertTrue(request(id).header("User-Agent")!!.equals("ShirohaQuiz/${com.yiqiu.shirohaquiz.BuildConfig.VERSION_NAME}"))
    }

    @Test fun goCompatiblePathsAreBuiltWithoutSendingCredentials() {
        val base = "https://opencode.ai/inference/go/v1"
        assertEquals("$base/chat/completions", AiEndpointPolicy.endpoint(base).toString())
        assertEquals("$base/models", AiEndpointPolicy.modelsEndpoint(base).toString())
    }

    @Test fun rejectsUnsafeFields() {
        for (name in listOf("Host", "aUThorization", "Proxy-Authorization", "Content-Length", "x\n", "TE")) {
            assertThrows(IllegalArgumentException::class.java) { AiHeaders.validate(listOf(name to "value")) }
        }
        for (value in listOf("bad\r\nX: a", "{{other}}", "")) {
            assertThrows(IllegalArgumentException::class.java) { AiHeaders.validate(listOf("X" to value)) }
        }
        assertThrows(IllegalArgumentException::class.java) { AiHeaders.validate(listOf("X" to "a","x" to "b")) }
    }
}
