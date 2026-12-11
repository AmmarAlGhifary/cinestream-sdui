package com.ammar.sdui

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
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
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** A share_action opens the system share sheet from any screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShareActionTest {

    @get:Rule
    val compose = createComposeRule()

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val actions = mutableListOf<SduiAction>()

    private class Owner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this)
        override val lifecycle: Lifecycle get() = registry
    }

    /** A screen with one share button and one button for another kind of action. */
    private fun render(content: String, owner: LifecycleOwner? = null) {
        val blueprint = CineStreamBlueprint.instance
        val json = """{"type":"column","children":[
            {"type":"icon_button","icon":"share","content_description":"share",
             "action":{"type":"share_action","content":${kotlinx.serialization.json.JsonPrimitive(content)}}},
            {"type":"icon_button","icon":"search","content_description":"search",
             "action":{"type":"navigate","destination":"search"}}]}"""
        val screen = blueprint.decodeScreen("""{"screen_id":"x","body":$json}""")
        compose.setContent {
            val body = @Composable { SduiScreenRenderer(screen, onAction = { actions += it }) }
            if (owner == null) {
                CompositionLocalProvider(LocalSduiBlueprint provides blueprint, content = body)
            } else {
                CompositionLocalProvider(
                    LocalSduiBlueprint provides blueprint,
                    LocalLifecycleOwner provides owner,
                    content = body
                )
            }
        }
        compose.waitForIdle()
    }

    private fun tapShare() {
        compose.onNodeWithContentDescription("share").performClick()
        compose.waitForIdle()
    }

    private fun started(): Intent? = shadowOf(application).nextStartedActivity

    /** The text of the one share sheet that was opened, after checking that it is a plain text share. */
    private fun sharedText(chooser: Intent): String? {
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("text/plain", send.type)
        assertNull(send.data)
        assertNull(send.clipData?.takeIf { it.itemCount > 0 && it.getItemAt(0).uri != null })
        return send.getStringExtra(Intent.EXTRA_TEXT)
    }

    @Test
    fun `share opens a chooser that carries the exact text`() {
        render("Check out The Answer on CineStream!")

        tapShare()

        assertEquals("Check out The Answer on CineStream!", sharedText(started()!!))
        assertNull(started())
        assertEquals(emptyList<SduiAction>(), actions)
    }

    @Test
    fun `the text is trimmed`() {
        render("  \n hello \t")

        tapShare()

        assertEquals("hello", sharedText(started()!!))
    }

    @Test
    fun `blank text does nothing`() {
        render(" \n\t ")

        tapShare()

        assertNull(started())
    }

    @Test
    fun `overlong text is cut to 2000 characters`() {
        render("a".repeat(5_000))

        tapShare()

        assertEquals("a".repeat(2_000), sharedText(started()!!))
    }

    @Test
    fun `a cut never leaves half of a character`() {
        // The emoji is two UTF-16 characters, and the limit falls between them.
        render("a".repeat(1_999) + "\uD83D\uDE00" + "b")

        tapShare()

        assertEquals("a".repeat(1_999), sharedText(started()!!))
    }

    @Test
    fun `the text is never read as an address`() {
        val text = "intent:#Intent;action=android.intent.action.CALL;end https://example.test/a"
        render(text)

        tapShare()

        assertEquals(text, sharedText(started()!!))
    }

    @Test
    fun `no app to share with does not crash, and a later tap works`() {
        shadowOf(application).checkActivities(true)
        render("hello")

        tapShare()
        assertNull(started())

        shadowOf(application).checkActivities(false)
        tapShare()
        assertEquals("hello", sharedText(started()!!))
    }

    @Test
    fun `a second tap does not open a second chooser`() {
        render("hello")

        tapShare()
        tapShare()

        sharedText(started()!!)
        assertNull(started())
    }

    @Test
    fun `sharing works again after returning to the app`() {
        val owner = Owner()
        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
        render("hello", owner)
        tapShare()
        sharedText(started()!!)

        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.STARTED }
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        tapShare()

        sharedText(started()!!)
    }

    @Test
    fun `share does nothing while the screen is leaving`() {
        val owner = Owner()
        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.STARTED }
        render("hello", owner)

        tapShare()

        assertNull(started())
        assertEquals(emptyList<SduiAction>(), actions)
    }

    @Test
    fun `other actions still reach the screen`() {
        render("hello")

        compose.onNodeWithContentDescription("search").performClick()
        compose.waitForIdle()

        assertEquals(1, actions.size)
        assertNull(started())
    }
}
