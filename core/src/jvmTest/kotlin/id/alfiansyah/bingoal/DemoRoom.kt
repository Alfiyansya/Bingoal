package id.alfiansyah.bingoal

import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.Polygon
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import javax.imageio.ImageIO
import kotlin.io.encoding.Base64
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The judges' demo room: seven poster targets drawn here (so they are original and can be printed
 * or shown on a laptop screen) plus one demo booth.
 *
 * Every test run checks that no poster passes for another. To create the room on the server:
 * `BINGOAL_CREATE_DEMO=1 ./gradlew :core:jvmTest --tests '*DemoRoom*' --rerun`, which prints the
 * room code, the booth code and the master key (keep that one private).
 */
class DemoRoom {
    private val folder = File("../demo/targets")
    private val posters = listOf(
        Poster("Find the sun poster", Color(0xD7263D)) { g -> g.color = Color(0xFFD23F); g.fillOval(170, 150, 460, 460) },
        Poster("Find the mountain poster", Color(0x1B4F9C)) { g -> g.color = Color.WHITE; g.fill(Polygon(intArrayOf(400, 130, 670), intArrayOf(130, 620, 620), 3)) },
        Poster("Find the star poster", Color(0x2E8B3D)) { g -> g.color = Color(0xF72585); g.fill(star(400, 380, 270, 110)) },
        Poster("Find the barcode poster", Color.WHITE) { g ->
            g.color = Color.BLACK
            for (x in 60 until 740 step 80) g.fillRect(x, 60, 40, 600)
            g.color = Color(0xFF8C00)
            g.fillRect(300, 260, 200, 200)
        },
        Poster("Find the rings poster", Color(0x5B2A86)) { g ->
            g.color = Color(0x4CC9F0)
            g.stroke = BasicStroke(36f)
            for (r in listOf(80, 170, 260)) g.drawOval(400 - r, 380 - r, 2 * r, 2 * r)
        },
        Poster("Find the checkers poster", Color(0x0F7173)) { g ->
            g.color = Color(0xF4D35E)
            for (row in 0 until 4) for (col in 0 until 4) if ((row + col) % 2 == 0) g.fillRect(120 + col * 140, 90 + row * 140, 140, 140)
        },
        Poster("Find the plus poster", Color(0xF77F00)) { g ->
            g.color = Color(0x14213D)
            g.fillRect(320, 100, 160, 560)
            g.fillRect(120, 300, 560, 160)
        },
    )

    private class Poster(val title: String, val background: Color, val draw: (Graphics2D) -> Unit)

    @Test
    fun noPosterPassesForAnother() {
        val images = posters.mapIndexed { i, poster -> poster.image(i + 1) }
        val descriptors = images.map { it.descriptor() }
        for (i in descriptors.indices) {
            for (j in descriptors.indices) {
                if (i == j) continue
                val score = checkPhoto(images[i].argb(), images[i].width, images[i].height, descriptors[j]).similarity
                assertTrue(score < MATCH_THRESHOLD, "Poster ${i + 1} passes for poster ${j + 1} (%.2f)".format(score))
            }
        }
        if (System.getenv("BINGOAL_CREATE_DEMO") == "1") create(images, descriptors)
    }

    private fun create(images: List<BufferedImage>, descriptors: List<FloatArray>) {
        val photoMissions = posters.indices.map { i ->
            Mission("t${i + 1}", posters[i].title, kind = MissionKind.Photo(descriptors[i].toList(), Base64.encode(images[i].previewJpeg())))
        }
        val booth = Mission("demo-booth", "Visit the demo booth", kind = MissionKind.Booth("demo-booth", "Demo Booth"))
        val room = NewRoom("Bingoal Demo", photoMissions + booth, demo = true)
        val request = HttpRequest.newBuilder(URI("https://yqeewryluvjarjqfvmkx.supabase.co/functions/v1/bingoal/rooms"))
            .header("content-type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(protocolJson.encodeToString(room)))
            .build()
        val response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString())
        check(response.statusCode() == 201) { "Server said ${response.statusCode()}: ${response.body()}" }
        val created = protocolJson.decodeFromString<CreatedRoom>(response.body())
        println("Demo room ${created.code} · booth code ${created.booths.single().code} · master key ${created.masterKey}")
    }

    /** Draws poster [number], saving it under demo/targets the first time. */
    private fun Poster.image(number: Int): BufferedImage {
        val file = File(folder, "target-$number.png")
        if (file.exists()) return ImageIO.read(file)
        val image = BufferedImage(800, 800, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = background
        g.fillRect(0, 0, 800, 800)
        draw(g)
        g.color = if (background == Color.WHITE) Color.BLACK else Color.WHITE
        g.font = Font(Font.SANS_SERIF, Font.BOLD, 40)
        g.drawString("BINGOAL TARGET $number", 210, 750)
        g.dispose()
        folder.mkdirs()
        ImageIO.write(image, "png", file)
        return image
    }

    private fun star(cx: Int, cy: Int, outer: Int, inner: Int): Polygon {
        val star = Polygon()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) outer else inner
            val angle = Math.PI / 5 * i - Math.PI / 2
            star.addPoint((cx + r * cos(angle)).toInt(), (cy + r * sin(angle)).toInt())
        }
        return star
    }

    private fun BufferedImage.argb(): IntArray = getRGB(0, 0, width, height, null, 0, width)

    private fun BufferedImage.descriptor(): FloatArray = imageDescriptor(argb(), width, height)

    private fun BufferedImage.previewJpeg(): ByteArray {
        val small = BufferedImage(320, 320, BufferedImage.TYPE_INT_RGB)
        small.createGraphics().apply {
            setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            drawImage(this@previewJpeg, 0, 0, 320, 320, null)
            dispose()
        }
        return ByteArrayOutputStream().also { ImageIO.write(small, "jpg", it) }.toByteArray()
    }
}
