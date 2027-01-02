package com.santicas.migym

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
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
import kotlin.math.abs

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
            Parade(
                shown, visible,
                Modifier.weight(1f).fillMaxWidth().padding(vertical = 18.dp)
                    .clip(RoundedCornerShape(24.dp)).background(Color.Black),
            )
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

/** Desfile de ilustraciones: la del centro en grande y las vecinas difuminadas en los bordes. */
@Composable
private fun Parade(exercises: List<Exercise>, visible: Boolean, modifier: Modifier) {
    val n = exercises.size
    if (n == 0) return Box(modifier)
    val context = LocalContext.current
    val paths = exercises.map { it.frames.last().path }
    LaunchedEffect(paths) { preload(context, paths) }
    key(n) {
        val pager = rememberPagerState(if (n > 1) n * 1000 else 0) { if (n > 1) Int.MAX_VALUE else 1 }
        val dragged by pager.interactionSource.collectIsDraggedAsState()
        LaunchedEffect(visible, dragged) {
            while (visible && !dragged && n > 1) {
                delay(1600)
                pager.animateScrollToPage(pager.currentPage + 1, animationSpec = tween(700, easing = FastOutSlowInEasing))
            }
        }
        BoxWithConstraints(modifier) {
            HorizontalPager(
                pager,
                Modifier.fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            Brush.horizontalGradient(
                                0f to Color.Transparent, 0.22f to Color.Black,
                                0.78f to Color.Black, 1f to Color.Transparent,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
                contentPadding = PaddingValues(horizontal = maxWidth * 0.08f),
                beyondViewportPageCount = 1,
            ) { page ->
                val exercise = exercises[page % n]
                // Se acerca hasta que la figura llene la tarjeta, recortando solo fondo
                val path = exercise.frames.last().path
                val span by produceState(0f to 1f, path) { value = figureSpan(context, path) }
                val pageWidth = maxWidth.value * 0.84f
                val fitWidth = minOf(pageWidth, maxHeight.value * exercise.aspectRatio)
                val zoom = minOf(
                    0.9f * pageWidth / (fitWidth * (span.second - span.first)),
                    maxHeight.value / (fitWidth / exercise.aspectRatio),
                    2.5f,
                ).coerceAtLeast(1f)
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        val away = abs(pager.currentPage - page + pager.currentPageOffsetFraction).coerceAtMost(1f)
                        scaleX = 1f - 0.3f * away
                        scaleY = 1f - 0.3f * away
                        alpha = 1f - 0.7f * away
                    }.clipToBounds(),
                ) {
                    AssetImage(
                        path, exercise.name,
                        Modifier.fillMaxSize().graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                            translationX = (0.5f - (span.first + span.second) / 2) * fitWidth.dp.toPx() * zoom
                        },
                        fit = true,
                    )
                }
            }
        }
    }
}
