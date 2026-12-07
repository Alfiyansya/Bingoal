package id.alfiansyah.bingoal

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.uuid.Uuid

/**
 * Which build this is, and the `bingoal` Edge Function it talks to (supabase/deploy.sh deploys both projects).
 * Dev keeps the testing shortcuts: demo rooms, and one phone playing every role at once.
 */
enum class Env(val apiUrl: String, val demoRooms: Boolean, val oneRolePerPhone: Boolean) {
    DEV(STAGING_API_URL, demoRooms = true, oneRolePerPhone = false),
    STAGING(STAGING_API_URL, demoRooms = false, oneRolePerPhone = true),
    PROD("https://yqeewryluvjarjqfvmkx.supabase.co/functions/v1/bingoal/", demoRooms = false, oneRolePerPhone = true),
}

/** The Bingoal-staging Supabase project, shared by the dev and staging builds. */
private const val STAGING_API_URL = "https://uzgedfiuezgognfefszs.supabase.co/functions/v1/bingoal/"

/**
 * The app's state and everything that changes it; screens only read it and call these. Each method
 * is one use case; it reaches the server and the disk only through the [Backend] and [SavedStore] ports.
 */
class AppModel(private val storage: SavedStore, val env: Env, private val api: Backend) {
    var saved by mutableStateOf(storage.load())
        private set

    init {
        serverClockOffset = saved.clockOffset
        // Profiles from before meet missions have no secret to sign their QR with yet.
        if (saved.me?.secret == "") update { it.copy(me = it.me?.copy(secret = newSecret())) }
    }

    /** Whether the last sync reached the server. */
    var online by mutableStateOf(true)
        private set

    private fun update(change: (Saved) -> Saved) {
        saved = change(saved).copy(clockOffset = serverClockOffset)
        storage.save(saved)
    }

    fun setAppearance(appearance: Appearance) = update { it.copy(appearance = appearance) }

    fun setProfile(name: String, avatar: String) =
        update { it.copy(me = Player(it.me?.id ?: Uuid.random().toString(), name.trim(), avatar, it.me?.secret ?: newSecret())) }

    suspend fun join(code: String) {
        val me = checkNotNull(saved.me)
        val room = api.room(code)
        api.join(room.code, me)
        update { it.copy(game = Game(room)) }
    }

    fun leaveGame() = update { it.copy(game = null) }

    /** Tells the lobby this player is ready, then refreshes the lobby to show it. */
    suspend fun ready() {
        val game = checkNotNull(saved.game)
        api.ready(game.room.code, checkNotNull(saved.me).id)
        sync()
    }

    /** Checks [proof] on the phone and, if it passes, completes the mission; sync sends it later. */
    fun complete(missionId: String, proof: Proof): Rejection? =
        play { it.complete(missionId, proof, checkNotNull(saved.me).id, nowSeconds()) }

    /** Counts another player's [qr] towards a meet mission, completing it once enough players are met. */
    fun meet(missionId: String, qr: String): Rejection? =
        play { it.meet(missionId, qr, checkNotNull(saved.me).id, nowSeconds()) }

    private fun play(move: (Game) -> Pair<Game, Rejection?>): Rejection? {
        val (played, rejection) = move(checkNotNull(saved.game))
        if (rejection == null) update { it.copy(game = played) }
        return rejection
    }

    /** This player's own QR for other players' meet missions. Needs no network: the phone signs it itself. */
    fun myQr(): String {
        val me = checkNotNull(saved.me)
        return issueBoothToken(checkNotNull(saved.game).room.code, me.id, me.secret, nowSeconds(), prefix = PLAYER_PREFIX).encode()
    }

    /** Sends the outbox and fetches the leaderboard. Being offline is normal, so failures only flip [online]. */
    suspend fun sync() {
        val game = saved.game ?: return
        val me = saved.me ?: return
        fun Saved.sameGame(change: (Game) -> Game) = copy(game = this.game?.let { if (it.room.code == game.room.code) change(it) else it })
        online = try {
            if (game.outbox.isNotEmpty()) {
                val verdicts = api.submit(game.room.code, ResultBatch(me.id, game.outbox))
                update { it.sameGame { g -> g.settle(verdicts) } }
            }
            val leaderboard = api.leaderboard(game.room.code)
            update { it.sameGame { g -> g.copy(leaderboard = leaderboard) } }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun createRoom(room: NewRoom) {
        val created = api.createRoom(room)
        update { it.copy(hosted = Hosted(room.name, created, room.missions, room.lineBonus)) }
    }

    suspend fun hostedLeaderboard(): Leaderboard = api.leaderboard(checkNotNull(saved.hosted).room.code)

    suspend fun startHostedRoom() {
        val room = checkNotNull(saved.hosted).room
        api.start(room.code, room.masterKey)
        markHostedStarted()
    }

    /** Remembers that the game is on, so the Room Master goes straight to the dashboard from now on. */
    fun markHostedStarted() = update { it.copy(hosted = it.hosted?.copy(started = true)) }

    suspend fun closeHostedRoom() {
        val room = checkNotNull(saved.hosted).room
        api.close(room.code, room.masterKey)
    }

    fun forgetHostedRoom() = update { it.copy(hosted = null) }

    suspend fun enterBooth(code: String) {
        val key = api.boothKey(code)
        update { it.copy(booth = key, qrsShown = 0) }
    }

    /** A fresh single-use QR for the next player. Needs no network: the booth signs it itself. */
    fun nextQr(): String {
        val key = checkNotNull(saved.booth)
        update { it.copy(qrsShown = it.qrsShown + 1) }
        return issueBoothToken(key.roomCode, key.boothId, key.secret, nowSeconds()).encode()
    }

    fun leaveBooth() = update { it.copy(booth = null, qrsShown = 0) }

    /** The role to end before taking another; null if this phone is free or may play every role at once. */
    val roleInTheWay: Role? get() = if (env.oneRolePerPhone) saved.activeRole else null

    /** Ends [role] so this phone can take another. A hosted room is closed on the server first, so it needs the network. */
    suspend fun end(role: Role) = when (role) {
        Role.MASTER -> {
            closeHostedRoom()
            forgetHostedRoom()
        }
        Role.PLAYER -> leaveGame()
        Role.BOOTH -> leaveBooth()
    }
}

/**
 * Seconds to add to this phone's clock to get the server's, from the last answer's Date header (see
 * Api). QRs are stamped and checked in server time, so a phone set minutes off doesn't expire every
 * booth QR; [AppModel] keeps it in [Saved.clockOffset] for a booth phone that restarts offline.
 */
var serverClockOffset = 0L

fun nowSeconds(): Long = Clock.System.now().epochSeconds + serverClockOffset

/** Uuid.random() draws from the platform's secure random generator. */
private fun newSecret(): String = Uuid.random().toHexString()
