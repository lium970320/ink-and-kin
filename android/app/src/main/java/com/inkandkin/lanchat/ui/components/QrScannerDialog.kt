package com.inkandkin.lanchat.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Size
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.InvertedLuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.EnumMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun QrScannerDialog(
    onDismiss: () -> Unit,
    onResult: (String) -> Unit,
    onErrorHint: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var torchEnabled by remember { mutableStateOf(false) }
    var activeCamera by remember { mutableStateOf<Camera?>(null) }
    var boundCameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    val deliveredOnce = remember { AtomicBoolean(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            onErrorHint("未授予相机权限，仍可点击下方「从相册选二维码」识别截图")
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val decoded = decodeQrFromUri(context, uri)
                if (!decoded.isNullOrBlank()) {
                    if (deliveredOnce.compareAndSet(false, true)) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onResult(decoded)
                    }
                } else {
                    onErrorHint("未能从所选图片中识别出二维码，请确保二维码清晰完整")
                }
            }
        }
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0B0E))
        ) {
            if (hasCameraPermission) {
                val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
                DisposableEffect(Unit) {
                    onDispose {
                        runCatching { activeCamera?.cameraControl?.enableTorch(false) }
                        runCatching { boundCameraProvider?.unbindAll() }
                        activeCamera = null
                        boundCameraProvider = null
                        runCatching { analysisExecutor.shutdown() }
                    }
                }

                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        val previewView = PreviewView(ctx).apply {
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                        }
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener({
                            val provider = runCatching { cameraProviderFuture.get() }.getOrNull() ?: return@addListener
                            boundCameraProvider = provider
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val reader = createQrReader()
                            val analysis = ImageAnalysis.Builder()
                                .setTargetResolution(Size(1280, 720))
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                                .also { imageAnalysis ->
                                    imageAnalysis.setAnalyzer(analysisExecutor) { proxy ->
                                        val text = decodeQrFromImageProxy(proxy, reader)
                                        if (!text.isNullOrBlank() && deliveredOnce.compareAndSet(false, true)) {
                                            previewView.post {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onResult(text)
                                            }
                                        }
                                    }
                                }

                            runCatching {
                                provider.unbindAll()
                                activeCamera = provider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    analysis
                                )
                            }.onFailure {
                                previewView.post {
                                    onErrorHint("后置摄像头启动失败，请改用「从相册选二维码」")
                                }
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    }
                )

                ScannerReticleOverlay()
            } else {
                // 未授权相机时展示优雅引导与相册入口
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF231F1B),
                        modifier = Modifier.size(76.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.QrCodeScanner,
                                contentDescription = null,
                                tint = Color(0xFFD7B598),
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = "需要相机权限以实时扫描二维码",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "用于扫描电脑设置页的配对二维码或连接网址；你也可以直接从相册选取二维码截图。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFB3ADA6),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFC9A68B),
                            contentColor = Color(0xFF23180F)
                        )
                    ) {
                        Text("授予相机权限", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // 顶部栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.48f)
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "关闭扫码",
                            tint = Color.White
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.48f)
                ) {
                    Text(
                        text = "扫码一键连接",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }

                if (hasCameraPermission && activeCamera?.cameraInfo?.hasFlashUnit() == true) {
                    Surface(
                        shape = CircleShape,
                        color = if (torchEnabled) Color(0xFFC9A68B) else Color.Black.copy(alpha = 0.48f)
                    ) {
                        IconButton(
                            onClick = {
                                val next = !torchEnabled
                                torchEnabled = next
                                activeCamera?.cameraControl?.enableTorch(next)
                            }
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
                                contentDescription = "手电筒",
                                tint = if (torchEnabled) Color(0xFF23180F) else Color.White
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.size(48.dp))
                }
            }

            // 底部提示与相册选二维码按钮
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.56f)
                ) {
                    Text(
                        text = "将取景框对准电脑端「手机直连」页面的配对二维码或网址二维码，自动填入并完成绑定",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFEAE4DD),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }

                OutlinedButton(
                    onClick = {
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0xFF1E2026).copy(alpha = 0.88f),
                        contentColor = Color(0xFFF3E6D8)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("从相册选择二维码截图", fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun ScannerReticleOverlay() {
    val transition = rememberInfiniteTransition(label = "qrSweep")
    val sweepProgress by transition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sweepLine"
    )

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 0.99f } // 启用离屏混合以支持挖空蒙版
    ) {
        val boxSide = (size.minDimension * 0.66f).coerceIn(220.dp.toPx(), 300.dp.toPx())
        val left = (size.width - boxSide) / 2f
        val top = (size.height - boxSide) * 0.44f
        val rect = Rect(left, top, left + boxSide, top + boxSide)
        val radius = 26.dp.toPx()

        // 半透明暗色背景
        drawRect(color = Color.Black.copy(alpha = 0.54f))

        // 中央透明取景窗
        drawRoundRect(
            color = Color.Transparent,
            topLeft = Offset(rect.left, rect.top),
            size = rect.size,
            cornerRadius = CornerRadius(radius, radius),
            blendMode = BlendMode.Clear
        )

        // 细边框
        drawRoundRect(
            color = Color.White.copy(alpha = 0.28f),
            topLeft = Offset(rect.left, rect.top),
            size = rect.size,
            cornerRadius = CornerRadius(radius, radius),
            style = Stroke(width = 1.2.dp.toPx())
        )

        // 四角琥珀金护角
        val accent = Color(0xFFDAB694)
        val arm = 28.dp.toPx()
        val stroke = 3.6.dp.toPx()
        val corners = Path().apply {
            // 左上
            moveTo(rect.left, rect.top + arm)
            lineTo(rect.left, rect.top + 8.dp.toPx())
            quadraticTo(rect.left, rect.top, rect.left + 8.dp.toPx(), rect.top)
            lineTo(rect.left + arm, rect.top)
            // 右上
            moveTo(rect.right - arm, rect.top)
            lineTo(rect.right - 8.dp.toPx(), rect.top)
            quadraticTo(rect.right, rect.top, rect.right, rect.top + 8.dp.toPx())
            lineTo(rect.right, rect.top + arm)
            // 左下
            moveTo(rect.left, rect.bottom - arm)
            lineTo(rect.left, rect.bottom - 8.dp.toPx())
            quadraticTo(rect.left, rect.bottom, rect.left + 8.dp.toPx(), rect.bottom)
            lineTo(rect.left + arm, rect.bottom)
            // 右下
            moveTo(rect.right - arm, rect.bottom)
            lineTo(rect.right - 8.dp.toPx(), rect.bottom)
            quadraticTo(rect.right, rect.bottom, rect.right, rect.bottom - 8.dp.toPx())
            lineTo(rect.right, rect.bottom - arm)
        }
        drawPath(
            path = corners,
            color = accent,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )

        // 柔和扫描光束线
        val lineY = rect.top + rect.height * sweepProgress
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    accent.copy(alpha = 0.92f),
                    Color.Transparent
                ),
                startX = rect.left + 12.dp.toPx(),
                endX = rect.right - 12.dp.toPx()
            ),
            start = Offset(rect.left + 14.dp.toPx(), lineY),
            end = Offset(rect.right - 14.dp.toPx(), lineY),
            strokeWidth = 2.6.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

