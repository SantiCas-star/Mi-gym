package com.santicas.migym.data

private val groups = mapOf(
    "chest" to "Pecho", "shoulders" to "Hombros", "triceps" to "Tríceps", "biceps" to "Bíceps",
    "forearms" to "Antebrazos", "lats" to "Espalda", "back" to "Espalda", "traps" to "Espalda",
    "lower_back" to "Lumbar", "core" to "Abdomen", "obliques" to "Abdomen", "glutes" to "Glúteos",
    "quads" to "Cuádriceps", "hamstrings" to "Femorales", "calves" to "Pantorrillas",
    "adductors" to "Aductores", "neck" to "Cuello", "tibialis" to "Tibiales",
)

/** Lo que se trabaja en un día: nombres a mostrar y qué músculos son principales o de apoyo. */
data class DayMuscles(
    val mainNames: List<String>, val otherNames: List<String>,
    val main: Set<String>, val support: Set<String>,
)

/** [exercises]: por cada ejercicio, sus series y sus músculos principales y secundarios. */
fun dayMuscles(exercises: List<Triple<Int, List<String>, List<String>>>): DayMuscles {
    val sets = linkedMapOf<String, Int>()
    exercises.forEach { (count, primary, _) ->
        primary.mapNotNull { groups[it] }.distinct().forEach { sets.merge(it, count, Int::plus) }
    }
    // Manda el grupo con más series y los que tengan al menos la mitad de las suyas
    val top = sets.values.maxOrNull() ?: 0
    val mainNames = sets.entries.filter { it.value * 2 >= top }.sortedByDescending { it.value }.map { it.key }
    val all = exercises.flatMap { it.second + it.third }.toSet()
    val main = exercises.flatMap { it.second }.filter { groups[it] in mainNames }.toSet()
    return DayMuscles(mainNames, sets.keys.filter { it !in mainNames }, main, all - main)
}
