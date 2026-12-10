package com.ammar.network

import com.ammar.network.error.AppError
import com.ammar.network.error.httpError
import com.ammar.network.source.ActionDataSourceImpl
import com.ammar.network.source.withSchemaHeaders
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class SduiCallTest {

    private val server = MockWebServer()

    @After
    fun tearDown() = server.shutdown()

    private fun calls(client: OkHttpClient = OkHttpClient()) = ActionDataSourceImpl(client, server.url("/"))

    @Test
    fun `any status is an answer, with its headers and body`() {
        server.enqueue(MockResponse().setResponseCode(401).addHeader("X-Session-Invalid", "true")
            .setBody("""{"error":{"code":"SESSION_EXPIRED"}}"""))
        val body = JsonObject(mapOf("favorite" to JsonPrimitive(true)))

        val answer = runBlocking { calls().call("POST", "api/favorite", body) }

        assertEquals(401, answer.status)
        val error = httpError(answer.status, answer.headers, answer.body)
        assertEquals("SESSION_EXPIRED", error.serverCode)
        val sent = server.takeRequest()
        assertEquals("/api/favorite", sent.path)
        assertEquals("""{"favorite":true}""", sent.body.readUtf8())
    }

    @Test
    fun `only the backend's own api paths are called`() {
        for (endpoint in listOf("favorite", "api/auth/session", "https://example.test/api/favorite")) {
            assertThrows(AppError.InvalidRequest::class.java) {
                runBlocking { calls().call("POST", endpoint, null) }
            }
        }
        assertEquals(0, server.requestCount)
    }

    private fun headersSent(enabled: Boolean) = OkHttpClient().withSchemaHeaders(enabled, "9.9.9").let { client ->
        server.enqueue(MockResponse())
        client.newCall(Request.Builder().url(server.url("/api/home")).build()).execute().close()
        server.takeRequest()
    }

    @Test
    fun `the schema headers are sent only when the flag is on`() {
        val on = headersSent(true)
        assertEquals("2", on.getHeader("X-SDUI-Schema"))
        assertEquals("9.9.9", on.getHeader("X-Blueprint-Version"))

        val off = headersSent(false)
        assertNull(off.getHeader("X-SDUI-Schema"))
        assertNull(off.getHeader("X-Blueprint-Version"))
    }
}
