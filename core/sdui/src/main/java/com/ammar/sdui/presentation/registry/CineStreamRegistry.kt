package com.ammar.sdui.presentation.registry

import android.util.Log
import com.ammar.sdui.domain.model.SduiToolbarSlot
import com.ammar.sdui.domain.model.ShareAction
import com.ammar.sdui.presentation.LocalToolbarTrailing
import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.actions.sduiActions
import io.github.ammaralghifary.blueprint.defaults.DefaultSduiRegistry
import io.github.ammaralghifary.blueprint.registry.sduiRegistry

/**
 * The wire vocabulary of the sdui-backend: every JSON `type` the client understands. It is Blueprint's
 * stock components and actions, plus CineStream's `share_action`. Anything else degrades to Blueprint's
 * fallback (a labelled placeholder in debug builds, nothing in release) instead of failing the screen.
 */
val CineStreamRegistry = sduiRegistry {
    include(DefaultSduiRegistry)
    sduiActions()
    action("share_action", ShareAction::class, ShareAction.serializer())
    component(TOOLBAR_SLOT_TYPE, SduiToolbarSlot::class, SduiToolbarSlot.serializer()) { _, _, _ -> LocalToolbarTrailing.current() }
}

/** Registry key of the synthetic [SduiToolbarSlot]. Never sent by the server. */
private const val TOOLBAR_SLOT_TYPE = "screen_toolbar_slot"

/**
 * The app's Blueprint instance. Hilt provides it to the repository (decoding) and to the app root,
 * which hands it to the UI through LocalSduiBlueprint. Each decode problem is logged with
 * `DecodeError.toString`, which leaves out the payload and any type string the registry does not know,
 * followed by a count per kind. No other server text is logged.
 */
object CineStreamBlueprint {
    val instance: Blueprint by lazy {
        Blueprint(
            registry = CineStreamRegistry,
            onDecodeError = { Log.w(TAG, it.toString()) },
            onDecoded = { _, errors ->
                if (errors.isNotEmpty()) {
                    Log.w(TAG, "Decoded with ${errors.size} problem(s): ${errors.groupingBy { it.kind }.eachCount()}")
                }
            },
        )
    }

    private const val TAG = "Blueprint"
}
