package com.ammar.sdui.presentation

import androidx.compose.runtime.staticCompositionLocalOf
import io.github.ammaralghifary.blueprint.actions.SduiApiExecutor

/**
 * What the app lends the renderer to carry out `api_call`.
 *
 * @param signOut the app's sign-out, for a request the backend refused for want of a session.
 * @param signIn the app's sign-in, offered by the error dialog.
 */
class SduiHost(
    val executor: SduiApiExecutor,
    val signOut: suspend () -> Unit,
    val signIn: () -> Unit
)

/** Without a host, `api_call` does nothing. */
val LocalSduiHost = staticCompositionLocalOf<SduiHost?> { null }
