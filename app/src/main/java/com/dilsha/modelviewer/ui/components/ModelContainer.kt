package com.dilsha.modelviewer.ui.components
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.dilsha.modelviewer.data.ModelItem

@Composable
fun ModelContainer(
    model: ModelItem,
    onToggleInteraction: () -> Unit,
    onToggleLabels: () -> Unit,
    onClose: () -> Unit,
    onTransformChanged: (offsetX: Float, offsetY: Float, scale: Float) -> Unit
) {
    var offsetX by remember { mutableFloatStateOf(model.offsetX) }
    var offsetY by remember { mutableFloatStateOf(model.offsetY) }
    var scale by remember { mutableFloatStateOf(model.scale) }

    var surfaceView by remember { mutableStateOf<ModelSurfaceView?>(null) }

    LaunchedEffect(model.offsetX, model.offsetY, model.scale) {
        offsetX = model.offsetX
        offsetY = model.offsetY
        scale = model.scale
    }

    DisposableEffect(Unit) {
        onDispose {
            surfaceView?.destroy()
        }
    }

    // IMPORTANT: Fixed size instead of fillMaxSize()
    // This solves the gesture stealing problem when models overlap
    Box(
        modifier = Modifier
            .offset { androidx.compose.ui.unit.IntOffset(offsetX.toInt(), offsetY.toInt()) }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .size(320.dp) // Fixed size container
    ) {
        // 3D View + Gesture area
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(model.isInteractionMode) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (model.isInteractionMode) {
                            surfaceView?.onGesture(pan.x, pan.y, zoom)
                        } else {
                            offsetX += pan.x
                            offsetY += pan.y
                            scale = (scale * zoom).coerceIn(0.4f, 3.0f)
                            onTransformChanged(offsetX, offsetY, scale)
                        }
                    }
                }
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                FilamentModelView(
                    assetPath = model.assetPath,
                    isInteractionMode = model.isInteractionMode,
                    showLabels = model.showLabels,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .border(
                            width = 2.dp,
                            color = if (model.isInteractionMode) Color(0xFF4CAF50) else Color.Gray,
                            shape = RoundedCornerShape(12.dp)
                        ),
                    onReady = { surfaceView = it }
                )
                if (model.showLabels && surfaceView != null) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        surfaceView?.labelScreenPositions?.forEach { (text, offset) ->
                            // Draw connector line
                            drawLine(
                                color = Color.White,
                                start = offset,
                                end = Offset(offset.x + 40f, offset.y - 30f),
                                strokeWidth = 2f
                            )

                            // Draw background + text (simplified)
                            // For real text you should use native Canvas or Text composable with absolute positioning
                        }
                    }
                }

            }

            // Control buttons
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = onToggleInteraction) {
                    Icon(
                        imageVector = Icons.Default.TouchApp,
                        contentDescription = "Toggle Interaction",
                        tint = if (model.isInteractionMode) Color(0xFF4CAF50) else Color.White
                    )
                }
                IconButton(onClick = onToggleLabels) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Toggle Labels",
                        tint = if (model.showLabels) Color(0xFF2196F3) else Color.White
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = Color(0xFFFF5252)
                    )
                }
            }
        }
    }
}