package com.ammar.sdui.presentation

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ammar.designsystems.CinestreamTheme
import com.ammar.designsystems.ErrorDialog
import com.ammar.sdui.domain.model.RouteAction
import com.ammar.sdui.domain.model.SduiScaffold
import com.ammar.sdui.domain.model.SduiToolbarSlot
import com.ammar.sdui.domain.model.ShareAction
import com.ammar.sdui.presentation.components.LocalSduiSchema
import com.ammar.sdui.presentation.components.rememberGestureNavigation
import com.ammar.sdui.presentation.error.errorDialogModel
import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.actions.ApiCallAction
import io.github.ammaralghifary.blueprint.actions.ProvideSduiActions
import io.github.ammaralghifary.blueprint.actions.SetStateAction
import io.github.ammaralghifary.blueprint.defaults.LocalSduiShowNavigationIcon
import io.github.ammaralghifary.blueprint.defaults.ProvideMaterialColorRoles
import io.github.ammaralghifary.blueprint.defaults.SduiTopBar
import io.github.ammaralghifary.blueprint.model.ActionEvent
import io.github.ammaralghifary.blueprint.model.NavigateAction
import io.github.ammaralghifary.blueprint.model.SduiAction
import io.github.ammaralghifary.blueprint.model.SduiComponent
import io.github.ammaralghifary.blueprint.model.SduiScreen
import io.github.ammaralghifary.blueprint.render.BlueprintRenderer
import java.util.concurrent.atomic.AtomicBoolean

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
 * A root `top_bar` is drawn above the body.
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
        SduiEnvironment(screen, screen.version, onAction) { dispatch, onEvent ->
            val blueprint = LocalSduiBlueprint.current
            val topBar = screen.topBar
            if (topBar == null && (screen.version ?: 1) < 2) {
                BlueprintRenderer(screen.body, blueprint, modifier, onEvent, dispatch)
            } else {
                // A schema 2 body is not a screen_scaffold, so the background, the text colour and
                // the system bar insets come from here.
                Scaffold(
                    modifier = modifier,
                    topBar = {
                        if (topBar != null) {
                            CompositionLocalProvider(
                                LocalSduiShowNavigationIcon provides !rememberGestureNavigation()
                            ) {
                                BlueprintRenderer(withToolbarSlot(topBar), blueprint, Modifier, onEvent, dispatch)
                            }
                        }
                    }
                ) { padding ->
                    Box(Modifier.padding(padding).consumeWindowInsets(padding)) {
                        BlueprintRenderer(screen.body, blueprint, Modifier, onEvent, dispatch)
                    }
                }
            }
        }
    }
}

/**
 * Renders one subtree, e.g. a screen body without its scaffold.
 *
 * @param schemaVersion the `version` of the screen the subtree came from.
 */
@Composable
fun SduiScreenRenderer(
    component: SduiComponent,
    modifier: Modifier = Modifier,
    schemaVersion: Int? = null,
    onAction: (SduiAction) -> Unit = {}
) {
    SduiEnvironment(component, schemaVersion, onAction) { dispatch, onEvent ->
        BlueprintRenderer(component, LocalSduiBlueprint.current, modifier, onEvent, dispatch)
    }
}

/** The theme, colour roles and action handling that every SDUI tree is drawn in. */
@Composable
private fun SduiEnvironment(
    tree: Any,
    schemaVersion: Int?,
    onAction: (SduiAction) -> Unit,
    content: @Composable (onAction: (SduiAction) -> Unit, onActionEvent: (ActionEvent) -> Unit) -> Unit
) {
    CinestreamTheme {
        ProvideMaterialColorRoles {
            val host = LocalSduiHost.current
            val actions = viewModel { SduiActionsViewModel() }
            val controller = actions.controllerFor(tree, host, LocalSduiBlueprint.current)
            CompositionLocalProvider(LocalSduiSchema provides (schemaVersion ?: 1)) {
                ProvideSduiActions(controller) {
                    content(handlingBack(onAction), controller::onActionEvent)
                }
            }
            actions.failure?.let { failure ->
                ErrorDialog(
                    model = errorDialogModel(failure.error),
                    onRetry = {
                        actions.dismissFailure()
                        controller.onActionEvent(failure.event)
                    },
                    onDismiss = actions::dismissFailure,
                    onSignIn = {
                        actions.dismissFailure()
                        host?.signIn?.invoke()
                    }
                )
            }
        }
    }
}

private fun withToolbarSlot(topBar: SduiComponent): SduiComponent =
    if (topBar is SduiTopBar) topBar.copy(actions = topBar.actions + SduiToolbarSlot()) else topBar

/** A navigation_action to this destination means "go back"; every screen treats it alike. */
private const val BACK = "back"

/** The most of a shared text that is passed on. */
internal const val MAX_SHARE_LENGTH = 2_000

/**
 * [onAction], except that going back and sharing are done here, so every screen treats them alike.
 * Going back works like the system back button; sharing opens the system share sheet.
 */
@Composable
private fun handlingBack(onAction: (SduiAction) -> Unit): (SduiAction) -> Unit {
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val context = LocalContext.current
    // Set when a share sheet has been asked for, until the app is in front again after it.
    val sharing = remember { AtomicBoolean(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { sharing.set(false) }
    return { sent ->
        val action = if (sent is RouteAction) NavigateAction(sent.destination, sent.params) else sent
        // Not while the screen is already leaving: a second tap would act on the one underneath.
        val resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        when {
            action is NavigateAction && action.destination == BACK -> if (resumed) back?.onBackPressed()
            action is ShareAction -> if (resumed && sharing.compareAndSet(false, true)) {
                if (!share(context, action.content)) sharing.set(false)
            }
            // The controller's own.
            action is ApiCallAction || action is SetStateAction -> Unit
            else -> onAction(action)
        }
    }
}

/**
 * Opens the share sheet for [content], which is only ever text. It is not read as an address or an
 * intent. Returns false when nothing was opened.
 */
private fun share(context: Context, content: String): Boolean {
    val text = content.trim().take(MAX_SHARE_LENGTH).dropLastWhile { it.isHighSurrogate() }
    if (text.isBlank()) return false
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    val chooser = Intent.createChooser(send, null)
    if (context.findActivity() == null) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return try {
        context.startActivity(chooser)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

private fun Context.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/** The screen's body without the toolbar scaffold, for hosts that draw their own chrome (e.g. search). */
val SduiScreen.content: SduiComponent
    get() = (body as? SduiScaffold)?.body ?: body
