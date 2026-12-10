package com.ammar.sdui

import com.ammar.network.source.SduiCallDataSource
import com.ammar.network.source.ServerAnswer
import com.ammar.sdui.data.repository.SduiApiExecutorImpl
import com.ammar.sdui.domain.model.ApiAction
import com.ammar.sdui.domain.model.SduiButton
import com.ammar.sdui.domain.model.SduiColumn
import com.ammar.sdui.domain.model.SduiIconButton
import com.ammar.sdui.domain.model.SduiText
import com.ammar.sdui.presentation.registry.CineStreamRegistry
import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.actions.ApiCallAction
import io.github.ammaralghifary.blueprint.model.NavigateAction
import io.github.ammaralghifary.blueprint.model.SduiAction
import io.github.ammaralghifary.blueprint.model.UnknownAction
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Decoding of v1 shapes that share a name with a stock one, and of `api_call`. */
class SchemaFoundationDecodeTest {

    private val blueprint = Blueprint(CineStreamRegistry)

    private fun body(json: String) = blueprint.decodeScreen("""{"screen_id":"x","body":$json}""").body

    private fun apiCall(method: String, endpoint: String): SduiAction? {
        val button = body(
            """{"type":"button","text":"x",
                "action":{"type":"api_call","method":"$method","endpoint":"$endpoint"}}"""
        )
        return (button as SduiButton).action
    }

    @Test
    fun `v1 nodes still decode to CineStream's types with their v1 fields`() {
        val column = body(
            """{"type":"column","children":[
              {"type":"text","text_content":"title"},
              {"type":"button","text":"Go","style":"secondary",
               "action":{"type":"navigation_action","destination":"d"}},
              {"type":"icon_button","icon_name":"favorite",
               "action":{"type":"api_action","endpoint":"api/favorite","method":"POST"}}]}"""
        ) as SduiColumn

        assertNull(column.arrangement)
        assertEquals(false, column.scrollable)
        val (text, button, icon) = column.children
        assertEquals("title", (text as SduiText).v1Text)
        assertEquals("secondary", (button as SduiButton).style)
        assertNull(button.variant)
        assertTrue(button.action is NavigateAction)
        assertEquals("favorite", (icon as SduiIconButton).v1Icon)
        assertNull(icon.icon)
        assertTrue(icon.action is ApiAction)
    }

    @Test
    fun `a relative api_call decodes`() {
        assertEquals("api/favorite", (apiCall("POST", "api/favorite") as ApiCallAction).endpoint)
    }

    @Test
    fun `an api_call to anything but a plain relative path is not decoded`() {
        val refused = listOf(
            "https://example.test/api/favorite", "mailto:a", "//example.test/api", "/api/favorite",
            "api/../admin", "api/%2e%2e/admin", "api/a@b", "api/a#b", "api/a b", ""
        )

        for (endpoint in refused) {
            assertTrue(endpoint, apiCall("POST", endpoint) is UnknownAction)
        }
    }

    @Test
    fun `an api_call with another method is not decoded`() {
        for (method in listOf("HEAD", "OPTIONS", "post", "")) {
            assertTrue(method, apiCall(method, "api/favorite") is UnknownAction)
        }
    }

    @Test
    fun `the executor passes the call and the answer through`() {
        val sent = mutableListOf<Any?>()
        val executor = SduiApiExecutorImpl(object : SduiCallDataSource {
            override suspend fun call(method: String, endpoint: String, body: JsonObject?): ServerAnswer {
                sent.addAll(listOf(method, endpoint, body))
                return ServerAnswer(418, mapOf("A" to listOf("b")), "tea")
            }
        })
        val body = JsonObject(mapOf("movie_id" to JsonPrimitive("550")))

        val response = runBlocking { executor.execute(ApiCallAction("PUT", "api/favorite", body)) }

        assertEquals(listOf("PUT", "api/favorite", body), sent)
        assertEquals(418, response.status)
        assertEquals("b", response.header("a"))
        assertEquals("tea", response.body)
    }
}
