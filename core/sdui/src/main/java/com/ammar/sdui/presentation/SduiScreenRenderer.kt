package com.ammar.sdui.presentation

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ammar.sdui.domain.model.SduiScaffold
import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.model.NavigateAction
import io.github.ammaralghifary.blueprint.model.SduiAction
import io.github.ammaralghifary.blueprint.model.SduiComponent
import io.github.ammaralghifary.blueprint.model.SduiScreen
import io.github.ammaralghifary.blueprint.render.BlueprintRenderer

/**
 * The Blueprint that renders SDUI. It has to be the instance that decoded the screen, so the app root
 * provides the injected one. There is deliberately no default: a second instance could drift apart.
 */
val LocalSduiBlueprint = staticCompositionLocalOf<Blueprint> {
    error("No Blueprint provided. Wrap the UI in CompositionLocalProvider(LocalSduiBlueprint provides blueprint).")
}

/** What the app itself adds after the server's toolbar actions. Not part of the server vocabulary. */
internal val LocalToolbarTrailing = compositionLocalOf<@Composable () -> Unit> { {} }

/**
 * Renders a decoded screen with [LocalSduiBlueprint]. Features call this instead of Blueprint directly.
 *
 * @param toolbarTrailing drawn at the end of the screen's toolbar, if the screen has one.
 */
@Composable
fun SduiScreenRenderer(
    screen: SduiScreen,
    modifier: Modifier = Modifier,
    toolbarTrailing: @Composable () -> Unit = {},
    onAction: (SduiAction) -> Unit = {}
) {
    CompositionLocalProvider(LocalToolbarTrailing provides toolbarTrailing) {
        BlueprintRenderer(screen, LocalSduiBlueprint.current, modifier, onAction = handlingBack(onAction))
    }
}

/** Renders one subtree, e.g. a screen body without its scaffold. */
@Composable
fun SduiScreenRenderer(
    component: SduiComponent,
    modifier: Modifier = Modifier,
    onAction: (SduiAction) -> Unit = {}
) {
    BlueprintRenderer(component, LocalSduiBlueprint.current, modifier, onAction = handlingBack(onAction))
}

/** A navigation_action to this destination means "go back"; every screen treats it alike. */
private const val BACK = "back"

/** [onAction], except that going back is done here, the same way as the system back button. */
@Composable
private fun handlingBack(onAction: (SduiAction) -> Unit): (SduiAction) -> Unit {
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return { action ->
        if (action is NavigateAction && action.destination == BACK) {
            // Not while the screen is already leaving: a second tap would pop the one underneath.
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) back?.onBackPressed()
        } else {
            onAction(action)
        }
    }
}

/** The screen's body without the toolbar scaffold, for hosts that draw their own chrome (e.g. search). */
val SduiScreen.content: SduiComponent
    get() = (body as? SduiScaffold)?.body ?: body
