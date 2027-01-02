package com.santicas.migym.data

import java.time.LocalDate

/** Datos personales. Van aparte de la biblioteca y solo guardan el id de cada ejercicio. */
data class Item(val uid: String, val exerciseId: String, val sets: Int = 4, val reps: Int = 10, val rest: Int = 90)
data class Day(val name: String = "", val items: List<Item> = emptyList())
data class Routine(val name: String, val days: List<Day> = List(7) { Day() }) // 0 = lunes

data class SetLog(
    val date: String, // AAAA-MM-DD
    val itemUid: String,
    val exerciseId: String,
    val weight: Double,
    val unit: String,
    val reps: Int,
)

data class AppData(
    val routines: List<Routine> = listOf(Routine("Rutina A"), Routine("Rutina B")),
    val active: Int = 0,
    val logs: List<SetLog> = emptyList(),
    val swaps: Map<String, String> = emptyMap(), // "fecha|item" -> ejercicio usado ese día
    val skipped: Set<String> = emptySet(), // "fecha|item"
    val assisted: Map<String, Boolean> = emptyMap(), // ajuste manual por ejercicio
    val dayChanges: Map<String, Int> = emptyMap(), // fecha -> día de la rutina que se entrena solo esa fecha
) {
    val routine get() = routines[active]

    /** Día de la rutina que toca en [date]: el de la semana, salvo que se haya cambiado solo esa fecha. */
    fun dayFor(date: LocalDate): Int = dayChanges[date.toString()] ?: (date.dayOfWeek.value - 1)

    fun changeDay(date: LocalDate, dayIndex: Int) = copy(
        dayChanges = if (dayIndex == date.dayOfWeek.value - 1) dayChanges - date.toString()
        else dayChanges + (date.toString() to dayIndex),
    )

    // En máquinas asistidas, más peso significa más ayuda
    fun isAssisted(exerciseId: String) =
        assisted[exerciseId] ?: (exerciseId in setOf("assisted-pull-up", "assisted-dip-machine"))
}
