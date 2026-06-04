package com.styleme.app.presentation.result

import android.content.res.Configuration
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.styleme.app.presentation.common.ErrorContent
import com.styleme.app.presentation.common.LoadingContent
import com.styleme.app.presentation.common.StyleMeTopBar
import java.io.File

@Composable
fun ResultScreen(
    personUri: String,
    clothUri: String,
    designName: String,
    designDescription: String,
    clothType: String,
    onTryAgain: () -> Unit,
    onGoHome: () -> Unit,
    onBack: () -> Unit,
    viewModel: ResultViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    LaunchedEffect(personUri, clothUri, designName) {
        viewModel.generate(personUri, clothUri, designName, designDescription, clothType)
    }

    Scaffold(
        topBar = {
            StyleMeTopBar(
                title = "Your Style",
                subtitle = designName,
                onBack = onBack
            )
        }
    ) { padding ->
        when {
            state.isLoading -> {
                LoadingContent(
                    message = "Generating your look with $designName...",
                    modifier = Modifier.padding(padding)
                )
            }
            state.error != null -> {
                ErrorContent(
                    message = state.error!!,
                    onRetry = { viewModel.generate(personUri, clothUri, designName, designDescription, clothType) },
                    modifier = Modifier.padding(padding)
                )
            }
            state.result != null -> {
                if (isLandscape) {
                    LandscapeResultContent(state, viewModel, onTryAgain, onGoHome, padding)
                } else {
                    PortraitResultContent(state, viewModel, onTryAgain, onGoHome, padding)
                }
            }
        }
    }
}

@Composable
private fun PortraitResultContent(
    state: ResultState,
    viewModel: ResultViewModel,
    onTryAgain: () -> Unit,
    onGoHome: () -> Unit,
    padding: PaddingValues
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Result image
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(450.dp),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(4.dp)
        ) {
            val file = File(state.result!!.resultImageUri)
            AsyncImage(
                model = file,
                contentDescription = "Generated try-on result",
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop
            )
        }

        // Info card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Design: ${state.result!!.designName}",
                    style = MaterialTheme.typography.titleMedium
                )
                if (state.isSaved) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Saved to gallery", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Action buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = { viewModel.saveResult() },
                enabled = !state.isSaved,
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Icon(Icons.Default.Bookmark, null)
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (state.isSaved) "Saved" else "Save")
            }
            OutlinedButton(
                onClick = onTryAgain,
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Icon(Icons.Default.Refresh, null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Try Again")
            }
        }

        OutlinedButton(
            onClick = onGoHome,
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Icon(Icons.Default.Home, null)
            Spacer(modifier = Modifier.width(4.dp))
            Text("Back to Home")
        }
    }
}

@Composable
private fun LandscapeResultContent(
    state: ResultState,
    viewModel: ResultViewModel,
    onTryAgain: () -> Unit,
    onGoHome: () -> Unit,
    padding: PaddingValues
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            shape = RoundedCornerShape(16.dp)
        ) {
            val file = File(state.result!!.resultImageUri)
            AsyncImage(
                model = file,
                contentDescription = "Result",
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Design: ${state.result!!.designName}", style = MaterialTheme.typography.titleMedium)
                    if (state.isSaved) {
                        Text("Saved to gallery", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Button(
                onClick = { viewModel.saveResult() },
                enabled = !state.isSaved,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Default.Bookmark, null)
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (state.isSaved) "Saved" else "Save to Gallery")
            }
            OutlinedButton(
                onClick = onTryAgain,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Try Another Design")
            }
            OutlinedButton(
                onClick = onGoHome,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Back to Home")
            }
        }
    }
}
