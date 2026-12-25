package com.santicas.migym.library

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

/** Biblioteca de solo lectura. Las rutinas y registros irán aparte y solo guardarán el [id]. */
data class Exercise(
    val id: String,
    val name: String,
    val description: String,
    val instructions: List<String>,
    val tips: List<String>,
    val bodyPart: String,
    val equipment: String,
    val primaryMuscles: List<String>,
    val secondaryMuscles: List<String>,
    val images: List<String>,
) {
    val searchKey = normalize(name)
}

fun normalize(text: String): String =
    Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

private fun JSONObject.strings(key: String): List<String> {
    val array: JSONArray = optJSONArray(key) ?: return emptyList()
    return List(array.length()) { array.getString(it) }
}

fun loadExercises(context: Context): List<Exercise> {
    val text = context.assets.open("repdb/exercises.json").bufferedReader().use { it.readText() }
    val array = JSONObject(text).getJSONArray("exercises")
    return List(array.length()) { index ->
        val o = array.getJSONObject(index)
        val flat = o.getJSONObject("images").getJSONObject("flat")
        Exercise(
            id = o.getString("id"),
            name = o.getString("name_es"),
            description = o.optString("description_es"),
            instructions = o.strings("instructions_es"),
            tips = o.strings("tips_es"),
            bodyPart = o.getString("body_part"),
            equipment = o.optString("equipment", "none").ifBlank { "none" },
            primaryMuscles = o.strings("primary_muscles"),
            secondaryMuscles = o.strings("secondary_muscles"),
            images = listOf("start", "peak", "main").mapNotNull { key ->
                flat.optString(key).ifBlank { null }?.let { "repdb/$it" }
            },
        )
    }.sortedBy { it.searchKey }
}
