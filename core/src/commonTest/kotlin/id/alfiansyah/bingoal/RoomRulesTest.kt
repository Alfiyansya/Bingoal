package id.alfiansyah.bingoal

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RoomRulesTest {
    private val now = 1_700_000_000L
    private val match = Proof.Photo(listOf(1f, 0f, 0f))
    private val booth = Mission("visit-kopi", "Visit Kopi", kind = MissionKind.Booth("kopi", "Kopi Nusantara"))
    private val missions = (1..7).map(::photo) + booth
    private val room = RoomBundle("DEVFEST", "DevFest", lineBonus = 50, missions = missions, closed = false)

    private fun photo(i: Int) = Mission("m$i", "Target $i", kind = MissionKind.Photo(listOf(1f, 0f, 0f), preview = ""))

    private fun qr(secret: String) = Proof.Booth(issueBoothToken("DEVFEST", "kopi", secret, now).encode())

    private fun check(completion: Completion, closedAt: Long? = null, at: Long = now): Rejection? =
        judge(room, completion, closedAt, at, boothSecrets = mapOf("kopi" to "s3cret"), playerId = "a", playerSecrets = emptyMap())

    @Test
    fun playableRoomPassesValidation() {
        NewRoom("DevFest", missions).validate()
    }

    @Test
    fun roomWhoseMissionsFitNoBoardIsRejected() {
        assertFailsWith<IllegalArgumentException> { NewRoom("DevFest", missions.drop(1)).validate() }
    }

    @Test
    fun duplicateMissionIdsAreRejected() {
        assertFailsWith<IllegalArgumentException> { NewRoom("DevFest", missions.drop(1) + photo(2)).validate() }
    }

    @Test
    fun meetMissionAsksForOneToTenPlayers() {
        val meet = { n: Int -> Mission("meet", "Meet people", kind = MissionKind.Meet(n)) }
        NewRoom("DevFest", missions.drop(1) + meet(10)).validate()
        assertFailsWith<IllegalArgumentException> { NewRoom("DevFest", missions.drop(1) + meet(0)).validate() }
        assertFailsWith<IllegalArgumentException> { NewRoom("DevFest", missions.drop(1) + meet(11)).validate() }
    }

    @Test
    fun twoMissionsForTheSameBoothAreRejected() {
        val again = booth.copy(id = "visit-kopi-again")
        assertFailsWith<IllegalArgumentException> { NewRoom("DevFest", missions.drop(1) + again).validate() }
    }

    @Test
    fun boothIdWithADotIsRejected() {
        val dotted = Mission("visit", "Visit", kind = MissionKind.Booth("ko.pi", "Kopi"))
        assertFailsWith<IllegalArgumentException> { NewRoom("DevFest", missions.dropLast(1) + dotted).validate() }
    }

    @Test
    fun unknownMissionIsRejected() {
        assertEquals(Rejection.UNKNOWN_MISSION, check(Completion("nope", now, match)))
    }

    @Test
    fun photoProofIsRechecked() {
        assertNull(check(Completion("m1", now, match)))
        assertEquals(Rejection.PHOTO_MISMATCH, check(Completion("m1", now, Proof.Photo(listOf(0f, 1f, 0f)))))
    }

    @Test
    fun boothQrMustBeSignedWithTheBoothSecret() {
        assertNull(check(Completion("visit-kopi", now, qr("s3cret"))))
        assertEquals(Rejection.QR_FORGED, check(Completion("visit-kopi", now, qr("guess"))))
    }

    @Test
    fun offlineResultsFromBeforeTheEndCountDuringTheGracePeriod() {
        val closedAt = now

        assertNull(check(Completion("m1", closedAt - 10, match), closedAt, at = closedAt + 600))
        assertEquals(Rejection.ROOM_CLOSED, check(Completion("m2", closedAt + 5, match), closedAt, at = closedAt + 600))
        assertEquals(
            Rejection.ROOM_CLOSED,
            check(Completion("m3", closedAt - 10, match), closedAt, at = closedAt + GRACE_SECONDS + 1),
        )
    }

    @Test
    fun leaderboardAddsLineBonusUsingEachPlayersOwnBoard() {
        val firstRowOfA = boardFor(missions.map { it.id }, "a").cells.take(3).filterNotNull()

        val board = leaderboard(
            room,
            listOf(
                PlayerProgress("b", "B", mapOf("m1" to now)),
                PlayerProgress("a", "A", firstRowOfA.associateWith { now }),
            ),
        )

        assertEquals(listOf("a" to 3 * 10 + 50, "b" to 10), board.standings.map { it.playerId to it.score })
        assertEquals(1, board.standings.first().lines)
        assertEquals(3, board.standings.first().completed)
        assertEquals(if ("m1" in firstRowOfA) 2 else 1, board.missionCounts["m1"])
    }

    @Test
    fun equalScoresGoToWhoGotThereFirst() {
        val board = leaderboard(
            room,
            listOf(PlayerProgress("late", "L", mapOf("m1" to now + 60)), PlayerProgress("early", "E", mapOf("m1" to now))),
        )

        assertEquals(listOf("early", "late"), board.standings.map { it.playerId })
    }

    @Test
    fun leaderboardSaysWhetherTheRoomClosed() {
        assertTrue(leaderboard(room.copy(closed = true), emptyList()).closed)
    }

    @Test
    fun nothingCountsBeforeTheRoomMasterStartsTheGame() {
        val waiting = room.copy(started = false)
        assertEquals(Rejection.NOT_STARTED, judge(waiting, Completion("m1", now, match), null, now, emptyMap(), "a", emptyMap()))
    }

    @Test
    fun lobbyShowsWhoIsReadyAndWhetherTheGameStarted() {
        val board = leaderboard(
            room.copy(started = false),
            listOf(PlayerProgress("a", "A", emptyMap(), avatar = "🦊", ready = true), PlayerProgress("b", "B", emptyMap())),
        )

        assertFalse(board.started)
        assertEquals(listOf(Triple("A", "🦊", true), Triple("B", DEFAULT_AVATAR, false)), board.standings.map { Triple(it.name, it.avatar, it.ready) })
    }
}
