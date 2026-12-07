package id.alfiansyah.bingoal.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import kotlin.test.Test
import kotlin.test.assertEquals

class ZoomTest {
    private val size = Size(400f, 800f)

    @Test
    fun pinchKeepsTheSpotUnderTheFingers() {
        val fingers = Offset(300f, 400f) // 100 px right of the centre
        val zoomed = Zoom().transformed(fingers, Offset.Zero, factor = 2f, size)

        assertEquals(2f, zoomed.scale)
        assertEquals(Offset(-100f, 0f), zoomed.offset) // that spot, now 200 px out, moved back under the fingers
    }

    @Test
    fun zoomStaysBetweenOneAndFiveAndEdgesStayInFrame() {
        assertEquals(Zoom(), Zoom().transformed(size.center, Offset(50f, 50f), factor = 0.5f, size))
        val far = Zoom().transformed(size.center, Offset(10_000f, -10_000f), factor = 10f, size)
        assertEquals(Zoom(5f, Offset(800f, -1600f)), far)
    }

    @Test
    fun doubleTapZoomsInThenBackOut() {
        val zoomed = Zoom().toggled(size.center, size)

        assertEquals(Zoom(2.5f, Offset.Zero), zoomed)
        assertEquals(Zoom(), zoomed.toggled(Offset(10f, 10f), size))
    }
}
