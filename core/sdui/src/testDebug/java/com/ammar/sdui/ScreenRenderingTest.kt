package com.ammar.sdui

import android.app.Application
import android.provider.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.ammar.sdui.presentation.LocalSduiBlueprint
import com.ammar.sdui.presentation.LocalSduiHost
import com.ammar.sdui.presentation.SduiHost
import com.ammar.sdui.presentation.SduiScreenRenderer
import com.ammar.sdui.presentation.registry.CineStreamBlueprint
import com.ammar.sdui.presentation.registry.CineStreamRegistry
import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.actions.SduiApiExecutor
import io.github.ammaralghifary.blueprint.actions.SduiApiResponse
import io.github.ammaralghifary.blueprint.defaults.LocalSduiShowNavigationIcon
import io.github.ammaralghifary.blueprint.model.NavigateAction
import io.github.ammaralghifary.blueprint.model.SduiAction
import io.github.ammaralghifary.blueprint.model.SduiComponent
import io.github.ammaralghifary.blueprint.model.SduiModifier
import io.github.ammaralghifary.blueprint.registry.sduiRegistry
import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import java.io.IOException

/** A screen as the backend sends it: stock shapes, a root top_bar, `navigate` and `api_call`. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScreenRenderingTest {

    @get:Rule
    val compose = createComposeRule()

    private val actions = mutableListOf<SduiAction>()
    private val calls = mutableListOf<String>()
    private var answer = SduiApiResponse(200, body = "")
    private var thrown: Exception? = null
    private var signOuts = 0
    private var signIns = 0

    private val host = SduiHost(
        executor = SduiApiExecutor { action ->
            calls += "${action.method} ${action.endpoint} ${action.body}"
            thrown?.let { throw it }
            answer
        },
        signOut = { signOuts++ },
        signIn = { signIns++ }
    )

    private fun heart(icon: String, description: String, favorite: Boolean) =
        """{"type":"icon_button","id":"favorite_550","icon":"$icon","content_description":"$description",
            "action":{"type":"api_call","method":"POST","endpoint":"api/favorite",
              "body":{"movie_id":"550","favorite":$favorite}}}"""

    private val screen = """{"version":2,"screen_id":"movie_detail_screen",
        "top_bar":{"type":"top_bar",
          "navigation_icon":{"type":"icon_button","icon":"arrow_back","content_description":"Go back",
            "action":{"type":"navigate","destination":"back"}},
          "title":{"type":"text","text":"Fight Club","style":"title_large"},
          "actions":[${heart("favorite_border", "Add to favorites", true)}]},
        "body":{"type":"column","scrollable":true,"children":[
          {"type":"text","text":"An insomniac office worker"},
          {"type":"button","text":"Similar","action":{"type":"navigate","destination":"movie_list_screen",
            "params":{"list_type":"similar","movie_id":"550"}}}]}}"""

    private fun render(json: String = screen, blueprint: Blueprint = CineStreamBlueprint.instance) {
        val decoded = blueprint.decodeScreen(json)
        compose.setContent {
            CompositionLocalProvider(LocalSduiBlueprint provides blueprint, LocalSduiHost provides host) {
                SduiScreenRenderer(decoded, toolbarTrailing = { Text("menu") }, onAction = { actions += it })
            }
        }
        compose.waitForIdle()
    }

    private fun tap(description: String) {
        compose.onNodeWithContentDescription(description).performClick()
        compose.waitForIdle()
    }

    @Test
    fun `stock shapes are drawn, with the app's menu in the top bar`() {
        render()

        val title = compose.onNodeWithText("Fight Club").assertIsDisplayed().getUnclippedBoundsInRoot()
        val body = compose.onNodeWithText("An insomniac office worker").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(title.bottom <= body.top)
        compose.onNodeWithText("menu").assertIsDisplayed()
        compose.onNodeWithContentDescription("Add to favorites").assertIsDisplayed()
    }

    @Test
    fun `navigate reaches the screen as the app's navigation action`() {
        render()

        compose.onNodeWithText("Similar").performClick()
        compose.waitForIdle()

        val action = actions.single() as NavigateAction
        assertEquals("movie_list_screen", action.destination)
        assertEquals(mapOf("list_type" to "similar", "movie_id" to "550"), action.params)
    }

    @Test
    fun `gesture navigation hides the top bar's back button`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        Settings.Secure.putInt(context.contentResolver, "navigation_mode", 2)

        render()

        compose.onNodeWithContentDescription("Go back").assertDoesNotExist()
        compose.onNodeWithText("Fight Club").assertIsDisplayed()
    }

    private fun shownNavigationIcon(navigationMode: Int): Boolean {
        val context = ApplicationProvider.getApplicationContext<Application>()
        Settings.Secure.putInt(context.contentResolver, "navigation_mode", navigationMode)
        var shown: Boolean? = null
        val blueprint = Blueprint(
            sduiRegistry {
                include(CineStreamRegistry)
                component("probe", Probe::class, Probe.serializer()) { _, _, _ ->
                    shown = LocalSduiShowNavigationIcon.current
                }
            }
        )
        val decoded = blueprint.decodeScreen(
            """{"version":2,"top_bar":{"type":"top_bar","title":{"type":"probe"}},"body":{"type":"column"}}"""
        )
        compose.setContent {
            CompositionLocalProvider(LocalSduiBlueprint provides blueprint) { SduiScreenRenderer(decoded) }
        }
        compose.waitForIdle()
        return shown!!
    }

    @Test
    fun `gesture navigation turns the navigation icon off`() = assertFalse(shownNavigationIcon(2))

    @Test
    fun `three button navigation keeps the navigation icon`() = assertTrue(shownNavigationIcon(0))

    @Serializable
    data class Probe(override val modifier: SduiModifier? = null) : SduiComponent

    @Test
    fun `an api_call patches the heart in the top bar`() {
        answer = SduiApiResponse(
            200,
            body = """{"patch":[{"id":"favorite_550",
                "node":${heart("favorite", "Remove from favorites", false)}}]}"""
        )
        render()

        tap("Add to favorites")
        tap("Remove from favorites")

        assertEquals(
            listOf(
                """POST api/favorite {"movie_id":"550","favorite":true}""",
                """POST api/favorite {"movie_id":"550","favorite":false}"""
            ),
            calls
        )
        assertEquals(emptyList<SduiAction>(), actions)
        assertEquals(0, signOuts)
    }

    @Test
    fun `a refused session signs out and offers to sign in`() {
        answer = SduiApiResponse(401, body = """{"error":{"code":"SIGN_IN_REQUIRED"}}""")
        render()

        tap("Add to favorites")

        assertEquals(1, signOuts)
        compose.onNodeWithText("Sign in").performClick()
        compose.waitForIdle()
        assertEquals(1, signIns)
        compose.onNodeWithContentDescription("Add to favorites").assertIsDisplayed()
    }

    @Test
    fun `a session marked invalid signs out whatever the status`() {
        answer = SduiApiResponse(500, headers = mapOf("X-Session-Invalid" to listOf("true")))
        render()

        tap("Add to favorites")

        assertEquals(1, signOuts)
    }

    @Test
    fun `any other failure keeps the session and can be retried`() {
        answer = SduiApiResponse(503, body = """{"error":{"code":"MAINTENANCE","retryable":true}}""")
        render()
        tap("Add to favorites")

        compose.onNodeWithText("Retry").performClick()
        compose.waitForIdle()

        assertEquals(2, calls.size)
        assertEquals(0, signOuts)
    }

    @Test
    fun `a call that gets no answer is shown and can be retried`() {
        thrown = IOException("offline")
        render()
        tap("Add to favorites")

        compose.onNodeWithText("Retry").performClick()
        compose.waitForIdle()

        assertEquals(2, calls.size)
        assertEquals(0, signOuts)
    }

    @Test
    fun `a fault that is not the call's is only logged`() {
        thrown = IllegalStateException("bug")
        render()

        tap("Add to favorites")

        compose.onNodeWithText("Retry").assertDoesNotExist()
    }

    private fun styleOf(text: String): TextStyle {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().layoutInput.style
    }

    @Test
    fun `typography hints style text and button labels`() {
        val hints = """"modifier":{"font_size":22,"font_weight":700,"text_color":"@secondary"}"""
        render(
            """{"version":2,"body":{"type":"column","children":[
              {"type":"text","text":"Title","style":"title",$hints},
              {"type":"button","variant":"text","text":"See All",$hints},
              {"type":"button","text":"View Details",$hints}]}}"""
        )

        for (text in listOf("Title", "See All", "View Details")) {
            val style = styleOf(text)
            assertEquals(text, FontWeight.Bold, style.fontWeight)
            assertEquals(text, 22.sp, style.fontSize)
            assertEquals(text, Color(0xB3FFFFFF), style.color)
        }
    }

    @Test
    fun `a tap is dispatched without logging the action`() {
        render(
            """{"version":2,"body":{"type":"icon_button","icon":"search","content_description":"Search",
                "action":{"type":"navigate","destination":"d","params":{"movie_id":"secret-id"}}}}"""
        )

        tap("Search")

        assertEquals("d", (actions.single() as NavigateAction).destination)
        assertTrue(ShadowLog.getLogs().none { "secret-id" in it.msg })
    }

    @Test
    fun `decode problems are logged without server supplied text`() {
        CineStreamBlueprint.instance.decodeScreen(
            """{"screen_id":"server-screen-id","body":{"type":"server-made-up-type"}}"""
        )

        val logged = ShadowLog.getLogsForTag("Blueprint").map { it.msg }
        assertTrue(logged.any { "UnregisteredType" in it })
        assertTrue(logged.any { "1 problem(s)" in it && "UnregisteredType=1" in it })
        assertTrue(logged.none { "server-made-up-type" in it || "server-screen-id" in it })
    }

    @Test
    fun `the renderer uses the provided Blueprint`() {
        val other = Blueprint(
            sduiRegistry { component("probe", Probe::class, Probe.serializer()) { _, _, _ -> Text("from the provided instance") } }
        )

        render("""{"body":{"type":"probe"}}""", other)

        compose.onNodeWithText("from the provided instance").assertIsDisplayed()
    }
}
