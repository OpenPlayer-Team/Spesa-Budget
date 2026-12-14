package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.GroceryColors
import com.example.ui.theme.liquidGlass
import com.example.util.ImageEncoder
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

enum class CameraCaptureMode {
    PHOTO_AI,
    BARCODE
}

@OptIn(ExperimentalGetImage::class)
@Composable
fun CameraCaptureDialog(
    onDismiss: () -> Unit,
    onPhotoCaptured: (String) -> Unit,
    onBarcodeScanned: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        if (!hasCameraPermission) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(56.dp)
                    )
                    Text(
                        text = "Permesso fotocamera necessario",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Consenti l'accesso alla fotocamera per fotografare prodotti, scontrini o codici a barre.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = onDismiss, shape = GroceryColors.ButtonCorner) {
                            Text("Chiudi")
                        }
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            shape = GroceryColors.ButtonCorner
                        ) {
                            Text("Consenti")
                        }
                    }
                }
            }
            return@Dialog
        }

        val cameraGlassState = rememberHazeState()
        val previewView = remember {
            PreviewView(context).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
        }

        var mode by remember { mutableStateOf(CameraCaptureMode.PHOTO_AI) }
        var camera by remember { mutableStateOf<Camera?>(null) }
        var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
        var flashMode by remember { mutableIntStateOf(ImageCapture.FLASH_MODE_AUTO) }
        var hasFlash by remember { mutableStateOf(false) }
        var zoomRatio by remember { mutableFloatStateOf(1f) }
        var minZoom by remember { mutableFloatStateOf(1f) }
        var maxZoom by remember { mutableFloatStateOf(4f) }
        var isCapturing by remember { mutableStateOf(false) }
        var barcodeHandled by remember { mutableStateOf(false) }

        var focusOffset by remember { mutableStateOf<Offset?>(null) }
        val focusAlpha = remember { Animatable(0f) }

        val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
        val barcodeScanner = remember {
            val options = BarcodeScannerOptions.Builder()
                .setBarcodeFormats(
                    Barcode.FORMAT_EAN_13,
                    Barcode.FORMAT_EAN_8,
                    Barcode.FORMAT_UPC_A,
                    Barcode.FORMAT_UPC_E,
                    Barcode.FORMAT_CODE_128
                )
                .build()
            BarcodeScanning.getClient(options)
        }

        DisposableEffect(Unit) {
            onDispose {
                analysisExecutor.shutdown()
                barcodeScanner.close()
            }
        }

        DisposableEffect(lifecycleOwner, mode) {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            val mainExecutor = ContextCompat.getMainExecutor(context)
            var provider: ProcessCameraProvider? = null
            barcodeHandled = false

            val listener = Runnable {
                try {
                    provider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setFlashMode(flashMode)
                        .build()

                    provider?.unbindAll()
                    val boundCamera = if (mode == CameraCaptureMode.BARCODE) {
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                        analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                            val mediaImage = imageProxy.image
                            if (mediaImage != null && !barcodeHandled) {
                                val inputImage = InputImage.fromMediaImage(
                                    mediaImage,
                                    imageProxy.imageInfo.rotationDegrees
                                )
                                barcodeScanner.process(inputImage)
                                    .addOnSuccessListener { barcodes ->
                                        val code = barcodes.firstOrNull()?.rawValue?.trim()
                                        if (!code.isNullOrBlank() && !barcodeHandled) {
                                            barcodeHandled = true
                                            mainExecutor.execute {
                                                onBarcodeScanned(code)
                                            }
                                        }
                                    }
                                    .addOnCompleteListener {
                                        imageProxy.close()
                                    }
                            } else {
                                imageProxy.close()
                            }
                        }
                        provider?.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analysis
                        )
                    } else {
                        provider?.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            capture
                        )
                    }

                    camera = boundCamera
                    imageCapture = capture
                    val zoomState = boundCamera?.cameraInfo?.zoomState?.value
                    if (zoomState != null) {
                        minZoom = zoomState.minZoomRatio
                        maxZoom = zoomState.maxZoomRatio.coerceAtLeast(minZoom + 0.1f)
                        zoomRatio = zoomState.zoomRatio
                    }
                    hasFlash = boundCamera?.cameraInfo?.hasFlashUnit() == true
                    if (!hasFlash) {
                        flashMode = ImageCapture.FLASH_MODE_OFF
                        capture.flashMode = ImageCapture.FLASH_MODE_OFF
                    }
                } catch (_: Exception) {
                    // Graceful camera recovery
                }
            }
            cameraProviderFuture.addListener(listener, mainExecutor)

            onDispose {
                provider?.unbindAll()
            }
        }

        LaunchedEffect(focusOffset) {
            if (focusOffset != null) {
                focusAlpha.snapTo(1f)
                focusAlpha.animateTo(0f, animationSpec = tween(durationMillis = 900))
                focusOffset = null
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(cameraGlassState)
                    .pointerInput(Unit) {
                        detectTransformGestures { _, _, zoom, _ ->
                            val currentCam = camera ?: return@detectTransformGestures
                            val nextZoom = (zoomRatio * zoom).coerceIn(minZoom, maxZoom)
                            zoomRatio = nextZoom
                            currentCam.cameraControl.setZoomRatio(nextZoom)
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val currentCam = camera ?: return@detectTapGestures
                            focusOffset = offset
                            val factory = previewView.meteringPointFactory
                            val point = factory.createPoint(offset.x, offset.y)
                            val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
                                .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                .build()
                            currentCam.cameraControl.startFocusAndMetering(action)
                        }
                    }
            )

            focusOffset?.let { offset ->
                val ringSizePx = with(LocalDensity.current) { 72.dp.toPx() }
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (offset.x - ringSizePx / 2f).roundToInt(),
                                (offset.y - ringSizePx / 2f).roundToInt()
                            )
                        }
                        .size(72.dp)
                        .alpha(focusAlpha.value)
                        .border(2.dp, Color.White, CircleShape)
                )
            }

            if (mode == CameraCaptureMode.BARCODE) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(width = 270.dp, height = 150.dp)
                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Text(
                        text = "Allinea il codice a barre nel riquadro",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
            }

            // Top bar with Mode switcher and Close
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = GroceryColors.PillCorner,
                    color = Color.Transparent,
                    modifier = Modifier.liquidGlass(GroceryColors.PillCorner, cameraGlassState)
                ) {
                    Row(modifier = Modifier.padding(4.dp)) {
                        val photoSelected = mode == CameraCaptureMode.PHOTO_AI
                        Row(
                            modifier = Modifier
                                .clip(GroceryColors.PillCorner)
                                .background(
                                    if (photoSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                                )
                                .clickable { mode = CameraCaptureMode.PHOTO_AI }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("camera_mode_photo"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Foto AI",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }

                        val barcodeSelected = mode == CameraCaptureMode.BARCODE
                        Row(
                            modifier = Modifier
                                .clip(GroceryColors.PillCorner)
                                .background(
                                    if (barcodeSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                                )
                                .clickable { mode = CameraCaptureMode.BARCODE }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("camera_mode_barcode"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Codice",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlass(CircleShape, cameraGlassState)
                        .testTag("camera_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Chiudi fotocamera",
                        tint = Color.White
                    )
                }
            }

            // Bottom controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 20.dp)
                    .align(Alignment.BottomCenter),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (maxZoom > minZoom + 0.1f) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(GroceryColors.PillCorner, cameraGlassState)
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = String.format("%.1fx", zoomRatio),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                        Slider(
                            value = zoomRatio,
                            onValueChange = { value ->
                                zoomRatio = value
                                camera?.cameraControl?.setZoomRatio(value)
                            },
                            valueRange = minZoom..maxZoom,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color.White,
                                inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                            )
                        )
                    }
                }

                if (mode == CameraCaptureMode.PHOTO_AI) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val flashLabel = when (flashMode) {
                            ImageCapture.FLASH_MODE_ON -> "Flash: On"
                            ImageCapture.FLASH_MODE_AUTO -> "Flash: Auto"
                            else -> "Flash: Off"
                        }
                        val flashIcon = when (flashMode) {
                            ImageCapture.FLASH_MODE_ON -> Icons.Default.FlashOn
                            ImageCapture.FLASH_MODE_AUTO -> Icons.Default.FlashAuto
                            else -> Icons.Default.FlashOff
                        }

                        Row(
                            modifier = Modifier
                                .liquidGlass(CircleShape, cameraGlassState)
                                .clickable(enabled = hasFlash) {
                                    flashMode = when (flashMode) {
                                        ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
                                        ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_OFF
                                        else -> ImageCapture.FLASH_MODE_AUTO
                                    }
                                    imageCapture?.flashMode = flashMode
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = flashIcon,
                                contentDescription = flashLabel,
                                tint = if (hasFlash) Color.White else Color.White.copy(alpha = 0.45f),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (hasFlash) flashLabel else "No flash",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }

                        val shutterInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .liquidGlass(CircleShape, cameraGlassState, shutterInteraction)
                                .border(3.dp, Color.White, CircleShape)
                                .clickable(
                                    interactionSource = shutterInteraction,
                                    indication = null,
                                    enabled = !isCapturing
                                ) {
                                    val capture = imageCapture ?: return@clickable
                                    isCapturing = true
                                    capture.takePicture(
                                        ContextCompat.getMainExecutor(context),
                                        object : ImageCapture.OnImageCapturedCallback() {
                                            override fun onCaptureSuccess(image: ImageProxy) {
                                                val rotation = image.imageInfo.rotationDegrees
                                                val buffer = image.planes[0].buffer
                                                val bytes = ByteArray(buffer.remaining())
                                                buffer.get(bytes)
                                                image.close()

                                                scope.launch {
                                                    val base64 = ImageEncoder.encodeJpegBytesToBase64(bytes, rotation)
                                                    isCapturing = false
                                                    if (base64 != null) {
                                                        onPhotoCaptured(base64)
                                                    }
                                                }
                                            }

                                            override fun onError(exception: ImageCaptureException) {
                                                isCapturing = false
                                            }
                                        }
                                    )
                                }
                                .testTag("camera_shutter_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCapturing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    color = Color.White,
                                    strokeWidth = 2.5.dp
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.92f))
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .liquidGlass(CircleShape, cameraGlassState)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "Pizzica zoom",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = GroceryColors.PillCorner,
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(GroceryColors.PillCorner, cameraGlassState)
                    ) {
                        Text(
                            text = "Scansione automatica EAN-13 / UPC attiva: inquadra il codice a barre del prodotto.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                        )
                    }
                }
            }
        }
    }
}
