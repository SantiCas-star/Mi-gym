package com.santicas.migym

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.santicas.migym.data.*
import com.santicas.migym.library.Exercise
import kotlinx.coroutines.delay
import java.time.LocalDate

@Composable
fun TrainScreen(
    store: Store, byId: Map<String, Exercise>, today: LocalDate, dayIndex: Int, onDay: (Int) -> Unit,
    startedKey: String, onStarted: (String) -> Unit,
    onSwap: (itemUid: String, current: Exercise) -> Unit, onDetail: (String) -> Unit,
    onRest: (seconds: Int) -> Unit,
) {
    val data = store.data
    val date = today.toString()
    val day = data.routine.days[dayIndex]
    val sessionKey = "$date|$dayIndex|${data.active}"
    val started = startedKey == sessionKey
    var registering by rememberSaveable { mutableStateOf(false) }

    fun done(item: Item) = data.logs.count { it.date == date && it.itemUid == item.uid }
    fun pending(item: Item) = done(item) < item.sets && "$date|${item.uid}" !in data.skipped
    val current = day.items.firstOrNull(::pending)
    val inProgress = day.items.any { done(it) > 0 || "$date|${it.uid}" in data.skipped }

    if (day.items.isEmpty() || (!started && !inProgress)) {
        Screen {
            Title("Entrenar")
            Choices(dayNames.map { it.take(3) }, dayIndex, onDay)
            if (day.items.isEmpty()) {
                Text("Este día no tiene ejercicios. Agrégalos en Mi rutina o elige otro día.", color = Muted)
            } else {
                Panel {
                    Text("${dayTitle(day, byId)} · ${day.items.size} ejercicios", fontWeight = FontWeight.Bold)
                    day.items.forEach { Text("${byId[it.exerciseId]?.name} · ${it.sets} × ${it.reps}", color = Muted) }
                }
                MainButton("Empezar") { onStarted(sessionKey) }
            }
        }
        return
    }

    if (current == null) {
        Screen {
            Title("¡Entrenamiento terminado!")
            Text("${data.logs.count { it.date == date }} series registradas hoy.", color = Muted)
            day.items.forEach { item ->
                Panel {
                    val id = data.swaps["$date|${item.uid}"] ?: item.exerciseId
                    Text(byId[id]?.name ?: id, fontWeight = FontWeight.SemiBold)
                    val sets = data.logs.filter { it.date == date && it.itemUid == item.uid }
                    Text(
                        if (sets.isEmpty()) "Sin registrar" else sets.joinToString("  ·  ") { "${formatWeight(it.weight)} ${it.unit} × ${it.reps}" },
                        color = Muted,
                    )
                }
            }
            if (day.items.any { "$date|${it.uid}" in data.skipped }) {
                TextButton({ store.update { d -> d.copy(skipped = d.skipped.filterNot { it.startsWith("$date|") }.toSet()) } }) {
                    Text("Hacer los ejercicios saltados")
                }
            }
            TextButton({ undoLast(store, date) }) { Text("Borrar la última serie") }
        }
        return
    }

    val key = "$date|${current.uid}"
    val exerciseId = data.swaps[key] ?: current.exerciseId
    val exercise = byId[exerciseId] ?: return
    val setNumber = done(current) + 1
    val previous = lastSession(data.logs, exerciseId, date)
    val reference = previous.getOrNull(setNumber - 1) ?: previous.lastOrNull()

    if (registering) {
        BackHandler { registering = false }
        // Se parte de la serie anterior de hoy o, si no hay, de la vez pasada
        val start = data.logs.lastOrNull { it.date == date && it.exerciseId == exerciseId }
            ?: reference ?: data.logs.lastOrNull { it.exerciseId == exerciseId }
        Entrance("register") {
            Register(
                store, exercise, "serie $setNumber de ${current.sets}", start, current.reps, current.rest,
                onRestChange = { seconds ->
                    store.updateDay(dayIndex) { d ->
                        d.copy(items = d.items.map { if (it.uid == current.uid) it.copy(rest = seconds) else it })
                    }
                },
                onBack = { registering = false },
            ) { weight, unit, reps, rest ->
                store.update { it.copy(logs = it.logs + SetLog(date, current.uid, exerciseId, weight, unit, reps)) }
                registering = false
                if (rest) onRest(current.rest)
            }
        }
        return
    }

    Entrance(exerciseId) { Screen {
        Text("${dayTitle(day, byId)} · ejercicio ${day.items.indexOf(current) + 1} de ${day.items.size}", color = Accent)
        Text(exercise.name, fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
        // Alterna inicio y final para mostrar el movimiento
        var frame by remember(exerciseId) { mutableIntStateOf(0) }
        LaunchedEffect(exerciseId) {
            while (true) {
                delay(1200)
                frame = (frame + 1) % exercise.frames.size
            }
        }
        Crossfade(exercise.frames[frame % exercise.frames.size].path, animationSpec = tween(500), label = "move") { path ->
            AssetImage(path, exercise.name, Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(18.dp)), fit = true)
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text("Serie $setNumber de ${current.sets}", fontWeight = FontWeight.Bold)
            Text("Meta: ${current.reps} reps", fontWeight = FontWeight.Bold)
        }
        Panel {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text("La vez pasada", color = Muted)
                Text(
                    reference?.let { "${formatWeight(it.weight)} ${it.unit} × ${it.reps}" } ?: "Sin registro",
                    color = Accent, fontWeight = FontWeight.Bold,
                )
            }
        }
        MainButton("Terminé la serie") { registering = true }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
            TextButton({ onSwap(current.uid, exercise) }, enabled = done(current) == 0) { Text("Cambiar ejercicio") }
            TextButton({ store.update { it.copy(skipped = it.skipped + key) } }) { Text("Saltar") }
            TextButton({ onDetail(exerciseId) }) { Text("Cómo se hace") }
        }
        if (data.logs.any { it.date == date }) {
            TextButton({ undoLast(store, date) }, Modifier.fillMaxWidth()) { Text("Borrar la última serie") }
        }
    } }
}

