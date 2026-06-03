package com.styleme.app.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.compose.rememberNavController
import com.styleme.app.domain.usecase.IsLoggedInUseCase
import com.styleme.app.presentation.navigation.Home
import com.styleme.app.presentation.navigation.Login
import com.styleme.app.presentation.navigation.StyleMeNavHost
import com.styleme.app.presentation.theme.StyleMeTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var isLoggedInUseCase: IsLoggedInUseCase

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            StyleMeTheme {
                val navController = rememberNavController()
                val startDestination = remember { mutableStateOf<Any?>(null) }

                LaunchedEffect(Unit) {
                    val isLoggedIn = isLoggedInUseCase()
                    startDestination.value = if (isLoggedIn) Home else Login
                }

                val destination = startDestination.value
                if (destination != null) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        StyleMeNavHost(
                            navController = navController,
                            startDestination = destination
                        )
                    }
                }
            }
        }
    }
}
