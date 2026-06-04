package com.styleme.app.presentation.connection

import android.content.res.Configuration
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectionScreen(
    onConnected: () -> Unit,
    onBack: (() -> Unit)? = null,
    viewModel: ConnectionViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    LaunchedEffect(state.isConnected, state.useHfOnly) {
        if (state.isConnected || state.useHfOnly) {
            kotlinx.coroutines.delay(if (state.isConnected) 800 else 0)
            onConnected()
        }
    }

    Scaffold(
        topBar = {
            if (onBack != null) {
                TopAppBar(
                    title = { Text("Server Setup") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        }
    ) { padding ->
        if (isLandscape) {
            LandscapeConnectionContent(padding, state, viewModel)
        } else {
            PortraitConnectionContent(padding, state, viewModel)
        }
    }
}

@Composable
private fun PortraitConnectionContent(
    padding: PaddingValues,
    state: ConnectionState,
    viewModel: ConnectionViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(32.dp))

        // Logo and title
        Icon(
            Icons.Outlined.Link,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Text("Connect to Server", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Enter your Colab ngrok URL to enable unlimited AI try-ons",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )

        Spacer(modifier = Modifier.height(8.dp))

        // URL input card
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(2.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedTextField(
                    value = state.inputUrl,
                    onValueChange = { viewModel.updateInputUrl(it) },
                    label = { Text("Server URL") },
                    placeholder = { Text("https://abc123.ngrok-free.app") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !state.isValidating,
                    leadingIcon = { Icon(Icons.Outlined.Language, null) },
                    isError = state.isValid == false
                )

                // Validation message
                if (state.validationMessage.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when {
                            state.isValidating -> {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text(state.validationMessage, style = MaterialTheme.typography.bodySmall)
                            }
                            state.isValid == true -> {
                                Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Text(state.validationMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            state.isValid == false -> {
                                Icon(Icons.Default.Error, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                Text(state.validationMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                // Connect button
                Button(
                    onClick = { viewModel.connect() },
                    enabled = !state.isValidating && state.inputUrl.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    if (state.isValidating) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(if (state.isValidating) "Connecting..." else "Connect")
                }
            }
        }

        // Instructions
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("How to get the URL:", style = MaterialTheme.typography.titleSmall)
                Text(
                    "1. Open the Colab notebook link\n" +
                    "2. Click Runtime → Run All\n" +
                    "3. Wait for the ngrok URL to appear\n" +
                    "4. Copy and paste it above",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f, fill = false))

        // Skip button
        TextButton(
            onClick = { viewModel.skipToHfOnly() },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Skip — Use Hugging Face Spaces only (limited)")
        }
    }
}

@Composable
private fun LandscapeConnectionContent(
    padding: PaddingValues,
    state: ConnectionState,
    viewModel: ConnectionViewModel
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Left: Info
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Outlined.Link, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
            Text("Connect to Server", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Enter your Colab ngrok URL to enable unlimited AI try-ons with CatV2TON, IDM-VTON, and CatVTON models.",
                style = MaterialTheme.typography.bodyMedium
            )
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("How to get the URL:", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "1. Open Colab notebook\n2. Runtime → Run All\n3. Copy the ngrok URL\n4. Paste it here",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        // Right: Input
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = state.inputUrl,
                onValueChange = { viewModel.updateInputUrl(it) },
                label = { Text("Server URL") },
                placeholder = { Text("https://abc123.ngrok-free.app") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !state.isValidating,
                leadingIcon = { Icon(Icons.Outlined.Language, null) },
                isError = state.isValid == false
            )

            if (state.validationMessage.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.isValidating) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    else if (state.isValid == true) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    else Icon(Icons.Default.Error, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Text(state.validationMessage, style = MaterialTheme.typography.bodySmall)
                }
            }

            Button(
                onClick = { viewModel.connect() },
                enabled = !state.isValidating && state.inputUrl.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                if (state.isValidating) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (state.isValidating) "Connecting..." else "Connect")
            }

            TextButton(onClick = { viewModel.skipToHfOnly() }, modifier = Modifier.fillMaxWidth()) {
                Text("Skip — Use HF Spaces only (limited)")
            }
        }
    }
}
