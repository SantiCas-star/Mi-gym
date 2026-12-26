package com.santicas.migym.data

import android.content.Context
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Guarda todo en un archivo del celular, con escritura segura. */
class Store(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "datos.json"))

    var data by mutableStateOf(load())
        private set

    fun update(change: (AppData) -> AppData) {
        data = change(data)
        val out = file.startWrite()
        try {
            out.write(toJson(data).toString().toByteArray())
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
    }

    fun updateDay(dayIndex: Int, change: (Day) -> Day) = update { d ->
        val routine = d.routine.copy(days = d.routine.days.mapIndexed { i, day -> if (i == dayIndex) change(day) else day })
        d.copy(routines = d.routines.mapIndexed { i, r -> if (i == d.active) routine else r })
    }

    private fun load(): AppData {
        if (!file.baseFile.exists()) return AppData()
        return try {
            fromJson(JSONObject(String(file.readFully())))
        } catch (e: Exception) {
            // No se pisa un archivo dañado: se guarda una copia
            file.baseFile.copyTo(File(file.baseFile.path + ".error"), overwrite = true)
            AppData()
        }
    }
}

private fun <T> JSONArray.mapObjects(f: (JSONObject) -> T) = List(length()) { f(getJSONObject(it)) }
private fun <T> array(list: List<T>, f: (T) -> Any) = JSONArray().also { a -> list.forEach { a.put(f(it)) } }

private fun toJson(d: AppData) = JSONObject()
    .put("active", d.active)
    .put("routines", array(d.routines) { r ->
        JSONObject().put("name", r.name).put("days", array(r.days) { day ->
            JSONObject().put("name", day.name).put("items", array(day.items) {
                JSONObject().put("uid", it.uid).put("exercise", it.exerciseId).put("sets", it.sets).put("reps", it.reps)
            })
        })
    })
    .put("logs", array(d.logs) {
        JSONObject().put("date", it.date).put("item", it.itemUid).put("exercise", it.exerciseId)
            .put("weight", it.weight).put("unit", it.unit).put("reps", it.reps)
    })
    .put("swaps", JSONObject(d.swaps))
    .put("skipped", array(d.skipped.toList()) { it })
    .put("assisted", JSONObject(d.assisted))

private fun fromJson(o: JSONObject): AppData {
    val swaps = o.getJSONObject("swaps")
    val skipped = o.getJSONArray("skipped")
    val assisted = o.getJSONObject("assisted")
    return AppData(
        active = o.getInt("active"),
        routines = o.getJSONArray("routines").mapObjects { r ->
            Routine(r.getString("name"), r.getJSONArray("days").mapObjects { day ->
                Day(day.getString("name"), day.getJSONArray("items").mapObjects {
                    Item(it.getString("uid"), it.getString("exercise"), it.getInt("sets"), it.getInt("reps"))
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
    )
}
