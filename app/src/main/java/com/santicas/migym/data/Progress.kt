package com.santicas.migym.data

import java.time.LocalDate

val weightSteps = mapOf("kg" to 2.5, "lb" to 5.0, "IF" to 10.0)

fun formatWeight(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()

/** Mejor serie: más peso (menos si es asistida) y, a igual peso, más repeticiones. */
fun best(sets: List<SetLog>, assisted: Boolean): SetLog =
    sets.maxWith(compareBy<SetLog> { if (assisted) -it.weight else it.weight }.thenBy { it.reps })

/** Series de la última vez (antes de [today]) que se hizo el ejercicio. */
fun lastSession(logs: List<SetLog>, exerciseId: String, today: String): List<SetLog> {
    val previous = logs.filter { it.exerciseId == exerciseId && it.date < today }
    val date = previous.maxOfOrNull { it.date } ?: return emptyList()
    return previous.filter { it.date == date }
}

data class Change(val exerciseId: String, val text: String, val trend: Int)

/** Compara la primera y la última sesión de los últimos 30 días, sin mezclar unidades. */
fun monthlyProgress(data: AppData, today: LocalDate): List<Change> {
    val from = today.minusDays(30).toString()
    return data.logs.filter { it.date >= from }
        .groupBy { it.exerciseId }
        .mapNotNull { (id, all) ->
            val unit = all.last().unit
            val sessions = all.filter { it.unit == unit }.groupBy { it.date }.toSortedMap().values.toList()
            if (sessions.size < 2) return@mapNotNull null
            val assisted = data.isAssisted(id)
            val first = best(sessions.first(), assisted)
            val last = best(sessions.last(), assisted)
            val weight = last.weight - first.weight
            val reps = last.reps - first.reps
            when {
                weight != 0.0 -> {
                    val trend = if ((weight > 0) != assisted) 1 else -1
                    val arrow = if (weight > 0) "▲" else "▼"
                    Change(id, "$arrow ${formatWeight(kotlin.math.abs(weight))} $unit", trend)
                }
                reps != 0 -> Change(id, "${if (reps > 0) "▲" else "▼"} ${kotlin.math.abs(reps)} reps", if (reps > 0) 1 else -1)
                else -> Change(id, "igual", 0)
            }
        }
}
