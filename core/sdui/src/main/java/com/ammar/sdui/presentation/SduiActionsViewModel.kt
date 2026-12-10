package com.ammar.sdui.presentation

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ammar.network.error.AppError
import com.ammar.network.error.httpError
import com.ammar.network.error.toAppError
import io.github.ammaralghifary.blueprint.Blueprint
import io.github.ammaralghifary.blueprint.actions.ActionResult
import io.github.ammaralghifary.blueprint.actions.SduiActionController
import io.github.ammaralghifary.blueprint.actions.SduiActionHandler
import io.github.ammaralghifary.blueprint.model.ActionEvent
import kotlinx.coroutines.launch
import java.io.IOException

private const val TAG = "CineStreamActions"

internal class ApiFailure(val error: AppError, val event: ActionEvent)

/**
 * Holds the action controller of the screen being shown, so that patches and running calls outlive
 * a trip to another destination. A newly loaded screen gets a new controller, without patches.
 */
internal class SduiActionsViewModel : ViewModel() {

    var failure by mutableStateOf<ApiFailure?>(null)
        private set

    private var screen: Any? = null
    private lateinit var controller: SduiActionController

    fun controllerFor(screen: Any, host: SduiHost?, blueprint: Blueprint): SduiActionController {
        if (screen !== this.screen) {
            this.screen = screen
            controller = create(host, blueprint)
        }
        return controller
    }

    fun dismissFailure() {
        failure = null
    }

    private fun create(host: SduiHost?, blueprint: Blueprint): SduiActionController {
        // Everything but api_call and set_state reaches the screen through onAction.
        val handler = SduiActionHandler { ActionResult.NotHandled }
        if (host == null) return SduiActionController(viewModelScope, handler)
        return SduiActionController(
            scope = viewModelScope,
            handler = handler,
            blueprint = blueprint,
            executor = host.executor,
            onApiError = { event, response ->
                val error = httpError(response.status, response.headers, response.body)
                val sessionRefused = response.status == 401 ||
                    response.header("X-Session-Invalid").equals("true", ignoreCase = true)
                if (sessionRefused) viewModelScope.launch { host.signOut() }
                failure = ApiFailure(error, event)
            },
            // Node ids and messages are server text, so neither is logged.
            onPatchRejected = { _, reason -> Log.w(TAG, "Patch rejected: $reason") },
            onHandlerError = { event, e ->
                Log.w(TAG, "api_call failed: ${e.javaClass.simpleName}")
                // No answer is a failure the user has to hear about, as it is for an api_action.
                if (e is IOException || e is AppError) failure = ApiFailure(e.toAppError(), event)
            }
        )
    }
}
