package com.mcpay.ui.noir.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraControl
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mcpay.McPayApplication
import com.mcpay.R
import com.mcpay.data.UserSettings
import com.mcpay.domain.PayeeTarget
import com.mcpay.domain.ScanDestination
import com.mcpay.domain.ScanDestinationBuilder
import com.mcpay.domain.UpiQrParser
import com.mcpay.scanner.QrImageDecoder
import com.mcpay.scanner.decodeQrFromLuminance
import com.mcpay.ui.noir.NoirBg
import com.mcpay.ui.noir.NoirBorder
import com.mcpay.ui.noir.NoirBorderInput
import com.mcpay.ui.noir.NoirCard
import com.mcpay.ui.noir.NoirLavender
import com.mcpay.ui.noir.NoirLavenderEdge
import com.mcpay.ui.noir.NoirMuted
import com.mcpay.ui.noir.NoirShape
import com.mcpay.ui.noir.NoirSheet
import com.mcpay.ui.noir.NoirStatusPending
import com.mcpay.ui.noir.NoirText
import com.mcpay.ui.noir.NoirTypography
import com.mcpay.ui.noir.Plunk
import com.mcpay.ui.noir.PlunkButton
import com.mcpay.ui.noir.PlunkSecondaryButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

/**
 * Noir QR Scanner Screen (UI_REDESIGN_SPEC.md §5.6, design/06_scanner.jpg).
 * Features live CameraX viewfinder, animated lavender scan line, custom flash & gallery controls,
 * pure ScanDestination evaluation, and blocked QR sheet.
 */
@Composable
fun NoirScannerScreen(
    onBack: () -> Unit,
    onNavigateToAmount: (PayeeTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val app = context.applicationContext as? McPayApplication

    val userSettings by app?.settingsRepository?.settingsFlow?.collectAsStateWithLifecycle(
        initialValue = UserSettings()
    ) ?: remember { mutableStateOf(UserSettings()) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasCameraPermission = isGranted
    }

    // Re-check permission on resume (e.g. user toggled in App Info)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasCameraPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    NoirScannerContent(
        carrier = userSettings.carrier,
        hasCameraPermission = hasCameraPermission,
        onOpenSettings = {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            )
            context.startActivity(intent)
        },
        onBack = onBack,
        onNavigateToAmount = onNavigateToAmount,
        modifier = modifier
    )
}

