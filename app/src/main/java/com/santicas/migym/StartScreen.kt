package com.santicas.migym

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.santicas.migym.data.dayMuscles
import kotlin.math.roundToInt
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.santicas.migym.data.Store
import com.santicas.migym.library.Exercise
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val CardBackground = Color(0xFF141414)
private val Chip = Color(0xFF222222)

/** Lo que se ve antes de entrenar: el día de hoy, sus ejercicios pasando y el botón de play. */
@Composable
fun StartScreen(
    store: Store, byId: Map<String, Exercise>, today: LocalDate, dayIndex: Int, visible: Boolean,
    onDay: (Int) -> Unit, onPlay: () -> Unit,
) {
    val data = store.data
    val day = data.routine.days[dayIndex]
    val shown = day.items.mapNotNull { byId[data.swaps["$today|${it.uid}"] ?: it.exerciseId] }
    var choosing by remember { mutableStateOf(false) }
    val anyDay = data.routine.days.any { it.items.isNotEmpty() }

    Column(
        Modifier.fillMaxSize().padding(14.dp).clip(RoundedCornerShape(30.dp)).background(CardBackground)
            .padding(horizontal = 18.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                val date = today.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale("es", "CO")))
                Text(date.replaceFirstChar(Char::uppercase), color = Muted, fontSize = 13.sp)
                Text(dayTitle(day, byId), fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold)
                if (day.items.isNotEmpty()) {
                    val count = day.items.size
                    val sets = day.items.sumOf { it.sets }
                    Text(
                        "$count ${if (count == 1) "ejercicio" else "ejercicios"} · $sets ${if (sets == 1) "serie" else "series"}",
                        color = Accent, fontSize = 13.sp,
                    )
                }
            }
            if (anyDay) {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(Chip).clickable { choosing = true },
                    Alignment.Center,
                ) { Icon(painterResource(R.drawable.ic_swap), "Cambiar lo de hoy", Modifier.size(22.dp), tint = Accent) }
            }
        }
        if (day.items.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                Text(
                    if (anyDay) "Hoy no tienes ejercicios. Si quieres entrenar, elige un día con el botón de cambiar."
                    else "Agrega ejercicios en Mi rutina para empezar.",
                    color = Muted,
                )
            }
        } else {
            val muscles = dayMuscles(day.items.mapNotNull { item ->
                byId[data.swaps["$today|${item.uid}"] ?: item.exerciseId]
                    ?.let { Triple(item.sets, it.primaryMuscles, it.secondaryMuscles) }
            })
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp)) {
                Slideshow(shown, visible, Modifier.fillMaxSize())
                Box(
                    Modifier.align(Alignment.TopEnd).clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF1C1C1C)).padding(horizontal = 10.dp, vertical = 8.dp),
                ) { DayBody(muscles.main, muscles.support, Modifier.size(54.dp, 108.dp)) }
            }
            Row(
                Modifier.padding(bottom = 14.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                muscles.mainNames.forEach { MuscleChip(it, true) }
                muscles.otherNames.take(2).forEach { MuscleChip(it, false) }
            }
            val source = remember { MutableInteractionSource() }
            Box(
                Modifier.size(76.dp).pressScale(source).clip(CircleShape).background(Color(0xFFF5F5F5))
                    .clickable(source, indication = null, onClick = onPlay),
                Alignment.Center,
            ) { Icon(painterResource(R.drawable.ic_play), "Iniciar", Modifier.size(34.dp), tint = Color(0xFF0A0A0A)) }
        }
    }

    if (choosing) {
        AlertDialog(
            onDismissRequest = { choosing = false },
            containerColor = CardBackground,
            title = { Text("¿Qué vas a entrenar hoy?", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold) },
            confirmButton = { TextButton({ choosing = false }) { Text("Cerrar") } },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Solo cambia hoy. Tu rutina queda igual.", color = Muted, fontSize = 13.sp)
                    val weekday = today.dayOfWeek.value - 1
                    data.routine.days.forEachIndexed { i, option ->
                        // El día de la semana siempre aparece para poder volver a él, aunque sea de descanso
                        if (option.items.isEmpty() && i != weekday) return@forEachIndexed
                        val selected = i == dayIndex
                        val text = if (selected) Color(0xFF0A0A0A) else Color(0xFFF5F5F5)
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (selected) Accent else Chip)
                                .clickable { onDay(i); choosing = false }.padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Text(dayTitle(option, byId), color = text, fontWeight = FontWeight.ExtraBold)
                            Text(
                                dayNames[i] + if (i == weekday) " · lo de hoy en tu rutina" else "",
                                color = text.copy(alpha = 0.7f), fontSize = 12.sp,
                            )
                        }
                    }
                }
            },
        )
    }
}

/** Las ilustraciones del día, una a una: la anterior sube y se desvanece y la siguiente aparece desde abajo. */
@Composable
private fun Slideshow(exercises: List<Exercise>, visible: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val paths = exercises.map { it.frames.last().path }
    var index by remember(paths) { mutableIntStateOf(0) }
    val progress = remember(paths) { Animatable(0f) }
    val figures by produceState(emptyMap<String, Figure>(), paths) {
        paths.distinct().forEach { path -> loadFigure(context, path)?.let { value = value + (path to it) } }
    }
    LaunchedEffect(paths, visible) {
        if (!visible || paths.size < 2) return@LaunchedEffect
        // Si se salió a mitad de una transición, primero se termina
        while (true) {
            if (progress.value == 0f) delay(1600)
            progress.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
            Snapshot.withMutableSnapshot { index = (index + 1) % paths.size }
            progress.snapTo(0f)
        }
    }
    Canvas(modifier.semantics { contentDescription = exercises.getOrNull(index)?.name ?: "" }) {
        fun show(i: Int, alpha: Float, shift: Float) {
            val figure = figures[paths.getOrNull(i) ?: return] ?: return
            if (alpha <= 0f) return
            val image = figure.image
            // La figura llena el espacio; lo que se sale es fondo
            val zoom = minOf(
                size.width * 0.94f / (image.width * (figure.right - figure.left)),
                size.height * 0.92f / image.height,
            )
            val width = image.width * zoom
            val height = image.height * zoom
            drawImage(
                image,
                dstOffset = IntOffset(
                    (size.width / 2 - width * (figure.left + figure.right) / 2).roundToInt(),
                    ((size.height - height) / 2 + shift).roundToInt(),
                ),
                dstSize = IntSize(width.roundToInt(), height.roundToInt()),
                alpha = alpha.coerceAtMost(1f),
                blendMode = BlendMode.Lighten,
            )
        }
        clipRect {
            val t = progress.value
            show(index, 1f - t * 1.5f, -14.dp.toPx() * t)
            if (paths.size > 1) show((index + 1) % paths.size, (t - 0.3f) / 0.7f, 22.dp.toPx() * (1 - t))
        }
    }
}

@Composable
private fun MuscleChip(name: String, main: Boolean) = Text(
    name, fontSize = 12.sp, fontWeight = FontWeight.Bold,
    color = if (main) Color(0xFF0A0A0A) else Color(0xFFC9D6E2),
    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (main) Accent else Color(0xFF2A333D))
        .padding(horizontal = 12.dp, vertical = 5.dp),
)
