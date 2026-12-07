package id.alfiansyah.bingoal

import kotlin.test.Test
import kotlin.test.assertEquals

class SavedTest {
    @Test
    fun phonesUpdatedFromOlderVersionsFollowTheSystemLook() {
        val older = """{"me":{"id":"a","name":"Ana"},"qrsShown":2}"""

        assertEquals(Appearance.SYSTEM, protocolJson.decodeFromString<Saved>(older).appearance)
    }

    @Test
    fun chosenLookIsRemembered() {
        val saved = Saved(appearance = Appearance.LIGHT)

        assertEquals(saved, protocolJson.decodeFromString<Saved>(protocolJson.encodeToString(saved)))
    }

    @Test
    fun theRoleInTheWayIsWhateverThePhoneHolds() {
        val hosted = Hosted("Mine", CreatedRoom("ABC234", "key", emptyList()))
        val game = Game(RoomBundle("XYZ789", "Theirs", lineBonus = 50, missions = emptyList(), closed = false))
        val booth = BoothKey("XYZ789", "kopi", "Kopi", "s3cret")

        assertEquals(null, Saved().activeRole)
        assertEquals(Role.PLAYER, Saved(game = game).activeRole)
        assertEquals(Role.BOOTH, Saved(booth = booth).activeRole)
        assertEquals(Role.MASTER, Saved(game = game, hosted = hosted, booth = booth).activeRole)
    }
}
