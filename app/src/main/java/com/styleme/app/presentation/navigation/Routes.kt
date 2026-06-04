package com.styleme.app.presentation.navigation

import kotlinx.serialization.Serializable

@Serializable object Connection
@Serializable object Login
@Serializable object Home
@Serializable object PersonPhoto
@Serializable object ClothPhoto
@Serializable data class DesignSelection(val gender: String)
@Serializable data class Result(val personUri: String, val clothUri: String, val designId: String, val designName: String, val designDescription: String, val clothType: String = "upper")
@Serializable object Gallery
