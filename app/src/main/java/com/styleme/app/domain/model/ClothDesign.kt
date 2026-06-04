package com.styleme.app.domain.model

data class ClothDesign(
    val id: String,
    val name: String,
    val gender: Gender,
    val iconName: String,
    val description: String,
    val clothType: String = "upper" // maps to cat-vton: upper, lower, overall, inner, outer
)

enum class Gender {
    MALE, FEMALE
}
