package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import com.example.ui.screens.AnimatedModalSheetContainer
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.Household
import com.example.ui.theme.LocalAppDimens
import com.example.ui.theme.ReceiptMonoFontFamily
import com.example.ui.theme.rememberAppHapticPerformer
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object FamilyInviteQrCodec {
    private const val URI_SCHEME = "onefamily"
    private const val URI_HOST = "join"

    fun encodeInvitePayload(joinCode: String, householdName: String): String {
        val cleanCode = joinCode.filter { it.isLetterOrDigit() }.uppercase()
        val encodedName = Uri.encode(householdName.trim().take(60))
        return "$URI_SCHEME://$URI_HOST?code=$cleanCode&name=$encodedName"
    }

    /**
     * Parses a OneFamily household invite code from a scanned QR string.
     * Supports:
     * - `onefamily://join?code=ABC123&name=My+Family`
     * - Any URL/query containing `code=ABC123`
     * - Bare 6-character alphanumeric invite codes (`ABC123` or `ABC-123`)
     */
    fun parseInviteCode(rawText: String): String? {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) return null

        // 1. URI format (`onefamily://join?code=...` or web link with `code=...`)
        runCatching {
            val uri = Uri.parse(trimmed)
            val queryCode = uri.getQueryParameter("code")
                ?.filter { it.isLetterOrDigit() }
                ?.uppercase()
            if (!queryCode.isNullOrBlank() && queryCode.length in 4..12) {
                return queryCode
            }
        }

        // 2. Key-value text snippet (`code: ABC123` / `code=ABC123`)
        val kvMatch = Regex("""\bcode\s*[:=]\s*([A-Za-z0-9]{4,12})\b""", RegexOption.IGNORE_CASE)
            .find(trimmed)
        if (kvMatch != null) {
            return kvMatch.groupValues[1].uppercase()
        }

        // 3. Bare 6-character invite code (allow optional spaces/dashes)
        val stripped = trimmed.filter { it.isLetterOrDigit() }.uppercase()
        if (stripped.length == 6 && trimmed.length <= 10) {
            return stripped
        }

        return null
    }

    fun generateQrBitmap(payload: String, sizePx: Int = 512): Bitmap? {
        if (payload.isBlank() || sizePx <= 0) return null
        return runCatching {
            val hints = mapOf(
                com.google.zxing.EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                com.google.zxing.EncodeHintType.MARGIN to 1,
                com.google.zxing.EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val rowOffset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[rowOffset + x] = if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE
                }
            }
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        }.getOrNull()
    }

    fun createQrReader(): MultiFormatReader {
        return MultiFormatReader().apply {
            setHints(
                mapOf(
                    DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                    DecodeHintType.TRY_HARDER to true
                )
            )
        }
    }

    fun decodeQrFromImageProxy(imageProxy: ImageProxy, reader: MultiFormatReader): String? {
        return try {
            val plane = imageProxy.planes.firstOrNull() ?: return null
            val buffer = plane.buffer
            val rowStride = plane.rowStride
            val width = imageProxy.width
            val height = imageProxy.height
            if (width <= 0 || height <= 0) return null

            val yBytes = ByteArray(buffer.remaining())
            buffer.get(yBytes)

            val packed = if (rowStride == width) {
                yBytes
            } else {
                ByteArray(width * height).also { out ->
                    for (row in 0 until height) {
                        val srcOffset = row * rowStride
                        val dstOffset = row * width
                        if (srcOffset + width <= yBytes.size) {
                            System.arraycopy(yBytes, srcOffset, out, dstOffset, width)
                        }
                    }
                }
            }

            val source = PlanarYUVLuminanceSource(
                packed,
                width,
                height,
                0,
                0,
                width,
                height,
                false
            )
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            runCatching { reader.decodeWithState(binaryBitmap).text }
                .also { reader.reset() }
                .getOrNull()
        } catch (_: Exception) {
            null
        }
    }

    fun decodeQrFromUri(context: Context, uri: Uri): String? {
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
            var sampleSize = 1
            while (maxDim / sampleSize > 1280) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            try {
                decodeQrFromBitmap(bitmap)
            } finally {
                bitmap.recycle()
            }
        }.getOrNull()
    }

    fun decodeQrFromBitmap(bitmap: Bitmap): String? {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return null
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val source = RGBLuminanceSource(width, height, pixels)
        val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
        val reader = createQrReader()
        return runCatching { reader.decode(binaryBitmap).text }.getOrNull()
    }
}

/**
 * Displays a scannable Family Invite QR Code dialog with Copy Code and Android Share actions.
 * Uses a pure-white quiet-zone container so camera scanners work reliably in Dark & AMOLED modes.
 */
