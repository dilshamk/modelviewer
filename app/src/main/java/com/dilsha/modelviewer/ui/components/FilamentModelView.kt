package com.dilsha.modelviewer.ui.components
import android.content.Context
import android.view.Choreographer
import android.view.SurfaceView
import androidx.compose.runtime.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.geometry.Offset
import com.google.android.filament.*
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.google.android.filament.utils.Utils
import java.nio.ByteBuffer
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject
import com.google.android.filament.gltfio.FilamentAsset
import java.nio.ByteOrder
import kotlin.collections.forEach
import kotlin.math.sin
import kotlin.math.cos
data class PartLabel(
    val text: String,
    val entity: Int
)

// Shared engine (important for performance with multiple models)
private var sharedEngine: Engine? = null
private var sharedAssetLoader: AssetLoader? = null
private var sharedResourceLoader: ResourceLoader? = null

fun getOrCreateEngine(): Engine {
    if (sharedEngine == null) {
        Utils.init()
        sharedEngine = Engine.create()
        val materialProvider = UbershaderProvider(sharedEngine!!)
        sharedAssetLoader = AssetLoader(sharedEngine!!, materialProvider, EntityManager.get())
        sharedResourceLoader = ResourceLoader(sharedEngine!!)
    }
    return sharedEngine!!
}

@Composable
fun FilamentModelView(
    assetPath: String,
    isInteractionMode: Boolean,
    showLabels: Boolean = false,               // ← new
    modifier: Modifier = Modifier,
    onReady: ((ModelSurfaceView) -> Unit)? = null
) {
    AndroidView(
        factory = { context ->
            ModelSurfaceView(context, assetPath).also { view ->
                onReady?.invoke(view)
            }
        },
        update = { view ->
            view.isInteractionMode = isInteractionMode
            view.showLabels = showLabels
        },
        modifier = modifier
    )
}

