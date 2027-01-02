package com.santicas.migym.data

import org.json.JSONArray
import org.json.JSONObject

/** Formato del archivo de datos; es el mismo de la copia de seguridad. */
private fun <T> JSONArray.mapObjects(f: (JSONObject) -> T) = List(length()) { f(getJSONObject(it)) }
private fun <T> array(list: List<T>, f: (T) -> Any) = JSONArray().also { a -> list.forEach { a.put(f(it)) } }

fun toJson(d: AppData): String = JSONObject()
    .put("active", d.active)
    .put("routines", array(d.routines) { r ->
        JSONObject().put("name", r.name).put("days", array(r.days) { day ->
            JSONObject().put("name", day.name).put("items", array(day.items) {
                JSONObject().put("uid", it.uid).put("exercise", it.exerciseId)
                    .put("sets", it.sets).put("reps", it.reps).put("rest", it.rest)
            })
        })
    })
    .put("logs", array(d.logs) {
        JSONObject().put("date", it.date).put("item", it.itemUid).put("exercise", it.exerciseId)
            .put("weight", it.weight).put("unit", it.unit).put("reps", it.reps)
    })
    .put("swaps", JSONObject().also { o -> d.swaps.forEach { (k, v) -> o.put(k, v) } })
    .put("skipped", array(d.skipped.toList()) { it })
    .put("assisted", JSONObject().also { o -> d.assisted.forEach { (k, v) -> o.put(k, v) } })
    .put("dayChanges", JSONObject().also { o -> d.dayChanges.forEach { (k, v) -> o.put(k, v) } })
    .toString()

/** Lanza una excepción si el texto no es un archivo de datos válido. */
fun fromJson(text: String): AppData {
    val o = JSONObject(text)
    val swaps = o.getJSONObject("swaps")
    val skipped = o.getJSONArray("skipped")
    val assisted = o.getJSONObject("assisted")
    // Los archivos de versiones anteriores no lo traen
    val dayChanges = o.optJSONObject("dayChanges") ?: JSONObject()
    val data = AppData(
        active = o.getInt("active"),
        routines = o.getJSONArray("routines").mapObjects { r ->
            Routine(r.getString("name"), r.getJSONArray("days").mapObjects { day ->
                Day(day.getString("name"), day.getJSONArray("items").mapObjects {
                    Item(it.getString("uid"), it.getString("exercise"), it.getInt("sets"), it.getInt("reps"),
                        it.optInt("rest", 90))
                })
            })
        },
        logs = o.getJSONArray("logs").mapObjects {
            SetLog(it.getString("date"), it.getString("item"), it.getString("exercise"),
                it.getDouble("weight"), it.getString("unit"), it.getInt("reps"))
        },
        swaps = swaps.keys().asSequence().associateWith { swaps.getString(it) },
        skipped = List(skipped.length()) { skipped.getString(it) }.toSet(),
        assisted = assisted.keys().asSequence().associateWith { assisted.getBoolean(it) },
        dayChanges = dayChanges.keys().asSequence().associateWith { dayChanges.getInt(it) }.filterValues { it in 0..6 },
    )
    require(data.active in data.routines.indices && data.routines.all { it.days.size == 7 })
    require(data.logs.all { it.unit in weightSteps })
    return data.mergeDuplicates()
}
