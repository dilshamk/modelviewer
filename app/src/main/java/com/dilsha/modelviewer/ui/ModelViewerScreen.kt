package com.dilsha.modelviewer.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

import com.dilsha.modelviewer.data.ModelItem
import com.dilsha.modelviewer.ui.components.ModelContainer

@Composable
fun ModelViewerScreen(
    viewModel: ModelViewerViewModel = viewModel()
) {
    var showMenu by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {

        // All active model containers
        viewModel.activeModels.forEach { model ->
            key(model.id) {
                ModelContainer(
                    model = model,
                    onToggleInteraction = {
                        viewModel.toggleInteractionMode(model.id)
                    },
                    onToggleLabels = {
                        viewModel.toggleLabels(model.id)
                    },
                    onClose = {
                        viewModel.removeModel(model.id)
                    },
                    onTransformChanged = { x, y, scale ->
                        viewModel.updateTransform(
                            model.id,
                            x,
                            y,
                            scale
                        )
                    }
                )
            }
        }

        // Add Model FAB
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
        ) {
            FloatingActionButton(
                onClick = { showMenu = true }
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = "Add model"
                )
            }

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false }
            ) {
                viewModel.availableModels.forEach { model ->
                    DropdownMenuItem(
                        text = { Text(model.displayName) },
                        onClick = {
                            viewModel.addModel(model)
                            showMenu = false
                        }
                    )
                }
            }
        }
    }
}
