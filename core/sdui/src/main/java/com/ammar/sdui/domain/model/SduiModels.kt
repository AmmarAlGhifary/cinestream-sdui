package com.ammar.sdui.domain.model

import io.github.ammaralghifary.blueprint.model.SduiAction
import io.github.ammaralghifary.blueprint.model.SduiComponent
import io.github.ammaralghifary.blueprint.model.SduiModifier
import kotlinx.serialization.Serializable

/* The little CineStream adds to Blueprint's stock components and actions. */

@Serializable
data class ShareAction(
    val content: String
) : SduiAction

/** Where the app's own toolbar content goes in a root `top_bar`. Added by the renderer. */
@Serializable
data class SduiToolbarSlot(
    override val modifier: SduiModifier? = null
) : SduiComponent
