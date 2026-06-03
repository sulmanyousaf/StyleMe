package com.styleme.app.domain.model

data class User(
    val name: String,
    val email: String,
    val isLoggedIn: Boolean = false
)
