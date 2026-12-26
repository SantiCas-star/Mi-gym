package com.santicas.migym

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.santicas.migym.data.Store
import com.santicas.migym.data.monthlyProgress
import com.santicas.migym.library.Exercise
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(store: Store, byId: Map<String, Exercise>, today: LocalDate, onStart: () -> Unit) = Screen {
    val data = store.data
    val weekday = today.dayOfWeek.value - 1
    val day = data.routine.days[weekday]
    val dates = remember(data.logs) { data.logs.map { it.date }.toSet() }
    val monday = today.minusDays(weekday.toLong())

    Text(today.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale("es", "CO")))
        .replaceFirstChar { it.uppercase() }, color = Muted)
    Title(if (day.items.isEmpty()) "Hoy es descanso" else "Hoy toca ${dayTitle(day, byId).lowercase()}")
    MainButton(if (day.items.isEmpty()) "Entrenar otro día" else "Empezar entrenamiento", onStart)

    Panel {
        val trained = (0..6).count { monday.plusDays(it.toLong()).toString() in dates }
        val planned = data.routine.days.count { it.items.isNotEmpty() }
        Text("Esta semana: $trained de $planned días", fontWeight = FontWeight.SemiBold)
        // Marcado = entrenado; hoy queda resaltado
        val marks = listOf("L", "M", "M", "J", "V", "S", "D").mapIndexed { i, letter ->
            if (monday.plusDays(i.toLong()).toString() in dates) "✓" else letter
        }
        Choices(marks, weekday) {}
    }
    Panel {
        Text("Tu progreso en los últimos 30 días", fontWeight = FontWeight.SemiBold)
        val changes = remember(data.logs, data.assisted, today) { monthlyProgress(data, today) }
        if (changes.isEmpty()) Text("Aparecerá cuando repitas un ejercicio en dos días distintos.", color = Muted)
        changes.forEach { change ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                Text(byId[change.exerciseId]?.name ?: change.exerciseId, Modifier.weight(1f))
                Text(change.text, color = if (change.trend > 0) Accent else Muted, fontWeight = FontWeight.Bold)
            }
        }
    }
    Panel {
        val month = today.toString().take(7)
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text("Días entrenados este mes")
            Text("${dates.count { it.startsWith(month) }}", color = Accent, fontWeight = FontWeight.Bold)
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text("Días entrenados en total")
            Text("${dates.size}", color = Accent, fontWeight = FontWeight.Bold)
        }
    }
    BackupPanel(store)
}
