package id.alfiansyah.bingoal

import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/**
 * Shows how real phone photos score against their targets, to tune [MATCH_THRESHOLD].
 *
 * ```
 * calibration/<target>/target.jpg    the image a Room Master would upload
 * calibration/<target>/<photo>.jpg   photos of that target, framed in the centre square
 * calibration/<other>/<photo>.jpg    (no target file) venue photos that must match nothing
 * ```
 *
 * Run `./gradlew :core:jvmTest --tests '*PhotoCalibration*' --rerun`, then read
 * `calibration/report.txt`. Does nothing when `calibration/` does not exist.
 */
class PhotoCalibration {
    private val root = File("../calibration")

    @Test
    fun report() {
        if (!root.isDirectory) return
        val folders = root.listFiles(File::isDirectory).orEmpty().sortedBy { it.name }
        val targets = folders.mapNotNull { dir ->
            dir.images().firstOrNull { it.nameWithoutExtension == "target" }?.let { dir.name to it.pixels().descriptor() }
        }.toMap()
        val same = mutableListOf<Float>()
        val other = mutableListOf<Float>()
        val out = StringBuilder("Threshold now: %.2f\n\n".format(MATCH_THRESHOLD))
        out.appendLine("%-36s %6s  %-22s %s".format("photo", "own", "best other target", "result"))

        for (dir in folders) {
            for (file in dir.images().filter { it.nameWithoutExtension != "target" }) {
                val photo = file.pixels()
                val scores = targets.mapValues { (_, ref) -> checkPhoto(photo.argb, photo.width, photo.height, ref).similarity }
                val own = scores[dir.name]?.also(same::add)
                val rivals = scores - dir.name
                other += rivals.values
                val best = rivals.maxByOrNull { it.value }
                val result = when {
                    own != null && own < MATCH_THRESHOLD -> "MISSED"
                    best != null && best.value >= MATCH_THRESHOLD -> "FALSE MATCH (${best.key})"
                    else -> "ok"
                }
                out.appendLine(
                    "%-36s %6s  %-22s %s".format(
                        "${dir.name}/${file.name}".take(36),
                        own?.let { "%.2f".format(it) } ?: "-",
                        best?.let { "%.2f %s".format(it.value, it.key) } ?: "-",
                        result,
                    ),
                )
            }
        }

        out.appendLine()
        if (same.isNotEmpty()) out.appendLine("Own-target scores:   lowest %.2f, median %.2f".format(same.min(), same.sorted()[same.size / 2]))
        if (other.isNotEmpty()) out.appendLine("Other-target scores: highest %.2f".format(other.max()))
        if (same.isNotEmpty() && other.isNotEmpty()) {
            out.appendLine(
                if (same.min() > other.max()) {
                    "Suggested threshold: %.2f (halfway between the two)".format((same.min() + other.max()) / 2)
                } else {
                    "Scores overlap: no threshold separates them. Check the MISSED / FALSE MATCH rows."
                },
            )
        }
        val unreadable = root.walk().filter { it.extension.lowercase() == "heic" }.count()
        if (unreadable > 0) out.appendLine("Skipped $unreadable .heic file(s): export them as JPEG.")

        File(root, "report.txt").writeText(out.toString())
        println(out)
    }

    private fun File.images() =
        listFiles { f -> f.extension.lowercase() in setOf("jpg", "jpeg", "png") }.orEmpty().sortedBy { it.name }

    private class Pixels(val argb: IntArray, val width: Int, val height: Int)

    private fun File.pixels(): Pixels {
        val image = ImageIO.read(this) ?: error("Cannot read $this")
        return Pixels(image.getRGB(0, 0, image.width, image.height, null, 0, image.width), image.width, image.height)
    }

    private fun Pixels.descriptor() = imageDescriptor(argb, width, height)
}
