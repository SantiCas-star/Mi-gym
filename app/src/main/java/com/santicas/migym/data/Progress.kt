package com.santicas.migym.data

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

val weightSteps = mapOf("kg" to 2.5, "lb" to 5.0, "IF" to 10.0)

fun formatWeight(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()

private val noWeightEquipment = setOf(
    "none", "pull-up-bar", "parallel-bars", "parallettes", "bench", "incline-bench", "decline-bench", "wall",
    "suspension-trainer", "step", "stability-ball", "plyo-box", "foam-roller", "towel", "doorway", "table",
    "captains-chair", "roman-chair", "glute-ham-developer", "ab-wheel", "anchor", "post", "jump-rope",
)

/** Ejercicios que normalmente se hacen sin carga (dominadas, fondos, flexiones, abdominales...). */
fun usesNoWeight(equipment: List<String>) = equipment.all { it in noWeightEquipment }

fun formatSet(set: SetLog): String =
    if (set.weight == 0.0) "Sin peso × ${set.reps}" else "${formatWeight(set.weight)} ${set.unit} × ${set.reps}"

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

private fun month(log: SetLog) = YearMonth.parse(log.date.take(7))

/** Mejor serie de cada ejercicio de este mes frente al mes anterior, sin mezclar unidades. */
fun monthChanges(data: AppData, today: LocalDate): List<Change> {
    val now = YearMonth.from(today)
    return data.logs.filter { month(it) == now || month(it) == now.minusMonths(1) }
        .groupBy { it.exerciseId }
        .mapNotNull { (id, all) ->
            val unit = all.last().unit
            val sets = all.filter { it.unit == unit }
            val current = sets.filter { month(it) == now }
            val previous = sets.filter { month(it) != now }
            if (current.isEmpty() || previous.isEmpty()) return@mapNotNull null
            val assisted = data.isAssisted(id)
            val last = best(current, assisted)
            val first = best(previous, assisted)
            val weight = last.weight - first.weight
            val reps = last.reps - first.reps
            when {
                weight != 0.0 -> Change(
                    id, "${if (weight > 0) "▲" else "▼"} ${formatWeight(abs(weight))} $unit",
                    if ((weight > 0) != assisted) 1 else -1,
                )
                reps != 0 -> Change(id, "${if (reps > 0) "▲" else "▼"} ${abs(reps)} reps", if (reps > 0) 1 else -1)
                else -> Change(id, "igual", 0)
            }
        }
        .sortedByDescending { it.trend }
}

/** Fuerza de una serie: 1RM estimado; asistidas al revés; sin peso cuentan las repeticiones. */
private fun strength(set: SetLog, assisted: Boolean): Double = when {
    set.weight == 0.0 -> set.reps.toDouble()
    assisted -> (1 + set.reps / 30.0) / set.weight
    else -> set.weight * (1 + set.reps / 30.0)
}

/** Nivel general por mes (el primero vale 1), comparando cada ejercicio consigo mismo. */
fun monthlyIndex(data: AppData): List<Pair<YearMonth, Double>> {
    val months = data.logs.groupBy(::month).toSortedMap()
    val last = mutableMapOf<String, Double>() // ejercicio, unidad y tipo -> mejor valor anterior
    var index = 1.0
    return months.map { (month, logs) ->
        val values = logs.groupBy { "${it.exerciseId}|${it.unit}|${it.weight == 0.0}" }.mapValues { (_, sets) ->
            val assisted = data.isAssisted(sets[0].exerciseId)
            sets.maxOf { strength(it, assisted) }
        }
        val ratios = values.mapNotNull { (key, value) -> last[key]?.takeIf { it > 0 }?.let { value / it } }
        if (ratios.isNotEmpty()) index *= ratios.average()
        last.putAll(values)
        month to index
    }
}

/** Series que superaron todo lo anterior de su ejercicio, de la más reciente a la más antigua. */
fun records(data: AppData, limit: Int = 3): List<SetLog> =
    data.logs.groupBy { "${it.exerciseId}|${it.unit}" }.values.mapNotNull { sets ->
        val assisted = data.isAssisted(sets[0].exerciseId)
        var top: SetLog? = null
        var record: SetLog? = null
        sets.groupBy { it.date }.toSortedMap().values.forEach { session ->
            val candidate = best(session, assisted)
            val previous = top
            if (previous == null) {
                top = candidate
            } else if (candidate != previous && best(listOf(previous, candidate), assisted) == candidate &&
                (candidate.weight != previous.weight || candidate.reps != previous.reps)
            ) {
                top = candidate
                record = candidate
            }
        }
        record
    }.sortedByDescending { it.date }.take(limit)

/** Series por músculo en los últimos 7 días: principal cuenta 1 y secundario media. */
fun muscleSets(
    logs: List<SetLog>, today: LocalDate, muscles: (String) -> Pair<List<String>, List<String>>?,
): Map<String, Double> {
    val from = today.minusDays(6).toString()
    val total = mutableMapOf<String, Double>()
    logs.filter { it.date >= from && it.date <= today.toString() }.forEach { log ->
        val (primary, secondary) = muscles(log.exerciseId) ?: return@forEach
        primary.forEach { total.merge(it, 1.0, Double::plus) }
        secondary.forEach { total.merge(it, 0.5, Double::plus) }
    }
    return total
}

/** 0 = nada; después menos de 5, de 10, de 15, y 15 o más. */
fun muscleLevel(sets: Double) = when {
    sets <= 0 -> 0
    sets < 5 -> 1
    sets < 10 -> 2
    sets < 15 -> 3
    else -> 4
}

/** Días entrenados seguidos; los de descanso (y hoy, si aún no toca) no la rompen. */
fun streak(data: AppData, today: LocalDate): Int {
    val dates = data.logs.map { it.date }.toSet()
    val first = dates.minOrNull() ?: return 0
    var day = if (today.toString() in dates) today else today.minusDays(1)
    var count = 0
    while (day.toString() >= first) {
        if (day.toString() in dates) count++
        else if (data.routine.days[day.dayOfWeek.value - 1].items.isNotEmpty()) break
        day = day.minusDays(1)
    }
    return count
}
