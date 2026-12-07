package id.alfiansyah.bingoal

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One JSON setup for app ↔ server traffic, so both sides read what the other writes. */
val protocolJson = Json { ignoreUnknownKeys = true }

@Serializable
data class Mission(
    val id: String,
    val title: String,
    val points: Int = 10,
    val kind: MissionKind,
)

@Serializable
sealed interface MissionKind {
    /**
     * [reference] is the target's [imageDescriptor]; [preview] is a small base64 JPEG of the target,
     * left out where only the rules are needed (the server's rule_missions).
     */
    @Serializable
    @SerialName("photo")
    data class Photo(val reference: List<Float>, val preview: String = "") : MissionKind

    /** [logo] is an optional small base64 JPEG of the booth's logo, shown on the mission. */
    @Serializable
    @SerialName("booth")
    data class Booth(val boothId: String, val boothName: String, val logo: String = "") : MissionKind

    /** Networking: photograph the own QR ([PLAYER_PREFIX]) of [count] other players in the room. */
    @Serializable
    @SerialName("meet")
    data class Meet(val count: Int) : MissionKind
}

@Serializable
sealed interface Proof {
    @Serializable
    @SerialName("photo")
    data class Photo(val descriptor: List<Float>) : Proof

    /** The text of the booth's QR, i.e. [BoothToken.encode]. */
    @Serializable
    @SerialName("booth")
    data class Booth(val token: String) : Proof

    /** The QR text of each player met, i.e. a [PLAYER_PREFIX] [BoothToken.encode]. */
    @Serializable
    @SerialName("meet")
    data class Meet(val qrs: List<String>) : Proof
}

/** Everything a player's phone needs to play the room offline. */
@Serializable
data class RoomBundle(
    val code: String,
    val name: String,
    val lineBonus: Int,
    val missions: List<Mission>,
    val closed: Boolean,
    val demo: Boolean = false,
    val started: Boolean = true,
)

const val MASTER_KEY_HEADER = "X-Master-Key"

/** A [demo] room also takes gallery photos, so judges can play on a simulator; real rooms need the camera. */
@Serializable
data class NewRoom(
    val name: String,
    val missions: List<Mission>,
    val lineBonus: Int = 50,
    val demo: Boolean = false,
)

/** Sent once to the Room Master: [masterKey] closes the room; booth codes go to the booth keepers. */
@Serializable
data class CreatedRoom(
    val code: String,
    val masterKey: String,
    val booths: List<BoothAccess>,
)

@Serializable
data class BoothAccess(
    val boothId: String,
    val boothName: String,
    val code: String,
)

/** What a booth keeper's phone gets for its booth code; [secret] signs the booth's QRs offline. */
@Serializable
data class BoothKey(
    val roomCode: String,
    val boothId: String,
    val boothName: String,
    val secret: String,
)

const val DEFAULT_AVATAR = "⭐"

/** [secret] signs this player's own QR for meet missions; only their phone and the server know it. */
@Serializable
data class Player(
    val id: String,
    val name: String,
    val avatar: String = DEFAULT_AVATAR,
    val secret: String = "",
)

/** [completedAt] is the player's device time in epoch seconds. */
@Serializable
data class Completion(
    val missionId: String,
    val completedAt: Long,
    val proof: Proof,
)

@Serializable
data class ResultBatch(
    val playerId: String,
    val completions: List<Completion>,
)

@Serializable
data class Verdict(
    val missionId: String,
    val rejection: Rejection?,
)

@Serializable
data class Standing(
    val playerId: String,
    val name: String,
    val score: Int,
    val lines: Int,
    val completed: Int,
    val avatar: String = DEFAULT_AVATAR,
    val ready: Boolean = false,
)

/** Also the lobby: before the game [started], standings say who is [Standing.ready]. */
@Serializable
data class Leaderboard(
    val standings: List<Standing>,
    val missionCounts: Map<String, Int>,
    val closed: Boolean,
    val started: Boolean = true,
)

