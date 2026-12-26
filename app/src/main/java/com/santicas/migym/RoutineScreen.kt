package com.santicas.migym

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.santicas.migym.data.Item
import com.santicas.migym.data.Store
import com.santicas.migym.library.Exercise

@Composable
fun RoutineScreen(
    store: Store, byId: Map<String, Exercise>, dayIndex: Int, onDay: (Int) -> Unit,
    onAdd: () -> Unit, onLibrary: () -> Unit,
) = Screen {
    val data = store.data
    val day = data.routine.days[dayIndex]
    var renaming by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Item?>(null) }

    Title("Mi rutina")
    Choices(data.routines.map { it.name }, data.active) { i -> store.update { it.copy(active = i) } }
    Choices(dayNames.map { it.take(3) }, dayIndex, onDay)
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text("${dayNames[dayIndex]} · ${dayTitle(day, byId)}", Modifier.weight(1f), fontWeight = FontWeight.Bold)
        TextButton({ renaming = true }) { Text("Cambiar nombre") }
    }
    day.items.forEachIndexed { index, item ->
        Panel {
            Text("${index + 1}. ${byId[item.exerciseId]?.name ?: item.exerciseId}", fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${item.sets} series × ${item.reps} reps", Modifier.weight(1f), color = Muted)
                TextButton({ editing = item }) { Text("Editar") }
            }
        }
    }
    OutlinedButton(onAdd, Modifier.fillMaxWidth().height(52.dp)) { Text("+ Agregar ejercicio") }
    TextButton(onLibrary, Modifier.fillMaxWidth()) { Text("Ver biblioteca de ejercicios") }

    if (renaming) {
        var name by remember { mutableStateOf(day.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Nombre del día") },
            text = { OutlinedTextField(name, { name = it }, singleLine = true, placeholder = { Text("Ej: Pecho") }) },
            confirmButton = {
                TextButton({ store.updateDay(dayIndex) { it.copy(name = name.trim()) }; renaming = false }) { Text("Guardar") }
            },
        )
    }

    editing?.let { original ->
        val item = day.items.firstOrNull { it.uid == original.uid } ?: return@let
        fun change(new: Item) = store.updateDay(dayIndex) { d -> d.copy(items = d.items.map { if (it.uid == new.uid) new else it }) }
        fun move(by: Int) = store.updateDay(dayIndex) { d ->
            val list = d.items.toMutableList()
            val from = list.indexOfFirst { it.uid == item.uid }
            val to = from + by
            if (from >= 0 && to in list.indices) list.add(to, list.removeAt(from))
            d.copy(items = list)
        }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(byId[item.exerciseId]?.name ?: item.exerciseId) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Stepper("Series", "${item.sets}", { change(item.copy(sets = maxOf(1, item.sets - 1))) }, { change(item.copy(sets = item.sets + 1)) })
                    Stepper("Repeticiones", "${item.reps}", { change(item.copy(reps = maxOf(1, item.reps - 1))) }, { change(item.copy(reps = item.reps + 1)) })
                    Row {
                        TextButton({ move(-1) }) { Text("Subir") }
                        TextButton({ move(1) }) { Text("Bajar") }
                        TextButton({
                            store.updateDay(dayIndex) { d -> d.copy(items = d.items.filter { it.uid != item.uid }) }
                            editing = null
                        }) { Text("Quitar") }
                    }
                }
            },
            confirmButton = { TextButton({ editing = null }) { Text("Listo") } },
        )
    }
}
