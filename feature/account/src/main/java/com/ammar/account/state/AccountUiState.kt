package com.ammar.account.state

import com.ammar.network.error.AppError
import io.github.ammaralghifary.blueprint.model.SduiScreen

/**
 * The account screen is personal. It lives only here, in memory, and leaves this state as soon as
 * the session it was loaded with is gone.
 */
sealed interface AccountUiState {
    data object Loading : AccountUiState

    /** @param refreshError set when a refresh failed; [screen] stays on display. */
    data class Success(val screen: SduiScreen, val refreshError: AppError? = null) : AccountUiState

    /** Nothing can be shown. [showDialog] turns false once the user has closed the dialog. */
    data class Error(val error: AppError, val showDialog: Boolean = true) : AccountUiState
}
