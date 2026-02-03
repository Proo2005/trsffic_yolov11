package com.daanidev.yolov11app.ui.camera

import android.Manifest
import android.util.Log
import androidx.camera.core.AspectRatio
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.toColorInt
import com.daanidev.yolov11app.ui.camera.detection.LiveObjectTracker
import com.daanidev.yolov11app.ui.camera.detection.ObjectDetectionAnalyzer
import com.daanidev.yolov11app.ui.camera.detection.YOLOv11Detector
import com.daanidev.yolov11app.ui.camera.model.TrackedObjectCamera
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.launch

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun CameraDetectionScreen(isHelmet: Boolean = false, isLicensePlate: Boolean = false, onBack: () -> Unit) {

    val (model, detectionClasses, colorList) = when {
        isLicensePlate -> {
            Triple(
                "yolo11n_int8_license_plate.tflite", listOf("license_plate"), listOf(
                    android.graphics.Color.GREEN
                )
            )
        }

        isHelmet -> {
            Triple(
                "yolo11n_int8_helmet.tflite", listOf("helmet", "no_helmet"), listOf(
                    android.graphics.Color.GREEN,
                    android.graphics.Color.RED
                )
            )
        }

        else -> {
            Triple(
                "yolo11n_int8.tflite", listOf(
                    "person",
                    "bicycle",
                    "car",
                    "motorcycle",
                    "airplane",
                    "bus",
                    "train",
                    "truck",
                    "boat",
                    "traffic light",
                    "fire hydrant",
                    "stop sign",
                    "parking meter",
                    "bench",
                    "bird",
                    "cat",
                    "dog",
                    "horse",
                    "sheep",
                    "cow",
                    "elephant",
                    "bear",
                    "zebra",
                    "giraffe",
                    "backpack",
                    "umbrella",
                    "handbag",
                    "tie",
                    "suitcase",
                    "frisbee",
                    "skis",
                    "snowboard",
                    "sports ball",
                    "kite",
                    "baseball bat",
                    "baseball glove",
                    "skateboard",
                    "surfboard",
                    "tennis racket",
                    "bottle",
                    "wine glass",
                    "cup",
                    "fork",
                    "knife",
                    "spoon",
                    "bowl",
                    "banana",
                    "apple",
                    "sandwich",
                    "orange",
                    "broccoli",
                    "carrot",
                    "hot dog",
                    "pizza",
                    "donut",
                    "cake",
                    "chair",
                    "couch",
                    "potted plant",
                    "bed",
                    "dining table",
                    "toilet",
                    "tv",
                    "laptop",
                    "mouse",
                    "remote",
                    "keyboard",
                    "cell phone",
                    "microwave",
                    "oven",
                    "toaster",
                    "sink",
                    "refrigerator",
                    "book",
                    "clock",
                    "vase",
                    "scissors",
                    "teddy bear",
                    "hair drier",
                    "toothbrush"
                ), listOf(
                    android.graphics.Color.RED,
                    android.graphics.Color.GREEN,
                    android.graphics.Color.BLUE,
                    android.graphics.Color.YELLOW,
                    android.graphics.Color.MAGENTA,
                    android.graphics.Color.CYAN,
                    "#FFA500".toColorInt(),
                    "#800080".toColorInt(),
                    "#FFC0CB".toColorInt(),
                    "#00FF00".toColorInt()
                )
            )
        }
    }


    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraPermissionState = rememberPermissionState(Manifest.permission.CAMERA)

    var detectedObjects by remember { mutableStateOf<List<TrackedObjectCamera>>(emptyList()) }
    var fps by remember { mutableFloatStateOf(0f) }
    var isDetecting by remember { mutableStateOf(false) }
    var confidenceThreshold by remember { androidx.compose.runtime.mutableFloatStateOf(0.3f) }

// Track actual image dimensions
    var imageSize by remember { mutableStateOf(Size(640f, 640f)) }
    var previewSize by remember { mutableStateOf(Size(0f, 0f)) }

    // FOR POP UP MESSAGES
    var showPopup by remember { mutableStateOf(false) }

    val detector = remember { YOLOv11Detector(context, model, detectionClasses) }
    val tracker = remember { LiveObjectTracker(colorList) }

    val scope = rememberCoroutineScope()

    var lastFrameTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var frameCount by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        onDispose {
            detector.close()
        }
    }
    // Track newly detected objects
    val previousObjects = remember { mutableStateOf<List<String>>(emptyList()) }


    if (cameraPermissionState.status.isGranted) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Camera Preview
            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)

                    cameraProviderFuture.addListener({
                        val cameraProvider = cameraProviderFuture.get()

                        val preview = Preview.Builder()
                            .setTargetAspectRatio(AspectRatio.RATIO_16_9)
                            .build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }

                        val imageAnalyzer = ImageAnalysis.Builder()
                            .setTargetAspectRatio(AspectRatio.RATIO_4_3)
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                            .build()
                            .also { analyzer ->
                                analyzer.setAnalyzer(
                                    ContextCompat.getMainExecutor(ctx),
                                    ObjectDetectionAnalyzer(
                                        detector,
                                        tracker
                                    ) { objects, timestamp, imgSize ->
                                        scope.launch {
                                            detectedObjects = objects
                                            imageSize = imgSize

                                            // Calculate FPS
                                            frameCount++
                                            val currentTime = System.currentTimeMillis()
                                            if (currentTime - lastFrameTime >= 1000) {
                                                fps =
                                                    frameCount / ((currentTime - lastFrameTime) / 1000f)
                                                frameCount = 0
                                                lastFrameTime = currentTime
                                            }
                                            // Show popup if a new object detected
                                            val currentClasses = objects.map { it.className }
                                            if (currentClasses.any { it !in previousObjects.value }) {
                                                showPopup = true
                                                previousObjects.value = currentClasses
                                                // Hide popup after 1.5 seconds
                                                scope.launch {
                                                    kotlinx.coroutines.delay(1500)
                                                    showPopup = false
                                                }
                                            }
                                        }
                                    }
                                )
                            }

                        val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

                        try {
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                cameraSelector,
                                preview,
                                imageAnalyzer
                            )
                            isDetecting = true
                        } catch (exc: Exception) {
                            Log.e("CameraX", "Use case binding failed", exc)
                        }

                    }, ContextCompat.getMainExecutor(ctx))

                    previewView
                },
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { size ->
                        previewSize = Size(size.width.toFloat(), size.height.toFloat())
                    }
            )

            // Detection Overlay
            DetectionOverlay(
                detectedObjects = detectedObjects,
                previewSize = previewSize,
                imageSize = imageSize,
                modifier = Modifier.fillMaxSize()
            )
            Button(
                onClick = onBack,
                modifier = Modifier.padding(16.dp).align(Alignment.TopStart),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Back")
            }

            // Popup for new object detection
            if (showPopup) {
                Card(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xAA000000)),
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(8.dp)
                ) {
                    Text(
                        text = "OBJECT DETECTED",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }



            Row(modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.Top){
                if (isLicensePlate) {
                    // License Plate OCR Panel
                    PlatesOcrPanel(
                        detectedObjects = detectedObjects,
                        modifier = Modifier
                            .padding(16.dp)
                            .weight(0.5f)
                    )
                }
                if(isHelmet){
                    // Safety Compliance Panel
                    SafetyCompliancePanel(
                        detectedObjects = detectedObjects,
                        modifier = Modifier
                            .padding(16.dp)
                            .weight(0.5f)
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                // Stats Panel
                StatsPanel(
                    detectedObjects = detectedObjects,
                    fps = fps,
                    isDetecting = isDetecting,
                    confidenceThreshold = confidenceThreshold,
                    onConfidenceChanged = { confidenceThreshold = it },
                    modifier = Modifier.weight(0.5f)
                )
            }

            // Detection Info Panel
            DetectionInfoPanel(
                detectedObjects = detectedObjects,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp)
            )
        }
    } else {
        // Permission Request Screen
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Default.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(100.dp),
                tint = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(16.dp))

            Text(
                text = "Camera Permission Required",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "This app needs camera access to perform live object detection",
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = { cameraPermissionState.launchPermissionRequest() }
            ) {
                Text("Grant Permission")
            }
        }
    }
}

