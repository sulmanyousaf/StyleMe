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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.styleme.app.presentation.connection.ConnectionViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onStartTryOn: () -> Unit,
    onGallery: () -> Unit,
    onConnectionLost: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
    connectionViewModel: ConnectionViewModel = hiltViewModel()
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val connState by connectionViewModel.state.collectAsStateWithLifecycle()

    // Navigate to connection screen if server disconnects
    LaunchedEffect(connState.isConnected, connState.useHfOnly) {
        if (!connState.isConnected && !connState.useHfOnly && connState.savedUrl.isNotBlank()) {
            // Was connected but now disconnected
            kotlinx.coroutines.delay(1000)
            if (!connState.isConnected) {
                onConnectionLost()
            }
        }
    }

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
            LandscapeHomeContent(padding, onStartTryOn, onGallery, connState, onConnectionLost)
        } else {
            PortraitHomeContent(padding, onStartTryOn, onGallery, connState, onConnectionLost)
        }
    }
}

@Composable
private fun PortraitHomeContent(
    padding: PaddingValues,
    onStartTryOn: () -> Unit,
    onGallery: () -> Unit,
    connState: com.styleme.app.presentation.connection.ConnectionState,
    onReconnect: () -> Unit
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
                    "Upload your photo and cloth, choose a garment style, and see yourself in the new outfit!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onStartTryOn,
                    modifier = Modifier.fillMaxWidth().height(56.dp)
                ) {
                    Icon(Icons.Default.Checkroom, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Start Virtual Try-On", style = MaterialTheme.typography.titleMedium)
                }
            }
        }

        // Connection status card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = when {
                    connState.isConnected -> MaterialTheme.colorScheme.tertiaryContainer
                    connState.useHfOnly -> MaterialTheme.colorScheme.surfaceVariant
                    else -> MaterialTheme.colorScheme.errorContainer
                }
            )
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    when {
                        connState.isConnected -> Icons.Outlined.CheckCircle
                        connState.useHfOnly -> Icons.Outlined.Cloud
                        else -> Icons.Outlined.Warning
                    },
                    contentDescription = null,
                    tint = when {
                        connState.isConnected -> MaterialTheme.colorScheme.tertiary
                        connState.useHfOnly -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.error
                    }
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        when {
                            connState.isConnected -> "Colab Server Connected"
                            connState.useHfOnly -> "Hugging Face Spaces (limited)"
                            else -> "Server Disconnected"
                        },
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        when {
                            connState.isConnected -> "CatV2TON + IDM-VTON + CatVTON — unlimited"
                            connState.useHfOnly -> "CatVTON + IDM-VTON — limited daily quota"
                            else -> "Reconnect your Colab server"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
                if (!connState.isConnected) {
                    TextButton(onClick = onReconnect) {
                        Text("Reconnect")
                    }
                }
            }
        }

        // Feature cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FeatureCard(Modifier.weight(1f), Icons.Outlined.PhotoCamera, "Take Photo", "Capture or upload your body photo")
            FeatureCard(Modifier.weight(1f), Icons.Outlined.DryCleaning, "Select Cloth", "Photograph the unstitched cloth")
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FeatureCard(Modifier.weight(1f), Icons.Outlined.Palette, "Pick Garment", "Choose from kurta, saree, and more")
            FeatureCard(Modifier.weight(1f), Icons.Outlined.AutoAwesome, "See Result", "AI generates your new look")
        }

        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onGallery,
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Icon(Icons.Default.PhotoLibrary, null)
            Spacer(Modifier.width(8.dp))
            Text("My Gallery")
        }
    }
}

@Composable
private fun LandscapeHomeContent(
    padding: PaddingValues,
    onStartTryOn: () -> Unit,
    onGallery: () -> Unit,
    connState: com.styleme.app.presentation.connection.ConnectionState,
    onReconnect: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Your Virtual Fitting Room", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Upload photo + cloth, pick a garment, AI generates your look!",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = onStartTryOn, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Icon(Icons.Default.Checkroom, null); Spacer(Modifier.width(8.dp)); Text("Start Try-On")
            }
            OutlinedButton(onClick = onGallery, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Icon(Icons.Default.PhotoLibrary, null); Spacer(Modifier.width(8.dp)); Text("Gallery")
            }
            if (!connState.isConnected) {
                OutlinedButton(onClick = onReconnect, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Icon(Icons.Outlined.Link, null); Spacer(Modifier.width(8.dp)); Text("Reconnect Server")
                }
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FeatureCard(Modifier.weight(1f), Icons.Outlined.PhotoCamera, "Photo", "Capture photo")
                FeatureCard(Modifier.weight(1f), Icons.Outlined.DryCleaning, "Cloth", "Select cloth")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FeatureCard(Modifier.weight(1f), Icons.Outlined.Palette, "Garment", "Pick style")
                FeatureCard(Modifier.weight(1f), Icons.Outlined.AutoAwesome, "Result", "AI generates")
            }
            // Connection status
            Card(colors = CardDefaults.cardColors(
                containerColor = if (connState.isConnected) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer
            )) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        if (connState.isConnected) Icons.Outlined.CheckCircle else Icons.Outlined.Warning,
                        null, Modifier.size(16.dp),
                        tint = if (connState.isConnected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                    )
                    Text(
                        if (connState.isConnected) "Colab Connected" else "Disconnected",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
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
    Card(modifier = modifier, elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
        }
    }
}
