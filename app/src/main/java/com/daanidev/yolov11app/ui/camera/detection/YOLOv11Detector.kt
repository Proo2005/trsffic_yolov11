package com.daanidev.yolov11app.ui.camera.detection

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import android.util.Log
import com.daanidev.yolov11app.ui.camera.model.DetectionCamera
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import androidx.core.graphics.scale
import androidx.core.graphics.createBitmap

class YOLOv11Detector(private val context: Context,model: String,private val detectionClasses:List<String>) {
    private var interpreter: Interpreter? = null
    private var inputImageWidth = 640
    private var inputImageHeight = 640
    private var isModelQuantized = false
    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    init {
        try {
            val modelFile = loadModelFile(model)
            val options = Interpreter.Options().apply {
                setNumThreads(4)
            }
            interpreter = Interpreter(modelFile, options)

            val inputShape = interpreter!!.getInputTensor(0).shape()
            inputImageHeight = inputShape[1]
            inputImageWidth = inputShape[2]

            isModelQuantized = interpreter!!.getInputTensor(0).dataType() == org.tensorflow.lite.DataType.UINT8
            Log.d("YOLODetector", "Model loaded: ${inputImageWidth}x${inputImageHeight}, Quantized: $isModelQuantized")
        } catch (e: Exception) {
            Log.e("YOLODetector", "Error loading model: ${e.message}")
        }
    }

