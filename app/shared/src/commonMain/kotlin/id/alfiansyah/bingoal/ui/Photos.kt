package id.alfiansyah.bingoal.ui

import androidx.compose.runtime.Composable
import id.alfiansyah.bingoal.Bounds
import kotlin.math.abs

/**
 * A photo from the camera or gallery, prepared by the platform: [argb] pixels (shrunk) for
 * [imageDescriptor], a small [jpeg] preview, the text of a QR code if the photo shows one, and the
 * [objects] ML Kit object detection found, in [argb] pixels.
 */
class Picture(
    val argb: IntArray,
    val width: Int,
    val height: Int,
    val jpeg: ByteArray,
    val qr: String?,
    val objects: List<Bounds>,
) {
    /** The object the photographer aimed at: the one nearest the middle. */
    val aimedAt: Bounds? get() = objects.minByOrNull { abs(it.left + it.right - width) + abs(it.top + it.bottom - height) }
}

enum class PhotoSource { CAMERA, GALLERY }

/** Returns a function that asks for a photo; [onPicture] gets null when the user backs out. */
@Composable
expect fun rememberPhotoPicker(onPicture: (Picture?) -> Unit): (PhotoSource) -> Unit

/** Long side of [Picture.argb]; the descriptor only looks at a 32×32 centre square. */
const val PIXELS_SIDE = 256

/**
 * Long side of [Picture.jpeg], the target preview players see, also full screen. A 640 px JPEG is
 * about 40 KB, so a 24-mission room is about 1.3 MB to download once and keep offline.
 */
const val PREVIEW_SIDE = 640

/** Long side used to find a QR; a booth QR must stay readable when it fills only part of the photo. */
const val QR_SIDE = 1280
