package com.santicas.migym

import com.santicas.migym.data.*
import org.junit.Assert.assertEquals
import org.junit.Test

class JsonTest {
    private val data = AppData(
        routines = listOf(
            Routine("Rutina A", List(7) { if (it == 0) Day("Pecho", listOf(Item("u", "bench-press", 4, 8, 120))) else Day() }),
            Routine("Rutina B"),
        ),
        logs = listOf(SetLog("2026-12-25", "u", "bench-press", 42.5, "kg", 8)),
        swaps = mapOf("2026-12-25|u" to "push-up"),
        skipped = setOf("2026-12-25|x"),
        assisted = mapOf("bench-press" to false),
    )

    @Test fun backupKeepsEverything() = assertEquals(data, fromJson(toJson(data)))

    // Los datos guardados con la versión anterior no tenían descanso
    @Test fun oldDataWithoutRestStillLoads() {
        val old = toJson(data).replace(Regex("\"rest\":\\d+,?"), "").replace(",}", "}")
        assertEquals(90, fromJson(old).routines[0].days[0].items[0].rest)
    }

    @Test(expected = Exception::class) fun rejectsOtherFiles() {
        fromJson("{\"hola\": 1}")
    }
}
