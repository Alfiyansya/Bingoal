@file:OptIn(ExperimentalForeignApi::class)

package id.alfiansyah.bingoal.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import id.alfiansyah.bingoal.Bounds
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.CoreGraphics.CGBitmapContextCreate
import platform.CoreGraphics.CGColorSpaceCreateDeviceRGB
import platform.CoreGraphics.CGColorSpaceRelease
import platform.CoreGraphics.CGContextDrawImage
import platform.CoreGraphics.CGContextRelease
import platform.CoreGraphics.CGImageAlphaInfo
import platform.CoreGraphics.CGImageGetHeight
import platform.CoreGraphics.CGImageGetWidth
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.CoreImage.CIDetector
import platform.CoreImage.CIDetectorAccuracy
import platform.CoreImage.CIDetectorAccuracyHigh
import platform.CoreImage.CIDetectorTypeQRCode
import platform.CoreImage.CIQRCodeFeature
import platform.Foundation.NSData
import platform.Foundation.NSValue
import platform.UIKit.CGRectValue
import platform.UIKit.UIApplication
import platform.UIKit.UIColor
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIRectFill
import platform.UIKit.UIViewController
import platform.darwin.NSObject
import platform.posix.memcpy
import kotlin.math.floor

/**
 * ML Kit object detection, written in Swift (iosApp/MLKitObjectFinder.swift) because ML Kit for iOS
 * comes from CocoaPods. [find] gets an upright photo and returns the objects' frames in its pixels.
 */
interface ObjectFinder {
    fun find(photo: UIImage): List<NSValue>
}

/** Set by [MainViewController]. */
internal var objectFinder: ObjectFinder? = null

/** Uses UIImagePickerController; without a camera (the simulator) it opens the photo library instead. */
@Composable
actual fun rememberPhotoPicker(onPicture: (Picture?) -> Unit): (PhotoSource) -> Unit {
    val scope = rememberCoroutineScope()
    val deliver by rememberUpdatedState(onPicture)
    val delegate = remember {
        PickerDelegate { image ->
            if (image == null) {
                deliver(null)
            } else {
                scope.launch { deliver(withContext(Dispatchers.Default) { image.picture() }) }
            }
        }
    }
    return delegate::present
}

private class PickerDelegate(private val onImage: (UIImage?) -> Unit) :
    NSObject(),
    UIImagePickerControllerDelegateProtocol,
    UINavigationControllerDelegateProtocol {

    fun present(source: PhotoSource) {
        val camera = UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
        val picker = UIImagePickerController()
        picker.sourceType = if (source == PhotoSource.CAMERA && UIImagePickerController.isSourceTypeAvailable(camera)) {
            camera
        } else {
            UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypePhotoLibrary
        }
        picker.delegate = this
        topViewController()?.presentViewController(picker, animated = true, completion = null)
    }

    override fun imagePickerController(picker: UIImagePickerController, didFinishPickingMediaWithInfo: Map<Any?, *>) {
        picker.dismissViewControllerAnimated(true, completion = null)
        onImage(didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage)
    }

    override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
        picker.dismissViewControllerAnimated(true, completion = null)
        onImage(null)
    }
}

private fun topViewController(): UIViewController? {
    var top = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (top?.presentedViewController != null) top = top.presentedViewController
    return top
}

private fun UIImage.picture(): Picture? {
    val photo = upright(QR_SIDE)
    val (argb, width, height) = photo.upright(PIXELS_SIDE).argb() ?: return null
    val jpeg = UIImageJPEGRepresentation(photo.upright(PREVIEW_SIDE), 0.7)?.toByteArray() ?: return null
    val scale = width / photo.size.useContents { this.width }
    val objects = objectFinder?.find(photo).orEmpty().map { frame ->
        frame.CGRectValue.useContents {
            Bounds((origin.x * scale).toInt(), (origin.y * scale).toInt(), ((origin.x + size.width) * scale).toInt(), ((origin.y + size.height) * scale).toInt())
        }
    }
    return Picture(argb, width, height, jpeg, photo.qr(), objects)
}

/** Redraws the photo upright (applying its orientation) at most [maxSide] px on the long side, on white. */
private fun UIImage.upright(maxSide: Int): UIImage {
    val (w, h) = size.useContents { width to height }
    val scale = minOf(1.0, maxSide / maxOf(w, h))
    val width = floor(w * scale).coerceAtLeast(1.0)
    val height = floor(h * scale).coerceAtLeast(1.0)
    val format = UIGraphicsImageRendererFormat.defaultFormat().apply {
        this.scale = 1.0
        opaque = true
    }
    return UIGraphicsImageRenderer(CGSizeMake(width, height), format).imageWithActions {
        UIColor.whiteColor.setFill() // transparent logos and PNGs would turn black
        UIRectFill(CGRectMake(0.0, 0.0, width, height))
        drawInRect(CGRectMake(0.0, 0.0, width, height))
    }
}

private fun UIImage.argb(): Triple<IntArray, Int, Int>? {
    val image = CGImage ?: return null
    val width = CGImageGetWidth(image).toInt()
    val height = CGImageGetHeight(image).toInt()
    val rgbx = UByteArray(width * height * 4)
    rgbx.usePinned { pixels ->
        val space = CGColorSpaceCreateDeviceRGB()
        val context = CGBitmapContextCreate(
            pixels.addressOf(0), width.convert(), height.convert(), 8u, (width * 4).convert(), space,
            CGImageAlphaInfo.kCGImageAlphaNoneSkipLast.value,
        )
        CGContextDrawImage(context, CGRectMake(0.0, 0.0, width.toDouble(), height.toDouble()), image)
        CGContextRelease(context)
        CGColorSpaceRelease(space)
    }
    val argb = IntArray(width * height) { i ->
        val r = rgbx[i * 4].toInt()
        val g = rgbx[i * 4 + 1].toInt()
        val b = rgbx[i * 4 + 2].toInt()
        (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
    return Triple(argb, width, height)
}

private fun UIImage.qr(): String? {
    val image = CGImage ?: return null
    val detector = CIDetector.detectorOfType(CIDetectorTypeQRCode, context = null, options = mapOf(CIDetectorAccuracy to CIDetectorAccuracyHigh))
    return detector?.featuresInImage(platform.CoreImage.CIImage(cGImage = image))?.firstNotNullOfOrNull { (it as? CIQRCodeFeature)?.messageString }
}

private fun NSData.toByteArray(): ByteArray = ByteArray(length.toInt()).apply {
    if (isNotEmpty()) usePinned { memcpy(it.addressOf(0), bytes, length) }
}
