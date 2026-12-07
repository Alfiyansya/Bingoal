@file:OptIn(ExperimentalJsExport::class)

package id.alfiansyah.bingoal

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// Entry points for the Supabase Edge Function (TypeScript), which owns HTTP and the database.
// Everything crosses as JSON text, so TypeScript never touches Kotlin types.

private val edgeJson = Json(protocolJson) { encodeDefaults = true }

@Serializable
private class JudgeRequest(
    val room: RoomBundle,
    val completion: Completion,
    val closedAt: Long? = null,
    val now: Long,
    val boothSecrets: Map<String, String>,
    val playerId: String,
    val playerSecrets: Map<String, String> = emptyMap(),
)

/** [tokenId] is set for an accepted booth QR; the caller must reserve it so the QR works only once. */
@Serializable
private class JudgeResult(val rejection: Rejection?, val tokenId: String?)

@Serializable
private class LeaderboardRequest(val room: RoomBundle, val players: List<PlayerProgress>)

/** The [NewRoom] as it should be stored, defaults spelled out; throws when it can't be played. */
@JsExport
fun validateRoomJson(newRoom: String): String =
    edgeJson.encodeToString(edgeJson.decodeFromString<NewRoom>(newRoom).also { it.validate() })

@JsExport
fun judgeJson(request: String): String {
    val r = edgeJson.decodeFromString<JudgeRequest>(request)
    val rejection = judge(r.room, r.completion, r.closedAt, r.now, r.boothSecrets, r.playerId, r.playerSecrets)
    val qr = (r.completion.proof as? Proof.Booth)?.takeIf { rejection == null }
    return edgeJson.encodeToString(JudgeResult(rejection, qr?.let { BoothToken.parse(it.token)?.tokenId }))
}

@JsExport
fun leaderboardJson(request: String): String =
    edgeJson.decodeFromString<LeaderboardRequest>(request).let { edgeJson.encodeToString(leaderboard(it.room, it.players)) }
