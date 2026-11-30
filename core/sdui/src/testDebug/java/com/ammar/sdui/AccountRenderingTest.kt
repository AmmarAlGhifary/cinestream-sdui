package com.ammar.sdui

import android.app.Application
import android.graphics.drawable.ColorDrawable
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import coil.Coil
import coil.ImageLoader
import coil.decode.DataSource
import coil.intercept.Interceptor
import coil.request.CachePolicy
import coil.request.ErrorResult
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.ammar.sdui.presentation.LocalSduiBlueprint
import com.ammar.sdui.presentation.SduiScreenRenderer
import com.ammar.sdui.presentation.registry.CineStreamBlueprint
import io.github.ammaralghifary.blueprint.model.NavigateAction
import io.github.ammaralghifary.blueprint.model.SduiAction
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AccountRenderingTest {

    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val requests = mutableListOf<ImageRequest>()
    private var imagesLoad = true
    private val actions = mutableListOf<SduiAction>()
    private var systemBacks = 0

    /** Answers every image request itself, so nothing leaves the test. */
    @Before
    fun fakeImages() {
        val answer = object : Interceptor {
            override suspend fun intercept(chain: Interceptor.Chain) = chain.request.let { request ->
                requests += request
                if (imagesLoad) SuccessResult(ColorDrawable(), request, DataSource.MEMORY)
                else ErrorResult(null, request, RuntimeException("404"))
            }
        }
        Coil.setImageLoader(ImageLoader.Builder(context).components { add(answer) }.build())
    }

    private fun render(body: String, toolbar: String? = null, owner: LifecycleOwner? = null) {
        val blueprint = CineStreamBlueprint.instance
        val json = if (toolbar == null) body
        else """{"type":"column","children":[$toolbar,$body]}"""
        val screen = blueprint.decodeScreen("""{"screen_id":"x","body":$json}""")
        compose.setContent {
            BackHandler { systemBacks++ }
            val content = @Composable {
                SduiScreenRenderer(screen, onAction = { actions += it })
            }
            if (owner == null) {
                CompositionLocalProvider(LocalSduiBlueprint provides blueprint, content = content)
            } else {
                CompositionLocalProvider(
                    LocalSduiBlueprint provides blueprint,
                    LocalLifecycleOwner provides owner,
                    content = content
                )
            }
        }
        compose.waitForIdle()
    }

    private fun profile(avatar: String) =
        """{"type":"profile_header","avatar_url":$avatar,"username":"Tukang Coding"}"""

    private fun card(title: String, poster: String, withAction: Boolean = true): String {
        val action = if (!withAction) "" else
            ""","action":{"type":"navigation_action","destination":"movie_detail_screen","params":{"movie_id":"1"}}"""
        return """{"type":"movie_card","movie_id":"1","poster_url":$poster,
                  "title":{"type":"text","text_content":"$title"}$action}"""
    }

    private val appBar =
        """{"type":"app_bar","title":{"type":"toolbar_title","text_content":"Account"},
           "navigation_icon":{"type":"icon_button","icon_name":"arrow_back",
             "action":{"type":"navigation_action","destination":"back"}}}"""

    private val nothing = """{"type":"column","children":[]}"""

    private fun back() = compose.onNodeWithContentDescription("Back")

    private fun navigationMode(mode: Int) {
        Settings.Secure.putInt(context.contentResolver, "navigation_mode", mode)
    }

    @Test
    fun `without an avatar the initials are shown and nothing is requested`() {
        render(profile("null"))

        compose.onNodeWithText("TC").assertIsDisplayed()
        compose.onNodeWithText("Tukang Coding").assertIsDisplayed()
        assertEquals(0, requests.size)
    }

    @Test
    fun `a loaded avatar replaces the initials and is not written to disk`() {
        render(profile(""""https://example.test/a.jpg""""))

        compose.onNodeWithText("TC").assertDoesNotExist()
        compose.onNodeWithText("Tukang Coding").assertIsDisplayed()
        assertEquals("https://example.test/a.jpg", requests.single().data)
        assertEquals(CachePolicy.DISABLED, requests.single().diskCachePolicy)
    }

    @Test
    fun `a failed avatar leaves the initials`() {
        imagesLoad = false

        render(profile(""""https://example.test/missing.jpg""""))

        compose.onNodeWithText("TC").assertIsDisplayed()
        assertEquals(1, requests.size)
    }

    @Test
    fun `a missing poster is a placeholder and never a request`() {
        render(
            """{"type":"column","children":[
               ${card("none", "null")},
               ${card("built from null", """"https://image.tmdb.org/t/p/w500null"""")}]}"""
        )

        compose.onAllNodes(hasContentDescription("No poster"), useUnmergedTree = true).assertCountEquals(2)
        assertEquals(0, requests.size)
    }

    @Test
    fun `an existing poster is requested`() {
        render(card("has one", """"https://image.tmdb.org/t/p/w500/a.jpg""""))

        assertEquals(listOf("https://image.tmdb.org/t/p/w500/a.jpg"), requests.map { it.data })
        compose.onNodeWithContentDescription("No poster").assertDoesNotExist()
    }

    @Test
    fun `a card without an action is not clickable`() {
        render(
            """{"type":"column","children":[
               ${card("movie", "null")}, ${card("show", "null", withAction = false)}]}"""
        )

        compose.onNodeWithText("show").assertHasNoClickAction()
        compose.onNodeWithText("movie").assertHasClickAction().performClick()

        assertEquals("movie_detail_screen", (actions.single() as NavigateAction).destination)
    }

    @Test
    fun `the back icon shows when the navigation mode cannot be read`() {
        render(nothing, appBar)

        // No setting at all, which is how an unreadable one looks.
        back().assertIsDisplayed()
    }

    @Test
    fun `button navigation shows the back icon`() {
        navigationMode(0)

        render(nothing, appBar)

        back().assertIsDisplayed()
    }

    @Test
    fun `gesture navigation hides the back icon but not the title`() {
        navigationMode(2)

        render(nothing, appBar)

        back().assertDoesNotExist()
        compose.onNodeWithText("Account").assertIsDisplayed()
    }

    private class Owner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this)
        override val lifecycle: Lifecycle get() = registry
    }

    @Test
    fun `a changed navigation mode is picked up on return`() {
        val owner = Owner()
        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
        render(nothing, appBar, owner)
        back().assertIsDisplayed()

        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.STARTED }
        navigationMode(2)
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }

        back().assertDoesNotExist()
    }

    @Test
    fun `back goes back instead of reaching the screen`() {
        render(nothing, appBar)

        back().performClick()
        compose.waitForIdle()

        assertEquals(1, systemBacks)
        assertEquals(emptyList<SduiAction>(), actions)
    }

    @Test
    fun `back does nothing while the screen is leaving`() {
        val owner = Owner()
        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.STARTED }
        render(nothing, appBar, owner)

        back().performClick()
        compose.waitForIdle()

        assertEquals(0, systemBacks)
        assertEquals(emptyList<SduiAction>(), actions)
    }
}
