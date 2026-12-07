package id.alfiansyah.bingoal.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RoomDraftTest {
    @Test
    fun defaultsFollowTheBoardAndEditedOnesStay() {
        val draft = RoomDraft()
        assertEquals(8, draft.missions.size) // 3×3: every cell but the free centre

        draft.side = 5
        draft.syncDefaults()
        assertEquals(24, draft.missions.size)

        val edited = draft.missions[20].copy(title = "Find the CEO")
        draft.missions[20] = edited
        draft.selected += listOf(draft.missions[0].id, edited.id)
        draft.side = 4
        draft.syncDefaults()
        assertEquals(17, draft.missions.size) // 16 defaults plus the edited one
        assertTrue(edited in draft.missions)

        draft.side = 3
        draft.syncDefaults()
        assertEquals(9, draft.missions.size)
        assertEquals(listOf(draft.missions[0], edited), draft.chosen) // selections outlive the change
        assertTrue(draft.missions.distinctBy { it.id }.size == draft.missions.size)
    }

    @Test
    fun removedDefaultsStayGoneUntilCleared() {
        val draft = RoomDraft()
        val gone = draft.missions[0]
        draft.selected += gone.id
        draft.remove(gone)
        assertTrue(gone !in draft.missions && gone.id !in draft.selected)

        draft.side = 4
        draft.syncDefaults()
        assertEquals(15, draft.missions.size) // 16 defaults minus the removed one
        assertTrue(draft.missions.none { it.id == gone.id })

        draft.clear()
        assertTrue(gone in draft.missions)
    }
}
