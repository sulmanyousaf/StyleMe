package com.styleme.app.domain.model

data class TryOnRequest(
    val personPhotoUri: String,
    val clothPhotoUri: String,
    val design: ClothDesign
)
