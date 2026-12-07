package id.alfiansyah.bingoal

import kotlin.random.Random

/** Mission IDs row by row; `null` is the FREE centre of an odd-sized board. */
data class Board(
    val side: Int,
    val cells: List<String?>,
)

/**
 * Every player gets the same missions in their own arrangement. The result is identical on
 * Android, iOS and the server, so the server can rebuild a player's board to check their lines.
 */
fun boardFor(missionIds: List<String>, playerId: String): Board {
    val side = boardSide(missionIds.size)
    val cells = missionIds.shuffled(Random(stableSeed(playerId))).toMutableList<String?>()
    if (side % 2 == 1) cells.add(cells.size / 2, null)
    return Board(side, cells)
}

/** 3×3, 4×4 or 5×5; odd boards keep their centre FREE. */
fun boardSide(missionCount: Int): Int = when (missionCount) {
    8 -> 3
    16 -> 4
    24 -> 5
    else -> throw IllegalArgumentException("$missionCount missions fit no board (8, 16 or 24)")
}

/** Complete rows, columns and diagonals, as cell indices. The FREE centre counts as done. */
fun Board.completedLines(done: Set<String>): List<List<Int>> {
    val range = 0 until side
    val lines = range.map { r -> range.map { c -> r * side + c } } +
        range.map { c -> range.map { r -> r * side + c } } +
        listOf(range.map { it * side + it }, range.map { it * side + side - 1 - it })
    return lines.filter { line -> line.all { cells[it] == null || cells[it] in done } }
}

fun score(board: Board, missions: List<Mission>, done: Set<String>, lineBonus: Int = 50): Int =
    missions.filter { it.id in done }.sumOf { it.points } + board.completedLines(done).size * lineBonus

// String.hashCode() is not guaranteed to match across platforms; FNV-1a over UTF-8 bytes is.
private fun stableSeed(text: String): Long =
    text.encodeToByteArray().fold(0xcbf29ce484222325uL.toLong()) { hash, byte ->
        (hash xor (byte.toLong() and 0xff)) * 0x100000001b3L
    }
