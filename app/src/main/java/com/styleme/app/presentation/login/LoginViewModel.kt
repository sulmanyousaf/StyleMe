package com.styleme.app.presentation.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.styleme.app.domain.usecase.LoginUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginState(
    val name: String = "",
    val email: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val isLoggedIn: Boolean = false
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(LoginState())
    val state: StateFlow<LoginState> = _state.asStateFlow()

    fun onNameChanged(name: String) {
        _state.value = _state.value.copy(name = name, error = null)
    }

    fun onEmailChanged(email: String) {
        _state.value = _state.value.copy(email = email, error = null)
    }

    fun login() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            val result = loginUseCase(_state.value.name, _state.value.email)
            result.fold(
                onSuccess = {
                    _state.value = _state.value.copy(isLoading = false, isLoggedIn = true)
                },
                onFailure = { e ->
                    _state.value = _state.value.copy(
                        isLoading = false,
                        error = e.message ?: "Login failed"
                    )
                }
            )
        }
    }

    fun skipLogin() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true)
            loginUseCase("Guest", "guest@styleme.com").fold(
                onSuccess = {
                    _state.value = _state.value.copy(isLoading = false, isLoggedIn = true)
                },
                onFailure = {
                    _state.value = _state.value.copy(isLoading = false, isLoggedIn = true)
                }
            )
        }
    }
}
