package id.alfiansyah.bingoal

import kotlinx.serialization.Serializable

/**
 * A room this phone plays in. Missions complete on the phone straight away, offline too; the
 * [outbox] holds what the server hasn't judged yet, and [reopened] what it turned down, and why.
 * [met] holds the player QRs scanned so far for each unfinished meet mission.
 */
@Serializable
data class Game(
    val room: RoomBundle,
    val done: Map<String, Long> = emptyMap(), // mission ID → device time it was completed
    val outbox: List<Completion> = emptyList(),
    val reopened: Map<String, Rejection> = emptyMap(),
    val leaderboard: Leaderboard? = null,
    val met: Map<String, List<String>> = emptyMap(),
)

fun Game.board(playerId: String): Board = boardFor(room.missions.map { it.id }, playerId)

fun Game.lines(playerId: String): Int = board(playerId).completedLines(done.keys).size

fun Game.score(playerId: String): Int = score(board(playerId), room.missions, done.keys, room.lineBonus)

val Game.closed: Boolean get() = room.closed || leaderboard?.closed == true

/** Until the Room Master starts the game, the player waits in the lobby. */
val Game.started: Boolean get() = room.started || leaderboard?.started == true

/** Checks [playerId]'s [proof] on the phone, without the network; a passing proof completes the mission. */
fun Game.complete(missionId: String, proof: Proof, playerId: String, now: Long): Pair<Game, Rejection?> {
    val mission = room.missions.first { it.id == missionId }
    rejectionOf(mission, proof, room.code, now, playerId)?.let { return this to it }
    val played = copy(
        done = done + (missionId to now),
        outbox = outbox + Completion(missionId, now, proof),
        reopened = reopened - missionId,
    )
    return played to null
}

/**
 * Counts another player's [qr] towards a meet mission; once enough players are met, the mission
 * completes. Only the phone can tell a QR is fresh, so a screenshot passed around soon stops working.
 */
fun Game.meet(missionId: String, qr: String, playerId: String, now: Long): Pair<Game, Rejection?> {
    val kind = room.missions.first { it.id == missionId }.kind as MissionKind.Meet
    val scans = met[missionId].orEmpty()
    val token = BoothToken.parse(qr)
    val rejection = playerQrRejection(qr, room.code, playerId) ?: when {
        token?.isFresh(now) != true -> Rejection.QR_EXPIRED
        scans.any { BoothToken.parse(it)?.boothId == token.boothId } -> Rejection.MEET_AGAIN
        else -> null
    }
    if (rejection != null) return this to rejection
    if (scans.size + 1 < kind.count) return copy(met = met + (missionId to scans + qr)) to null
    return copy(met = met - missionId).complete(missionId, Proof.Meet(scans + qr), playerId, now)
}

/** Applies the server's verdicts: judged results leave the outbox, and rejected ones reopen their mission. */
fun Game.settle(verdicts: List<Verdict>): Game {
    val rejected = verdicts.mapNotNull { v -> v.rejection?.let { v.missionId to it } }.toMap()
    val judged = verdicts.map { it.missionId }.toSet()
    return copy(
        outbox = outbox.filter { it.missionId !in judged },
        done = done - rejected.keys,
        reopened = reopened + rejected,
    )
}