@Composable
fun FamilyInviteQrDialog(
    household: Household,
    onDismiss: () -> Unit,
    onCodeCopied: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val dimens = LocalAppDimens.current
    val clipboardManager = LocalClipboardManager.current
    val performHaptic = rememberAppHapticPerformer()

    val qrPayload = remember(household.joinCode, household.name) {
        FamilyInviteQrCodec.encodeInvitePayload(household.joinCode, household.name)
    }
    val qrBitmap = remember(qrPayload) {
        FamilyInviteQrCodec.generateQrBitmap(qrPayload, sizePx = 560)
    }
    var copiedNotice by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AnimatedModalSheetContainer(
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            ReceiptTicketCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(dimens.cardPadding)
                        .testTag("family_invite_qr_dialog"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            SquircleIconBadge(
                                icon = Icons.Default.QrCode2,
                                tint = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                size = 40.dp,
                                iconSize = 22.dp
                            )
                            Column {
                                Text(
                                    text = household.name.ifBlank { "Family Invite QR" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Scan during onboarding to join family budget",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                performHaptic()
                                onDismiss()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("close_family_qr_dialog_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close QR dialog")
                        }
                    }

                    ReceiptDashedDividerLine()

                    // Pure white high-contrast QR container for reliable scanning in dark/light mode
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .size(236.dp)
                            .testTag("family_invite_qr_image_box")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (qrBitmap != null) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "Family invite QR code for ${household.name}",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = household.joinCode,
                                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = ReceiptMonoFontFamily),
                                    color = Color.Black,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "Code: ${household.joinCode}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = ReceiptMonoFontFamily),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                        )
                    }

                    if (copiedNotice) {
                        Text(
                            text = "Invite code copied to clipboard",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                performHaptic()
                                clipboardManager.setText(AnnotatedString(household.joinCode))
                                copiedNotice = true
                                onCodeCopied?.invoke()
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("family_qr_copy_code_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Code")
                        }
                        Button(
                            onClick = {
                                performHaptic()
                                val shareText = "Join our family budget \"${household.name}\" on OneFamily!\n\n" +
                                    "1. Sign in to OneFamily\n" +
                                    "2. On the first screen, enter invite code: ${household.joinCode}\n" +
                                    "   (or scan our Family QR code)"
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Join ${household.name} on OneFamily")
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(sendIntent, "Share Family Invite"))
                                }
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("family_qr_share_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
            }
        }
    }
}

/**
 * Live CameraX + ZXing QR Scanner dialog with a zero-permission Photo Picker ("Pick QR Image")
 * fallback so users can scan either another phone's screen or a shared QR screenshot.
 */
