package com.styleme.app.presentation.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.styleme.app.domain.model.TryOnResult
import com.styleme.app.domain.usecase.DeleteResultUseCase
import com.styleme.app.domain.usecase.GetSavedResultsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GalleryState(
    val results: List<TryOnResult> = emptyList(),
    val isLoading: Boolean = true
)

@HiltViewModel
class GalleryViewModel @Inject constructor(
    private val getSavedResultsUseCase: GetSavedResultsUseCase,
    private val deleteResultUseCase: DeleteResultUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(GalleryState())
    val state: StateFlow<GalleryState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            getSavedResultsUseCase().collect { results ->
                _state.value = GalleryState(results = results, isLoading = false)
            }
        }
    }

    fun deleteResult(id: String) {
        viewModelScope.launch {
            deleteResultUseCase(id)
        }
    }
}
