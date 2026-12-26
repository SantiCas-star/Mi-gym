package com.santicas.migym

import com.santicas.migym.data.*
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ProgressTest {
    private val today = LocalDate.parse("2026-12-25")
    private fun log(date: String, id: String, weight: Double, unit: String = "kg", reps: Int = 10) =
        SetLog(date, "i", id, weight, unit, reps)

    private fun data(vararg logs: SetLog) = AppData(logs = logs.toList())
    private fun change(vararg logs: SetLog) = monthChanges(data(*logs), today).single()

    @Test fun moreWeightThanLastMonth() {
        val c = change(log("2026-11-10", "bench-press", 40.0), log("2026-12-20", "bench-press", 45.0))
        assertEquals("▲ 5 kg", c.text)
        assertEquals(1, c.trend)
    }

    @Test fun lessAssistanceIsBetter() {
        val c = change(log("2026-11-10", "assisted-pull-up", 40.0, "IF"), log("2026-12-20", "assisted-pull-up", 30.0, "IF"))
        assertEquals("▼ 10 IF", c.text)
        assertEquals(1, c.trend)
    }

    @Test fun unitsAreNotMixed() {
        val d = data(log("2026-11-10", "leg-press", 100.0), log("2026-12-20", "leg-press", 20.0, "IF"))
        assertEquals(0, monthChanges(d, today).size)
        assertEquals(1.0, monthlyIndex(d).last().second, 0.0001)
    }

    @Test fun monthlyIndexGrows() {
        val index = monthlyIndex(data(
            log("2026-10-05", "squat", 50.0), log("2026-11-05", "squat", 55.0), log("2026-12-05", "squat", 66.0),
        ))
        assertEquals(listOf(1.0, 1.1, 1.32), index.map { Math.round(it.second * 100) / 100.0 })
    }

    @Test fun recordOnlyWhenBeatingAPreviousMark() {
        assertEquals(0, records(data(log("2026-12-01", "squat", 50.0))).size)
        val d = data(log("2026-12-01", "squat", 50.0), log("2026-12-05", "squat", 60.0), log("2026-12-09", "squat", 60.0))
        assertEquals("2026-12-05", records(d).single().date)
    }

    @Test fun musclesAndLevels() {
        val d = data(log("2026-12-25", "bench", 40.0), log("2026-12-25", "bench", 40.0), log("2026-12-10", "bench", 40.0))
        val sets = muscleSets(d.logs, today) { listOf("chest") to listOf("triceps") }
        assertEquals(mapOf("chest" to 2.0, "triceps" to 1.0), sets)
        assertEquals(listOf(0, 1, 2, 3, 4), listOf(0.0, 4.5, 5.0, 10.0, 15.0).map(::muscleLevel))
    }

    @Test fun restDaysDoNotBreakTheStreak() {
        val trainingDay = Day(items = listOf(Item("u", "squat")))
        // Entrena lunes, miércoles y viernes; 25-12-2026 es viernes
        val routine = Routine("A", List(7) { if (it in listOf(0, 2, 4)) trainingDay else Day() })
        val logs = listOf("2026-12-18", "2026-12-21", "2026-12-23").map { log(it, "squat", 50.0) }
        val d = AppData(routines = listOf(routine), logs = logs)
        assertEquals(3, streak(d, today)) // hoy aún no ha entrenado
        assertEquals(0, streak(d, LocalDate.parse("2026-12-26"))) // se saltó el viernes
    }

    @Test fun lastSessionIgnoresToday() {
        val logs = listOf(log("2026-12-20", "squat", 50.0), log("2026-12-25", "squat", 60.0))
        assertEquals(50.0, lastSession(logs, "squat", "2026-12-25").single().weight, 0.0)
    }
}
