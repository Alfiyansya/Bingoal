package id.alfiansyah.bingoal

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class BingoTest {
    private val eight = (1..8).map { "m$it" }
    private val sixteen = (1..16).map { "m$it" }

    // a b c
    // d . e
    // f g h
    private val fixed = Board(3, listOf("a", "b", "c", "d", null, "e", "f", "g", "h"))

    @Test
    fun oddBoardHasFreeCentreAndEveryMissionOnce() {
        val board = boardFor(eight, "p1")

        assertEquals(3, board.side)
        assertNull(board.cells[4])
        assertEquals(eight.toSet(), board.cells.filterNotNull().toSet())
        assertEquals(8, board.cells.filterNotNull().size)
    }

    @Test
    fun evenBoardHasNoFreeCell() {
        val board = boardFor(sixteen, "p1")

        assertEquals(4, board.side)
        assertEquals(sixteen.toSet(), board.cells.toSet())
    }

    @Test
    fun missionCountThatFitsNoBoardIsRejected() {
        assertFailsWith<IllegalArgumentException> { boardFor(eight.take(7), "p1") }
    }

    @Test
    fun samePlayerAlwaysGetsSameBoard() {
        assertEquals(boardFor(sixteen, "p1"), boardFor(sixteen, "p1"))
    }

    @Test
    fun differentPlayersGetDifferentArrangements() {
        assertNotEquals(boardFor(sixteen, "p1"), boardFor(sixteen, "p2"))
    }

    @Test
    fun arrangementIsPinnedSoEveryPlatformAndTheServerAgree() {
        assertEquals(
            listOf("m1", "m6", "m7", "m5", null, "m2", "m4", "m3", "m8"),
            boardFor(eight, "player-1").cells,
        )
    }

    @Test
    fun nothingDoneMeansNoLines() {
        assertEquals(emptyList(), fixed.completedLines(emptySet()))
    }

    @Test
    fun completedRowIsALine() {
        assertEquals(listOf(listOf(0, 1, 2)), fixed.completedLines(setOf("a", "b", "c")))
    }

    @Test
    fun completedColumnIsALine() {
        assertEquals(listOf(listOf(0, 3, 6)), fixed.completedLines(setOf("a", "d", "f")))
    }

    @Test
    fun freeCentreCountsForMiddleRowAndDiagonals() {
        assertEquals(listOf(listOf(3, 4, 5)), fixed.completedLines(setOf("d", "e")))
        assertEquals(listOf(listOf(0, 4, 8)), fixed.completedLines(setOf("a", "h")))
        assertEquals(listOf(listOf(2, 4, 6)), fixed.completedLines(setOf("c", "f")))
    }

    @Test
    fun fullBoardHasEveryLine() {
        assertEquals(8, fixed.completedLines(fixed.cells.filterNotNull().toSet()).size)
    }

    private fun mission(id: String, points: Int = 10) = Mission(id, id, points, MissionKind.Booth(id, id))

    @Test
    fun scoreSumsPointsOfDoneMissions() {
        val missions = listOf(mission("a", points = 10), mission("b", points = 20))

        assertEquals(30, score(fixed, missions, setOf("a", "b")))
    }

    @Test
    fun eachCompletedLineAddsBonus() {
        val missions = fixed.cells.filterNotNull().map { mission(it) }

        assertEquals(3 * 10 + 50, score(fixed, missions, setOf("a", "b", "c")))
        assertEquals(3 * 10 + 7, score(fixed, missions, setOf("a", "b", "c"), lineBonus = 7))
    }
}