@Composable
fun FamilyQrScannerDialog(
    onCodeScanned: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val dimens = LocalAppDimens.current
    val coroutineScope = rememberCoroutineScope()
    val performHaptic = rememberAppHapticPerformer()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraPermissionRequested by remember { mutableStateOf(false) }
    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var scanFeedbackError by remember { mutableStateOf<String?>(null) }
    val scanConsumed = remember { AtomicBoolean(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        cameraPermissionRequested = true
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val decodedRaw = withContext(Dispatchers.IO) {
                    FamilyInviteQrCodec.decodeQrFromUri(context, uri)
                }
                val parsedCode = decodedRaw?.let { FamilyInviteQrCodec.parseInviteCode(it) }
                if (!parsedCode.isNullOrBlank()) {
                    if (scanConsumed.compareAndSet(false, true)) {
                        performHaptic()
                        onCodeScanned(parsedCode)
                    }
                } else {
                    scanFeedbackError = if (decodedRaw == null) {
                        "No QR code found in that image. Try a clearer screenshot of the Family QR."
                    } else {
                        "That QR code isn't a valid OneFamily invite code."
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission && !cameraPermissionRequested) {
            cameraPermissionRequested = true
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
            analysisExecutor.shutdown()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AnimatedModalSheetContainer(
            modifier = Modifier.fillMaxWidth(0.94f)
        ) {
            ReceiptTicketCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(dimens.cardPadding)
                        .testTag("family_qr_scanner_dialog"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            SquircleIconBadge(
                                icon = Icons.Default.QrCodeScanner,
                                tint = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                size = 40.dp,
                                iconSize = 22.dp
                            )
                            Column {
                                Text(
                                    text = "Scan Family QR",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Point at the Family QR in Settings -> Family",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                performHaptic()
                                onDismiss()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("close_qr_scanner_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close scanner")
                        }
                    }

                    // Camera viewfinder or permission prompt
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFF0E1116))
                            .border(
                                width = 1.5.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(22.dp)
                            )
                            .testTag("qr_scanner_camera_viewport"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (hasCameraPermission) {
                            val primaryColor = MaterialTheme.colorScheme.primary
                            val scanTransition = rememberInfiniteTransition(label = "qr_laser_line")
                            val laserFraction by scanTransition.animateFloat(
                                initialValue = 0.16f,
                                targetValue = 0.84f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(durationMillis = 1900, easing = LinearEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "qr_laser_y"
                            )

                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { ctx ->
                                    val previewView = PreviewView(ctx).apply {
                                        scaleType = PreviewView.ScaleType.FILL_CENTER
                                    }
                                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                    cameraProviderFuture.addListener(
                                        {
                                            runCatching {
                                                val cameraProvider = cameraProviderFuture.get()
                                                val preview = Preview.Builder().build().also {
                                                    it.surfaceProvider = previewView.surfaceProvider
                                                }
                                                val reader = FamilyInviteQrCodec.createQrReader()
                                                val analysis = ImageAnalysis.Builder()
                                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                                    .build()
                                                analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                                    try {
                                                        if (!scanConsumed.get()) {
                                                            val raw = FamilyInviteQrCodec.decodeQrFromImageProxy(imageProxy, reader)
                                                            if (!raw.isNullOrBlank()) {
                                                                val code = FamilyInviteQrCodec.parseInviteCode(raw)
                                                                if (!code.isNullOrBlank() && scanConsumed.compareAndSet(false, true)) {
                                                                    ContextCompat.getMainExecutor(ctx).execute {
                                                                        performHaptic()
                                                                        onCodeScanned(code)
                                                                    }
                                                                } else if (code == null) {
                                                                    ContextCompat.getMainExecutor(ctx).execute {
                                                                        scanFeedbackError = "That QR code isn't a OneFamily invite code."
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    } finally {
                                                        imageProxy.close()
                                                    }
                                                }
                                                cameraProvider.unbindAll()
                                                boundCamera = cameraProvider.bindToLifecycle(
                                                    lifecycleOwner,
                                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                                    preview,
                                                    analysis
                                                )
                                            }.onFailure {
                                                scanFeedbackError = "Camera preview unavailable on this device. You can pick a QR screenshot below."
                                            }
                                        },
                                        ContextCompat.getMainExecutor(ctx)
                                    )
                                    previewView
                                }
                            )

                            // Viewfinder corner brackets & animated scan bar
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val pad = size.minDimension * 0.14f
                                val corner = size.minDimension * 0.11f
                                val stroke = 4.dp.toPx()
                                val left = pad
                                val top = pad
                                val right = size.width - pad
                                val bottom = size.height - pad

                                // Top-left
                                drawLine(primaryColor, Offset(left, top), Offset(left + corner, top), stroke, StrokeCap.Round)
                                drawLine(primaryColor, Offset(left, top), Offset(left, top + corner), stroke, StrokeCap.Round)
                                // Top-right
                                drawLine(primaryColor, Offset(right - corner, top), Offset(right, top), stroke, StrokeCap.Round)
                                drawLine(primaryColor, Offset(right, top), Offset(right, top + corner), stroke, StrokeCap.Round)
                                // Bottom-left
                                drawLine(primaryColor, Offset(left, bottom), Offset(left + corner, bottom), stroke, StrokeCap.Round)
                                drawLine(primaryColor, Offset(left, bottom - corner), Offset(left, bottom), stroke, StrokeCap.Round)
                                // Bottom-right
                                drawLine(primaryColor, Offset(right - corner, bottom), Offset(right, bottom), stroke, StrokeCap.Round)
                                drawLine(primaryColor, Offset(right, bottom - corner), Offset(right, bottom), stroke, StrokeCap.Round)

                                // Animated scan beam
                                val beamY = size.height * laserFraction
                                drawLine(
                                    color = primaryColor.copy(alpha = 0.78f),
                                    start = Offset(left + 12f, beamY),
                                    end = Offset(right - 12f, beamY),
                                    strokeWidth = 2.5.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }

                            // Flash / Torch button in bottom-right corner
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.56f),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(12.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        performHaptic()
                                        val next = !torchEnabled
                                        torchEnabled = next
                                        runCatching { boundCamera?.cameraControl?.enableTorch(next) }
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("qr_scanner_torch_button")
                                ) {
                                    Icon(
                                        imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                        contentDescription = if (torchEnabled) "Turn off flash" else "Turn on flash",
                                        tint = Color.White
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(42.dp)
                                )
                                Text(
                                    text = "Camera permission is needed to scan QR codes live",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = {
                                        performHaptic()
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("qr_scanner_grant_camera_button")
                                ) {
                                    Text("Allow Camera")
                                }
                            }
                        }
                    }

                    if (!scanFeedbackError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = scanFeedbackError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Zero-permission Photo Picker fallback for scanning a shared QR screenshot
                    FilledTonalButton(
                        onClick = {
                            performHaptic()
                            scanFeedbackError = null
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("qr_scanner_pick_image_button")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Scan QR from Gallery / Screenshot")
                    }
                }
            }
        }
    }
}
