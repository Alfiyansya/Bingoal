package id.alfiansyah.bingoal

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue

class EdgeTest {
    private val now = 1_700_000_000L
    private val booth = Mission("visit-kopi", "Visit Kopi", kind = MissionKind.Booth("kopi", "Kopi Nusantara"))
    private val missions = (1..7).map { Mission("m$it", "Target $it", kind = MissionKind.Photo(listOf(1f, 0f, 0f), "")) } + booth
    private val room = RoomBundle("DEVFEST", "DevFest", lineBonus = 50, missions = missions, closed = false)

    @Test
    fun validRoomComesBackWithItsDefaultsSpelledOut() {
        val stored = validateRoomJson("""{"name":"DevFest","missions":${protocolJson.encodeToString(missions)}}""")

        assertTrue(""""lineBonus":50""" in stored)
        assertTrue(""""points":10""" in stored)
    }

    @Test
    fun boothLogoIsStoredWithTheRoom() {
        val withLogo = missions.dropLast(1) + booth.copy(kind = MissionKind.Booth("kopi", "Kopi Nusantara", logo = "LOGO"))
        val stored = validateRoomJson("""{"name":"DevFest","missions":${protocolJson.encodeToString(withLogo)}}""")

        assertTrue(""""logo":"LOGO"""" in stored)
    }

    @Test
    fun unplayableRoomThrows() {
        assertFails { validateRoomJson("""{"name":"DevFest","missions":[]}""") }
    }

    @Test
    fun acceptedBoothQrReturnsItsTokenIdToReserve() {
        val token = issueBoothToken("DEVFEST", "kopi", "s3cret", now)
        val completion = """{"missionId":"visit-kopi","completedAt":$now,"proof":{"type":"booth","token":"${token.encode()}"}}"""
        val request = """{"room":${protocolJson.encodeToString(room)},"completion":$completion,"now":$now,"boothSecrets":{"kopi":"s3cret"},"playerId":"a"}"""

        assertEquals("""{"rejection":null,"tokenId":"${token.tokenId}"}""", judgeJson(request))
    }

    @Test
    fun rejectedCompletionReturnsTheReason() {
        val completion = """{"missionId":"m1","completedAt":$now,"proof":{"type":"photo","descriptor":[0,1,0]}}"""
        val request = """{"room":${protocolJson.encodeToString(room)},"completion":$completion,"now":$now,"boothSecrets":{},"playerId":"a"}"""

        assertEquals("""{"rejection":"PHOTO_MISMATCH","tokenId":null}""", judgeJson(request))
    }

    @Test
    fun missionsWithoutTheirPhotosAreJudgedTheSame() {
        val photoOnly = missions.dropLast(1).map { """{"id":"${it.id}","title":"${it.title}","kind":{"type":"photo","reference":[1,0,0]}}""" }
        val booth = """{"id":"visit-kopi","title":"Visit Kopi","kind":{"type":"booth","boothId":"kopi","boothName":"Kopi Nusantara"}}"""
        val lean = """{"code":"DEVFEST","name":"DevFest","lineBonus":50,"missions":[${(photoOnly + booth).joinToString(",")}],"closed":false}"""
        val completion = """{"missionId":"m1","completedAt":$now,"proof":{"type":"photo","descriptor":[1,0,0]}}"""

        assertEquals("""{"rejection":null,"tokenId":null}""", judgeJson("""{"room":$lean,"completion":$completion,"now":$now,"boothSecrets":{},"playerId":"a"}"""))
    }

    @Test
    fun meetIsCheckedAgainstThePlayersSecrets() {
        val meetRoom = room.copy(missions = missions.dropLast(1) + Mission("meet", "Meet someone", kind = MissionKind.Meet(1)))
        val qr = issueBoothToken("DEVFEST", "b", "b-secret", now, prefix = PLAYER_PREFIX).encode()
        val completion = """{"missionId":"meet","completedAt":$now,"proof":{"type":"meet","qrs":["$qr"]}}"""
        fun judge(secret: String) = judgeJson(
            """{"room":${protocolJson.encodeToString(meetRoom)},"completion":$completion,"now":$now,"boothSecrets":{},"playerId":"a","playerSecrets":{"b":"$secret"}}""",
        )

        assertEquals("""{"rejection":null,"tokenId":null}""", judge("b-secret"))
        assertEquals("""{"rejection":"QR_FORGED","tokenId":null}""", judge("guess"))
    }

    @Test
    fun leaderboardIsComputedFromPlayersProgress() {
        val request = """{"room":${protocolJson.encodeToString(room)},"players":[{"id":"a","name":"A","accepted":{"m1":$now}}]}"""

        val board = protocolJson.decodeFromString<Leaderboard>(leaderboardJson(request))

        assertEquals(listOf(Standing("a", "A", 10, 0, 1)), board.standings)
    }
}
