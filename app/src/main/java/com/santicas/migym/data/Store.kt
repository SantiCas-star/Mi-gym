package com.santicas.migym.data

import android.content.Context
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
            out.write(toJson(data).toByteArray())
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
            fromJson(String(file.readFully()))
        } catch (e: Exception) {
            // No se pisa un archivo dañado: se guarda una copia
            file.baseFile.copyTo(File(file.baseFile.path + ".error"), overwrite = true)
            AppData()
        }
    }
}