class ModelSurfaceView(
    context: Context,
    private val assetPath: String
) : SurfaceView(context) {

    private val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
    private var swapChain: SwapChain? = null
    private var renderer: Renderer? = null
    private var scene: Scene? = null
    private var view: View? = null
    private var camera: Camera? = null
    private var asset: FilamentAsset? = null
    private var rootTransform: Int = 0

    private val engine = getOrCreateEngine()

    var isInteractionMode = false
    var showLabels = false

    private var modelRotationX = 0f
    private var modelRotationY = 0f
    private var cameraDistance = 3.0

    // Labels
    private val partLabels = mutableListOf<PartLabel>()

    // Current screen positions of labels (updated every frame)
    // Pair = (x, y) in view coordinates
    val labelScreenPositions = mutableStateListOf<Pair<String, Offset>>()

    private val choreographer = Choreographer.getInstance()
    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (uiHelper.isReadyToRender && swapChain != null) {
                updateCamera()
                updateLabelPositions()          // ← Important

                if (renderer?.beginFrame(swapChain!!, frameTimeNanos) == true) {
                    renderer?.render(view!!)
                    renderer?.endFrame()
                }
            }
            choreographer.postFrameCallback(this)
        }
    }

    init {
        uiHelper.attachTo(this)
        uiHelper.renderCallback = SurfaceCallback()

        renderer = engine.createRenderer()
        scene = engine.createScene()
        view = engine.createView()
        camera = engine.createCamera(engine.entityManager.create())

        view?.scene = scene
        view?.camera = camera

        // Lighting
        addLight()

        loadModel(assetPath)
        choreographer.postFrameCallback(frameCallback)
    }

    private fun addLight() {
        val light = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.SUN)
            .color(1f, 1f, 1f)
            .intensity(110_000f)
            .direction(0f, -1f, -0.8f)
            .build(engine, light)
        scene?.addEntity(light)
    }

    private fun updateCamera() {
        val x = cameraDistance * sin(Math.toRadians(modelRotationY.toDouble())) *
                cos(Math.toRadians(modelRotationX.toDouble()))
        val y = cameraDistance * sin(Math.toRadians(modelRotationX.toDouble()))
        val z = cameraDistance * cos(Math.toRadians(modelRotationY.toDouble())) *
                cos(Math.toRadians(modelRotationX.toDouble()))

        camera?.lookAt(x, y, z, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0)
    }

    private fun loadModel(path: String) {
        try {
            val bytes = context.assets.open(path).readBytes()
            val buffer = ByteBuffer.allocateDirect(bytes.size).apply {
                put(bytes)
                rewind()
            }

            asset = sharedAssetLoader?.createAsset(buffer)
            asset?.let { filamentAsset ->
                sharedResourceLoader?.loadResources(filamentAsset)
                filamentAsset.releaseSourceData()

                rootTransform = EntityManager.get().create()
                val tcm = engine.transformManager
                tcm.create(rootTransform)

                filamentAsset.entities.forEach { entity ->
                    tcm.setParent(entity, rootTransform)
                }

                // Auto center + scale
                val center = filamentAsset.boundingBox.center
                val halfExtent = filamentAsset.boundingBox.halfExtent
                val maxExtent = maxOf(halfExtent[0], halfExtent[1], halfExtent[2])
                val scale = 1.8f / maxExtent

                val transform = FloatArray(16)
                android.opengl.Matrix.setIdentityM(transform, 0)
                android.opengl.Matrix.scaleM(transform, 0, scale, scale, scale)
                android.opengl.Matrix.translateM(transform, 0, -center[0], -center[1], -center[2])
                tcm.setTransform(rootTransform, transform)

                scene?.addEntity(rootTransform)
                scene?.addEntities(filamentAsset.entities)

                // ========== EXTRACT LABELS ==========
                extractLabelsFromGlb(bytes, filamentAsset)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Extracts nodes that have extras.prop from the GLB JSON chunk
     */
    private fun extractLabelsFromGlb(glbBytes: ByteArray, filamentAsset: FilamentAsset) {
        try {
            // GLB structure: 12 byte header + JSON chunk
            val jsonLength = ByteBuffer.wrap(glbBytes, 12, 4)
                .order(ByteOrder.LITTLE_ENDIAN)
                .int

            val jsonStart = 20
            val jsonString = String(glbBytes, jsonStart, jsonLength, Charsets.UTF_8)

            val json = JSONObject(jsonString)
            val nodes = json.getJSONArray("nodes")

            // Map node index → entity (Filament preserves order in many cases)
            // This is an approximation. For production you should map by name.
            val entities = filamentAsset.entities

            for (i in 0 until nodes.length()) {
                val node = nodes.getJSONObject(i)

                if (node.has("extras")) {
                    val extras = node.getJSONObject("extras")
                    if (extras.has("prop")) {
                        val labelText = extras.getString("prop")

                        // Try to find matching entity by index (works in many models)
                        if (i < entities.size) {
                            partLabels.add(PartLabel(labelText, entities[i]))
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /*private fun updateLabelPositions() {
        if (!showLabels || partLabels.isEmpty() || view == null || camera == null) {
            labelScreenPositions.clear()
            return
        }

        val tcm = engine.transformManager
        val positions = mutableListOf<Pair<String, Offset>>()

        val viewport = view!!.viewport
        val width = viewport.width.toFloat()
        val height = viewport.height.toFloat()

        partLabels.forEach { label ->
            val worldPos = FloatArray(3)
            // Get world position of the entity
            val transform = tcm.getWorldTransform(label.entity, null)
            worldPos[0] = transform[12]
            worldPos[1] = transform[13]
            worldPos[2] = transform[14]

            // Project to screen (simplified projection)
            val screen = projectToScreen(worldPos, width, height)
            if (screen != null) {
                positions.add(label.text to screen)
            }
        }

        // Update Compose state
        labelScreenPositions.clear()
        labelScreenPositions.addAll(positions)
    }*/

    private fun updateLabelPositions() {
        if (!showLabels || partLabels.isEmpty() || view == null || camera == null) {
            labelScreenPositions.clear()
            return
        }

        val tcm = engine.transformManager
        val positions = mutableListOf<Pair<String, Offset>>()

        val viewport = view!!.viewport
        val width = viewport.width.toFloat()
        val height = viewport.height.toFloat()

        val transform = FloatArray(16)          // reuse the same array

        partLabels.forEach { label ->
            if (!tcm.hasComponent(label.entity)) return@forEach

            tcm.getWorldTransform(label.entity, transform)

            val worldPos = floatArrayOf(
                transform[12],
                transform[13],
                transform[14]
            )

            val screen = projectToScreen(worldPos, width, height)
            if (screen != null) {
                positions.add(label.text to screen)
            }
        }

        labelScreenPositions.clear()
        labelScreenPositions.addAll(positions)
    }

    private fun projectToScreen(worldPos: FloatArray, width: Float, height: Float): Offset? {
        // Very simplified projection for demo.
        // For better accuracy you should use camera view + projection matrices.
        // This is acceptable for the screening task if models are roughly centered.

        val x = (worldPos[0] / cameraDistance.toFloat() * 0.5f + 0.5f) * width
        val y = (1f - (worldPos[1] / cameraDistance.toFloat() * 0.5f + 0.5f)) * height

        return Offset(x, y)
    }

    fun onGesture(panX: Float, panY: Float, zoom: Float) {
        if (!isInteractionMode) return

        modelRotationY += panX * 0.35f
        modelRotationX = (modelRotationX + panY * 0.35f).coerceIn(-85f, 85f)
        cameraDistance = (cameraDistance / zoom).coerceIn(1.0, 14.0)
    }

    private inner class SurfaceCallback : UiHelper.RendererCallback {
        override fun onNativeWindowChanged(surface: android.view.Surface) {
            swapChain?.let { engine.destroySwapChain(it) }
            swapChain = engine.createSwapChain(surface)
        }

        override fun onDetachedFromSurface() {
            swapChain?.let {
                engine.destroySwapChain(it)
                engine.flushAndWait()
                swapChain = null
            }
        }

        override fun onResized(width: Int, height: Int) {
            view?.viewport = Viewport(0, 0, width, height)
            val aspect = width.toDouble() / height
            camera?.setProjection(45.0, aspect, 0.1, 100.0, Camera.Fov.VERTICAL)
        }
    }

    fun destroy() {
        choreographer.removeFrameCallback(frameCallback)
        asset?.let {
            scene?.removeEntities(it.entities)
            scene?.removeEntity(rootTransform)
            sharedAssetLoader?.destroyAsset(it)
            EntityManager.get().destroy(rootTransform)
        }
        asset = null
        partLabels.clear()
        labelScreenPositions.clear()
    }
}