package com.styleme.app.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.styleme.app.presentation.cloth_photo.ClothPhotoScreen
import com.styleme.app.presentation.connection.ConnectionScreen
import com.styleme.app.presentation.design_selection.DesignSelectionScreen
import com.styleme.app.presentation.gallery.GalleryScreen
import com.styleme.app.presentation.home.HomeScreen
import com.styleme.app.presentation.person_photo.PersonPhotoScreen
import com.styleme.app.presentation.result.ResultScreen

@Composable
fun StyleMeNavHost(
    navController: NavHostController,
    startDestination: Any,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        composable<Connection> {
            ConnectionScreen(
                onConnected = {
                    navController.navigate(Home) {
                        popUpTo(Connection) { inclusive = true }
                    }
                }
            )
        }

        composable<Home> {
            HomeScreen(
                onStartTryOn = { navController.navigate(PersonPhoto) },
                onGallery = { navController.navigate(Gallery) },
                onConnectionLost = {
                    navController.navigate(Connection) {
                        popUpTo(Home) { inclusive = true }
                    }
                }
            )
        }

        composable<PersonPhoto> {
            PersonPhotoScreen(
                onPhotoSelected = { navController.navigate(ClothPhoto) },
                onBack = { navController.popBackStack() }
            )
        }

        composable<ClothPhoto> {
            ClothPhotoScreen(
                onPhotoSelected = { navController.navigate(DesignSelection("MALE")) },
                onBack = { navController.popBackStack() }
            )
        }

        composable<DesignSelection> { backStackEntry ->
            val args = backStackEntry.toRoute<DesignSelection>()
            DesignSelectionScreen(
                initialGender = args.gender,
                onDesignSelected = { design ->
                    navController.navigate(
                        Result(
                            personUri = PersonPhotoStore.uri,
                            clothUri = ClothPhotoStore.uri,
                            designId = design.id,
                            designName = design.name,
                            designDescription = design.description,
                            clothType = design.clothType
                        )
                    )
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable<Result> { backStackEntry ->
            val args = backStackEntry.toRoute<Result>()
            ResultScreen(
                personUri = args.personUri,
                clothUri = args.clothUri,
                designName = args.designName,
                designDescription = args.designDescription,
                clothType = args.clothType,
                onTryAgain = { navController.popBackStack(DesignSelection("MALE"), false) },
                onGoHome = {
                    navController.navigate(Home) {
                        popUpTo(Home) { inclusive = true }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable<Gallery> {
            GalleryScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}

// Simple state holders for passing URIs between screens
object PersonPhotoStore {
    var uri: String = ""
}

object ClothPhotoStore {
    var uri: String = ""
}
