package com.example.qrsafetyscanner

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.qrsafetyscanner.ui.theme.QRSafetyScannerTheme
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            QRSafetyScannerTheme {
                QRScannerApp()
            }
        }
    }
}

@Composable
fun QRScannerApp() {
    val context = LocalContext.current
    var scanning by remember { mutableStateOf(false) }
    var decodedText by remember { mutableStateOf<String?>(null) }
    var scanCounter by remember { mutableIntStateOf(0) }
    var urlCheckState by remember { mutableStateOf<UrlCheckState?>(null) }
    var permissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    LaunchedEffect(decodedText, scanCounter) {
        val text = decodedText
        if (text == null) {
            urlCheckState = null
            return@LaunchedEffect
        }
        val validUrl = extractValidHttpUrl(text)
        if (validUrl == null) {
            urlCheckState = UrlCheckState.NotHttpUrl
        } else {
            urlCheckState = UrlCheckState.Loading
            urlCheckState = checkUrlSafety(validUrl)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        if (granted) scanning = true
    }

    when {
        scanning && permissionGranted -> CameraScanner(
            onQrDetected = { result ->
                decodedText = result
                scanCounter += 1
                scanning = false
            },
            onCancel = { scanning = false }
        )

        else -> HomeScreen(
            decodedText = decodedText,
            urlCheckState = urlCheckState,
            onScanClick = {
                if (permissionGranted) {
                    scanning = true
                } else {
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onScanAgain = {
                decodedText = null
                urlCheckState = null
                scanning = true
            }
        )
    }
}

@Composable
fun HomeScreen(
    decodedText: String?,
    urlCheckState: UrlCheckState?,
    onScanClick: () -> Unit,
    onScanAgain: () -> Unit
) {
    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "QR Safety Scanner",
                style = MaterialTheme.typography.headlineMedium
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (decodedText == null) {
                Text(
                    text = "Scan a QR code to view its contents.",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(onClick = onScanClick) {
                    Text("Scan QR code")
                }
            } else {
                Text(
                    text = "Scanned content",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = decodedText,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge
                )

                Spacer(modifier = Modifier.height(16.dp))

                when (urlCheckState) {
                    UrlCheckState.Loading -> {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Checking URL safety…",
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    is UrlCheckState.KnownThreat -> {
                        Text(
                            text = "Known threat",
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (urlCheckState.threatTypes.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Threat types: ${urlCheckState.threatTypes.joinToString(", ")}",
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    UrlCheckState.NoKnownThreat -> {
                        Text(
                            text = "No known threat found",
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    UrlCheckState.Error -> {
                        Text(
                            text = "Couldn’t check",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    UrlCheckState.NotHttpUrl -> {
                        Text(
                            text = "Not an HTTP or HTTPS URL — safety check skipped.",
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    null -> Unit
                }

                Spacer(modifier = Modifier.height(24.dp))
                Button(onClick = onScanAgain) {
                    Text("Scan another")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Links won’t open automatically.",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
fun CameraScanner(
    onQrDetected: (String) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    var handledCode by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            cameraProviderFuture.addListener(
                {
                    cameraProviderFuture.get().unbindAll()
                },
                ContextCompat.getMainExecutor(context)
            )
            cameraExecutor.shutdown()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                createCameraPreview(
                    context = ctx,
                    lifecycleOwner = lifecycleOwner,
                    executor = cameraExecutor,
                    onQrDetected = { value ->
                        if (!handledCode) {
                            handledCode = true
                            onQrDetected(value)
                        }
                    }
                )
            }
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Point the camera at a QR code",
                color = androidx.compose.ui.graphics.Color.White,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = onCancel) {
                Text("Cancel")
            }
        }
    }
}
@androidx.camera.core.ExperimentalGetImage
fun createCameraPreview(
    context: Context,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    executor: java.util.concurrent.ExecutorService,
    onQrDetected: (String) -> Unit
): PreviewView {
    val previewView = PreviewView(context)
    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)

    cameraProviderFuture.addListener({
        val cameraProvider = cameraProviderFuture.get()
        val preview = Preview.Builder().build().also {
            it.surfaceProvider = previewView.surfaceProvider
        }

        val scanner = BarcodeScanning.getClient()
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()

        analysis.setAnalyzer(executor) { imageProxy ->
            val mediaImage = imageProxy.image
            if (mediaImage != null) {
                val image = InputImage.fromMediaImage(
                    mediaImage,
                    imageProxy.imageInfo.rotationDegrees
                )
                scanner.process(image)
                    .addOnSuccessListener { barcodes ->
                        val qr = barcodes.firstOrNull {
                            it.format == Barcode.FORMAT_QR_CODE
                        }
                        qr?.rawValue?.let(onQrDetected)
                    }
                    .addOnCompleteListener {
                        imageProxy.close()
                    }
            } else {
                imageProxy.close()
            }
        }

        try {
            cameraProvider.unbindAll()
            cameraProvider.bindToLifecycle(
                lifecycleOwner,
                CameraSelector.DEFAULT_BACK_CAMERA,
                preview,
                analysis
            )
        } catch (exception: Exception) {
            exception.printStackTrace()
        }
    }, ContextCompat.getMainExecutor(context))

    return previewView
}