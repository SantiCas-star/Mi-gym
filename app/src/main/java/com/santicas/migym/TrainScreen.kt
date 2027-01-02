package com.santicas.migym

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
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
    visible: Boolean, song: Song?, onRest: (seconds: Int) -> Unit,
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

    val context = LocalContext.current
    if (day.items.isEmpty() || (!started && !inProgress)) {
        StartScreen(store, byId, today, dayIndex, visible, onDay) { onStarted(sessionKey) }
        return
    }
    // Sin nada registrado todavía, "atrás" regresa a la pantalla de inicio
    BackHandler(visible && !registering && !inProgress) {
        Alerts.setSession(context, "")
        onStarted("")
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
                        if (sets.isEmpty()) "Sin registrar" else sets.joinToString("  ·  ") { formatSet(it) },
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

    Column(Modifier.fillMaxSize()) {
    // Con música, el aviso baja y la ilustración se encoge
    MusicBar(song, Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp))
    Box(Modifier.weight(1f)) {
    Entrance(exerciseId) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column {
                Text("${dayTitle(day, byId)} · ejercicio ${day.items.indexOf(current) + 1} de ${day.items.size}",
                    color = Accent, fontSize = 13.sp)
                Text(exercise.name, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            // Alterna inicio y final para mostrar el movimiento, solo si la pestaña está visible
            var frame by remember(exerciseId) { mutableIntStateOf(0) }
            LaunchedEffect(exerciseId, visible) {
                preload(context, exercise.frames.map { it.path })
                while (visible) {
                    delay(1400)
                    frame = (frame + 1) % exercise.frames.size
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                Crossfade(
                    exercise.frames[frame % exercise.frames.size].path,
                    Modifier.aspectRatio(exercise.aspectRatio).clip(RoundedCornerShape(18.dp)),
                    animationSpec = tween(600), label = "move",
                ) { path -> AssetImage(path, exercise.name, Modifier.fillMaxSize(), fit = true) }
            }
            Panel {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Stat("Serie", "$setNumber de ${current.sets}")
                    Stat("Meta", "${current.reps} reps")
                    Stat("La vez pasada", reference?.let(::formatSet) ?: "—", Accent)
                }
            }
            MainButton("Terminé la serie") { registering = true }
            Row(Modifier.fillMaxWidth()) {
                IconAction(R.drawable.ic_swap, "Cambiar", done(current) == 0) { onSwap(current.uid, exercise) }
                IconAction(R.drawable.ic_skip, "Saltar") { store.update { it.copy(skipped = it.skipped + key) } }
                IconAction(R.drawable.ic_help, "Cómo se hace") { onDetail(exerciseId) }
                IconAction(R.drawable.ic_undo, "Deshacer", data.logs.any { it.date == date }) { undoLast(store, date) }
            }
        }
    }
    }
    }
}

@Composable
private fun Stat(label: String, value: String, color: Color = Color.Unspecified) = Column {
    Text(label, color = Muted, fontSize = 12.sp)
    Text(value, color = color, fontWeight = FontWeight.Bold)
}

@Composable
private fun RowScope.IconAction(icon: Int, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Column(
        Modifier.weight(1f).alpha(if (enabled) 1f else 0.35f).pressScale(source)
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF1A1A1A)), Alignment.Center) {
            Icon(painterResource(icon), null, Modifier.size(22.dp), tint = Accent)
        }
        Text(label, color = Muted, fontSize = 11.sp, maxLines = 1)
    }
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
    // En los ejercicios que normalmente van sin carga, primero se pregunta si hubo peso
    val optional = usesNoWeight(exercise.equipment) && !store.data.isAssisted(exercise.id)
    var loaded by rememberSaveable { mutableStateOf((start?.weight ?: 0.0) > 0) }
    val weighted = !optional || loaded
    val haptic = LocalHapticFeedback.current
    fun save(withRest: Boolean) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onSave(if (weighted) weight else 0.0, if (weighted) unit else "kg", reps, withRest)
    }
    val step = weightSteps.getValue(unit)

    TextButton(onBack) { Text("← Volver") }
    Title("¿Cómo te fue?")
    Text("${exercise.name} · $subtitle", color = Muted)
    if (optional) Choices(listOf("Sin peso", "Con peso"), if (loaded) 1 else 0) { loaded = it == 1 }
    if (weighted) {
        Stepper(
            "Peso (toca el número para escribirlo)", formatWeight(weight),
            { weight = maxOf(0.0, weight - step) }, { weight += step }, onTap = { typing = true },
        )
        Choices(units, units.indexOf(unit)) { unit = units[it] }
    }
    Stepper("Repeticiones", "$reps", { reps = maxOf(0, reps - 1) }, { reps++ })
    if (weighted) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Máquina asistida (más peso = más ayuda)", Modifier.weight(1f), color = Muted)
            Switch(store.data.isAssisted(exercise.id), { on ->
                store.update { it.copy(assisted = it.assisted + (exercise.id to on)) }
            })
        }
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
