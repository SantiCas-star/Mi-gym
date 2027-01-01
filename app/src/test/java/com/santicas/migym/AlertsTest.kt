package com.santicas.migym

import com.santicas.migym.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class AlertsTest {
    private val monday = LocalDate.of(2026, 12, 28)
    private val chest = Day("Pechito 1", listOf(Item("a", "bench-press", sets = 2)))
    private val legs = Day("Pierna 1", listOf(Item("b", "squat", sets = 1)))
    private val data = AppData(listOf(Routine("A", listOf(chest, Day(), legs) + List(4) { Day() })))
    private fun morning(d: AppData, date: LocalDate) = morningText(d, date, { it.name }, { "Press de banca" })

    @Test fun morningAndRestDays() {
        assertEquals("Hoy toca Pechito 1" to "1 ejercicio · Empiezas con press de banca", morning(data, monday))
        assertEquals("Hoy descansas" to "Recupérate bien · Mañana toca Pierna 1", morning(data, monday.plusDays(1)))
        assertEquals("Hoy descansas" to "Recupérate bien", morning(data, monday.plusDays(3)))
        assertNull(morning(AppData(), monday))
    }

    @Test fun night() {
        assertEquals("Mañana descansas" to "Recupérate bien", nightText(data, monday) { it.name })
        assertEquals("Mañana toca Pierna 1" to "1 ejercicio", nightText(data, monday.plusDays(1)) { it.name })
        assertEquals("Mañana toca Pechito 1" to "1 ejercicio", nightText(data, monday.plusDays(6)) { it.name })
    }

    @Test fun currentSetAdvances() {
        val log = SetLog("2026-12-28", "a", "bench-press", 10.0, "kg", 10)
        assertEquals(1, currentSet(data, "2026-12-28", 0)?.number)
        assertEquals(2, currentSet(data.copy(logs = listOf(log)), "2026-12-28", 0)?.number)
        assertNull(currentSet(data.copy(logs = listOf(log, log)), "2026-12-28", 0))
    }
}
