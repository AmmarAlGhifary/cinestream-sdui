package com.ammar.sdui.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.defaults.DefaultSduiRegistry
import io.github.ammaralghifary.blueprint.model.SduiComponent
import io.github.ammaralghifary.blueprint.render.BlueprintRenderer
import io.github.ammaralghifary.blueprint.render.SduiScope

/** The schema of the screen being drawn: its root `version`. */
internal val LocalSduiSchema = compositionLocalOf { 1 }

private val StockBlueprint by lazy { Blueprint(DefaultSduiRegistry) }

/**
 * Draws a node that has no children with Blueprint's own component. [component] must have neither a
 * modifier nor an id: [modifier] already carries the first, and the second was already patched.
 */
@Composable
internal fun StockComponent(component: SduiComponent, modifier: Modifier, scope: SduiScope) {
    BlueprintRenderer(component, StockBlueprint, modifier, onAction = scope::dispatch)
}
