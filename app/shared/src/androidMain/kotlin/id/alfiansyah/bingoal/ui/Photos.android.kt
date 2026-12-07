package id.alfiansyah.bingoal.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import id.alfiansyah.bingoal.Bounds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume

/**
 * The camera runs inside the app: behind the system camera app, Android kills Bingoal for memory on
 * many phones, and the photo is lost. The gallery uses the system photo picker.
 */
@Composable
actual fun rememberPhotoPicker(onPicture: (Picture?) -> Unit): (PhotoSource) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val deliver by rememberUpdatedState(onPicture)
    var camera by rememberSaveable { mutableStateOf(false) }

    fun receive(photo: () -> Bitmap?) {
        scope.launch { deliver(withContext(Dispatchers.Default) { runCatching { photo()?.picture() }.getOrNull() }) }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) camera = true else deliver(null)
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) deliver(null) else receive { context.decode(uri, QR_SIDE) }
    }
    if (camera) {
        CameraDialog(
            onShot = { shot ->
                camera = false
                receive { shot }
            },
            onClose = {
                camera = false
                deliver(null)
            },
        )
    }
    return { source ->
        when (source) {
            PhotoSource.CAMERA ->
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    camera = true
                } else {
                    permission.launch(Manifest.permission.CAMERA)
                }
            PhotoSource.GALLERY ->
                try {
                    gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                } catch (_: ActivityNotFoundException) {
                    deliver(null)
                }
        }
    }
}

@Composable
private fun CameraDialog(onShot: (Bitmap) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val controller = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_CAPTURE)
            imageCaptureResolutionSelector = ResolutionSelector.Builder()
                .setResolutionStrategy(ResolutionStrategy(Size(QR_SIDE, QR_SIDE * 3 / 4), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                .build()
        }
    }
    DisposableEffect(controller, lifecycle) {
        controller.bindToLifecycle(lifecycle)
        onDispose { controller.unbind() }
    }
    var busy by remember { mutableStateOf(false) }

    fun shoot() {
        busy = true
        controller.takePicture(
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) = onShot(image.use { it.toBitmap().rotated(it.imageInfo.rotationDegrees) })

                override fun onError(exception: ImageCaptureException) {
                    busy = false
                }
            },
        )
    }

    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(
                factory = {
                    PreviewView(it).apply {
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        this.controller = controller
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.align(Alignment.Start).size(40.dp).clip(CircleShape).background(Color.Black.tint(0x80)).tap(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) { Text("✕", color = Color.White, fontSize = 16.sp) }
                Spacer(Modifier.weight(1f))
                Hint("Point at the target and hold still", color = Color.White, size = 13.sp)
                Spacer(Modifier.height(20.dp))
                Box(
                    Modifier.size(76.dp).border(4.dp, Color.White, CircleShape).padding(8.dp).clip(CircleShape).background(Color.White)
                        .tap(enabled = !busy, onClick = ::shoot),
                    contentAlignment = Alignment.Center,
                ) { if (busy) Spinner(Colors.primary, 28.dp) }
            }
        }
    }
}

/** Shrinks the photo for [imageDescriptor] and the preview, and looks for a QR and objects in it. */
private suspend fun Bitmap.picture(): Picture {
    val photo = scaledTo(QR_SIDE).onWhite()
    val small = photo.scaledTo(PIXELS_SIDE)
    val argb = IntArray(small.width * small.height).also { small.getPixels(it, 0, small.width, 0, 0, small.width, small.height) }
    val jpeg = ByteArrayOutputStream().also { photo.scaledTo(PREVIEW_SIDE).compress(Bitmap.CompressFormat.JPEG, 70, it) }.toByteArray()
    val scale = small.width.toFloat() / photo.width
    val objects = findObjects(photo).map { Bounds((it.left * scale).toInt(), (it.top * scale).toInt(), (it.right * scale).toInt(), (it.bottom * scale).toInt()) }
    return Picture(argb, small.width, small.height, jpeg, findQr(photo), objects)
}

/** Decodes at most [maxSide] px on the long side; Android 9+ also turns the photo upright. */
private fun Context.decode(uri: Uri, maxSide: Int): Bitmap? {
    if (Build.VERSION.SDK_INT >= 28) {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { decoder, info, _ ->
            val scale = maxSide.toFloat() / maxOf(info.size.width, info.size.height)
            if (scale < 1) decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE // getPixels can't read hardware bitmaps
        }
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
}

private fun Bitmap.scaledTo(maxSide: Int): Bitmap {
    val scale = maxSide.toFloat() / maxOf(width, height)
    if (scale >= 1) return this
    return Bitmap.createScaledBitmap(this, (width * scale).toInt().coerceAtLeast(1), (height * scale).toInt().coerceAtLeast(1), true)
}

/** Transparent pixels (logos, PNGs) on white, as on paper; JPEG and the matcher would see them black. */
private fun Bitmap.onWhite(): Bitmap {
    if (!hasAlpha()) return this
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
        Canvas(it).apply {
            drawColor(android.graphics.Color.WHITE)
            drawBitmap(this@onWhite, 0f, 0f, null)
        }
    }
}

private fun Bitmap.rotated(degrees: Int): Bitmap =
    if (degrees == 0) this else Bitmap.createBitmap(this, 0, 0, width, height, Matrix().apply { postRotate(degrees.toFloat()) }, true)

private suspend fun findQr(bitmap: Bitmap): String? =
    BarcodeScanning.getClient(BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()).use { scanner ->
        scanner.process(InputImage.fromBitmap(bitmap, 0)).awaitOr(emptyList()).firstNotNullOfOrNull { it.rawValue }
    }

/** ML Kit object detection: up to five prominent objects, in [bitmap] pixels. */
private suspend fun findObjects(bitmap: Bitmap) =
    ObjectDetection.getClient(ObjectDetectorOptions.Builder().setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE).enableMultipleObjects().build()).use { detector ->
        detector.process(InputImage.fromBitmap(bitmap, 0)).awaitOr(emptyList()).map { it.boundingBox }
    }

private suspend fun <T> Task<T>.awaitOr(fallback: T): T = suspendCancellableCoroutine { result ->
    addOnSuccessListener { result.resume(it) }
    addOnFailureListener { result.resume(fallback) }
}
