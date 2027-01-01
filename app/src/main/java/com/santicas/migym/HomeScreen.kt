package com.santicas.migym

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.santicas.migym.data.*
import com.santicas.migym.library.Exercise
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val spanish = Locale("es", "CO")

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color(0xFF141414)).padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    content = content,
)

@Composable
private fun CardTitle(text: String) = Text(text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)

@Composable
fun HomeScreen(store: Store, byId: Map<String, Exercise>, today: LocalDate, onStart: () -> Unit) = Screen {
    val data = store.data
    fun name(id: String) = byId[id]?.name ?: id

    TodayCard(data, byId, today, onStart)

    Card {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            CardTitle("Tus músculos")
            Text("7 días", color = Muted, fontSize = 13.sp)
        }
        val level = remember(data.logs, today) {
            muscleSets(data.logs, today) { id -> byId[id]?.let { it.primaryMuscles to it.secondaryMuscles } }
                .mapValues { muscleLevel(it.value) }
        }
        BodyMap(level)
        // Escala de menos a más, sin texto
        Box(
            Modifier.align(Alignment.CenterHorizontally).size(140.dp, 6.dp).clip(CircleShape)
                .background(Brush.horizontalGradient(MuscleScale))
                .semantics { contentDescription = "Escala de menos a más entrenado" },
        )
    }

    val months = remember(data.logs, data.assisted) { monthlyIndex(data).takeLast(6) }
    Card {
        CardTitle("Tu progreso")
        if (months.isNotEmpty()) MonthBars(months.map {
            it.first.month.getDisplayName(TextStyle.SHORT, spanish).replace(".", "").replaceFirstChar(Char::uppercase) to it.second
        })
        if (months.size < 2) Text("Se irá llenando: cada mes se compara con los anteriores.", color = Muted, fontSize = 13.sp)
    }

    val changes = remember(data.logs, data.assisted, today) { monthChanges(data, today).take(5) }
    if (changes.isEmpty()) {
        Card { Text("Cuando repitas un ejercicio el mes siguiente, verás aquí cuánto subiste.", color = Muted) }
    } else {
        val pager = rememberPagerState { changes.size }
        val previous = today.minusMonths(1).month.getDisplayName(TextStyle.FULL, spanish)
        HorizontalPager(pager, pageSpacing = 12.dp) { page ->
            val change = changes.getOrNull(page) ?: return@HorizontalPager
            Card {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(name(change.exerciseId), fontWeight = FontWeight.Bold, maxLines = 2)
                        Text("Frente a $previous", color = Muted, fontSize = 13.sp)
                    }
                    Text(change.text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold,
                        color = if (change.trend > 0) Accent else Muted)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            repeat(changes.size) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(if (it == pager.currentPage) Accent else Color(0xFF333333)))
            }
        }
    }

    Card {
        CardTitle("Récords recientes")
        val recent = remember(data.logs, data.assisted) { records(data) }
        if (recent.isEmpty()) Text("Aparecerán cuando superes una marca anterior.", color = Muted)
        recent.forEach {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                Text(name(it.exerciseId), Modifier.weight(1f))
                Text("${formatWeight(it.weight)} ${it.unit} × ${it.reps}", color = Accent, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
    Card {
        AlertsSettings()
        MusicSetting()
    }
    BackupRow(store)
}

@Composable
private fun TodayCard(data: AppData, byId: Map<String, Exercise>, today: LocalDate, onStart: () -> Unit) = Card {
    val weekday = today.dayOfWeek.value - 1
    val day = data.routine.days[weekday]
    val dates = remember(data.logs) { data.logs.map { it.date }.toSet() }
    val days = streak(data, today)

    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(
            today.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", spanish)).replaceFirstChar(Char::uppercase),
            color = Muted, fontSize = 13.sp,
        )
        if (days > 0) Text(if (days == 1) "1 día" else "$days días seguidos", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
    Text(
        if (day.items.isEmpty()) "Hoy es descanso" else "Hoy toca ${dayTitle(day, byId).lowercase()}",
        fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold,
    )
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
        listOf("L", "M", "M", "J", "V", "S", "D").forEachIndexed { i, letter ->
            val done = today.minusDays((weekday - i).toLong()).toString() in dates
            Text(
                letter, textAlign = TextAlign.Center, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                color = if (done) Color(0xFF0A0A0A) else Color(0xFFF5F5F5),
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                    .background(if (done) Accent else Color(0xFF262626))
                    .then(if (i == weekday) Modifier.border(2.dp, if (done) Color.White else Accent, RoundedCornerShape(12.dp)) else Modifier)
                    .padding(vertical = 10.dp),
            )
        }
    }
    MainButton(if (day.items.isEmpty()) "Entrenar otro día" else "Empezar entrenamiento", onStart)
}

/** Barras sin cifras: solo muestran cómo va subiendo el nivel general. */
@Composable
private fun MonthBars(months: List<Pair<String, Double>>) {
    val low = months.minOf { it.second }
    val range = months.maxOf { it.second } - low
    Row(Modifier.fillMaxWidth().height(110.dp), Arrangement.spacedBy(12.dp)) {
        months.forEachIndexed { i, (label, value) ->
            val fraction = if (range < 0.001) 0.5f else (0.35 + 0.65 * (value - low) / range).toFloat()
            Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.Bottom, Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f).fillMaxWidth(), Alignment.BottomCenter) {
                    Box(
                        Modifier.fillMaxWidth().fillMaxHeight(fraction).clip(RoundedCornerShape(10.dp))
                            .background(if (i == months.lastIndex) Accent else Color(0xFF2B333C)),
                    )
                }
                Text(label, color = Muted, fontSize = 12.sp)
            }
        }
    }
}
