package id.alfiansyah.bingoal.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ApiTest {
    @Test
    fun theDateHeaderTellsHowFarThisPhoneClockIsOff() {
        val serverNow = 1_796_648_643L // Mon, 07 Dec 2026 13:04:03 GMT
        assertEquals(-180, offsetTo("Mon, 07 Dec 2026 13:04:03 GMT", now = serverNow + 180))
        assertEquals(0, offsetTo("Mon, 07 Dec 2026 13:04:03 GMT", now = serverNow))
        assertNull(offsetTo("not a date", now = serverNow))
    }
}
