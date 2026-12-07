package id.alfiansyah.bingoal

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameTest {
    private val now = 1_700_000_000L
    private val match = Proof.Photo(listOf(1f, 0f, 0f))
    private val booth = Mission("visit-kopi", "Visit Kopi", kind = MissionKind.Booth("kopi", "Kopi Nusantara"))
    private val missions = (1..7).map { Mission("m$it", "Target $it", kind = MissionKind.Photo(listOf(1f, 0f, 0f), "")) } + booth
    private val game = Game(RoomBundle("DEVFEST", "DevFest", lineBonus = 50, missions = missions, closed = false))

    private fun qr(issuedAt: Long) = Proof.Booth(issueBoothToken("DEVFEST", "kopi", "s3cret", issuedAt).encode())

    @Test
    fun matchingPhotoCompletesTheMissionAndQueuesItForTheServer() {
        val (played, rejection) = game.complete("m1", match, "a", now)

        assertNull(rejection)
        assertEquals(setOf("m1"), played.done.keys)
        assertEquals(listOf(Completion("m1", now, match)), played.outbox)
    }

    @Test
    fun wrongPhotoChangesNothing() {
        val (played, rejection) = game.complete("m1", Proof.Photo(listOf(0f, 1f, 0f)), "a", now)

        assertEquals(Rejection.PHOTO_MISMATCH, rejection)
        assertEquals(game, played)
    }

    @Test
    fun expiredBoothQrIsRejectedOffline() {
        assertEquals(Rejection.QR_EXPIRED, game.complete("visit-kopi", qr(issuedAt = now - 60), "a", now).second)
        assertNull(game.complete("visit-kopi", qr(issuedAt = now), "a", now).second)
    }

    @Test
    fun acceptedResultsLeaveTheOutbox() {
        val played = game.complete("m1", match, "a", now).first.complete("m2", match, "a", now).first

        val settled = played.settle(listOf(Verdict("m1", null)))

        assertEquals(listOf("m2"), settled.outbox.map { it.missionId })
        assertEquals(setOf("m1", "m2"), settled.done.keys)
    }

    @Test
    fun rejectedResultReopensTheMissionWithTheReason() {
        val played = game.complete("visit-kopi", qr(issuedAt = now), "a", now).first

        val settled = played.settle(listOf(Verdict("visit-kopi", Rejection.QR_ALREADY_USED)))

        assertEquals(emptyList(), settled.outbox)
        assertEquals(emptySet(), settled.done.keys)
        assertEquals(mapOf("visit-kopi" to Rejection.QR_ALREADY_USED), settled.reopened)
    }

    @Test
    fun completingAReopenedMissionClearsTheReason() {
        val reopened = game.copy(reopened = mapOf("visit-kopi" to Rejection.QR_ALREADY_USED))

        assertEquals(emptyMap(), reopened.complete("visit-kopi", qr(issuedAt = now), "a", now).first.reopened)
    }

    private val meetGame = game.copy(room = game.room.copy(missions = missions.dropLast(1) + Mission("meet", "Meet two people", kind = MissionKind.Meet(2))))

    private fun playerQr(id: String, issuedAt: Long = now) = issueBoothToken("DEVFEST", id, "$id-secret", issuedAt, prefix = PLAYER_PREFIX).encode()

    @Test
    fun meetMissionCompletesOnceEnoughDifferentPlayersAreMet() {
        val (once, first) = meetGame.meet("meet", playerQr("b"), "a", now)
        assertNull(first)
        assertEquals(emptySet(), once.done.keys)
        assertEquals(Rejection.MEET_AGAIN, once.meet("meet", playerQr("b"), "a", now).second)

        val (twice, second) = once.meet("meet", playerQr("c"), "a", now)

        assertNull(second)
        assertEquals(setOf("meet"), twice.done.keys)
        assertEquals(emptyMap(), twice.met)
        assertEquals(2, (twice.outbox.single().proof as Proof.Meet).qrs.size)
    }

    @Test
    fun staleOrOwnPlayerQrIsRejectedOffline() {
        assertEquals(Rejection.QR_EXPIRED, meetGame.meet("meet", playerQr("b", issuedAt = now - 60), "a", now).second)
        assertEquals(Rejection.MEET_YOURSELF, meetGame.meet("meet", playerQr("a"), "a", now).second)
        assertEquals(Rejection.QR_NOT_PLAYER, meetGame.meet("meet", qr(issuedAt = now).token, "a", now).second)
    }

    @Test
    fun localScoreCountsLinesOnThePlayersOwnBoard() {
        val firstRow = game.board("a").cells.take(3).filterNotNull()
        val played = firstRow.fold(game) { g, id ->
            g.complete(id, if (id == "visit-kopi") qr(issuedAt = now) else match, "a", now).first
        }

        assertEquals(1, played.lines("a"))
        assertEquals(3 * 10 + 50, played.score("a"))
    }

    @Test
    fun lobbyEndsWhenTheServerSaysTheGameStarted() {
        val waiting = game.copy(room = game.room.copy(started = false))

        assertFalse(waiting.started)
        assertTrue(waiting.copy(leaderboard = Leaderboard(emptyList(), emptyMap(), closed = false, started = true)).started)
    }

    @Test
    fun savedStateSurvivesJson() {
        val saved = Saved(me = Player("a", "Ana"), game = game.complete("m1", match, "a", now).first)

        assertEquals(saved, protocolJson.decodeFromString<Saved>(protocolJson.encodeToString(saved)))
    }
}
