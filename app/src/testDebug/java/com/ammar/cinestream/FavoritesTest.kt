package com.ammar.cinestream

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import com.ammar.detail.ui.DetailScreen
import com.ammar.detail.viewmodel.DetailViewModel
import com.ammar.network.error.AppError
import com.ammar.sdui.domain.usecase.GetSduiScreenUseCase
import com.ammar.sdui.presentation.LocalSduiBlueprint
import com.ammar.sdui.presentation.LocalSduiHost
import com.ammar.sdui.presentation.SduiHost
import com.ammar.sdui.presentation.registry.CineStreamBlueprint
import io.github.ammaralghifary.blueprint.actions.SduiApiExecutor
import io.github.ammaralghifary.blueprint.actions.SduiApiResponse
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.UnknownHostException

/** The heart on the detail screen, with the real screen and ViewModel. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class FavoritesTest {

    @get:Rule
    val compose = createComposeRule()

    private fun heart(favorite: Boolean): String {
        val icon = if (favorite) "favorite" else "favorite_border"
        return """{"type":"icon_button","id":"favorite_550","icon":"$icon","content_description":"$icon",
            "action":{"type":"api_call","method":"POST","endpoint":"api/favorite",
              "body":{"movie_id":"550","favorite":${!favorite}}}}"""
    }

    private fun page(favorite: Boolean) = screen(
        """{"type":"column","scrollable":true,"children":[
           ${(1..60).joinToString { """{"type":"text","text":"line $it"}""" }}]}""",
        topBar = """{"type":"top_bar","title":{"type":"text","text":"CineStream"},"actions":[${heart(favorite)}]}"""
    )

    private fun saved(favorite: Boolean) =
        SduiApiResponse(200, body = """{"patch":[{"id":"favorite_550","node":${heart(favorite)}}]}""")

    private fun refused(code: String, status: Int = 401) =
        SduiApiResponse(status, body = """{"error":{"code":"$code"}}""")

    private val repository = FakeRepository(page(favorite = false))
    private val sent = mutableListOf<String>()
    private var answer: suspend () -> SduiApiResponse = { saved(favorite = true) }
    private val sessions = FakeSessions()
    private var backs = 0
    private var signInRequests = 0

    private val host = SduiHost(
        executor = SduiApiExecutor {
            sent += it.body.toString()
            answer()
        },
        signOut = { sessions.signOut() },
        signIn = { signInRequests++ }
    )

    private fun open() {
        val viewModel = DetailViewModel(
            GetSduiScreenUseCase(repository),
            sessions,
            SavedStateHandle(mapOf("movie_id" to "550"))
        )
        compose.setContent {
            CompositionLocalProvider(
                LocalSduiBlueprint provides CineStreamBlueprint.instance,
                LocalSduiHost provides host
            ) {
                DetailScreen(
                    viewModel = viewModel,
                    onNavigateBack = { backs++ },
                    onSignIn = { signInRequests++ },
                    onNavigateToDetail = {},
                    onNavigateToList = { _, _ -> }
                )
            }
        }
    }

    private fun tapHeart(icon: String = "favorite_border") {
        compose.onNodeWithContentDescription(icon).performClick()
        compose.waitForIdle()
    }

    private fun tap(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    @Test
    fun `a tap sends the action and swaps in the returned heart`() {
        open()

        tapHeart()

        compose.onNodeWithContentDescription("favorite").assertIsDisplayed()
        compose.onNodeWithContentDescription("favorite_border").assertDoesNotExist()
        assertEquals(listOf("""{"movie_id":"550","favorite":true}"""), sent)
        assertEquals("the page is not loaded again", 1, repository.requests.size)

        tapHeart("favorite")
        assertEquals("""{"movie_id":"550","favorite":false}""", sent.last())
    }

    @Test
    fun `swapping the heart keeps the scroll position`() {
        open()
        compose.onNodeWithText("line 60").performScrollTo()

        tapHeart()

        compose.onNodeWithText("line 60").assertIsDisplayed()
    }

    @Test
    fun `taps are ignored while a request is in flight`() {
        val gate = CompletableDeferred<SduiApiResponse>()
        answer = { gate.await() }
        open()

        // The spinner that replaces the heart keeps its description.
        repeat(3) { tapHeart() }
        assertEquals(1, sent.size)

        gate.complete(saved(favorite = true))
        compose.waitForIdle()
        compose.onNodeWithContentDescription("favorite").assertIsDisplayed()
    }

    @Test
    fun `a failure shows over the page and retry sends the action again`() {
        answer = { throw UnknownHostException() }
        open()

        tapHeart()
        compose.onNodeWithText("No internet connection").assertIsDisplayed()
        compose.onNodeWithText("line 1").assertExists()

        answer = { saved(favorite = true) }
        tap("Retry")

        compose.onNodeWithText("No internet connection").assertDoesNotExist()
        compose.onNodeWithContentDescription("favorite").assertIsDisplayed()
        assertEquals(2, sent.size)
        assertEquals(1, repository.requests.size)
    }

    @Test
    fun `signed out, the heart offers sign in and the page loads again afterwards`() {
        answer = { refused("SIGN_IN_REQUIRED") }
        open()

        tapHeart()
        compose.onNodeWithText("Sign in required").assertIsDisplayed()
        tap("Sign in")

        assertEquals(1, signInRequests)
        compose.onNodeWithText("Sign in required").assertDoesNotExist()

        repository.next = page(favorite = true)
        compose.runOnIdle { sessions.accountChanges.tryEmit(Unit) }
        compose.waitForIdle()

        compose.onNodeWithContentDescription("favorite").assertIsDisplayed()
    }

    @Test
    fun `an expired session can be closed without leaving the page`() {
        answer = { refused("SESSION_EXPIRED") }
        open()

        tapHeart()
        compose.onNodeWithText("Session expired").assertIsDisplayed()
        tap("Close")

        compose.onNodeWithContentDescription("favorite_border").assertIsDisplayed()
        assertEquals(0, backs)
        assertEquals(0, signInRequests)
    }

    @Test
    fun `a screen that failed with a sign-in error offers sign in and close`() {
        repository.next = Result.failure(AppError.Http(401, serverCode = "SESSION_EXPIRED"))
        open()

        compose.onNodeWithText("Sign in").assertIsDisplayed()
        tap("Close")

        assertEquals(0, backs)
        compose.onNodeWithText("Retry").assertIsDisplayed()
    }
}
