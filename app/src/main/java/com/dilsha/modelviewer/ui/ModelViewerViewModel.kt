package com.dilsha.modelviewer.ui

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.lifecycle.ViewModel
import java.util.UUID
import com.dilsha.modelviewer.data.ModelItem
// ---------- Data class ----------
data class ModelItem(
    val id: String = "",
    val assetPath: String,
    val displayName: String,
    val isInteractionMode: Boolean = false,
    val showLabels: Boolean = false,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1f
)

// ---------- ViewModel ----------
class ModelViewerViewModel : ViewModel() {

    val availableModels = listOf(
        ModelItem(assetPath = "models/Bulb.glb", displayName = "Bulb"),
        ModelItem(assetPath = "models/Fiagena.glb", displayName = "Fiagena"),
        ModelItem(assetPath = "models/Lungs.glb", displayName = "Lungs"),
        ModelItem(assetPath = "models/Microscope.glb", displayName = "Microscope"),
        ModelItem(assetPath = "models/solarsystem.glb", displayName = "Solar System")
    )

    private val _activeModels = mutableStateListOf<ModelItem>()
    val activeModels: SnapshotStateList<ModelItem> = _activeModels

    fun addModel(model: ModelItem) {
        _activeModels.add(
            model.copy(
                id = UUID.randomUUID().toString(),
                isInteractionMode = false,
                showLabels = false,
                offsetX = 0f,
                offsetY = 0f,
                scale = 1f
            )
        )
    }

    fun removeModel(id: String) {
        _activeModels.removeAll { it.id == id }
    }

    fun toggleInteractionMode(id: String) {
        val index = _activeModels.indexOfFirst { it.id == id }
        if (index != -1) {
            val current = _activeModels[index]
            _activeModels[index] = current.copy(isInteractionMode = !current.isInteractionMode)
        }
    }

    fun toggleLabels(id: String) {
        val index = _activeModels.indexOfFirst { it.id == id }
        if (index != -1) {
            val current = _activeModels[index]
            _activeModels[index] = current.copy(showLabels = !current.showLabels)
        }
    }

    fun updateTransform(id: String, offsetX: Float, offsetY: Float, scale: Float) {
        val index = _activeModels.indexOfFirst { it.id == id }
        if (index != -1) {
            val current = _activeModels[index]
            _activeModels[index] = current.copy(
                offsetX = offsetX,
                offsetY = offsetY,
                scale = scale.coerceIn(0.4f, 3.0f)
            )
        }
    }
}