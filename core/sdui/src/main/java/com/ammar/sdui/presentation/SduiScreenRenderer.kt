package com.ammar.sdui.presentation

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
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
import com.ammar.sdui.domain.model.SduiScaffold
import com.ammar.sdui.domain.model.ShareAction
import io.github.ammaralghifary.blueprint.Blueprint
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
    return { action ->
        // Not while the screen is already leaving: a second tap would act on the one underneath.
        val resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        when {
            action is NavigateAction && action.destination == BACK -> if (resumed) back?.onBackPressed()
            action is ShareAction -> if (resumed && sharing.compareAndSet(false, true)) {
                if (!share(context, action.content)) sharing.set(false)
            }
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
