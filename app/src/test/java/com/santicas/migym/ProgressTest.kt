package com.santicas.migym

import com.santicas.migym.data.*
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ProgressTest {
    private val today = LocalDate.parse("2026-12-25")
    private fun log(date: String, id: String, weight: Double, unit: String = "kg", reps: Int = 10) =
        SetLog(date, "i", id, weight, unit, reps)

    private fun change(vararg logs: SetLog) = monthlyProgress(AppData(logs = logs.toList()), today).single()

    @Test fun moreWeightIsBetter() {
        val c = change(log("2026-12-01", "bench-press", 40.0), log("2026-12-20", "bench-press", 45.0))
        assertEquals("▲ 5 kg", c.text)
        assertEquals(1, c.trend)
    }

    @Test fun lessAssistanceIsBetter() {
        val c = change(log("2026-12-01", "assisted-pull-up", 40.0, "IF"), log("2026-12-20", "assisted-pull-up", 30.0, "IF"))
        assertEquals("▼ 10 IF", c.text)
        assertEquals(1, c.trend)
    }

    @Test fun unitsAreNotMixed() {
        val logs = listOf(log("2026-12-01", "leg-press", 100.0), log("2026-12-20", "leg-press", 20.0, "IF"))
        assertEquals(0, monthlyProgress(AppData(logs = logs), today).size)
    }

    @Test fun lastSessionIgnoresToday() {
        val logs = listOf(log("2026-12-20", "squat", 50.0), log("2026-12-25", "squat", 60.0))
        assertEquals(50.0, lastSession(logs, "squat", "2026-12-25").single().weight, 0.0)
    }
}