@Composable
private fun NoirScannerContent(
    carrier: String,
    hasCameraPermission: Boolean,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    onNavigateToAmount: (PayeeTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var cameraControl by remember { mutableStateOf<CameraControl?>(null) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var isTorchOn by remember { mutableStateOf(false) }

    var blockedReason by remember { mutableStateOf<String?>(null) }
    var bannerMessage by remember { mutableStateOf<String?>(null) }
    var lastInvalidMessageTime by remember { mutableStateOf(0L) }

    fun turnTorchOff() {
        if (isTorchOn) {
            isTorchOn = false
            cameraControl?.enableTorch(false)
        }
    }

    // CameraX Analyzer
    val analyzer = remember {
        NoirQrCodeAnalyzer { rawText ->
            val parsed = UpiQrParser.parseUpiQr(rawText)
            if (parsed != null) {
                turnTorchOff()
                when (val dest = ScanDestinationBuilder.buildScanDestination(parsed, carrier)) {
                    is ScanDestination.Blocked -> {
                        blockedReason = dest.reason
                    }
                    is ScanDestination.GoToAmount -> {
                        onNavigateToAmount(dest.payee)
                    }
                }
            } else {
                val now = System.currentTimeMillis()
                if (now - lastInvalidMessageTime > 2000L) {
                    lastInvalidMessageTime = now
                    bannerMessage = "This is not a UPI QR code"
                }
            }
        }
    }

    // Photo Picker launcher (Gallery scan)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val decodedText = withContext(Dispatchers.Default) {
                    QrImageDecoder.decodeQrFromUri(context, uri)
                }
                if (decodedText != null) {
                    val parsed = UpiQrParser.parseUpiQr(decodedText)
                    if (parsed != null) {
                        turnTorchOff()
                        when (val dest = ScanDestinationBuilder.buildScanDestination(parsed, carrier)) {
                            is ScanDestination.Blocked -> {
                                blockedReason = dest.reason
                            }
                            is ScanDestination.GoToAmount -> {
                                onNavigateToAmount(dest.payee)
                            }
                        }
                    } else {
                        bannerMessage = "This is not a UPI QR code"
                    }
                } else {
                    bannerMessage = "No QR code found in that picture"
                }
                if (blockedReason == null) {
                    analyzer.isEnabled = true
                }
            }
        } else {
            analyzer.isEnabled = (blockedReason == null)
        }
    }

    // Auto-hide the banner message after 2.5 seconds
    LaunchedEffect(bannerMessage) {
        if (bannerMessage != null) {
            delay(2500)
            bannerMessage = null
        }
    }

    // Camera executor and lifecycle cleanup
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    turnTorchOff()
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (blockedReason == null) {
                        analyzer.isEnabled = true
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            turnTorchOff()
            cameraExecutor.shutdown()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NoirBg)
    ) {
        if (hasCameraPermission) {
            // ── 1. Live Camera Preview ────────────────────────────
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        val cameraProvider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }

                        val imageAnalysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()

                        imageAnalysis.setAnalyzer(cameraExecutor, analyzer)

                        try {
                            cameraProvider.unbindAll()
                            val camera = cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                imageAnalysis
                            )
                            cameraControl = camera.cameraControl
                            hasFlashUnit = camera.cameraInfo.hasFlashUnit()
                        } catch (_: Exception) {}
                    }, ContextCompat.getMainExecutor(ctx))

                    previewView
                }
            )

            // ── 2. Viewfinder Mask & Animated Scan Line ───────────
            NoirViewfinderOverlay(isScanning = blockedReason == null)

            // ── 3. Close ✕ Button (Top-left, 48dp square) ─────────
            Box(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(start = 20.dp, top = 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(NoirShape)
                        .background(NoirCard)
                        .border(1.dp, NoirBorder, NoirShape)
                        .clickable {
                            turnTorchOff()
                            onBack()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_lucide_x),
                        contentDescription = "Close",
                        tint = NoirText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // ── 4. Bottom Controls: Flash & Gallery ───────────────
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Flash Button (shown only if device has flash unit)
                    if (hasFlashUnit) {
                        val flashFaceColor = if (isTorchOn) Color.White else NoirCard
                        val flashTextColor = if (isTorchOn) NoirBg else NoirText
                        val flashBorderColor = if (isTorchOn) Color.White else NoirBorderInput

                        Box(
                            modifier = Modifier
                                .size(width = 132.dp, height = 56.dp)
                                .clip(NoirShape)
                                .background(flashFaceColor)
                                .border(1.dp, flashBorderColor, NoirShape)
                                .clickable {
                                    val next = !isTorchOn
                                    isTorchOn = next
                                    cameraControl?.enableTorch(next)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_lucide_zap),
                                    contentDescription = "Flash",
                                    tint = flashTextColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "FLASH",
                                    style = NoirTypography.label.copy(
                                        color = flashTextColor,
                                        letterSpacing = 1.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }

                    // Gallery Button (132x56dp outlined)
                    Box(
                        modifier = Modifier
                            .size(width = 132.dp, height = 56.dp)
                            .clip(NoirShape)
                            .background(NoirCard)
                            .border(1.dp, NoirBorderInput, NoirShape)
                            .clickable {
                                analyzer.isEnabled = false
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_lucide_image),
                                contentDescription = "Gallery",
                                tint = NoirText,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "GALLERY",
                                style = NoirTypography.label.copy(
                                    color = NoirText,
                                    letterSpacing = 1.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        } else {
            // ── Camera Permission Rationale (Restyled with Noir) ──
            NoirCameraPermissionRationale(
                onBack = onBack,
                onOpenSettings = onOpenSettings,
                onPickFromGallery = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            )
        }

        // ── Rate-limited Message Pill (Top-center) ────────────────
        AnimatedVisibility(
            visible = bannerMessage != null,
            enter = fadeIn() + slideInVertically(),
            exit = fadeOut() + slideOutVertically(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 70.dp, start = 20.dp, end = 20.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(NoirShape)
                    .background(NoirCard)
                    .border(1.dp, NoirStatusPending.copy(alpha = 0.7f), NoirShape)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(
                    text = bannerMessage ?: "",
                    color = NoirStatusPending,
                    style = NoirTypography.bodySecondary.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    ),
                    textAlign = TextAlign.Center
                )
            }
        }

        // ── Blocked QR Sheet ("CAN'T PAY THIS QR") ─────────────────
        if (blockedReason != null) {
            NoirSheet(
                title = "CAN'T PAY THIS QR",
                onDismiss = {
                    blockedReason = null
                    analyzer.isEnabled = true
                }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = blockedReason.orEmpty(),
                        style = NoirTypography.bodySecondary.copy(
                            fontSize = 14.sp,
                            lineHeight = 20.sp
                        ),
                        color = NoirText
                    )

                    Spacer(Modifier.height(8.dp))

                    Plunk(
                        faceColor = NoirLavender,
                        edgeColor = NoirLavenderEdge,
                        onClick = {
                            blockedReason = null
                            analyzer.isEnabled = true
                        }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "SCAN AGAIN",
                                style = NoirTypography.bodyName.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                ),
                                color = NoirBg
                            )
                        }
                    }

                    PlunkSecondaryButton(
                        text = "CLOSE",
                        onClick = onBack,
                        height = 50.dp
                    )
                }
            }
        }
    }
}

