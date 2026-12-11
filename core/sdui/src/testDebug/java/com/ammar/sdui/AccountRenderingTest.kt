package com.ammar.sdui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.ammar.sdui.presentation.LocalSduiBlueprint
import com.ammar.sdui.presentation.SduiScreenRenderer
import com.ammar.sdui.presentation.registry.CineStreamBlueprint
import io.github.ammaralghifary.blueprint.model.NavigateAction
import io.github.ammaralghifary.blueprint.model.SduiAction
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The backend's signed-in account screen, rendered from its own fixtures. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h1600dp")
class AccountRenderingTest {

    @get:Rule
    val compose = createComposeRule()

    private val actions = mutableListOf<SduiAction>()

    private fun render(fixture: String) {
        val json = requireNotNull(javaClass.classLoader?.getResource(fixture)).readText()
        val screen = CineStreamBlueprint.instance.decodeScreen(json)
        compose.setContent {
            CompositionLocalProvider(LocalSduiBlueprint provides CineStreamBlueprint.instance) {
                SduiScreenRenderer(screen, onAction = { actions += it })
            }
        }
        compose.waitForIdle()
    }

    private fun assertShown(vararg texts: String) =
        texts.forEach { compose.onNodeWithText(it).assertIsDisplayed() }

    @Test
    fun `favorites are listed, a missing poster shows its fallback`() {
        render("account_favorites.json")

        assertShown(
            "Account", "Jane Placeholder", "Favorite movies", "Favorite TV shows",
            "Placeholder Movie", "No Poster Movie", "NP", "Placeholder Show"
        )
        compose.onNodeWithText("No Poster Movie").performClick()
        compose.waitForIdle()
        assertEquals(mapOf("movie_id" to "7"), (actions.single() as NavigateAction).params)
    }

    @Test
    fun `without an avatar or favorites the initials and empty texts are shown`() {
        render("account_empty.json")

        assertShown(
            "JP", "Jane Placeholder", "Favorite movies", "No favorite movies yet",
            "Favorite TV shows", "No favorite TV shows yet"
        )
        compose.onNodeWithContentDescription("Back").assertIsDisplayed()
    }
}
