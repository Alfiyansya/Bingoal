package id.alfiansyah.bingoal

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.sqrt

// ponytail: picked on synthetic images in PhotoMatchTest; tune with real venue photos before the event.
const val MATCH_THRESHOLD = 0.7f

private const val GRID = 32 // the photo's centre square is shrunk to GRID×GRID pixels
private const val CELLS = 4 // edge-direction histograms per row and column
private const val DIRECTIONS = 8
private const val COLOR_REGIONS = 2 // colour mix per region and column, so where a colour sits counts
private const val HUES = 8 // colour bins per region, plus one for white/grey
private const val NEUTRAL_WEIGHT = 0.25f // white/grey is mostly wall or paper, not what makes a target
private const val COLOR_WEIGHT = 0.7f
private const val PI_F = PI.toFloat()

class PhotoCheck(
    val descriptor: FloatArray,
    val similarity: Float,
) {
    val isMatch: Boolean get() = similarity >= MATCH_THRESHOLD
}

/** Where ML Kit object detection found an object, in pixels of the photo; right and bottom exclusive. */
data class Bounds(val left: Int, val top: Int, val right: Int, val bottom: Int)

/**
 * Fingerprint of the [focus] box stretched to a square, so an object gives the same fingerprint in
 * photos of any shape; without one, of the centre square (the viewfinder). Edge directions per
 * region plus the colour mix. Pure Kotlin, so Android, iOS and the server compute the same numbers.
 */
fun imageDescriptor(argb: IntArray, width: Int, height: Int, focus: Bounds? = null): FloatArray =
    describe(shrink(argb, width, height, focus))

/**
 * Compares the centre square and the square around each detected object with [reference], so the
 * target counts wherever it sits in the photo. Tries all four quarter turns too, because devices
 * store photo orientation differently (EXIF).
 */
fun checkPhoto(argb: IntArray, width: Int, height: Int, reference: FloatArray, objects: List<Bounds> = emptyList()): PhotoCheck =
    (listOf(null) + objects).asSequence()
        .flatMap { focus -> generateSequence(shrink(argb, width, height, focus), ::rotate).take(4) }
        .map { describe(it) }
        .map { PhotoCheck(it, similarity(it, reference)) }
        .maxBy { it.similarity }

/** Cosine similarity; 1 = same picture, around 0 = unrelated. */
fun similarity(a: FloatArray, b: FloatArray): Float {
    require(a.size == b.size) { "Descriptors differ in size: ${a.size} vs ${b.size}" }
    var dot = 0f
    var normA = 0f
    var normB = 0f
    for (i in a.indices) {
        dot += a[i] * b[i]
        normA += a[i] * a[i]
        normB += b[i] * b[i]
    }
    return if (normA == 0f || normB == 0f) 0f else dot / sqrt(normA * normB)
}

/** Averages the [focus] box (or the centre square) down to GRID×GRID packed RGB pixels. */
private fun shrink(argb: IntArray, width: Int, height: Int, focus: Bounds? = null): IntArray {
    require(argb.size == width * height) { "Expected ${width * height} pixels, got ${argb.size}" }
    val short = minOf(width, height)
    require(short >= GRID) { "Photo must be at least ${GRID}px on its short side" }
    val (left, top, right, bottom) = focus?.within(width, height) ?: Bounds((width - short) / 2, (height - short) / 2, (width + short) / 2, (height + short) / 2)
    val w = right - left
    val h = bottom - top
    return IntArray(GRID * GRID) { cell ->
        val x0 = left + cell % GRID * w / GRID
        val x1 = left + (cell % GRID + 1) * w / GRID
        val y0 = top + cell / GRID * h / GRID
        val y1 = top + (cell / GRID + 1) * h / GRID
        var r = 0
        var g = 0
        var b = 0
        for (y in y0 until y1) {
            for (x in x0 until x1) {
                val p = argb[y * width + x]
                r += (p shr 16) and 0xff
                g += (p shr 8) and 0xff
                b += p and 0xff
            }
        }
        val n = (x1 - x0) * (y1 - y0)
        ((r / n) shl 16) or ((g / n) shl 8) or (b / n)
    }
}

