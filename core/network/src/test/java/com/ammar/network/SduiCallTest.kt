package com.ammar.network

import com.ammar.cinestream.core.network.BuildConfig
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
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File
import java.io.IOException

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

    @Test
    fun `the version header is the catalog's Blueprint version`() {
        server.enqueue(MockResponse())
        val client = OkHttpClient().withSchemaHeaders(true, BuildConfig.BLUEPRINT_VERSION)
        client.newCall(Request.Builder().url(server.url("/api/home")).build()).execute().close()
        val catalog = File("../../gradle/libs.versions.toml").readText()
        val version = Regex("(?m)^blueprint = \"([^\"]+)\"").find(catalog)!!.groupValues[1]

        assertEquals(version, server.takeRequest().getHeader("X-Blueprint-Version"))
    }

    @Test
    fun `with the flag off the client is left as it is`() {
        val client = OkHttpClient()

        assertSame(client, client.withSchemaHeaders(false, "9.9.9"))
    }

    @Test
    fun `an api_call carries the headers of a client that has them`() {
        server.enqueue(MockResponse())
        val client = OkHttpClient().withSchemaHeaders(true, "9.9.9")

        runBlocking { calls(client).call("POST", "api/favorite", null) }

        assertEquals("2", server.takeRequest().getHeader("X-SDUI-Schema"))
    }

    @Test
    fun `a relative api path is called with its query`() {
        server.enqueue(MockResponse())

        runBlocking { calls().call("GET", "api/movies?page=2", null) }

        assertEquals("/api/movies?page=2", server.takeRequest().path)
    }

    @Test
    fun `endpoints that leave the api paths or the backend are refused`() {
        val refused = listOf(
            "https://example.test/api/favorite",
            "//example.test/api/favorite",
            "ftp://example.test/api/favorite",
            "api/../admin",
            "api/%2e%2e/admin",
            "api/a%2Fb",
            "api\\..\\admin",
            "apix/favorite",
            "api",
            "",
            "api/auth/session",
            "api//auth/session",
            "API/AUTH/session",
        )

        for (endpoint in refused) {
            assertThrows(endpoint, AppError.InvalidRequest::class.java) {
                runBlocking { calls().call("POST", endpoint, null) }
            }
        }
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `only the five methods are sent`() {
        for (method in listOf("HEAD", "OPTIONS", "TRACE", "CONNECT", "FETCH", "")) {
            assertThrows(method, AppError.InvalidRequest::class.java) {
                runBlocking { calls().call(method, "api/favorite", null) }
            }
        }
        assertEquals(0, server.requestCount)

        for (method in listOf("GET", "POST", "PUT", "PATCH", "DELETE")) {
            server.enqueue(MockResponse())
            runBlocking { calls().call(method, "api/favorite", null) }
            assertEquals(method, server.takeRequest().method)
        }
    }

    @Test
    fun `a GET sends no body, even when the action has one`() {
        server.enqueue(MockResponse())

        runBlocking { calls().call("GET", "api/favorite", JsonObject(mapOf("a" to JsonPrimitive(1)))) }

        val sent = server.takeRequest()
        assertEquals(0L, sent.bodySize)
        assertNull(sent.getHeader("Content-Type"))
    }

    @Test
    fun `a redirect is an answer, not followed`() {
        server.enqueue(MockResponse().setResponseCode(307).addHeader("Location", "/api/elsewhere"))

        val answer = runBlocking { calls().call("POST", "api/favorite", null) }

        assertEquals(307, answer.status)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `no answer is thrown`() {
        val calls = calls()
        server.shutdown()

        assertThrows(IOException::class.java) { runBlocking { calls.call("POST", "api/favorite", null) } }
    }
}
