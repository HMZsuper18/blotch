package com.hamzah.blotch.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.hamzah.blotch.ui.BlotchIcons
import com.hamzah.blotch.R
import com.hamzah.blotch.net.JoinQr
import com.hamzah.blotch.ui.BackPill
import com.hamzah.blotch.ui.BlotBackground
import com.hamzah.blotch.ui.Coral
import com.hamzah.blotch.ui.Ink
import com.hamzah.blotch.ui.InkSoft
import com.hamzah.blotch.ui.InkCard
import com.hamzah.blotch.ui.Mint
import com.hamzah.blotch.ui.Paper
import com.hamzah.blotch.ui.PrimaryButton
import com.hamzah.blotch.ui.Yellow
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min

@Composable
fun ScannerScreen(
    onClose: () -> Unit,
    onScanned: (String) -> Unit
) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted = it }

    LifecycleResumeEffect(Unit) {
        granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        onPauseOrDispose { }
    }

    LaunchedEffect(Unit) {
        if (!granted) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    BackHandler { onClose() }

    if (granted) {
        CameraScanner(onClose = onClose, onScanned = onScanned)
    } else {
        CameraPermission(onClose = onClose, onRequest = {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        })
    }
}

@Composable
private fun CameraPermission(
    onClose: () -> Unit,
    onRequest: () -> Unit
) {
    val context = LocalContext.current
    BlotBackground {
        Box(Modifier.fillMaxSize().padding(22.dp)) {
            BackPill(
                text = stringResource(R.string.back),
                onClick = onClose,
                modifier = Modifier.align(Alignment.TopStart)
            )
            InkCard(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 430.dp),
                padding = 26.dp
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .size(74.dp)
                            .clip(CircleShape)
                            .background(Mint),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            BlotchIcons.Qr,
                            contentDescription = null,
                            modifier = Modifier.size(34.dp),
                            tint = Ink
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        stringResource(R.string.scanner_camera_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Ink,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.scanner_camera_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSoft,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(22.dp))
                    PrimaryButton(
                        text = stringResource(R.string.scanner_allow_camera),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onRequest
                    )
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            )
                        )
                    }) {
                        Text(stringResource(R.string.scanner_open_settings))
                    }
                    TextButton(onClick = onClose) {
                        Text(stringResource(R.string.scanner_type_code))
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraScanner(
    onClose: () -> Unit,
    onScanned: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val onScannedState = rememberUpdatedState(onScanned)
    val currentOnClose by rememberUpdatedState(onClose)
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val scanDone = remember { AtomicBoolean(false) }
    var rejected by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf(false) }
    var torchAvailable by remember { mutableStateOf(false) }
    var torchOn by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    val scanner = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            scanDone.set(true)
            scanner.close()
        }
    }

    DisposableEffect(lifecycleOwner, previewView) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val analysisExecutor = Executors.newSingleThreadExecutor()
        var provider: ProcessCameraProvider? = null
        var analysis: ImageAnalysis? = null
        var disposed = false
        val listener = Runnable {
            if (disposed) return@Runnable
            try {
                provider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { imageAnalysis ->
                        imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                            analyzeFrame(
                                imageProxy = imageProxy,
                                scanner = scanner,
                                scanDone = scanDone,
                                onResult = { raw -> onScannedState.value(raw) },
                                onRejected = { rejected = true }
                            )
                        }
                    }
                provider?.unbindAll()
                camera = provider?.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                )
                torchAvailable = camera?.cameraInfo?.hasFlashUnit() == true
            } catch (_: Throwable) {
                cameraError = true
            }
        }
        providerFuture.addListener(listener, mainExecutor)

        onDispose {
            disposed = true
            scanDone.set(true)
            analysis?.clearAnalyzer()
            provider?.unbindAll()
            camera = null
            analysisExecutor.shutdown()
        }
    }

    LaunchedEffect(camera, torchOn) {
        camera?.cameraControl?.enableTorch(torchOn)
    }

    Box(Modifier.fillMaxSize().background(Ink)) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )
        ScannerOverlay(Modifier.fillMaxSize())

        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoundAction(onClick = currentOnClose)
                if (torchAvailable) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (torchOn) Yellow else Color.White,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { torchOn = !torchOn }
                    ) {
                        Row(
                            Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (torchOn) BlotchIcons.FlashOff else BlotchIcons.FlashOn,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = Ink
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                stringResource(R.string.scanner_torch),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Ink
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = Ink.copy(alpha = 0.88f),
                border = androidx.compose.foundation.BorderStroke(1.dp, Paper.copy(alpha = 0.16f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        stringResource(R.string.scanner_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Paper,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        stringResource(R.string.scanner_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Paper.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )
                    if (rejected || cameraError) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                BlotchIcons.Warning,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = Coral
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                stringResource(
                                    if (cameraError) R.string.scanner_camera_error else R.string.scanner_invalid
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Coral,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = currentOnClose) {
                        Text(
                            stringResource(R.string.scanner_type_code),
                            color = Mint,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundAction(onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = Color.White,
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                BlotchIcons.Close,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = Ink
            )
        }
    }
}

@Composable
private fun ScannerOverlay(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "scanner")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scanline"
    )
    Canvas(modifier) {
        val frame = min(size.width * 0.78f, size.height * 0.46f)
        val left = (size.width - frame) / 2f
        val top = (size.height - frame) / 2f - size.height * 0.035f
        val dim = Ink.copy(alpha = 0.56f)
        drawRect(dim, Offset.Zero, Size(size.width, top))
        drawRect(dim, Offset(0f, top + frame), Size(size.width, size.height - top - frame))
        drawRect(dim, Offset(0f, top), Size(left, frame))
        drawRect(dim, Offset(left + frame, top), Size(size.width - left - frame, frame))

        drawRoundRect(
            color = Paper.copy(alpha = 0.4f),
            topLeft = Offset(left, top),
            size = Size(frame, frame),
            cornerRadius = CornerRadius(28f, 28f),
            style = Stroke(width = 2.dp.toPx())
        )

        val bracket = 38.dp.toPx()
        val stroke = 6.dp.toPx()
        val color = Yellow
        drawLine(color, Offset(left, top + bracket), Offset(left, top), stroke, StrokeCap.Round)
        drawLine(color, Offset(left, top), Offset(left + bracket, top), stroke, StrokeCap.Round)
        drawLine(color, Offset(left + frame - bracket, top), Offset(left + frame, top), stroke, StrokeCap.Round)
        drawLine(color, Offset(left + frame, top), Offset(left + frame, top + bracket), stroke, StrokeCap.Round)
        drawLine(color, Offset(left, top + frame - bracket), Offset(left, top + frame), stroke, StrokeCap.Round)
        drawLine(color, Offset(left, top + frame), Offset(left + bracket, top + frame), stroke, StrokeCap.Round)
        drawLine(
            color,
            Offset(left + frame - bracket, top + frame),
            Offset(left + frame, top + frame),
            stroke,
            StrokeCap.Round
        )
        drawLine(
            color,
            Offset(left + frame, top + frame),
            Offset(left + frame, top + frame - bracket),
            stroke,
            StrokeCap.Round
        )

        val lineY = top + 14.dp.toPx() + (frame - 28.dp.toPx()) * progress
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, Mint, Color.Transparent)
            ),
            topLeft = Offset(left + 12.dp.toPx(), lineY),
            size = Size(frame - 24.dp.toPx(), 2.dp.toPx())
        )
    }
}

@SuppressLint("UnsafeOptInUsageError")
private fun analyzeFrame(
    imageProxy: ImageProxy,
    scanner: BarcodeScanner,
    scanDone: AtomicBoolean,
    onResult: (String) -> Unit,
    onRejected: () -> Unit
) {
    if (scanDone.get()) {
        imageProxy.close()
        return
    }
    val mediaImage = imageProxy.image
    if (mediaImage == null) {
        imageProxy.close()
        return
    }
    val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
    scanner.process(input)
        .addOnSuccessListener { barcodes ->
            if (scanDone.get()) return@addOnSuccessListener
            val raw = barcodes.firstNotNullOfOrNull { it.rawValue } ?: return@addOnSuccessListener
            if (JoinQr.parse(raw) != null) {
                if (scanDone.compareAndSet(false, true)) onResult(raw)
            } else {
                onRejected()
            }
        }
        .addOnCompleteListener { imageProxy.close() }
}