private fun createQrReader(): MultiFormatReader {
    val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
        put(DecodeHintType.POSSIBLE_FORMATS, listOf(BarcodeFormat.QR_CODE))
        put(DecodeHintType.CHARACTER_SET, "UTF-8")
        put(DecodeHintType.TRY_HARDER, true)
    }
    return MultiFormatReader().apply { setHints(hints) }
}

private fun decodeQrFromImageProxy(image: ImageProxy, reader: MultiFormatReader): String? {
    try {
        val plane = image.planes.firstOrNull() ?: return null
        val buffer = plane.buffer
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val width = image.width
        val height = image.height
        if (width <= 0 || height <= 0) return null

        val yBytes = ByteArray(width * height)
        if (pixelStride == 1 && rowStride == width) {
            buffer.rewind()
            buffer.get(yBytes, 0, yBytes.size)
        } else {
            val rowBuffer = ByteArray(rowStride)
            buffer.rewind()
            for (row in 0 until height) {
                val length = if (pixelStride == 1) width else (width - 1) * pixelStride + 1
                if (buffer.remaining() < length) break
                buffer.get(rowBuffer, 0, length)
                if (pixelStride == 1) {
                    System.arraycopy(rowBuffer, 0, yBytes, row * width, width)
                } else {
                    for (col in 0 until width) {
                        yBytes[row * width + col] = rowBuffer[col * pixelStride]
                    }
                }
                val skip = rowStride - length
                if (skip > 0 && buffer.remaining() >= skip) {
                    buffer.position(buffer.position() + skip)
                }
            }
        }

        val cropSize = (minOf(width, height) * 0.78f).toInt().coerceAtLeast(120)
        val left = (width - cropSize) / 2
        val top = (height - cropSize) / 2
        val source = PlanarYUVLuminanceSource(
            yBytes,
            width,
            height,
            left,
            top,
            cropSize,
            cropSize,
            false
        )

        runCatching {
            return reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
        }
        reader.reset()
        runCatching {
            return reader.decodeWithState(
                BinaryBitmap(HybridBinarizer(InvertedLuminanceSource(source)))
            ).text
        }
        return null
    } catch (_: Exception) {
        return null
    } finally {
        reader.reset()
        image.close()
    }
}

private suspend fun decodeQrFromUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOpts)
        }
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@runCatching null

        var sample = 1
        while (boundsOpts.outWidth / sample > 1600 || boundsOpts.outHeight / sample > 1600) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return@runCatching null

        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        bitmap.recycle()

        val reader = createQrReader()
        val source = RGBLuminanceSource(w, h, pixels)
        runCatching {
            return@withContext reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
        }
        reader.reset()
        runCatching {
            return@withContext reader.decodeWithState(
                BinaryBitmap(HybridBinarizer(InvertedLuminanceSource(source)))
            ).text
        }
        null
    }.getOrNull()
}
