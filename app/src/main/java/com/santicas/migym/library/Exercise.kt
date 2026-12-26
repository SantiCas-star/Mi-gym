package com.santicas.migym.library

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

/** Biblioteca de solo lectura. Las rutinas y registros irán aparte y solo guardarán el [id]. */
data class Frame(val type: String, val path: String)

data class Exercise(
    val id: String,
    val name: String,
    val nameEn: String,
    val aliases: List<String>,
    val category: String,
    val level: String,
    val unilateral: Boolean,
    val equipment: List<String>,
    val primaryMuscles: List<String>,
    val secondaryMuscles: List<String>,
    val note: String,
    val frames: List<Frame>,
    val aspectRatio: Float,
    val description: String,
    val instructions: List<String>,
    val tips: List<String>,
) {
    val zones: Set<String> = primaryMuscles.mapNotNull { muscleZones[it] }.toSet()

    // Se puede buscar en español, en inglés o por otros nombres
    val searchKey = normalize((listOf(name, nameEn) + aliases).joinToString(" | "))
}

fun normalize(text: String): String =
    Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .replace('-', ' ')

private fun JSONObject.strings(key: String): List<String> {
    val array: JSONArray = optJSONArray(key) ?: return emptyList()
    return List(array.length()) { array.getString(it) }
}

fun loadExercises(context: Context): List<Exercise> {
    val text = context.assets.open("library/exercises.json").bufferedReader().use { it.readText() }
    val array = JSONArray(text)
    return List(array.length()) { index ->
        val o = array.getJSONObject(index)
        val frames = o.getJSONArray("frames")
        Exercise(
            id = o.getString("id"),
            name = o.getString("name"),
            nameEn = o.getString("nameEn"),
            aliases = o.strings("aliases"),
            category = o.getString("category"),
            level = o.getString("level"),
            unilateral = o.getBoolean("unilateral"),
            equipment = o.strings("equipment").ifEmpty { listOf("none") },
            primaryMuscles = o.strings("primary"),
            secondaryMuscles = o.strings("secondary"),
            note = o.optString("note"),
            frames = List(frames.length()) {
                val frame = frames.getJSONObject(it)
                Frame(frame.getString("type"), "library/" + frame.getString("path"))
            },
            aspectRatio = o.getInt("width").toFloat() / o.getInt("height"),
            description = o.optString("description"),
            instructions = o.strings("instructions"),
            tips = o.strings("tips"),
        )
    }.sortedBy { normalize(it.name) }
}