@Composable
fun DetectionOverlay(
    detectedObjects: List<TrackedObjectCamera>,
    previewSize: Size,
    imageSize: Size,
    modifier: Modifier = Modifier,
    textMeasurer: TextMeasurer = rememberTextMeasurer()
) {
    Canvas(modifier = modifier) {
        val canvasWidth = size.width
        val canvasHeight = size.height

        if (imageSize.width <= 0 || imageSize.height <= 0 || canvasWidth <= 0 || canvasHeight <= 0) return@Canvas

        detectedObjects.forEach { obj ->
            val box = obj.box
            val color = obj.color

            val scaleX = canvasWidth / imageSize.width
            val scaleY = canvasHeight / imageSize.height

            val left = box.left * scaleX
            val top = box.top * scaleY
            val right = box.right * scaleX
            val bottom = box.bottom * scaleY

            val clampedLeft = maxOf(0f, minOf(left, canvasWidth))
            val clampedTop = maxOf(0f, minOf(top, canvasHeight))
            val clampedRight = maxOf(clampedLeft, minOf(right, canvasWidth))
            val clampedBottom = maxOf(clampedTop, minOf(bottom, canvasHeight))

            if (clampedRight > clampedLeft && clampedBottom > clampedTop) {
                // Thicker semi-transparent rectangle with soft shadow
                drawRect(
                    color = Color(color).copy(alpha = 0.6f),
                    topLeft = Offset(clampedLeft, clampedTop),
                    size = Size(clampedRight - clampedLeft, clampedBottom - clampedTop),
                    style = Stroke(width = 3.dp.toPx())
                )

                val label = "${obj.className.replace("_", " ").uppercase()} ${(obj.confidence * 100).toInt()}%"
                val textPadding = 8.dp.toPx()
                val textLayoutResult = textMeasurer.measure(label)

                val labelTop = maxOf(0f, clampedTop - textLayoutResult.size.height - textPadding)
                val labelWidth = textLayoutResult.size.width.toFloat() + textPadding * 2
                val labelHeight = textLayoutResult.size.height.toFloat() + textPadding

                // Rounded label background with subtle transparency
                drawRoundRect(
                    color = Color(color).copy(alpha = 0.8f),
                    topLeft = Offset(clampedLeft, labelTop),
                    size = Size(minOf(labelWidth, canvasWidth - clampedLeft), labelHeight),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )

                drawContext.canvas.nativeCanvas.drawText(
                    label,
                    clampedLeft + textPadding,
                    labelTop + textLayoutResult.size.height + textPadding / 2,
                    android.graphics.Paint().apply {
                        this.color = android.graphics.Color.WHITE
                        textSize = 32f
                        isAntiAlias = true
                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                    }
                )
            }
        }
    }
}

