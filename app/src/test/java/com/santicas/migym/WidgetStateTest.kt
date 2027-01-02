package com.santicas.migym

import com.santicas.migym.data.*
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class WidgetStateTest {
    private val monday = LocalDate.of(2026, 12, 21)
    private val chest = Day("Pechito 1", listOf(Item("a", "bench-press", sets = 2)))
    private val legs = Day("Pierna 1", listOf(Item("b", "squat", sets = 1)))
    private val data = AppData(listOf(Routine("A", listOf(chest, legs) + List(5) { Day() })))
    private fun log(uid: String) = SetLog("2026-12-21", uid, "x", 10.0, "kg", 10)

    @Test fun pendingUntilAllSetsAreDone() {
        assertEquals(Kind.PENDING, widgetState(data, monday).kind)
        assertEquals(Kind.PENDING, widgetState(data.copy(logs = listOf(log("a"))), monday).kind)
        val done = widgetState(data.copy(logs = listOf(log("a"), log("a"))), monday)
        assertEquals(Kind.DONE, done.kind)
        assertEquals(2, done.setsToday)
        assertEquals("Pierna 1", done.tomorrow.name)
        assertEquals(true, done.week[0])
        assertEquals(2, done.planned)
    }

    @Test fun skippedExercisesCountAsFinished() {
        val d = data.copy(logs = listOf(log("a")), skipped = setOf("2026-12-21|a"))
        assertEquals(Kind.DONE, widgetState(d, monday).kind)
    }

    @Test fun trainingAnotherDayShowsThatDay() {
        val state = widgetState(data.copy(logs = listOf(log("b"))), monday)
        assertEquals(Kind.DONE, state.kind)
        assertEquals("Pierna 1", state.day.name)
    }

    @Test fun restAndEmpty() {
        assertEquals(Kind.REST, widgetState(data, monday.plusDays(2)).kind)
        assertEquals(Kind.EMPTY, widgetState(AppData(), monday).kind)
    }

    @Test fun changingTodayDoesNotChangeTheRoutine() {
        val changed = data.changeDay(monday, 1)
        assertEquals("Pierna 1", widgetState(changed, monday).day.name)
        assertEquals(data.routines, changed.routines)
        assertEquals("Pechito 1", widgetState(changed, monday.plusWeeks(1)).day.name)
        assertEquals(changed.dayChanges, fromJson(toJson(changed)).dayChanges)
        assertEquals(emptyMap<String, Int>(), changed.changeDay(monday, 0).dayChanges)
    }

    @Test fun bodyweightExercisesAreDetectedByEquipment() {
        assertEquals(true, usesNoWeight(listOf("pull-up-bar")))
        assertEquals(true, usesNoWeight(listOf("none")))
        assertEquals(false, usesNoWeight(listOf("bench", "barbell")))
        assertEquals("Sin peso × 10", formatSet(log("a").copy(weight = 0.0)))
    }

    @Test fun dayMusclesSeparatesMainFromSupport() {
        val m = dayMuscles(listOf(
            Triple(4, listOf("lats", "back"), listOf("biceps", "core")),
            Triple(3, listOf("biceps"), listOf("forearms")),
            Triple(4, listOf("back"), emptyList()),
        ))
        assertEquals(listOf("Espalda"), m.mainNames)
        assertEquals(listOf("Bíceps"), m.otherNames)
        assertEquals(setOf("lats", "back"), m.main)
        assertEquals(setOf("biceps", "core", "forearms"), m.support)
    }
}
