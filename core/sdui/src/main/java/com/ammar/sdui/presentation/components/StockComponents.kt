package com.ammar.sdui.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.defaults.DefaultSduiRegistry
import io.github.ammaralghifary.blueprint.model.SduiComponent
import io.github.ammaralghifary.blueprint.model.SduiModifier
import io.github.ammaralghifary.blueprint.render.BlueprintRenderer
import io.github.ammaralghifary.blueprint.render.SduiScope

/** The schema of the screen being drawn: its root `version`. */
internal val LocalSduiSchema = compositionLocalOf { 1 }

private val StockBlueprint by lazy { Blueprint(DefaultSduiRegistry) }

/**
 * The part of a modifier that a component draws itself. The rest, padding and size among it, is
 * already in the Compose modifier, so a stock component given all of it would apply it twice.
 */
internal fun SduiModifier?.typography(): SduiModifier? =
    this?.let { SduiModifier(textColor = it.textColor, fontSize = it.fontSize, fontWeight = it.fontWeight) }

/**
 * Draws a node that has no children with Blueprint's own component. [component] gets no id, which was
 * already patched, and of its modifier only the [typography].
 */
@Composable
internal fun StockComponent(component: SduiComponent, modifier: Modifier, scope: SduiScope) {
    BlueprintRenderer(component, StockBlueprint, modifier, onAction = scope::dispatch)
}
