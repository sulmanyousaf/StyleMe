package com.styleme.app.presentation.result

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.styleme.app.domain.model.ClothDesign
import com.styleme.app.domain.model.Gender
import com.styleme.app.domain.model.TryOnRequest
import com.styleme.app.domain.model.TryOnResult
import com.styleme.app.domain.usecase.GenerateTryOnUseCase
import com.styleme.app.domain.usecase.SaveResultUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ResultState(
    val isLoading: Boolean = false,
    val loadingMessage: String = "Preparing your look...",
    val result: TryOnResult? = null,
    val error: String? = null,
    val isSaved: Boolean = false
)

@HiltViewModel
class ResultViewModel @Inject constructor(
    private val generateTryOnUseCase: GenerateTryOnUseCase,
    private val saveResultUseCase: SaveResultUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(ResultState())
    val state: StateFlow<ResultState> = _state.asStateFlow()

    fun generate(personUri: String, clothUri: String, designName: String, designDescription: String, clothType: String) {
        viewModelScope.launch {
            _state.value = ResultState(
                isLoading = true,
                loadingMessage = "Uploading photos to CatVTON AI..."
            )

            // Update loading message over time
            val progressJob = launch {
                kotlinx.coroutines.delay(8000)
                _state.value = _state.value.copy(loadingMessage = "CatVTON AI is generating your look...")
                kotlinx.coroutines.delay(20000)
                _state.value = _state.value.copy(loadingMessage = "Almost there, processing on GPU...")
                kotlinx.coroutines.delay(30000)
                _state.value = _state.value.copy(loadingMessage = "Trying CatVTON (HF Space) as backup...")
                kotlinx.coroutines.delay(30000)
                _state.value = _state.value.copy(loadingMessage = "Waiting for HF Space response (cold start can take 2-3 min)...")
            }

            val request = TryOnRequest(
                personPhotoUri = personUri,
                clothPhotoUri = clothUri,
                design = ClothDesign(
                    id = "current",
                    name = designName,
                    gender = Gender.MALE,
                    iconName = "checkroom",
                    description = designDescription,
                    clothType = clothType
                )
            )
            generateTryOnUseCase(request).fold(
                onSuccess = { result ->
                    progressJob.cancel()
                    _state.value = ResultState(result = result)
                },
                onFailure = { e ->
                    progressJob.cancel()
                    _state.value = ResultState(error = e.message ?: "AI generation failed. Please try again.")
                }
            )
        }
    }

    fun saveResult() {
        val result = _state.value.result ?: return
        viewModelScope.launch {
            saveResultUseCase(result)
            _state.value = _state.value.copy(isSaved = true)
        }
    }
}