@Composable
fun StatsPanel(
    detectedObjects: List<TrackedObjectCamera>,
    fps: Float,
    isDetecting: Boolean,
    confidenceThreshold: Float,
    onConfidenceChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.padding(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
        ),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(8.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Live Detection Stats",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column {
                    Text("FPS", style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = String.format("%.1f", fps),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (fps > 15) Color.Green else Color.Red,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column {
                    Text("Objects", style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = detectedObjects.size.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (!isDetecting) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "⚠️ Detection Paused",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Red
                )
            }
        }
    }
}

@Composable
fun DetectionInfoPanel(
    detectedObjects: List<TrackedObjectCamera>,
    modifier: Modifier = Modifier
) {
    if (detectedObjects.isNotEmpty()) {
        Card(
            modifier = modifier,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
            ),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(8.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Detected Objects",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(8.dp))

                val groupedObjects = detectedObjects.groupBy { it.className }

                val helmetCount = groupedObjects["helmet"]?.size ?: 0
                val noHelmetCount = groupedObjects["no_helmet"]?.size ?: 0

                if (helmetCount > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("✅ Helmet", style = MaterialTheme.typography.bodyMedium, color = Color.Green, fontWeight = FontWeight.Bold)
                        Text(helmetCount.toString(), style = MaterialTheme.typography.bodyMedium, color = Color.Green, fontWeight = FontWeight.Bold)
                    }
                }

                if (noHelmetCount > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("❌ No Helmet", style = MaterialTheme.typography.bodyMedium, color = Color.Red, fontWeight = FontWeight.Bold)
                        Text(noHelmetCount.toString(), style = MaterialTheme.typography.bodyMedium, color = Color.Red, fontWeight = FontWeight.Bold)
                    }
                }

                groupedObjects.entries.filter { it.key != "helmet" && it.key != "no_helmet" }.take(3)
                    .forEach { (className, objects) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                className.replace("_", " ").replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                objects.size.toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                if (groupedObjects.size > 3) {
                    Text(
                        text = "... and ${groupedObjects.size - 3} more types",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    }
}

@Composable
fun SafetyCompliancePanel(
    detectedObjects: List<TrackedObjectCamera>,
    modifier: Modifier = Modifier
) {
    val helmetCount = detectedObjects.count { it.className == "helmet" }
    val noHelmetCount = detectedObjects.count { it.className == "no_helmet" }
    val totalPersons = helmetCount + noHelmetCount

    if (totalPersons > 0) {
        val complianceRate = (helmetCount.toFloat() / totalPersons) * 100
        val isCompliant = complianceRate >= 100f

        Card(
            modifier = modifier,
            colors = CardDefaults.cardColors(
                containerColor = if (isCompliant) Color(0xFF4CAF50).copy(alpha = 0.85f) else Color(0xFFF44336).copy(alpha = 0.85f)
            ),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(8.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (isCompliant) "✅ SAFE" else "⚠️ UNSAFE",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Text(
                    text = "${complianceRate.toInt()}% Compliance",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Medium
                )

                Text(
                    text = "$helmetCount/$totalPersons wearing helmets",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
fun PlatesOcrPanel(
    detectedObjects: List<TrackedObjectCamera>,
    modifier: Modifier = Modifier
) {
    val plateCount = detectedObjects.count { it.className == "license_plate" }

    if (plateCount > 0) {
        Card(
            modifier = modifier,
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF1E88E5).copy(alpha = 0.85f)
            ),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(8.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "🚗 Plates Detected: $plateCount",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(12.dp))

                detectedObjects.filter { it.className == "license_plate" }
                    .forEachIndexed { index, obj ->
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = "Plate #${index + 1}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = Color.Yellow
                            )
                            Text(
                                text = obj.ocrText ?: "Reading...",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White
                            )
                        }
                    }
            }
        }
    }
}

