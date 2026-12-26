package com.santicas.migym

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.santicas.migym.data.Item
import com.santicas.migym.data.Store
import com.santicas.migym.library.Exercise
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun RoutineScreen(
    store: Store, byId: Map<String, Exercise>, dayIndex: Int, onDay: (Int) -> Unit,
    onAdd: () -> Unit, onLibrary: () -> Unit,
) {
    val data = store.data
    val day = data.routine.days[dayIndex]
    var renaming by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Item?>(null) }
    val haptic = LocalHapticFeedback.current

    // Copia local mientras se arrastra; se guarda al soltar
    var items by remember(day.items) { mutableStateOf(day.items) }
    val listState = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        val list = items.toMutableList()
        val a = list.indexOfFirst { it.uid == from.key }
        val b = list.indexOfFirst { it.uid == to.key }
        if (a >= 0 && b >= 0) {
            list.add(b, list.removeAt(a))
            items = list
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    LazyColumn(
        state = listState, modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Title("Mi rutina")
                Choices(data.routines.map { it.name }, data.active) { i -> store.update { it.copy(active = i) } }
                Choices(dayNames.map { it.take(3) }, dayIndex, onDay)
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("${dayNames[dayIndex]} · ${dayTitle(day, byId)}", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    TextButton({ renaming = true }) { Text("Cambiar nombre") }
                }
            }
        }
        itemsIndexed(items, key = { _, item -> item.uid }) { index, item ->
            ReorderableItem(reorder, key = item.uid) { dragging ->
                val lift by animateDpAsState(if (dragging) 16.dp else 0.dp, label = "lift")
                Panel(
                    Modifier
                        .graphicsLayer { val s = 1f + lift.value / 500f; scaleX = s; scaleY = s }
                        .shadow(lift, RoundedCornerShape(16.dp))
                        .longPressDraggableHandle(
                            onDragStarted = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                            onDragStopped = { store.updateDay(dayIndex) { it.copy(items = items) } },
                        ),
                ) {
                    Text("${index + 1}. ${byId[item.exerciseId]?.name ?: item.exerciseId}", fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${item.sets} series × ${item.reps} reps · ${if (item.rest == 0) "sin descanso" else formatTime(item.rest)}",
                            Modifier.weight(1f), color = Muted,
                        )
                        IconButton({ editing = item }) {
                            Icon(painterResource(R.drawable.ic_edit), "Editar", Modifier.size(20.dp), tint = Accent)
                        }
                    }
                }
            }
        }
        item(key = "footer") {
            Column {
                OutlinedButton(onAdd, Modifier.fillMaxWidth().height(52.dp)) { Text("+ Agregar ejercicio") }
                TextButton(onLibrary, Modifier.fillMaxWidth()) { Text("Ver biblioteca de ejercicios") }
            }
        }
    }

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
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(byId[item.exerciseId]?.name ?: item.exerciseId) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Stepper("Series", "${item.sets}", { change(item.copy(sets = maxOf(1, item.sets - 1))) }, { change(item.copy(sets = item.sets + 1)) })
                    Stepper("Repeticiones", "${item.reps}", { change(item.copy(reps = maxOf(1, item.reps - 1))) }, { change(item.copy(reps = item.reps + 1)) })
                    Stepper("Descanso", formatTime(item.rest), { change(item.copy(rest = maxOf(0, item.rest - 15))) }, { change(item.copy(rest = minOf(900, item.rest + 15))) })
                }
            },
            confirmButton = { TextButton({ editing = null }) { Text("Listo") } },
            dismissButton = {
                TextButton({
                    store.updateDay(dayIndex) { d -> d.copy(items = d.items.filter { it.uid != item.uid }) }
                    editing = null
                }) { Text("Quitar") }
            },
        )
    }
}
