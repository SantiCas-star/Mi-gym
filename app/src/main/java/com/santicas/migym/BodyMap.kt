package com.santicas.migym

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

val MuscleScale = listOf(0xFF2E2E2E, 0xFF3D4C5B, 0xFF607890, 0xFF8FA9C2, 0xFFD6E6F5).map { Color(it) }

// Nombre de la zona en la figura -> músculos de la biblioteca
internal val bodyMuscles = mapOf(
    "chest" to listOf("chest"), "deltoids" to listOf("shoulders"), "triceps" to listOf("triceps"),
    "biceps" to listOf("biceps"), "forearm" to listOf("forearms"), "upper-back" to listOf("lats", "back"),
    "trapezius" to listOf("traps"), "lower-back" to listOf("lower_back"), "abs" to listOf("core"),
    "obliques" to listOf("obliques"), "gluteal" to listOf("glutes"), "quadriceps" to listOf("quads"),
    "hamstring" to listOf("hamstrings"), "calves" to listOf("calves"), "tibialis" to listOf("tibialis"),
    "neck" to listOf("neck"), "adductors" to listOf("adductors"),
)

internal class Half(val outline: Path, val parts: List<Pair<String, Path>>)

private var cached: List<Half>? = null

internal fun loadBody(context: Context): List<Half> = cached ?: run {
    val json = JSONObject(context.assets.open("body.json").bufferedReader().use { it.readText() })
    fun path(d: String) = PathParser().parsePathString(d).toPath()
    listOf("front", "back").map { side ->
        val half = json.getJSONObject(side)
        val parts = half.getJSONArray("parts")
        Half(path(half.getString("outline")), List(parts.length()) { i ->
            val part = parts.getJSONObject(i)
            val paths = part.getJSONArray("paths")
            List(paths.length()) { part.getString("slug") to path(paths.getString(it)) }
        }.flatten())
    }.also { cached = it }
}

/** Cuerpo de frente y espalda; [level] da la intensidad (0 a 4) de cada músculo. */
@Composable
fun BodyMap(level: Map<String, Int>) {
    val context = LocalContext.current
    val halves by produceState(cached) { value = withContext(Dispatchers.Default) { loadBody(context) } }
    Canvas(
        Modifier.fillMaxWidth().aspectRatio(344f / 300f)
            .semantics { contentDescription = "Músculos coloreados según lo entrenado en los últimos 7 días" },
    ) {
        val width = size.width / 2
        halves?.forEachIndexed { index, half ->
            // El dibujo original mide 724 x 1448 por lado; se ensancha un poco
            translate(left = width * index) {
                scale(width / 724f, size.height / 1448f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                    translate(left = -724f * index) {
                        drawPath(half.outline, Color(0xFF4A4A4A), style = Stroke(3f))
                        half.parts.forEach { (slug, path) ->
                            val muscles = bodyMuscles[slug]
                            val color = if (muscles == null) Color(0xFF3A3A3A)
                            else MuscleScale[muscles.maxOf { level[it] ?: 0 }]
                            drawPath(path, color)
                        }
                    }
                }
            }
        }
    }
}

/** Un solo lado del cuerpo, con los músculos del día resaltados; elige el lado donde más se ven. */
@Composable
fun DayBody(main: Set<String>, support: Set<String>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val halves by produceState(cached) { value = withContext(Dispatchers.Default) { loadBody(context) } }
    Canvas(modifier.semantics { contentDescription = "Músculos que se entrenan" }) {
        val all = halves ?: return@Canvas
        fun lit(half: Half, set: Set<String>) =
            half.parts.count { (slug, _) -> bodyMuscles[slug]?.any { it in set } == true }
        val index = all.indices.maxByOrNull { lit(all[it], main) * 100 + lit(all[it], support) } ?: 0
        val half = all[index]
        scale(size.width / 724f, size.height / 1448f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            translate(left = -724f * index) {
                drawPath(half.outline, Color(0xFF4A4A4A), style = Stroke(5f))
                half.parts.forEach { (slug, path) ->
                    val muscles = bodyMuscles[slug].orEmpty()
                    val color = when {
                        muscles.any { it in main } -> Accent
                        muscles.any { it in support } -> MuscleScale[2]
                        else -> MuscleScale[0]
                    }
                    drawPath(path, color)
                }
            }
        }
    }
}