/**
 * Custom Viewfinder Canvas with 240dp square cutout, 4 lavender corner brackets (4dp thick, 40dp long),
 * continuous 2.4s lavender scan line animation, and "ALIGN THE QR INSIDE THE FRAME" label.
 */
@Composable
private fun NoirViewfinderOverlay(isScanning: Boolean) {
    val infiniteTransition = rememberInfiniteTransition(label = "scan_line")
    val scanProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scan_progress"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasWidth = size.width
            val canvasHeight = size.height

            val boxSize = 240.dp.toPx()
            val boxLeft = (canvasWidth - boxSize) / 2f
            val boxTop = (canvasHeight - boxSize) / 2f - 40.dp.toPx()
            val boxRight = boxLeft + boxSize
            val boxBottom = boxTop + boxSize

            // 1. Dimmed outer mask
            val overlayPath = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(0f, 0f, canvasWidth, canvasHeight))
                addRoundRect(
                    RoundRect(
                        rect = Rect(boxLeft, boxTop, boxRight, boxBottom),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                )
            }
            drawPath(overlayPath, Color(0xAA000000))

            // 2. 4 Lavender Corner Brackets (4dp thick, 40dp long)
            val cornerLength = 40.dp.toPx()
            val strokeWidth = 4.dp.toPx()

            // Top-left
            drawLine(NoirLavender, Offset(boxLeft, boxTop), Offset(boxLeft + cornerLength, boxTop), strokeWidth)
            drawLine(NoirLavender, Offset(boxLeft, boxTop), Offset(boxLeft, boxTop + cornerLength), strokeWidth)

            // Top-right
            drawLine(NoirLavender, Offset(boxRight, boxTop), Offset(boxRight - cornerLength, boxTop), strokeWidth)
            drawLine(NoirLavender, Offset(boxRight, boxTop), Offset(boxRight, boxTop + cornerLength), strokeWidth)

            // Bottom-left
            drawLine(NoirLavender, Offset(boxLeft, boxBottom), Offset(boxLeft + cornerLength, boxBottom), strokeWidth)
            drawLine(NoirLavender, Offset(boxLeft, boxBottom), Offset(boxLeft, boxBottom - cornerLength), strokeWidth)

            // Bottom-right
            drawLine(NoirLavender, Offset(boxRight, boxBottom), Offset(boxRight - cornerLength, boxBottom), strokeWidth)
            drawLine(NoirLavender, Offset(boxRight, boxBottom), Offset(boxRight, boxBottom - cornerLength), strokeWidth)

            // 3. Animated Lavender Scan Line (2.4s continuous loop)
            if (isScanning) {
                val lineY = boxTop + (scanProgress * boxSize)
                drawLine(
                    color = NoirLavender,
                    start = Offset(boxLeft + 4.dp.toPx(), lineY),
                    end = Offset(boxRight - 4.dp.toPx(), lineY),
                    strokeWidth = 2.dp.toPx()
                )
            }
        }

        // Label: "ALIGN THE QR INSIDE THE FRAME"
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center)
                .padding(top = 220.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "ALIGN THE QR INSIDE THE FRAME",
                style = NoirTypography.label.copy(
                    color = NoirText,
                    fontSize = 11.sp,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.Bold
                ),
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Noir-styled camera permission rationale screen.
 */
@Composable
private fun NoirCameraPermissionRationale(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickFromGallery: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NoirBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp)
    ) {
        // Top-left Close ✕ Button
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(48.dp)
                .clip(NoirShape)
                .background(NoirCard)
                .border(1.dp, NoirBorder, NoirShape)
                .clickable { onBack() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_lucide_x),
                contentDescription = "Close",
                tint = NoirText,
                modifier = Modifier.size(20.dp)
            )
        }

        // Center Content Card
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(NoirCard)
                    .border(1.dp, NoirLavender.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_lucide_qr_code),
                    contentDescription = null,
                    tint = NoirLavender,
                    modifier = Modifier.size(36.dp)
                )
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = "Camera permission needed",
                style = NoirTypography.screenTitle.copy(fontSize = 24.sp),
                color = NoirText,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(10.dp))

            Text(
                text = "MC'pay needs the camera only to scan QR codes",
                style = NoirTypography.bodySecondary.copy(fontSize = 14.sp),
                color = NoirMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(Modifier.height(28.dp))

            PlunkButton(
                text = "OPEN APP SETTINGS",
                onClick = onOpenSettings
            )

            Spacer(Modifier.height(12.dp))

            PlunkSecondaryButton(
                text = "SCAN QR FROM GALLERY",
                onClick = onPickFromGallery
            )

            Spacer(Modifier.height(12.dp))

            PlunkSecondaryButton(
                text = "GO BACK",
                onClick = onBack
            )
        }
    }
}

