package com.styleme.app.domain.model

data class ClothDesign(
    val id: String,
    val name: String,
    val gender: Gender,
    val iconName: String,
    val description: String
)

enum class Gender {
    MALE, FEMALE
}
