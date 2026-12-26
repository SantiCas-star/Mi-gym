package com.santicas.migym

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.santicas.migym.library.Exercise
import com.santicas.migym.library.muscleLabels
import com.santicas.migym.library.label

val Accent = Color(0xFF8FA9C2)
val Muted = Color(0xFFA3A3A3)
private val CardColor = Color(0xFF161616)
private val Line = Color(0xFF262626)

val GymColors = darkColorScheme(
    primary = Accent, onPrimary = Color(0xFF0A0A0A),
    secondaryContainer = Accent, onSecondaryContainer = Color(0xFF0A0A0A),
    background = Color(0xFF0A0A0A), surface = Color(0xFF0A0A0A),
    onBackground = Color(0xFFF5F5F5), onSurface = Color(0xFFF5F5F5), onSurfaceVariant = Muted,
    surfaceContainer = CardColor, surfaceContainerHigh = CardColor, outline = Color(0xFF404040),
)

@Composable
fun Screen(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    content = content,
)

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Column(
    modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CardColor).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    content = content,
)

@Composable
fun Title(text: String) = Text(text, fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)

@Composable
fun MainButton(text: String, onClick: () -> Unit) = Button(
    onClick, Modifier.fillMaxWidth().height(58.dp), shape = RoundedCornerShape(16.dp),
    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0A0A0A)),
) { Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold) }

/** Fila de opciones de igual ancho (rutinas, días, unidades). */
@Composable
fun Choices(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        labels.forEachIndexed { i, label ->
            Text(
                label, textAlign = TextAlign.Center, maxLines = 1,
                color = if (i == selected) Color(0xFF0A0A0A) else Color(0xFFF5F5F5),
                fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                    .background(if (i == selected) Accent else Line)
                    .clickable { onSelect(i) }.padding(vertical = 14.dp),
            )
        }
    }

@Composable
fun Stepper(label: String, value: String, onLess: () -> Unit, onMore: () -> Unit, onTap: (() -> Unit)? = null) =
    Panel {
        Text(label, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            StepButton("−", onLess)
            Text(value, fontSize = 40.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.clickable(enabled = onTap != null) { onTap?.invoke() })
            StepButton("+", onMore)
        }
    }

@Composable
private fun StepButton(text: String, onClick: () -> Unit) = FilledTonalButton(
    onClick, Modifier.size(64.dp), shape = RoundedCornerShape(16.dp), contentPadding = PaddingValues(0.dp),
    colors = ButtonDefaults.filledTonalButtonColors(containerColor = Line, contentColor = Color(0xFFF5F5F5)),
) { Text(text, fontSize = 30.sp) }

val dayNames = listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")

/** Nombre del día; si no tiene, se usan los músculos principales. */
fun dayTitle(day: com.santicas.migym.data.Day, byId: Map<String, Exercise>): String = when {
    day.name.isNotBlank() -> day.name
    day.items.isEmpty() -> "Descanso"
    else -> day.items.mapNotNull { byId[it.exerciseId]?.primaryMuscles?.firstOrNull() }
        .distinct().take(2).joinToString(" y ") { muscleLabels.label(it) }
}
