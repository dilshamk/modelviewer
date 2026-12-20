package com.dilsha.modelviewer.data

import java.util.UUID

data class ModelItem(
    val id: String = UUID.randomUUID().toString(),
    val assetPath: String,               // e.g. "models/Bulb.glb"
    val displayName: String,
    val isInteractionMode: Boolean = false,
    val showLabels: Boolean = false,
    // Position & scale of the container (Normal mode)
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1f
)