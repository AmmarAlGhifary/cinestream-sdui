package com.ammar.sdui

import android.app.Application
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import com.ammar.sdui.presentation.LocalSduiBlueprint
import com.ammar.sdui.presentation.SduiScreenRenderer
import com.ammar.sdui.presentation.registry.CineStreamBlueprint
import io.github.ammaralghifary.blueprint.model.SduiAction
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The back icon of a top bar: when it shows, and what it does. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TopBarBackTest {

    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val actions = mutableListOf<SduiAction>()
    private var systemBacks = 0

    private class Owner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this)
        override val lifecycle: Lifecycle get() = registry
    }

    private fun render(owner: LifecycleOwner? = null) {
        val blueprint = CineStreamBlueprint.instance
        val screen = blueprint.decodeScreen(
            """{"version":2,"screen_id":"x",
               "top_bar":{"type":"top_bar","title":{"type":"text","text":"Account"},
                 "navigation_icon":{"type":"icon_button","icon":"arrow_back","content_description":"Back",
                   "action":{"type":"navigate","destination":"back"}}},
               "body":{"type":"column","children":[]}}"""
        )
        compose.setContent {
            BackHandler { systemBacks++ }
            val content = @androidx.compose.runtime.Composable {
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

    private fun back() = compose.onNodeWithContentDescription("Back")

    private fun navigationMode(mode: Int) {
        Settings.Secure.putInt(context.contentResolver, "navigation_mode", mode)
    }

    @Test
    fun `the back icon shows when the navigation mode cannot be read`() {
        render()

        // No setting at all, which is how an unreadable one looks.
        back().assertIsDisplayed()
    }

    @Test
    fun `button navigation shows the back icon`() {
        navigationMode(0)

        render()

        back().assertIsDisplayed()
    }

    @Test
    fun `gesture navigation hides the back icon but not the title`() {
        navigationMode(2)

        render()

        back().assertDoesNotExist()
        compose.onNodeWithText("Account").assertIsDisplayed()
    }

    @Test
    fun `a changed navigation mode is picked up on return`() {
        val owner = Owner()
        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
        render(owner)
        back().assertIsDisplayed()

        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.STARTED }
        navigationMode(2)
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }

        back().assertDoesNotExist()
    }

    @Test
    fun `back goes back instead of reaching the screen`() {
        render()

        back().performClick()
        compose.waitForIdle()

        assertEquals(1, systemBacks)
        assertEquals(emptyList<SduiAction>(), actions)
    }

    @Test
    fun `back does nothing while the screen is leaving`() {
        val owner = Owner()
        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.STARTED }
        render(owner)

        back().performClick()
        compose.waitForIdle()

        assertEquals(0, systemBacks)
        assertEquals(emptyList<SduiAction>(), actions)
    }
}
