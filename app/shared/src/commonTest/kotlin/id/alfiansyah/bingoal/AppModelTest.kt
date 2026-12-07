package id.alfiansyah.bingoal

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock

class AppModelTest {
    private val backend = FakeBackend()
    private val store = MemoryStore()
    private val model = AppModel(store, Env.DEV, backend)

    private fun joinAndComplete(code: String) = blocking {
        model.setProfile("Ana", DEFAULT_AVATAR)
        model.join(code)
        assertNull(model.complete("m1", MATCH))
    }

    @Test
    fun resultsWaitInTheOutboxUntilTheServerIsBack() {
        joinAndComplete("DEVFEST")
        backend.reachable = false
        blocking { model.sync() }

        assertFalse(model.online)
        assertEquals(listOf("m1"), model.saved.game?.outbox?.map { it.missionId })
        assertEquals(model.saved, store.saved) // a restart keeps the outbox

        backend.reachable = true
        blocking { model.sync() }

        val game = checkNotNull(model.saved.game)
        assertTrue(model.online)
        assertEquals(emptyList(), game.outbox)
        assertEquals(setOf("m1"), game.done.keys)
        assertEquals(backend.leaderboard, game.leaderboard)
    }

    @Test
    fun aRejectedResultReopensItsMission() {
        joinAndComplete("DEVFEST")
        backend.verdict = Rejection.PHOTO_MISMATCH
        blocking { model.sync() }

        val game = checkNotNull(model.saved.game)
        assertEquals(emptySet(), game.done.keys)
        assertEquals(mapOf("m1" to Rejection.PHOTO_MISMATCH), game.reopened)
        assertEquals(emptyList(), game.outbox)
    }

    @Test
    fun aSyncThatEndsAfterSwitchingRoomsLeavesTheNewRoomAlone() {
        joinAndComplete("DEVFEST")
        backend.verdict = Rejection.PHOTO_MISMATCH
        backend.duringSubmit = {
            model.leaveGame()
            model.join("KOTLIN")
        }
        blocking { model.sync() }

        val game = checkNotNull(model.saved.game)
        assertEquals(Game(roomOf("KOTLIN")), game) // no verdicts or leaderboard from the old room
    }

    @Test
    fun aPhoneClockMinutesFastStillTakesAFreshBoothQr() = blocking {
        backend.serverAhead = -180 // this phone runs 3 minutes fast; the booth's clock is right
        model.setProfile("Ana", DEFAULT_AVATAR)
        model.join("DEVFEST")
        val qr = issueBoothToken("DEVFEST", "kopi", "s3cret", Clock.System.now().epochSeconds - 180).encode()

        assertNull(model.complete("visit-kopi", Proof.Booth(qr)))
    }

    @Test
    fun aBoothRestartedOfflineKeepsServerTime() = blocking {
        backend.serverAhead = 120
        model.enterBooth("35KR8V")
        backend.reachable = false
        serverClockOffset = 0 // a new process starts on the phone's own clock
        val restarted = AppModel(store, Env.DEV, backend)

        val issuedAt = checkNotNull(BoothToken.parse(restarted.nextQr())).issuedAt
        assertTrue(issuedAt - Clock.System.now().epochSeconds in 119..121)
    }

    @Test
    fun endingTheMasterRoleOfflineKeepsTheMasterKey() = blocking {
        model.createRoom(NewRoom("DevFest", roomOf("DEVFEST").missions))
        model.startHostedRoom()
        backend.reachable = false

        assertTrue(runCatching { model.end(Role.MASTER) }.isFailure)
        assertEquals(true, model.saved.hosted?.started) // still held, so closing can be retried

        backend.reachable = true
        model.end(Role.MASTER)
        assertNull(model.saved.hosted)
    }
}

private val MATCH = Proof.Photo(listOf(1f, 0f, 0f))

private fun roomOf(code: String) = RoomBundle(
    code,
    "DevFest",
    lineBonus = 50,
    missions = (1..8).map { Mission("m$it", "Target $it", kind = MissionKind.Photo(MATCH.descriptor)) } +
        Mission("visit-kopi", "Visit Kopi", kind = MissionKind.Booth("kopi", "Kopi Nusantara")),
    closed = false,
)

/**
 * A server that answers at once: it fails while not [reachable], and gives every result [verdict].
 * Its clock is [serverAhead] seconds ahead of this phone's, which each answer reports as Api does.
 */
private class FakeBackend : Backend {
    var reachable = true
    var verdict: Rejection? = null
    var duringSubmit: suspend () -> Unit = {}
    var serverAhead = 0L
    val leaderboard = Leaderboard(emptyList(), emptyMap(), closed = false)

    private fun <T> answer(value: () -> T): T {
        if (!reachable) error("offline")
        serverClockOffset = serverAhead
        return value()
    }

    override suspend fun room(code: String): RoomBundle = answer { roomOf(code) }

    override suspend fun join(code: String, player: Player) = answer {}

    override suspend fun submit(code: String, batch: ResultBatch): List<Verdict> {
        duringSubmit()
        return answer { batch.completions.map { Verdict(it.missionId, verdict) } }
    }

    override suspend fun leaderboard(code: String): Leaderboard = answer { leaderboard }

    override suspend fun createRoom(room: NewRoom): CreatedRoom = answer { CreatedRoom("DEVFEST", "master-key", emptyList()) }

    override suspend fun boothKey(code: String): BoothKey = answer { BoothKey(code, "b1", "Booth 1", "booth-secret") }

    override suspend fun ready(code: String, playerId: String) = answer {}

    override suspend fun start(code: String, masterKey: String) = answer {}

    override suspend fun close(code: String, masterKey: String) = answer {}
}

private class MemoryStore : SavedStore {
    var saved = Saved()

    override fun load(): Saved = saved

    override fun save(saved: Saved) {
        this.saved = saved
    }
}

/** Runs [block] to its end; the fakes never suspend, so it needs no dispatcher. */
private fun blocking(block: suspend () -> Unit) {
    var result: Result<Unit>? = null
    block.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
    checkNotNull(result) { "block suspended" }.getOrThrow()
}
