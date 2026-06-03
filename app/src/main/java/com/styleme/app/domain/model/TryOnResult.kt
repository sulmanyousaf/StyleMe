package com.styleme.app.domain.model

data class TryOnResult(
    val id: String,
    val resultImageUri: String,
    val personPhotoUri: String,
    val clothPhotoUri: String,
    val designName: String,
    val timestamp: Long
)