enum class Rejection(val message: String) {
    WRONG_PROOF("This mission needs a different kind of proof."),
    PHOTO_MISMATCH("That doesn't look like the target. Try closer or from another angle."),
    QR_UNREADABLE("This is not a Bingoal booth QR."),
    QR_WRONG_BOOTH("This QR belongs to another booth."),
    QR_EXPIRED("This QR has expired. Ask for a new one."),
    QR_FORGED("This QR's signature is not valid."),
    QR_ALREADY_USED("Someone else already used this QR. Ask the booth for a new one."),
    QR_NOT_PLAYER("This is not a player's QR. Ask them to open My QR."),
    PLAYER_OTHER_ROOM("This player is in another room."),
    MEET_YOURSELF("That's your own QR. Meet someone else!"),
    MEET_AGAIN("You already met this player for this mission."),
    MEET_TOO_FEW("Meet more players to finish this mission."),
    UNKNOWN_MISSION("This mission is not part of the room."),
    ROOM_CLOSED("The room had already ended."),
    NOT_STARTED("The game hasn't started yet."),
}

/**
 * Why [proof] does not complete [playerId]'s [mission], or null if it does. Runs on the player's
 * phone while offline (no secrets) and again on the server, which knows the booth's
 * [boothSecret] and every player's secret in [playerSecrets].
 */
fun rejectionOf(
    mission: Mission,
    proof: Proof,
    roomCode: String,
    completedAt: Long,
    playerId: String,
    boothSecret: String? = null,
    playerSecrets: Map<String, String>? = null,
): Rejection? =
    when (val kind = mission.kind) {
        is MissionKind.Photo -> {
            val photo = proof as? Proof.Photo
            when {
                photo == null -> Rejection.WRONG_PROOF
                photo.descriptor.size != kind.reference.size -> Rejection.PHOTO_MISMATCH
                similarity(photo.descriptor.toFloatArray(), kind.reference.toFloatArray()) < MATCH_THRESHOLD ->
                    Rejection.PHOTO_MISMATCH
                else -> null
            }
        }
        is MissionKind.Booth -> {
            val token = (proof as? Proof.Booth)?.let { BoothToken.parse(it.token) }
            when {
                proof !is Proof.Booth -> Rejection.WRONG_PROOF
                token == null || token.prefix != BOOTH_PREFIX -> Rejection.QR_UNREADABLE
                token.roomId != roomCode || token.boothId != kind.boothId -> Rejection.QR_WRONG_BOOTH
                !token.isFresh(completedAt) -> Rejection.QR_EXPIRED
                boothSecret != null && !token.isSignedBy(boothSecret) -> Rejection.QR_FORGED
                else -> null
            }
        }
        is MissionKind.Meet -> {
            val qrs = (proof as? Proof.Meet)?.qrs
            when {
                qrs == null -> Rejection.WRONG_PROOF
                else -> qrs.firstNotNullOfOrNull { playerQrRejection(it, roomCode, playerId, playerSecrets) }
                    ?: Rejection.MEET_TOO_FEW.takeIf { qrs.mapNotNull { BoothToken.parse(it)?.boothId }.toSet().size < kind.count }
            }
        }
    }

/**
 * Why [qr] can't count as [playerId] meeting someone, or null. Without [playerSecrets] (on the
 * phone) the signature is left to the server.
 */
fun playerQrRejection(qr: String, roomCode: String, playerId: String, playerSecrets: Map<String, String>? = null): Rejection? {
    val token = BoothToken.parse(qr)
    return when {
        token == null || token.prefix != PLAYER_PREFIX -> Rejection.QR_NOT_PLAYER
        token.roomId != roomCode -> Rejection.PLAYER_OTHER_ROOM
        token.boothId == playerId -> Rejection.MEET_YOURSELF
        playerSecrets != null && playerSecrets[token.boothId]?.let(token::isSignedBy) != true -> Rejection.QR_FORGED
        else -> null
    }
}
