package com.ammar.sdui

import android.os.Looper
import com.ammar.network.error.AppError
import com.ammar.sdui.domain.model.SduiToolbarSlot
import com.ammar.sdui.presentation.SduiActionsViewModel
import com.ammar.sdui.presentation.SduiHost
import com.ammar.sdui.presentation.registry.CineStreamBlueprint
import io.github.ammaralghifary.blueprint.actions.ApiCallAction
import io.github.ammaralghifary.blueprint.actions.SduiApiExecutor
import io.github.ammaralghifary.blueprint.actions.SduiApiResponse
import io.github.ammaralghifary.blueprint.model.ActionEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import java.net.UnknownHostException

/** What the answer to an `api_call` does to the session and to the failure shown. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SduiActionsViewModelTest {

    private var answer = SduiApiResponse(200)
    private var thrown: Exception? = null
    private var calls = 0
    private var signOuts = 0
    private val host = SduiHost(
        executor = SduiApiExecutor {
            calls++
            thrown?.let { throw it }
            answer
        },
        signOut = { signOuts++ },
        signIn = {}
    )
    private val event = ActionEvent(ApiCallAction("POST", "api/favorite"), SduiToolbarSlot())
    private val viewModel = SduiActionsViewModel()

    private fun send(host: SduiHost? = this.host) {
        viewModel.controllerFor("screen", host, CineStreamBlueprint.instance).onActionEvent(event)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun httpFailure() = viewModel.failure?.error as AppError.Http

    @Test
    fun `a 401 signs out and is reported`() {
        answer = SduiApiResponse(401, body = """{"error":{"code":"SIGN_IN_REQUIRED"}}""")

        send()

        assertEquals(1, signOuts)
        assertEquals(401, httpFailure().status)
        assertEquals("SIGN_IN_REQUIRED", httpFailure().serverCode)
    }

    @Test
    fun `an invalid session header signs out on another status`() {
        answer = SduiApiResponse(403, headers = mapOf("x-session-invalid" to listOf("TRUE")))

        send()

        assertEquals(1, signOuts)
        assertEquals(403, httpFailure().status)
    }

    @Test
    fun `a session header that is not true keeps the session`() {
        answer = SduiApiResponse(403, headers = mapOf("X-Session-Invalid" to listOf("false")))

        send()

        assertEquals(0, signOuts)
        assertEquals(403, httpFailure().status)
    }

    @Test
    fun `an error envelope is parsed and keeps the session`() {
        answer = SduiApiResponse(
            500,
            headers = mapOf("Retry-After" to listOf("30")),
            body = """{"error":{"code":"UPSTREAM","title":"Sorry","message":"Try later",
                "retryable":true,"request_id":"req-1"}}"""
        )

        send()

        assertEquals(0, signOuts)
        val error = httpFailure()
        assertEquals(
            listOf(500, "UPSTREAM", "Sorry", "Try later", true, "req-1", 30),
            listOf(error.status, error.serverCode, error.serverTitle, error.serverMessage,
                error.retryable, error.requestId, error.retryAfterSeconds)
        )
        assertSame(event, viewModel.failure?.event)

        viewModel.dismissFailure()
        assertNull(viewModel.failure)
    }

    @Test
    fun `a rejected patch is only logged`() {
        answer = SduiApiResponse(200, body = """{"patch":[{"id":"a","node":{"type":"made-up"}}]}""")

        send()

        assertNull(viewModel.failure)
        assertEquals(0, signOuts)
        assertTrue(ShadowLog.getLogsForTag("CineStreamActions").any { it.msg.startsWith("Patch rejected") })
    }

    @Test
    fun `a refused request is reported`() {
        thrown = AppError.InvalidRequest()

        send()

        assertSame(thrown, viewModel.failure?.error)
        assertEquals(0, signOuts)
    }

    @Test
    fun `a failed connection is reported as one`() {
        thrown = UnknownHostException("offline")

        send()

        assertTrue(viewModel.failure?.error is AppError.NoConnection)
    }

    @Test
    fun `without a host an api_call does nothing`() {
        send(host = null)

        assertEquals(0, calls)
        assertNull(viewModel.failure)
    }

    @Test
    fun `a screen keeps its controller until another is loaded`() {
        val blueprint = CineStreamBlueprint.instance
        val screen = Any()
        val first = viewModel.controllerFor(screen, host, blueprint)

        assertSame(first, viewModel.controllerFor(screen, host, blueprint))
        assertNotSame(first, viewModel.controllerFor(Any(), host, blueprint))
    }
}
