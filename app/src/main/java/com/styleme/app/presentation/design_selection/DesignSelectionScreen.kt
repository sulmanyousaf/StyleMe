package com.styleme.app.presentation.design_selection

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.styleme.app.domain.model.ClothDesign
import com.styleme.app.domain.model.Gender
import com.styleme.app.presentation.common.StyleMeTopBar

@Composable
fun DesignSelectionScreen(
    initialGender: String,
    onDesignSelected: (ClothDesign) -> Unit,
    onBack: () -> Unit,
    viewModel: DesignSelectionViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    LaunchedEffect(Unit) {
        viewModel.selectGender(if (initialGender == "FEMALE") Gender.FEMALE else Gender.MALE)
    }

    Scaffold(
        topBar = {
            StyleMeTopBar(
                title = "Choose Garment",
                subtitle = "Select a clothing style from the list below",
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Gender tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = state.gender == Gender.MALE,
                    onClick = { viewModel.selectGender(Gender.MALE) },
                    label = { Text("Men's Collection (${state.designs.size})") },
                    leadingIcon = {
                        if (state.gender == Gender.MALE) Icon(Icons.Default.Check, null, Modifier.size(18.dp))
                    }
                )
                FilterChip(
                    selected = state.gender == Gender.FEMALE,
                    onClick = { viewModel.selectGender(Gender.FEMALE) },
                    label = { Text("Women's Collection (${state.designs.size})") },
                    leadingIcon = {
                        if (state.gender == Gender.FEMALE) Icon(Icons.Default.Check, null, Modifier.size(18.dp))
                    }
                )
            }

            // Design grid
            val columns = if (isLandscape) 4 else 2
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.designs) { design ->
                    DesignCard(
                        design = design,
                        isSelected = state.selectedDesign?.id == design.id,
                        onClick = { viewModel.selectDesign(design) }
                    )
                }
            }

            // Generate button
            if (state.selectedDesign != null) {
                Button(
                    onClick = { state.selectedDesign?.let { onDesignSelected(it) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .height(56.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generate Try-On with ${state.selectedDesign!!.name}", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun DesignCard(
    design: ClothDesign,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val borderColor by animateColorAsState(
        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        label = "border"
    )
    val containerColor by animateColorAsState(
        if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        label = "container"
    )

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = borderColor
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isSelected) 4.dp else 1.dp
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = getDesignIcon(design.iconName),
                contentDescription = design.name,
                modifier = Modifier.size(40.dp),
                tint = if (isSelected) MaterialTheme.colorScheme.primary
                       else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
            Text(
                text = design.name,
                style = MaterialTheme.typography.titleSmall,
                color = if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = design.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                maxLines = 2
            )
            // Cloth type badge
            SuggestionChip(
                onClick = {},
                label = {
                    Text(
                        text = when (design.clothType) {
                            "upper" -> "Upper Body"
                            "lower" -> "Lower Body"
                            "overall" -> "Full Body"
                            "inner" -> "Inner Wear"
                            "outer" -> "Outer Wear"
                            else -> design.clothType
                        },
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                modifier = Modifier.height(28.dp),
                shape = RoundedCornerShape(12.dp)
            )
        }
    }
}

private fun getDesignIcon(iconName: String): ImageVector {
    return when (iconName) {
        "tune" -> Icons.Outlined.Tune
        "checkroom" -> Icons.Outlined.Checkroom
        "auto_awesome" -> Icons.Outlined.AutoAwesome
        else -> Icons.Outlined.Checkroom
    }
}
