package com.styleme.app.presentation.connection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.styleme.app.data.local.LocalDataSource
import com.styleme.app.domain.repository.TryOnRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ConnectionState(
    val savedUrl: String = "",
    val inputUrl: String = "",
    val isValidating: Boolean = false,
    val isValid: Boolean? = null,
    val validationMessage: String = "",
    val isConnected: Boolean = false,
    val useHfOnly: Boolean = false
)

@HiltViewModel
class ConnectionViewModel @Inject constructor(
    private val localDataSource: LocalDataSource,
    private val tryOnRepository: TryOnRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ConnectionState())
    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    init {
        loadSavedUrl()
    }

    private fun loadSavedUrl() {
        viewModelScope.launch {
            val url = localDataSource.getColabUrl()
            if (url.isNotBlank()) {
                _state.value = _state.value.copy(savedUrl = url, inputUrl = url)
                // Auto-validate saved URL on load (one-time check, no continuous ping)
                validateUrl(url)
            }
        }
    }

    fun updateInputUrl(url: String) {
        _state.value = _state.value.copy(inputUrl = url, isValid = null, validationMessage = "")
    }

    fun connect() {
        val url = _state.value.inputUrl.trim()
        if (url.isBlank()) {
            _state.value = _state.value.copy(isValid = false, validationMessage = "Please enter a URL")
            return
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            _state.value = _state.value.copy(isValid = false, validationMessage = "URL must start with http:// or https://")
            return
        }
        validateUrl(url)
    }

    fun skipToHfOnly() {
        _state.value = _state.value.copy(useHfOnly = true, isConnected = false)
        viewModelScope.launch { localDataSource.saveColabUrl("") }
    }

    /** One-time ping to check server health. No continuous polling. */
    fun checkStatus() {
        val url = _state.value.inputUrl.trim().ifBlank { _state.value.savedUrl }
        if (url.isBlank()) {
            _state.value = _state.value.copy(isValid = false, validationMessage = "No URL to check")
            return
        }
        validateUrl(url)
    }

    private fun validateUrl(url: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isValidating = true, validationMessage = "Pinging server...")

            val result = tryOnRepository.checkServerHealth(url)
            if (result) {
                _state.value = _state.value.copy(
                    isValidating = false,
                    isValid = true,
                    isConnected = true,
                    validationMessage = "Server verified!",
                    savedUrl = url,
                    useHfOnly = false
                )
                localDataSource.saveColabUrl(url)
            } else {
                _state.value = _state.value.copy(
                    isValidating = false,
                    isValid = false,
                    isConnected = false,
                    validationMessage = "Server not responding."
                )
            }
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            localDataSource.saveColabUrl("")
            _state.value = ConnectionState()
        }
    }

    fun resetForHome() {
        // Reset validation state when returning to home
        _state.value = _state.value.copy(isValid = null, validationMessage = "")
    }
}
