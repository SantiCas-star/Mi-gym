package com.santicas.migym.data

import java.time.LocalDate

/** La serie que toca ahora en un entrenamiento, o null si ya no queda ninguna. */
data class CurrentSet(val item: Item, val exerciseId: String, val number: Int)

fun currentSet(data: AppData, date: String, dayIndex: Int): CurrentSet? {
    fun done(item: Item) = data.logs.count { it.date == date && it.itemUid == item.uid }
    val item = data.routine.days[dayIndex].items.firstOrNull { done(it) < it.sets && "$date|${it.uid}" !in data.skipped }
        ?: return null
    return CurrentSet(item, data.swaps["$date|${item.uid}"] ?: item.exerciseId, done(item) + 1)
}

private fun exercises(n: Int) = "$n ejercicio${if (n == 1) "" else "s"}"

/** Texto del aviso de la mañana (título y detalle), o null si no hay nada que avisar. */
fun morningText(data: AppData, today: LocalDate, title: (Day) -> String, name: (String) -> String): Pair<String, String>? {
    val state = widgetState(data, today)
    return when (state.kind) {
        Kind.PENDING -> {
            val first = state.day.items.first()
            val id = data.swaps["$today|${first.uid}"] ?: first.exerciseId
            "Hoy toca ${title(state.day)}" to
                "${exercises(state.day.items.size)} · Empiezas con ${name(id).replaceFirstChar(Char::lowercase)}"
        }
        Kind.REST -> "Hoy descansas" to
            if (state.tomorrow.items.isEmpty()) "Recupérate bien" else "Recupérate bien · Mañana toca ${title(state.tomorrow)}"
        Kind.DONE, Kind.EMPTY -> null
    }
}

/** Texto del aviso de la noche. */
fun nightText(data: AppData, today: LocalDate, title: (Day) -> String): Pair<String, String>? {
    if (data.routine.days.all { it.items.isEmpty() }) return null
    val tomorrow = data.routine.days[data.dayFor(today.plusDays(1))]
    return if (tomorrow.items.isEmpty()) "Mañana descansas" to "Recupérate bien"
    else "Mañana toca ${title(tomorrow)}" to exercises(tomorrow.items.size)
}
