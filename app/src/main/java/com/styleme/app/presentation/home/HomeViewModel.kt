package com.styleme.app.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.styleme.app.domain.usecase.GetApiTokenUseCase
import com.styleme.app.domain.usecase.SaveApiTokenUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeState(
    val apiToken: String = ""
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val getApiTokenUseCase: GetApiTokenUseCase,
    private val saveApiTokenUseCase: SaveApiTokenUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val token = getApiTokenUseCase()
            _state.value = _state.value.copy(apiToken = token)
        }
    }

    fun saveApiToken(token: String) {
        viewModelScope.launch {
            saveApiTokenUseCase(token)
            _state.value = _state.value.copy(apiToken = token)
        }
    }
}
