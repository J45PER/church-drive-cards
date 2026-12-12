package com.churchdrive.todo

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.churchdrive.app.ui.CdIcon
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.toneColors
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

/**
 * What a snap is: Auto (the default: a barcode in view is read at once, and a tap on the shutter sends a photo that Clive sorts into one product or a
 * list), or chosen by hand: a barcode (read as soon as it is in view), a product photo, or a photo of a list or receipt.
 */
enum class SnapMode(val label: String, val icon: String, val server: String) {
    Auto("Auto", "cd:eye", "auto"),
    Barcode("Barcode", "cd:qr-code", "barcode"),
    Product("Product", "cd:snapshot", "product"),
    List("List", "cd:checklist", "list"),
}

/**
 * The full-screen camera for Snap to Shop. With [scanOnly] it only reads a barcode, for an item already on a list (see [ItemScan]). A barcode is read by the phone itself (ML Kit) and only its number goes to the house; a product or
 * list photo is shrunk to 1280 px and sent to be read. The screen closes as soon as something is sent: the answer comes back as a toast or a sheet.
 */
@androidx.annotation.OptIn(ExperimentalGetImage::class)
@Composable
fun SnapScreen(vm: TodoModel, forEan: String? = null, scanOnly: Boolean = false, onClose: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val tone = toneColors(Tone.Shopping)
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }
    // [forEan] is a barcode the house did not know: the camera starts on Product and the photo is remembered under that barcode.
    var mode by remember { mutableStateOf(if (scanOnly) SnapMode.Barcode else if (forEan != null) SnapMode.Product else SnapMode.Auto) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torch by remember { mutableStateOf(false) }
    val modeNow = rememberUpdatedState(mode)
    var sent by remember { mutableStateOf(false) }
    val capture = remember { ImageCapture.Builder().build() }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A).build(),
        )
    }
    BackHandler { onClose() }
    // The camera stops with the screen, so nothing keeps it running behind the lists.
    DisposableEffect(Unit) {
        onDispose {
            runCatching { ProcessCameraProvider.getInstance(context).get().unbindAll() }
            scanner.close()
            executor.shutdown()
        }
    }
    fun send(action: () -> Unit) {
        if (sent) return
        sent = true
        action()
        onClose()
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (granted) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val view = PreviewView(ctx)
                    val future = ProcessCameraProvider.getInstance(ctx)
                    future.addListener({
                        val provider = future.get()
                        val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
                        val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                        analysis.setAnalyzer(executor) { proxy ->
                            val media = proxy.image
                            if (media == null || (modeNow.value != SnapMode.Barcode && modeNow.value != SnapMode.Auto) || sent) {
                                proxy.close()
                            } else {
                                val image = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
                                scanner.process(image)
                                    .addOnSuccessListener { codes ->
                                        val code = codes.firstOrNull()?.rawValue
                                        if (code != null) android.os.Handler(android.os.Looper.getMainLooper()).post { send { if (scanOnly) vm.itemScanCode(code) else vm.snapBarcode(code) } }
                                    }
                                    .addOnCompleteListener { proxy.close() }
                            }
                        }
                        provider.unbindAll()
                        camera = provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis, capture)
                    }, ContextCompat.getMainExecutor(ctx))
                    view
                },
            )
        }
        // The corners of the frame to aim at (nothing is drawn over the picture but these and the scan line).
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width * 0.78f
            val h = when (mode) { SnapMode.Barcode -> size.height * 0.22f; SnapMode.Auto -> size.height * 0.32f; else -> size.height * 0.42f }
            val left = (size.width - w) / 2f
            val top = size.height * 0.30f
            val len = 40.dp.toPx()
            val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            fun corner(x: Float, y: Float, dx: Float, dy: Float) {
                drawLine(Color.White, Offset(x, y), Offset(x + dx * len, y), stroke.width, StrokeCap.Round)
                drawLine(Color.White, Offset(x, y), Offset(x, y + dy * len), stroke.width, StrokeCap.Round)
            }
            corner(left, top, 1f, 1f)
            corner(left + w, top, -1f, 1f)
            corner(left, top + h, 1f, -1f)
            corner(left + w, top + h, -1f, -1f)
            if (mode == SnapMode.Barcode || mode == SnapMode.Auto) drawLine(tone.accent, Offset(left + 12.dp.toPx(), top + h / 2), Offset(left + w - 12.dp.toPx(), top + h / 2), 2.dp.toPx())
        }
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)).clickable(onClickLabel = "Close") { onClose() },
                contentAlignment = Alignment.Center,
            ) { CdIcon("cd:close", Color.White, 24.dp) }
            Text(if (scanOnly) "Scan barcode" else "Snap to shop", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            // The torch, for dark kitchens and cupboards; only on a phone that has one.
            if (camera?.cameraInfo?.hasFlashUnit() == true) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(if (torch) tone.accent else Color.White.copy(alpha = 0.14f))
                        .clickable(onClickLabel = if (torch) "Turn the torch off" else "Turn the torch on") {
                            torch = !torch
                            camera?.cameraControl?.enableTorch(torch)
                        },
                    contentAlignment = Alignment.Center,
                ) { CdIcon(if (torch) "cd:bolt" else "cd:bolt-outline", if (torch) tone.onAccent else Color.White, 24.dp) }
            } else Box(Modifier.size(44.dp))
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(
                if (!granted) "Allow the camera to snap things." else when (mode) {
                    SnapMode.Auto -> "Point at a barcode, or tap to snap a product or list"
                    SnapMode.Barcode -> "Point at a barcode"
                    SnapMode.Product -> if (forEan != null) "Photograph the product so Clive remembers this barcode" else "Fill the frame with the product"
                    SnapMode.List -> "Fit your list or receipt in the frame"
                },
                color = Color.White, fontSize = 15.sp,
            )
            // Auto first and chosen; the others are there when Clive guesses wrong. Small, so the shutter stays the main thing.
            if (forEan == null && !scanOnly) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SnapMode.entries.forEach { m ->
                    val on = m == mode
                    Column(
                        Modifier.width(78.dp).height(56.dp).clip(RoundedCornerShape(18.dp))
                            .background(if (on) tone.accent else Color.White.copy(alpha = 0.12f))
                            .clickable(onClickLabel = m.label) { mode = m },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        CdIcon(m.icon, if (on) tone.onAccent else Color.White, 20.dp)
                        Text(m.label, color = if (on) tone.onAccent else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            if (mode == SnapMode.Barcode) {
                Box(Modifier.height(76.dp), contentAlignment = Alignment.Center) { Text("It reads by itself", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp) }
            } else {
                Box(
                    Modifier.size(76.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.0f))
                        .clickable(enabled = granted && !sent, onClickLabel = "Take the photo") {
                            capture.takePicture(executor, object : ImageCapture.OnImageCapturedCallback() {
                                override fun onCaptureSuccess(image: ImageProxy) {
                                    val b64 = runCatching { shrink(image) }.getOrNull()
                                    image.close()
                                    val chosen = modeNow.value
                                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                                        if (b64 != null) send { vm.snapPhoto(b64, chosen.server, forEan.orEmpty()) }
                                    }
                                }

                                override fun onError(exception: ImageCaptureException) {}
                            })
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.size(76.dp)) {
                        drawCircle(Color.White, radius = size.minDimension / 2f - 2.dp.toPx(), style = Stroke(4.dp.toPx()))
                        drawCircle(tone.accent, radius = size.minDimension / 2f - 10.dp.toPx())
                    }
                }
            }
        }
    }
}

/** A captured frame as a base64 JPEG no larger than 1280 px on its long side (about 300 kB), the right way up. */
internal fun shrink(image: ImageProxy): String {
    val raw = image.toBitmap()
    val turned = Matrix().apply { postRotate(image.imageInfo.rotationDegrees.toFloat()) }
    var bmp = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, turned, true)
    val long = maxOf(bmp.width, bmp.height)
    if (long > 1280) {
        val scale = 1280f / long
        bmp = Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true)
    }
    val out = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.JPEG, 80, out)
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}
