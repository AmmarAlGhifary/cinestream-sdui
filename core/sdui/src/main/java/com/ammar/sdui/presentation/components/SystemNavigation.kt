package com.ammar.sdui.presentation.components

import android.content.ContentResolver
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

private const val NAVIGATION_MODE = "navigation_mode"
private const val GESTURES = 2

/**
 * Whether the device navigates by gestures, which makes an on-screen back button unnecessary.
 * "navigation_mode" is not a public setting, so a device that cannot answer counts as not.
 */
internal fun usesGestureNavigation(resolver: ContentResolver): Boolean =
    runCatching { Settings.Secure.getInt(resolver, NAVIGATION_MODE) == GESTURES }.getOrDefault(false)

/** [usesGestureNavigation], read again on every return: the user may have changed it in Settings. */
@Composable
internal fun rememberGestureNavigation(): Boolean {
    val resolver = LocalContext.current.contentResolver
    var gestures by remember(resolver) { mutableStateOf(usesGestureNavigation(resolver)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { gestures = usesGestureNavigation(resolver) }
    return gestures
}