private data class LuminanceFrame(
    val bytes: ByteArray,
    val width: Int,
    val height: Int,
    val rowStride: Int,
)

/**
 * QR Code Analyzer using shared [decodeQrFromLuminance] (normal + inverted dark-mode QRs).
 * Throttles analysis to ~5 fps and pauses on first valid QR.
 */
private class NoirQrCodeAnalyzer(
    private val onQrDecoded: (String) -> Unit
) : ImageAnalysis.Analyzer {

    @Volatile
    var isEnabled = true

    private var lastAnalyzedTime = 0L

    override fun analyze(image: ImageProxy) {
        if (!isEnabled) {
            image.close()
            return
        }

        val currentTime = System.currentTimeMillis()
        if (currentTime - lastAnalyzedTime < 200L) { // ~5 fps
            image.close()
            return
        }
        lastAnalyzedTime = currentTime

        try {
            val frame = extractLuminanceFrame(image)
            val decoded = decodeQrFromLuminance(
                luminanceBytes = frame.bytes,
                width = frame.width,
                height = frame.height,
                rowStride = frame.rowStride
            )

            if (isEnabled && !decoded.isNullOrBlank()) {
                isEnabled = false // Pause on first valid decode
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    onQrDecoded(decoded)
                }
            }
        } catch (_: Exception) {
            // Ignore unreadable frame
        } finally {
            image.close()
        }
    }

    private fun extractLuminanceFrame(image: ImageProxy): LuminanceFrame {
        val plane = image.planes[0]
        val buffer = plane.buffer
        buffer.rewind()

        val width = image.width
        val height = image.height
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride

        val data: ByteArray
        if (pixelStride == 1 && rowStride == width) {
            data = ByteArray(buffer.remaining())
            buffer.get(data)
        } else {
            data = ByteArray(width * height)
            val row = ByteArray(rowStride)
            for (y in 0 until height) {
                buffer.position(y * rowStride)
                val toRead = minOf(rowStride, buffer.remaining())
                buffer.get(row, 0, toRead)
                for (x in 0 until width) {
                    data[y * width + x] = row[x * pixelStride]
                }
            }
        }

        val rotation = image.imageInfo.rotationDegrees
        return when (rotation) {
            90 -> {
                val rotated = ByteArray(data.size)
                for (y in 0 until height) {
                    for (x in 0 until width) {
                        rotated[x * height + height - y - 1] = data[x + y * width]
                    }
                }
                LuminanceFrame(rotated, height, width, height)
            }
            180 -> {
                val rotated = ByteArray(data.size)
                for (i in data.indices) {
                    rotated[data.size - 1 - i] = data[i]
                }
                LuminanceFrame(rotated, width, height, width)
            }
            270 -> {
                val rotated = ByteArray(data.size)
                for (y in 0 until height) {
                    for (x in 0 until width) {
                        rotated[(width - x - 1) * height + y] = data[x + y * width]
                    }
                }
                LuminanceFrame(rotated, height, width, height)
            }
            else -> {
                LuminanceFrame(data, width, height, width)
            }
        }
    }
}
