package id.alfiansyah.bingoal

import kotlinx.serialization.Serializable

/** After the room closes, results completed before the end still count for this long. */
const val GRACE_SECONDS = 30 * 60L

/** Throws [IllegalArgumentException] when the room can't be played. */
fun NewRoom.validate() {
    boardSide(missions.size)
    require(missions.distinctBy { it.id }.size == missions.size) { "Mission IDs must be unique" }
    val booths = missions.mapNotNull { it.kind as? MissionKind.Booth }
    require(booths.distinctBy { it.boothId }.size == booths.size) { "Booth IDs must be unique" }
    require(booths.none { '.' in it.boothId }) { "Booth IDs must not contain '.'" }
    require(missions.all { (it.kind as? MissionKind.Meet)?.count?.let { n -> n in 1..10 } ?: true }) { "Meet 1 to 10 players" }
}

/**
 * The server's check of [playerId]'s completion. What only the database knows (a result already
 * accepted, a QR already used) is left to the caller.
 */
fun judge(
    room: RoomBundle,
    completion: Completion,
    closedAt: Long?,
    now: Long,
    boothSecrets: Map<String, String>,
    playerId: String,
    playerSecrets: Map<String, String>,
): Rejection? {
    val mission = room.missions.find { it.id == completion.missionId } ?: return Rejection.UNKNOWN_MISSION
    if (!room.started) return Rejection.NOT_STARTED
    if (closedAt != null && (completion.completedAt > closedAt || now > closedAt + GRACE_SECONDS)) {
        return Rejection.ROOM_CLOSED
    }
    val secret = (mission.kind as? MissionKind.Booth)?.let { boothSecrets.getValue(it.boothId) }
    return rejectionOf(mission, completion.proof, room.code, completion.completedAt, playerId, secret, playerSecrets)
}

/** A player's accepted missions, each with the server time (epoch seconds) it was accepted. */
@Serializable
data class PlayerProgress(
    val id: String,
    val name: String,
    val accepted: Map<String, Long>,
    val avatar: String = DEFAULT_AVATAR,
    val ready: Boolean = false,
)

/** Highest score first; equal scores go to whoever finished their last mission first. */
fun leaderboard(room: RoomBundle, players: List<PlayerProgress>): Leaderboard {
    val ids = room.missions.map { it.id }
    val standings = players
        .sortedBy { it.accepted.values.maxOrNull() ?: 0 }
        .map { player ->
            val board = boardFor(ids, player.id)
            val done = player.accepted.keys
            Standing(
                player.id, player.name, score(board, room.missions, done, room.lineBonus), board.completedLines(done).size, done.size,
                player.avatar, player.ready,
            )
        }
        .sortedByDescending { it.score } // stable, so equal scores keep the earlier finisher first
    return Leaderboard(standings, ids.associateWith { id -> players.count { id in it.accepted } }, room.closed, room.started)
}
