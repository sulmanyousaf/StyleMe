package com.styleme.app.presentation.home

import android.content.res.Configuration
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.styleme.app.data.local.LocalDataSource
import androidx.compose.ui.platform.LocalContext
import com.styleme.app.domain.usecase.GetApiTokenUseCase
import com.styleme.app.domain.usecase.SaveApiTokenUseCase
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onStartTryOn: () -> Unit,
    onGallery: () -> Unit,
    viewModel: HomeViewModel = androidx.hilt.navigation.compose.hiltViewModel()
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showApiDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = {
                    Column {
                        Text("StyleMe", style = MaterialTheme.typography.headlineLarge)
                        Text(
                            "Your Virtual Fitting Room",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                }
            )
        }
    ) { padding ->
        if (isLandscape) {
            LandscapeHomeContent(padding, onStartTryOn, onGallery, state, onShowApiDialog = { showApiDialog = true })
        } else {
            PortraitHomeContent(padding, onStartTryOn, onGallery, state, onShowApiDialog = { showApiDialog = true })
        }
    }

    if (showApiDialog) {
        ApiKeyDialog(
            currentKey = state.apiToken,
            onDismiss = { showApiDialog = false },
            onSave = { key ->
                viewModel.saveApiToken(key)
                showApiDialog = false
            }
        )
    }
}

@Composable
private fun PortraitHomeContent(
    padding: PaddingValues,
    onStartTryOn: () -> Unit,
    onGallery: () -> Unit,
    state: HomeState,
    onShowApiDialog: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Your Virtual Fitting Room",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    "Upload your photo and cloth, choose a design, and see yourself in the new outfit instantly!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onStartTryOn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Icon(Icons.Default.Checkroom, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Start Virtual Try-On", style = MaterialTheme.typography.titleMedium)
                }
            }
        }

        // API status card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (state.apiToken.isNotBlank())
                    MaterialTheme.colorScheme.tertiaryContainer
                else MaterialTheme.colorScheme.errorContainer
            )
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    if (state.apiToken.isNotBlank()) Icons.Outlined.CheckCircle else Icons.Outlined.Warning,
                    contentDescription = null,
                    tint = if (state.apiToken.isNotBlank()) MaterialTheme.colorScheme.tertiary
                           else MaterialTheme.colorScheme.error
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (state.apiToken.isNotBlank()) "AI Mode Active" else "Local Mode",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        if (state.apiToken.isNotBlank()) "Using fal.ai AI for production-quality results"
                        else "Set fal.ai API key for best AI results (free signup)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
                TextButton(onClick = onShowApiDialog) {
                    Text(if (state.apiToken.isNotBlank()) "Change" else "Setup")
                }
            }
        }

        // Feature cards row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FeatureCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Outlined.PhotoCamera,
                title = "Take Photo",
                description = "Capture or upload your full/half body photo"
            )
            FeatureCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Outlined.DryCleaning,
                title = "Select Cloth",
                description = "Photograph the unstitched cloth you like"
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FeatureCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Outlined.Palette,
                title = "Pick Garment",
                description = "Choose from kurta, kameez, saree, and more"
            )
            FeatureCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Outlined.AutoAwesome,
                title = "See Result",
                description = "AI generates your look in the new outfit"
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            onClick = onGallery,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Icon(Icons.Default.PhotoLibrary, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("My Gallery")
        }
    }
}

@Composable
private fun LandscapeHomeContent(
    padding: PaddingValues,
    onStartTryOn: () -> Unit,
    onGallery: () -> Unit,
    state: HomeState,
    onShowApiDialog: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Your Virtual Fitting Room", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Upload your photo and cloth, choose a design, and see yourself in the new outfit!",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onStartTryOn,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Default.Checkroom, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Start Virtual Try-On")
            }
            OutlinedButton(
                onClick = onGallery,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("My Gallery")
            }
            OutlinedButton(
                onClick = onShowApiDialog,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Outlined.Key, null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (state.apiToken.isNotBlank()) "Change API Key" else "Setup fal.ai API Key")
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FeatureCard(Modifier.weight(1f), Icons.Outlined.PhotoCamera, "Take Photo", "Capture your photo")
                FeatureCard(Modifier.weight(1f), Icons.Outlined.DryCleaning, "Select Cloth", "Photograph cloth")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FeatureCard(Modifier.weight(1f), Icons.Outlined.Palette, "Pick Garment", "Choose style")
                FeatureCard(Modifier.weight(1f), Icons.Outlined.AutoAwesome, "See Result", "AI generates look")
            }
        }
    }
}

@Composable
private fun FeatureCard(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String
) {
    Card(
        modifier = modifier,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun ApiKeyDialog(
    currentKey: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var apiKey by remember { mutableStateOf(currentKey) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("fal.ai API Key") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Get your FREE API key at fal.ai for production-quality AI try-on results.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "1. Go to https://fal.ai and sign up (free)\n2. Go to Dashboard > Keys\n3. Copy your API key and paste it below",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API Key") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(apiKey) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
