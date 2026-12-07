package id.alfiansyah.bingoal.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import id.alfiansyah.bingoal.Mission
import id.alfiansyah.bingoal.MissionKind

/** The room being set up, kept across the two setup steps. */
class RoomDraft {
    var name by mutableStateOf("My Bingoal Room")
    var side by mutableIntStateOf(3)
    var demo by mutableStateOf(false)

    /** Every mission on offer: the master's own first, then the [DEFAULT_MISSIONS] for this board. */
    val missions = mutableStateListOf<Mission>()

    /** IDs of the [missions] that go into the room. */
    val selected = mutableStateListOf<String>()

    /** IDs the master removed, so [syncDefaults] doesn't bring their default back. */
    private val removed = mutableSetOf<String>()
    private var nextId = 1

    init {
        syncDefaults()
    }

    /** Missions the board needs: every cell except the free centre of odd boards. */
    val needed: Int get() = side * side - side % 2

    val chosen: List<Mission> get() = missions.filter { it.id in selected }

    fun newMissionId(): String = "m${nextId++}"

    /** Offers the first [needed] default missions; ones the master edited stay whatever the board. */
    fun syncDefaults() {
        val wanted = DEFAULT_MISSIONS.take(needed)
        missions.removeAll { it.isDefault() && it !in wanted }
        missions += wanted.filter { default -> default.id !in removed && missions.none { it.id == default.id } }
        selected.retainAll(missions.map { it.id }.toSet())
    }

    fun remove(mission: Mission) {
        missions.remove(mission)
        selected.remove(mission.id)
        removed += mission.id
    }

    fun clear() {
        name = "My Bingoal Room"
        side = 3
        demo = false
        missions.clear()
        selected.clear()
        removed.clear()
        syncDefaults()
    }
}

/**
 * Ready-made "find someone who…" missions, so a room can be tried without making any. Each is
 * proven by scanning the other player's QR, so they need no photo or booth; group ones come last.
 */
private val DEFAULT_MISSIONS: List<Mission> = listOf(
    "Meet someone new" to 1,
    "Find a fellow coffee lover" to 1,
    "Meet someone from another city" to 1,
    "Find someone wearing blue" to 1,
    "Find a first-time attendee" to 1,
    "Find someone with a pet" to 1,
    "Meet someone who codes" to 1,
    "Find a fellow early bird" to 1,
    "Find someone who loves to cook" to 1,
    "Meet someone who plays music" to 1,
    "Find your birthday-month twin" to 1,
    "Team up with 2 players" to 2,
    "Meet a speaker or organizer" to 1,
    "Find someone who's been abroad" to 1,
    "Find someone who runs" to 1,
    "Meet someone with glasses" to 1,
    "Find a fellow gamer" to 1,
    "Meet someone who loves books" to 1,
    "Find someone wearing a hat" to 1,
    "Meet 3 new people" to 3,
    "Find a multilingual friend" to 1,
    "Find a fellow foodie" to 1,
    "Meet someone taller than you" to 1,
    "Meet 5 new people" to 5,
).mapIndexed { i, (title, count) -> Mission("d${i + 1}", title, points = 10 * count, kind = MissionKind.Meet(count)) }

/** An untouched default mission; once edited it is the master's own. */
internal fun Mission.isDefault(): Boolean = this in DEFAULT_MISSIONS
