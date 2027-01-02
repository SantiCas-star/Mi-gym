package com.santicas.migym.data

import java.time.LocalDate

enum class Kind { PENDING, DONE, REST, EMPTY }

/** Lo que muestran los widgets: qué toca hoy, si ya se terminó y cómo va la semana. */
data class WidgetState(
    val kind: Kind,
    val dayIndex: Int,
    val day: Day,
    val tomorrow: Day,
    val setsToday: Int,
    val week: List<Boolean>, // lunes a domingo: hubo entrenamiento
    val planned: Int,
)

fun widgetState(data: AppData, today: LocalDate): WidgetState {
    val days = data.routine.days
    val date = today.toString()
    val weekday = today.dayOfWeek.value - 1
    val logs = data.logs.filter { it.date == date }
    // Se puede entrenar el día de otra fecha: manda lo último que se registró hoy
    val trained = logs.lastOrNull()?.let { log -> days.indexOfFirst { d -> d.items.any { it.uid == log.itemUid } } } ?: -1
    val index = data.dayChanges[date] ?: if (trained >= 0) trained else weekday
    val day = days[index]
    val pending = day.items.any { item ->
        logs.count { it.itemUid == item.uid } < item.sets && "$date|${item.uid}" !in data.skipped
    }
    val kind = when {
        logs.isNotEmpty() && (trained < 0 || !pending) -> Kind.DONE
        day.items.isNotEmpty() -> Kind.PENDING
        days.all { it.items.isEmpty() } -> Kind.EMPTY
        else -> Kind.REST
    }
    val dates = data.logs.map { it.date }.toSet()
    return WidgetState(
        kind, index, day, days[data.dayFor(today.plusDays(1))], logs.size,
        List(7) { today.minusDays((weekday - it).toLong()).toString() in dates },
        days.count { it.items.isNotEmpty() },
    )
}