/** The box cut to the photo, and at least GRID px each way so every cell averages some pixels. */
private fun Bounds.within(width: Int, height: Int): Bounds {
    fun span(start: Int, end: Int, size: Int): Pair<Int, Int> {
        val from = start.coerceIn(0, size)
        val to = end.coerceIn(0, size)
        val length = (to - from).coerceIn(GRID, size)
        val begin = ((from + to - length) / 2).coerceIn(0, size - length)
        return begin to begin + length
    }
    val (x0, x1) = span(left, right, width)
    val (y0, y1) = span(top, bottom, height)
    return Bounds(x0, y0, x1, y1)
}

private fun rotate(img: IntArray): IntArray = IntArray(img.size) { i -> img[(GRID - 1 - i % GRID) * GRID + i / GRID] }

private fun describe(img: IntArray): FloatArray {
    val gray = FloatArray(img.size) { i ->
        val p = img[i]
        0.299f * ((p shr 16) and 0xff) + 0.587f * ((p shr 8) and 0xff) + 0.114f * (p and 0xff)
    }
    val edges = FloatArray(CELLS * CELLS * DIRECTIONS)
    val cellSide = GRID / CELLS
    for (y in 1 until GRID - 1) {
        for (x in 1 until GRID - 1) {
            val dx = gray[y * GRID + x + 1] - gray[y * GRID + x - 1]
            val dy = gray[(y + 1) * GRID + x] - gray[(y - 1) * GRID + x]
            val direction = (atan2(dy, dx) + PI_F) % PI_F // edges have no sign: 0 until π
            val bin = (direction / PI_F * DIRECTIONS).toInt().coerceAtMost(DIRECTIONS - 1)
            val cell = y / cellSide * CELLS + x / cellSide
            edges[cell * DIRECTIONS + bin] += sqrt(dx * dx + dy * dy)
        }
    }
    // Hue and saturation ignore how bright the venue lighting is.
    val colors = FloatArray(COLOR_REGIONS * COLOR_REGIONS * (HUES + 1))
    for (i in img.indices) {
        val p = img[i]
        val r = (p shr 16) and 0xff
        val g = (p shr 8) and 0xff
        val b = p and 0xff
        val max = maxOf(r, g, b)
        val spread = (max - minOf(r, g, b)).toFloat()
        if (max < 40) continue // near-black pixels have no reliable colour
        val bin = if (spread * 4 < max) {
            HUES // low saturation: white or grey
        } else {
            val hue = when (max) {
                r -> (g - b) / spread
                g -> 2 + (b - r) / spread
                else -> 4 + (r - g) / spread
            }
            ((hue + 6) % 6 / 6 * HUES).toInt().coerceAtMost(HUES - 1)
        }
        val region = i / GRID * COLOR_REGIONS / GRID * COLOR_REGIONS + i % GRID * COLOR_REGIONS / GRID
        colors[region * (HUES + 1) + bin] += if (bin == HUES) NEUTRAL_WEIGHT else 1f
    }
    // Edge histograms are dense: centre them so unrelated images score near 0, not near 1.
    // Colour histograms are mostly empty bins: centring would make every pair look alike.
    val colorPart = unitLength(colors)
    return unitLength(edges.centred()) + FloatArray(colorPart.size) { colorPart[it] * COLOR_WEIGHT }
}

private fun FloatArray.centred(): FloatArray {
    val mean = average().toFloat()
    return FloatArray(size) { this[it] - mean }
}

private fun unitLength(v: FloatArray): FloatArray {
    val norm = sqrt(v.fold(0f) { acc, x -> acc + x * x })
    return if (norm == 0f) v else FloatArray(v.size) { v[it] / norm }
}
