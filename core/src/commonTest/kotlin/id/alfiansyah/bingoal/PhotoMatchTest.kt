package id.alfiansyah.bingoal

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val WHITE = 0xFFFFFFFF.toInt()
private const val BLACK = 0xFF000000.toInt()
private const val GRAY = 0xFF808080.toInt()
private const val RED = 0xFFE53935.toInt()
private const val BLUE = 0xFF1E88E5.toInt()
private const val GREEN = 0xFF43A047.toInt()
private const val YELLOW = 0xFFFDD835.toInt()

/** Stand-in for a venue poster: red disc top-left, blue bar at the bottom, black diagonal. */
private fun poster(u: Float, v: Float): Int = when {
    hypot(u - 0.3f, v - 0.3f) < 0.2f -> RED
    v > 0.75f && u in 0.2f..0.9f -> BLUE
    abs(u - v) < 0.04f -> BLACK
    else -> WHITE
}

/** Same colours as [poster], different layout. */
private fun otherPoster(u: Float, v: Float): Int = when {
    hypot(u - 0.7f, v - 0.6f) < 0.2f -> BLUE
    u < 0.25f && v in 0.1f..0.8f -> RED
    abs(u + v - 1f) < 0.04f -> BLACK
    else -> WHITE
}

private fun rings(u: Float, v: Float): Int = if ((hypot(u - 0.5f, v - 0.5f) * 10).toInt() % 2 == 0) GREEN else YELLOW

/** Renders [target] into the centre square of a [width]×[height] photo, like a player framing it. */
private fun photo(
    width: Int,
    height: Int,
    target: (Float, Float) -> Int,
    fill: Float = 1f,
    quarterTurns: Int = 0,
    brightness: Float = 1f,
): IntArray {
    val side = minOf(width, height)
    return IntArray(width * height) { i ->
        val u = ((i % width - (width - side) / 2f) / side - 0.5f) / fill + 0.5f
        val v = ((i / width - (height - side) / 2f) / side - 0.5f) / fill + 0.5f
        if (u !in 0f..1f || v !in 0f..1f) return@IntArray dim(GRAY, brightness)
        var (tu, tv) = u to v
        repeat(quarterTurns) {
            val t = tu
            tu = tv
            tv = 1f - t
        }
        dim(target(tu, tv), brightness)
    }
}

/** A busy [width]×[height] photo with [target] drawn small into [bounds], where the detector found it. */
private fun scene(width: Int, height: Int, target: (Float, Float) -> Int, bounds: Bounds): IntArray =
    IntArray(width * height) { i ->
        val x = i % width
        val y = i / width
        if (x in bounds.left until bounds.right && y in bounds.top until bounds.bottom) {
            target((x - bounds.left).toFloat() / (bounds.right - bounds.left), (y - bounds.top).toFloat() / (bounds.bottom - bounds.top))
        } else {
            rings(x.toFloat() / width, y.toFloat() / height)
        }
    }

private fun dim(argb: Int, factor: Float): Int {
    fun channel(shift: Int) = ((argb shr shift and 0xff) * factor).toInt().coerceIn(0, 255) shl shift
    return (0xFF shl 24) or channel(16) or channel(8) or channel(0)
}

class PhotoMatchTest {
    private val reference = imageDescriptor(photo(240, 240, ::poster), 240, 240)

    private fun assertMatch(pixels: IntArray, width: Int, height: Int) {
        val check = checkPhoto(pixels, width, height, reference)
        assertTrue(check.isMatch, "similarity ${check.similarity}")
    }

    private fun assertNoMatch(pixels: IntArray, width: Int, height: Int) {
        val check = checkPhoto(pixels, width, height, reference)
        assertFalse(check.isMatch, "similarity ${check.similarity}")
    }

    @Test
    fun targetMatchesItself() {
        val check = checkPhoto(photo(240, 240, ::poster), 240, 240, reference)

        assertTrue(check.similarity > 0.99f, "similarity ${check.similarity}")
    }

    @Test
    fun landscapePhotoWithTargetInCentreMatches() {
        assertMatch(photo(400, 300, ::poster, fill = 0.85f), 400, 300)
    }

    @Test
    fun photoTakenInAnyOrientationMatches() {
        for (turns in 1..3) assertMatch(photo(300, 400, ::poster, quarterTurns = turns), 300, 400)
    }

    @Test
    fun darkerPhotoMatches() {
        assertMatch(photo(240, 240, ::poster, brightness = 0.6f), 240, 240)
    }

    @Test
    fun differentTargetDoesNotMatch() {
        assertNoMatch(photo(240, 240, ::rings), 240, 240)
    }

    @Test
    fun samePaletteDifferentLayoutDoesNotMatch() {
        assertNoMatch(photo(240, 240, ::otherPoster), 240, 240)
    }

    @Test
    fun blankPhotoDoesNotMatch() {
        assertNoMatch(IntArray(240 * 240) { WHITE }, 240, 240)
    }

    @Test
    fun serverRecheckOfSubmittedDescriptorGivesSameSimilarity() {
        val check = checkPhoto(photo(400, 300, ::poster, fill = 0.85f), 400, 300, reference)

        assertEquals(check.similarity, similarity(check.descriptor, reference))
    }

    @Test
    fun objectFoundByTheDetectorMatchesWhereverItSits() {
        val found = Bounds(20, 150, 120, 250)
        val pixels = scene(400, 300, ::poster, found)

        assertNoMatch(pixels, 400, 300)
        val check = checkPhoto(pixels, 400, 300, reference, listOf(found))
        assertTrue(check.isMatch, "similarity ${check.similarity}")
        assertEquals(check.similarity, similarity(check.descriptor, reference))
    }

    @Test
    fun otherObjectFoundByTheDetectorDoesNotMatch() {
        val found = Bounds(20, 150, 120, 250)
        val check = checkPhoto(scene(400, 300, ::otherPoster, found), 400, 300, reference, listOf(found))

        assertFalse(check.isMatch, "similarity ${check.similarity}")
    }

    @Test
    fun targetPhotoIsDescribedByTheObjectInIt() {
        val found = Bounds(260, 40, 380, 160)
        val target = imageDescriptor(scene(400, 300, ::poster, found), 400, 300, focus = found)
        val check = checkPhoto(photo(240, 240, ::poster), 240, 240, target)

        assertTrue(check.isMatch, "similarity ${check.similarity}")
    }

    @Test
    fun tallObjectInANarrowGalleryImageMatchesACameraPhoto() {
        val inGallery = Bounds(25, 62, 93, 252) // a TV remote in a 9:20 phone photo
        val target = imageDescriptor(scene(115, 256, ::poster, inGallery), 115, 256, focus = inGallery)
        val inCamera = Bounds(60, 25, 133, 230) // the same remote, framed by a player in 3:4
        val check = checkPhoto(scene(192, 256, ::poster, inCamera), 192, 256, target, listOf(inCamera))

        assertTrue(check.isMatch, "similarity ${check.similarity}")
    }

    @Test
    fun photoSmallerThanTheGridIsRejected() {
        assertFailsWith<IllegalArgumentException> { imageDescriptor(IntArray(100), 10, 10) }
    }
}