    private fun loadModelFile(filename: String): MappedByteBuffer {
        val assetFileDescriptor = context.assets.openFd(filename)
        val inputStream = FileInputStream(assetFileDescriptor.fileDescriptor)
        val fileChannel = inputStream.channel
        val startOffset = assetFileDescriptor.startOffset
        val declaredLength = assetFileDescriptor.declaredLength
        return fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength)
    }

    private fun preprocessImage(bitmap: Bitmap): Pair<ByteBuffer, Triple<Float, Float, Float>> {
        val originalWidth = bitmap.width
        val originalHeight = bitmap.height

        // Calculate scale to maintain aspect ratio
        val scale = minOf(
            inputImageWidth.toFloat() / originalWidth,
            inputImageHeight.toFloat() / originalHeight
        )

        val newWidth = (originalWidth * scale).toInt()
        val newHeight = (originalHeight * scale).toInt()

        // Resize image
        val resizedBitmap = bitmap.scale(newWidth, newHeight, false)

        // Create padded image
        val paddedBitmap = createBitmap(inputImageWidth, inputImageHeight)
        val canvas = Canvas(paddedBitmap)
        canvas.drawColor(android.graphics.Color.rgb(114, 114, 114)) // Gray padding

        val startX = (inputImageWidth - newWidth) / 2f
        val startY = (inputImageHeight - newHeight) / 2f

        canvas.drawBitmap(resizedBitmap, startX, startY, null)

        // Convert to ByteBuffer
        val byteBuffer = ByteBuffer.allocateDirect(
            if (isModelQuantized) inputImageWidth * inputImageHeight * 3
            else inputImageWidth * inputImageHeight * 3 * 4
        )
        byteBuffer.order(ByteOrder.nativeOrder())

        val intValues = IntArray(inputImageWidth * inputImageHeight)
        paddedBitmap.getPixels(intValues, 0, inputImageWidth, 0, 0, inputImageWidth, inputImageHeight)

        for (pixelValue in intValues) {
            val r = (pixelValue shr 16) and 0xFF
            val g = (pixelValue shr 8) and 0xFF
            val b = pixelValue and 0xFF

            if (isModelQuantized) {
                byteBuffer.put(r.toByte())
                byteBuffer.put(g.toByte())
                byteBuffer.put(b.toByte())
            } else {
                byteBuffer.putFloat(r / 255.0f)
                byteBuffer.putFloat(g / 255.0f)
                byteBuffer.putFloat(b / 255.0f)
            }
        }

        return Pair(byteBuffer, Triple(scale, startX, startY))
    }

    fun detectObjects(bitmap: Bitmap,confidenceThreshold: Float = 0.25f): List<DetectionCamera> {
        val interpreter = this.interpreter ?: return emptyList()

        try {
            val (inputBuffer, scaleInfo) = preprocessImage(bitmap)
            val (scale, padX, padY) = scaleInfo

            // Get output tensor info
            val outputTensor = interpreter.getOutputTensor(0)
            val outputShape = outputTensor.shape() // e.g. [1, 84, 8400]
            val numElements = outputShape.reduce { a, b -> a * b }

            // Allocate buffer for UINT8 output
            val outputBuffer = ByteBuffer.allocateDirect(numElements)
            outputBuffer.order(ByteOrder.nativeOrder())

            // Run inference
            interpreter.run(inputBuffer, outputBuffer)
            outputBuffer.rewind()

            // Quantization params
            val quantParams = outputTensor.quantizationParams()
            val scaleQ = quantParams.scale
            val zeroPointQ = quantParams.zeroPoint

            // Convert to float array [84][8400]
            val outputArray = Array(outputShape[1]) { FloatArray(outputShape[2]) }
            for (c in 0 until outputShape[1]) {
                for (i in 0 until outputShape[2]) {
                    val quantized = outputBuffer.get().toInt() and 0xFF
                    val dequantized = (quantized - zeroPointQ) * scaleQ
                    outputArray[c][i] = dequantized
                }
            }

            val detections = mutableListOf<DetectionCamera>()

            // Process detections
            for (i in 0 until outputShape[2]) {
                val xCenter = outputArray[0][i]
                val yCenter = outputArray[1][i]
                val width = outputArray[2][i]
                val height = outputArray[3][i]

                // Find best class
                var maxConfidence = 0f
                var maxClassIndex = 0
                for (j in 4 until outputShape[1]) {
                    val classConfidence = outputArray[j][i]
                    if (classConfidence > maxConfidence) {
                        maxConfidence = classConfidence
                        maxClassIndex = j - 4
                    }
                }

                if (maxConfidence >= confidenceThreshold) {
                    val x1 = (xCenter - width / 2) * inputImageWidth
                    val y1 = (yCenter - height / 2) * inputImageHeight
                    val w = width * inputImageWidth
                    val h = height * inputImageHeight

                    val originalX = (x1 - padX) / scale
                    val originalY = (y1 - padY) / scale
                    val originalW = w / scale
                    val originalH = h / scale

                    val clampedX = maxOf(0f, minOf(originalX, bitmap.width.toFloat()))
                    val clampedY = maxOf(0f, minOf(originalY, bitmap.height.toFloat()))
                    val clampedW = minOf(originalW, bitmap.width - clampedX)
                    val clampedH = minOf(originalH, bitmap.height - clampedY)

                    if (clampedW > 10 && clampedH > 10) {
                        val className = if (maxClassIndex < detectionClasses.size) {
                            detectionClasses[maxClassIndex]
                        } else "Unknown"

                        detections.add(
                            DetectionCamera(
                                box = RectF(clampedX, clampedY, clampedX + clampedW, clampedY + clampedH),
                                confidence = maxConfidence,
                                classIndex = maxClassIndex,
                                className = className
                            )
                        )
                    }
                }
            }

            return applyNMS(detections, confidenceThreshold, 0.45f)

        } catch (e: Exception) {
            Log.e("YOLODetector", "Error during detection: ${e.message}", e)
            return emptyList()
        }
    }

    private fun applyNMS(detections: List<DetectionCamera>, scoreThreshold: Float, iouThreshold: Float): List<DetectionCamera> {
        val filteredDetections = detections.filter { it.confidence >= scoreThreshold }
            .sortedByDescending { it.confidence }

        val result = mutableListOf<DetectionCamera>()
        val suppressed = BooleanArray(filteredDetections.size) { false }

        for (i in filteredDetections.indices) {
            if (suppressed[i]) continue

            result.add(filteredDetections[i])

            for (j in i + 1 until filteredDetections.size) {
                if (suppressed[j]) continue

                val iou = calculateIoU(filteredDetections[i].box, filteredDetections[j].box)
                if (iou > iouThreshold) {
                    suppressed[j] = true
                }
            }
        }

        return result
    }

    private fun calculateIoU(box1: RectF, box2: RectF): Float {
        val intersectionLeft = maxOf(box1.left, box2.left)
        val intersectionTop = maxOf(box1.top, box2.top)
        val intersectionRight = minOf(box1.right, box2.right)
        val intersectionBottom = minOf(box1.bottom, box2.bottom)

        if (intersectionRight <= intersectionLeft || intersectionBottom <= intersectionTop) {
            return 0f
        }

        val intersectionArea = (intersectionRight - intersectionLeft) * (intersectionBottom - intersectionTop)
        val box1Area = box1.width() * box1.height()
        val box2Area = box2.width() * box2.height()
        val unionArea = box1Area + box2Area - intersectionArea

        return if (unionArea > 0) intersectionArea / unionArea else 0f
    }

    fun close() {
        interpreter?.close()
        cameraExecutor.shutdown()
    }
}