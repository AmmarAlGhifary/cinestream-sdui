package com.ammar.account.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ammar.account.state.AccountUiState
import com.ammar.network.error.AppError
import com.ammar.network.error.toAppError
import com.ammar.network.session.SessionRepository
import com.ammar.network.session.SessionState
import com.ammar.sdui.domain.usecase.GetSduiScreenUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AccountViewModel @Inject constructor(
    private val getSduiScreenUseCase: GetSduiScreenUseCase,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<AccountUiState>(AccountUiState.Loading)
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _signedOut = MutableStateFlow(false)

    /** True once the user has signed out: there is no account left to show. */
    val signedOut: StateFlow<Boolean> = _signedOut.asStateFlow()

    private var loadJob: Job? = null
    private var resumedBefore = false

    init {
        viewModelScope.launch { sessionRepository.accountChanges.collect { onAccountChanged() } }
        load()
    }

    /**
     * Coming back to the screen refreshes it, so that favorites changed elsewhere show up. The first
     * time is the one that opened it, which is already loading.
     */
    fun onResume() {
        val returning = resumedBefore
        resumedBefore = true
        if (!returning || _uiState.value !is AccountUiState.Success) return
        // A session the backend ended elsewhere takes the content with it.
        if (sessionRepository.session.value is SessionState.SignedOut) load() else fetch()
    }

    /** The retry action: refreshes content that is already shown, otherwise loads from scratch. */
    fun reload() {
        if (_uiState.value is AccountUiState.Success) refreshScreen() else load()
    }

    fun refreshScreen() {
        hideError()
        _isRefreshing.value = true
        fetch()
    }

    fun dismissError() = hideError()

    private fun onAccountChanged() {
        if (sessionRepository.session.value is SessionState.SignedOut) {
            loadJob?.cancel()
            _isRefreshing.value = false
            _uiState.value = AccountUiState.Loading
            _signedOut.value = true
        } else {
            _signedOut.value = false
            // Possibly another account: nothing loaded before may stay, even if this load fails.
            load()
        }
    }

    private fun load() {
        _isRefreshing.value = false
        _uiState.value = AccountUiState.Loading
        fetch()
    }

    private fun fetch() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            getSduiScreenUseCase(SCREEN_ID).collect { result ->
                result.fold(
                    onSuccess = { _uiState.value = AccountUiState.Success(it) },
                    onFailure = { failure ->
                        val error = failure.toAppError()
                        // Refused as signed out: what was loaded before must not stay on screen.
                        val refused = error is AppError.Http && error.status == 401
                        _uiState.update { state ->
                            if (state is AccountUiState.Success && !refused) state.copy(refreshError = error)
                            else AccountUiState.Error(error)
                        }
                    }
                )
                _isRefreshing.value = false
            }
        }
    }

    private fun hideError() {
        _uiState.update { state ->
            when (state) {
                is AccountUiState.Success -> state.copy(refreshError = null)
                is AccountUiState.Error -> state.copy(showDialog = false)
                AccountUiState.Loading -> state
            }
        }
    }

    private companion object {
        const val SCREEN_ID = "account_screen"
    }
}
