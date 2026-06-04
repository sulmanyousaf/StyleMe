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
import com.styleme.app.presentation.connection.ConnectionState
import com.styleme.app.presentation.connection.ConnectionViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onStartTryOn: () -> Unit,
    onGallery: () -> Unit,
    onManageServer: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
    connectionViewModel: ConnectionViewModel = hiltViewModel()
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val connState by connectionViewModel.state.collectAsStateWithLifecycle()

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
            LandscapeHomeContent(padding, onStartTryOn, onGallery, connState, connectionViewModel, onManageServer)
        } else {
            PortraitHomeContent(padding, onStartTryOn, onGallery, connState, connectionViewModel, onManageServer)
        }
    }
}

@Composable
private fun PortraitHomeContent(
    padding: PaddingValues,
    onStartTryOn: () -> Unit,
    onGallery: () -> Unit,
    connState: ConnectionState,
    connVm: ConnectionViewModel,
    onManageServer: () -> Unit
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
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Your Virtual Fitting Room", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Upload your photo and cloth, choose a garment style, and see yourself in the new outfit!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = onStartTryOn, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    Icon(Icons.Default.Checkroom, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Start Virtual Try-On", style = MaterialTheme.typography.titleMedium)
                }
            }
        }

        // Server status card with manual check button
        ServerStatusCard(connState, connVm, onManageServer)

        // Feature cards
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FeatureCard(Modifier.weight(1f), Icons.Outlined.PhotoCamera, "Take Photo", "Capture or upload body photo")
            FeatureCard(Modifier.weight(1f), Icons.Outlined.DryCleaning, "Select Cloth", "Photograph unstitched cloth")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FeatureCard(Modifier.weight(1f), Icons.Outlined.Palette, "Pick Garment", "Kurta, saree, and more")
            FeatureCard(Modifier.weight(1f), Icons.Outlined.AutoAwesome, "See Result", "AI generates your look")
        }

        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onGallery, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Icon(Icons.Default.PhotoLibrary, null); Spacer(Modifier.width(8.dp)); Text("My Gallery")
        }
    }
}

@Composable
private fun ServerStatusCard(
    connState: ConnectionState,
    connVm: ConnectionViewModel,
    onManageServer: () -> Unit
) {
    val isConnected = connState.isConnected
    val containerColor = if (isConnected) MaterialTheme.colorScheme.tertiaryContainer
                         else if (connState.useHfOnly) MaterialTheme.colorScheme.surfaceVariant
                         else MaterialTheme.colorScheme.errorContainer

    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = containerColor)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // Status indicator
                Icon(
                    when {
                        connState.isValidating -> Icons.Outlined.HourglassTop
                        isConnected -> Icons.Outlined.CheckCircle
                        connState.useHfOnly -> Icons.Outlined.Cloud
                        else -> Icons.Outlined.Cancel
                    },
                    contentDescription = null,
                    tint = when {
                        connState.isValidating -> MaterialTheme.colorScheme.onSurface
                        isConnected -> MaterialTheme.colorScheme.tertiary
                        connState.useHfOnly -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        when {
                            connState.isValidating -> "Verifying..."
                            isConnected -> "Verified"
                            connState.useHfOnly -> "HF Spaces Only"
                            else -> "Not Connected"
                        },
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        when {
                            connState.isValidating -> "Pinging server..."
                            isConnected -> "CatV2TON + IDM-VTON + CatVTON"
                            connState.useHfOnly -> "Limited daily quota"
                            else -> "Enter Colab URL for unlimited AI"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            }

            // Action buttons row
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Check Status button
                OutlinedButton(
                    onClick = { connVm.checkStatus() },
                    enabled = !connState.isValidating && (connState.savedUrl.isNotBlank() || connState.inputUrl.isNotBlank()),
                    modifier = Modifier.weight(1f).height(40.dp)
                ) {
                    if (connState.isValidating) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.NetworkCheck, null, Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("Check Status", style = MaterialTheme.typography.labelMedium)
                }

                // Manage Server button
                OutlinedButton(
                    onClick = onManageServer,
                    modifier = Modifier.weight(1f).height(40.dp)
                ) {
                    Icon(Icons.Outlined.Settings, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Manage Server", style = MaterialTheme.typography.labelMedium)
                }
            }

            // Validation message
            if (connState.validationMessage.isNotBlank() && !connState.isValidating) {
                Text(
                    connState.validationMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (connState.isValid == true) MaterialTheme.colorScheme.tertiary
                            else MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun LandscapeHomeContent(
    padding: PaddingValues,
    onStartTryOn: () -> Unit,
    onGallery: () -> Unit,
    connState: ConnectionState,
    connVm: ConnectionViewModel,
    onManageServer: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Your Virtual Fitting Room", style = MaterialTheme.typography.headlineMedium)
            Text("Upload photo + cloth, pick garment, AI generates your look!", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            Button(onClick = onStartTryOn, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Icon(Icons.Default.Checkroom, null); Spacer(Modifier.width(8.dp)); Text("Start Try-On")
            }
            OutlinedButton(onClick = onGallery, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Icon(Icons.Default.PhotoLibrary, null); Spacer(Modifier.width(8.dp)); Text("Gallery")
            }
            ServerStatusCard(connState, connVm, onManageServer)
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
