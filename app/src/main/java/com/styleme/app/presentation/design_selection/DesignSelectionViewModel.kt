package com.styleme.app.presentation.design_selection

import androidx.lifecycle.ViewModel
import com.styleme.app.domain.model.ClothDesign
import com.styleme.app.domain.model.Gender
import com.styleme.app.domain.usecase.GetDesignsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

data class DesignSelectionState(
    val gender: Gender = Gender.MALE,
    val designs: List<ClothDesign> = emptyList(),
    val selectedDesign: ClothDesign? = null
)

@HiltViewModel
class DesignSelectionViewModel @Inject constructor(
    private val getDesignsUseCase: GetDesignsUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(DesignSelectionState())
    val state: StateFlow<DesignSelectionState> = _state.asStateFlow()

    init {
        loadDesigns(Gender.MALE)
    }

    fun selectGender(gender: Gender) {
        loadDesigns(gender)
    }

    fun selectDesign(design: ClothDesign) {
        _state.value = _state.value.copy(selectedDesign = design)
    }

    private fun loadDesigns(gender: Gender) {
        val designs = getDesignsUseCase(gender)
        _state.value = _state.value.copy(
            gender = gender,
            designs = designs,
            selectedDesign = null
        )
    }
}