private fun undoLast(store: Store, date: String) = store.update { d ->
    val index = d.logs.indexOfLast { it.date == date }
    if (index < 0) d else d.copy(logs = d.logs.filterIndexed { i, _ -> i != index })
}

@Composable
private fun Register(
    store: Store, exercise: Exercise, subtitle: String, start: SetLog?, targetReps: Int, rest: Int,
    onRestChange: (Int) -> Unit, onBack: () -> Unit, onSave: (Double, String, Int, Boolean) -> Unit,
) = Screen {
    val units = weightSteps.keys.toList()
    var unit by rememberSaveable { mutableStateOf(start?.unit ?: "kg") }
    var weight by rememberSaveable { mutableDoubleStateOf(start?.weight ?: 0.0) }
    var reps by rememberSaveable { mutableIntStateOf(start?.reps ?: targetReps) }
    var typing by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    fun save(withRest: Boolean) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onSave(weight, unit, reps, withRest)
    }
    val step = weightSteps.getValue(unit)

    TextButton(onBack) { Text("← Volver") }
    Title("¿Cómo te fue?")
    Text("${exercise.name} · $subtitle", color = Muted)
    Stepper(
        "Peso (toca el número para escribirlo)", formatWeight(weight),
        { weight = maxOf(0.0, weight - step) }, { weight += step }, onTap = { typing = true },
    )
    Choices(units, units.indexOf(unit)) { unit = units[it] }
    Stepper("Repeticiones", "$reps", { reps = maxOf(0, reps - 1) }, { reps++ })
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Máquina asistida (más peso = más ayuda)", Modifier.weight(1f), color = Muted)
        Switch(store.data.isAssisted(exercise.id), { on ->
            store.update { it.copy(assisted = it.assisted + (exercise.id to on)) }
        })
    }
    Stepper(
        "Descanso", if (rest == 0) "No" else formatTime(rest),
        { onRestChange(maxOf(0, rest - 15)) }, { onRestChange(minOf(900, rest + 15)) },
    )
    if (rest > 0) {
        MainButton("Guardar y descansar") { save(true) }
        TextButton({ save(false) }, Modifier.fillMaxWidth()) { Text("Guardar sin descanso") }
    } else {
        MainButton("Guardar y seguir") { save(false) }
    }

    if (typing) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { typing = false },
            title = { Text("Peso en $unit") },
            text = {
                OutlinedTextField(text, { text = it }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            },
            confirmButton = {
                TextButton({
                    text.replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0 && it < 10000 }?.let { weight = it }
                    typing = false
                }) { Text("Aceptar") }
            },
        )
    }
}
