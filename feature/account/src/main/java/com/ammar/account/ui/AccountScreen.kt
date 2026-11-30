package com.ammar.account.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ammar.account.state.AccountUiState
import com.ammar.account.viewmodel.AccountViewModel
import com.ammar.designsystems.ErrorDialog
import com.ammar.designsystems.ErrorSecondaryAction
import com.ammar.designsystems.RetryPlaceholder
import com.ammar.sdui.presentation.SduiScreenRenderer
import com.ammar.sdui.presentation.error.errorDialogModel
import io.github.ammaralghifary.blueprint.model.NavigateAction

/** The signed-in user's page. Its back button is handled by SduiScreenRenderer. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(
    modifier: Modifier = Modifier,
    viewModel: AccountViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit,
    onSignedOut: () -> Unit,
    onSignIn: () -> Unit,
    onNavigateToDetail: (String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val signedOut by viewModel.signedOut.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResume() }
    LaunchedEffect(signedOut) { if (signedOut) onSignedOut() }

    // Hides the dialog before leaving, so a second tap cannot pop another screen.
    val leave = {
        viewModel.dismissError()
        onNavigateBack()
    }
    val signIn = {
        viewModel.dismissError()
        onSignIn()
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { viewModel.refreshScreen() },
        modifier = modifier.fillMaxSize()
    ) {
        when (val state = uiState) {
            is AccountUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is AccountUiState.Success -> {
                SduiScreenRenderer(
                    screen = state.screen,
                    modifier = Modifier.fillMaxSize(),
                    onAction = { action ->
                        if (action is NavigateAction && action.destination == "movie_detail_screen") {
                            action.params.get("movie_id")?.let(onNavigateToDetail)
                        }
                    }
                )
                state.refreshError?.let { error ->
                    ErrorDialog(
                        model = errorDialogModel(error),
                        onRetry = viewModel::reload,
                        onDismiss = viewModel::dismissError,
                        onSignIn = signIn
                    )
                }
            }
            is AccountUiState.Error -> {
                RetryPlaceholder(onRetry = if (state.showDialog) null else viewModel::reload)
                if (state.showDialog) {
                    val model = errorDialogModel(state.error, ErrorSecondaryAction.GO_BACK)
                    ErrorDialog(
                        model = model,
                        onRetry = viewModel::reload,
                        onDismiss = if (model.secondaryAction == ErrorSecondaryAction.GO_BACK) leave
                        else viewModel::dismissError,
                        onSignIn = signIn
                    )
                }
            }
        }
    }
}
