package id.alfiansyah.bingoal

import kotlinx.serialization.Serializable

/** Everything the app remembers between launches. One room per role keeps it simple. */
@Serializable
data class Saved(
    val me: Player? = null,
    val game: Game? = null,
    val hosted: Hosted? = null,
    val booth: BoothKey? = null,
    val qrsShown: Int = 0,
    val appearance: Appearance = Appearance.SYSTEM,
    /** The last known [serverClockOffset]. */
    val clockOffset: Long = 0,
)

/** What this phone does in a room: play it, run it as Room Master, or keep one of its booths. */
enum class Role { PLAYER, MASTER, BOOTH }

/** The role this phone has now, if any. Dev builds may hold all three; then the Room Master's comes first. */
val Saved.activeRole: Role?
    get() = when {
        hosted != null -> Role.MASTER
        game != null -> Role.PLAYER
        booth != null -> Role.BOOTH
        else -> null
    }

/** Light or dark look; [SYSTEM] follows the phone's own setting. */
@Serializable
enum class Appearance { SYSTEM, LIGHT, DARK }

/** A room this phone created; only the creator holds its master key, so only it can [started] the game. */
@Serializable
data class Hosted(
    val name: String,
    val room: CreatedRoom,
    val missions: List<Mission> = emptyList(),
    val lineBonus: Int = 50,
    val started: Boolean = false,
)
