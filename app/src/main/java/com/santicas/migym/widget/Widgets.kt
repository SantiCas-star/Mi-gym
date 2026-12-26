package com.santicas.migym.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.util.Log
import android.widget.RemoteViews
import com.santicas.migym.MainActivity
import com.santicas.migym.R
import com.santicas.migym.data.*
import com.santicas.migym.dayTitle
import com.santicas.migym.library.Exercise
import com.santicas.migym.library.loadExercises
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.Executors

const val EXTRA_TAB = "tab"
private const val NEW_DAY = "com.santicas.migym.NEW_DAY"

open class GymWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            NEW_DAY, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> refreshWidgets(context, goAsync())
            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refreshWidgets(context, goAsync())

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        refreshWidgets(context, goAsync())
}

class TodayWidget : GymWidget()
class WeekWidget : GymWidget()
class MuscleWidget : GymWidget()

private val worker = Executors.newSingleThreadExecutor()

/** Vuelve a dibujar todos los widgets puestos en la pantalla principal. */
fun refreshWidgets(context: Context, pending: BroadcastReceiver.PendingResult? = null) {
    val app = context.applicationContext
    val manager = AppWidgetManager.getInstance(app)
    val widgets = listOf(TodayWidget::class.java, WeekWidget::class.java, MuscleWidget::class.java)
        .associateWith { manager.getAppWidgetIds(ComponentName(app, it)) }
    if (widgets.values.all { it.isEmpty() }) {
        pending?.finish()
        return
    }
    val data = Store(app).data
    scheduleNewDay(app)
    worker.execute {
        try {
            val byId = loadExercises(app).associateBy { it.id }
            val today = LocalDate.now()
            widgets.forEach { (type, ids) ->
                ids.forEach { id ->
                    val options = manager.getAppWidgetOptions(id)
                    // Medidas en vertical; si el celular no las da, se usan las del diseño
                    val wide = type == WeekWidget::class.java
                    val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: if (wide) 340 else 170
                    val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 170
                    val views = when (type) {
                        TodayWidget::class.java -> todayViews(app, data, byId, today, width, height)
                        WeekWidget::class.java -> weekViews(app, data, byId, today, width, height)
                        else -> muscleViews(app, data, byId, today, width, height)
                    }
                    manager.updateAppWidget(id, views)
                }
            }
        } catch (e: Exception) {
            Log.e("MiGym", "No se pudo actualizar el widget", e)
        } finally {
            pending?.finish()
        }
    }
}

/** Al empezar un día nuevo cambia lo que toca. */
private fun scheduleNewDay(context: Context) {
    val midnight = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val intent = PendingIntent.getBroadcast(
        context, 2, Intent(context, TodayWidget::class.java).setAction(NEW_DAY),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    context.getSystemService(AlarmManager::class.java).set(AlarmManager.RTC, midnight + 5_000, intent)
}

private fun views(context: Context, bitmaps: List<Bitmap>, tab: Int, description: String): RemoteViews {
    val layout = if (bitmaps.size > 1) R.layout.widget_flip else R.layout.widget_single
    return RemoteViews(context.packageName, layout).apply {
        setImageViewBitmap(R.id.first, bitmaps[0])
        if (bitmaps.size > 1) setImageViewBitmap(R.id.second, bitmaps[1])
        setContentDescription(R.id.widget_root, description)
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_TAB, tab)
        setOnClickPendingIntent(
            R.id.widget_root,
            PendingIntent.getActivity(context, 10 + tab, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
        )
    }
}

private fun name(day: Day, byId: Map<String, Exercise>) = dayTitle(day, byId).ifBlank { "Entrenar" }

/** Músculos principales de los ejercicios del día, contando los cambios hechos hoy. */
private fun dayExercises(data: AppData, state: WidgetState, byId: Map<String, Exercise>, today: LocalDate) =
    state.day.items.mapNotNull { byId[data.swaps["$today|${it.uid}"] ?: it.exerciseId] }

private fun count(n: Int, word: String) = "$n $word${if (n == 1) "" else "s"}"

fun todayViews(context: Context, data: AppData, byId: Map<String, Exercise>, today: LocalDate, width: Int, height: Int): RemoteViews {
    val state = widgetState(data, today)
    val exercises = dayExercises(data, state, byId, today)
    val muscles = exercises.flatMap { it.primaryMuscles }.groupingBy { it }.eachCount()
    val title = name(state.day, byId)
    val tomorrow = if (state.tomorrow.items.isEmpty()) "descanso" else name(state.tomorrow, byId)
    return when (state.kind) {
        Kind.PENDING -> views(
            context,
            drawToday(context, width, height, title, count(state.day.items.size, "ejercicio"),
                exercises.firstOrNull()?.frames?.lastOrNull()?.path, muscles),
            2, "Hoy toca $title. Empezar",
        )
        Kind.DONE -> views(
            context,
            listOf(drawDone(context, width, height, title, count(state.setsToday, "serie"), "Mañana: $tomorrow", muscles)),
            0, "Hoy terminaste $title",
        )
        Kind.REST -> views(
            context, listOf(drawRest(context, width, height, "Hoy", "Descanso", "Mañana: $tomorrow")),
            0, "Hoy es descanso",
        )
        Kind.EMPTY -> views(
            context, listOf(drawRest(context, width, height, "Mi Gym", "Tu rutina", "Toca para armarla")),
            1, "Arma tu rutina",
        )
    }
}

fun weekViews(context: Context, data: AppData, byId: Map<String, Exercise>, today: LocalDate, width: Int, height: Int): RemoteViews {
    val state = widgetState(data, today)
    val title = name(state.day, byId)
    val tomorrow = if (state.tomorrow.items.isEmpty()) "descanso" else name(state.tomorrow, byId).lowercase()
    val (heading, detail) = when (state.kind) {
        Kind.PENDING -> "Hoy toca ${title.lowercase()}" to count(state.day.items.size, "ejercicio")
        Kind.DONE -> "$title, hecho" to "${count(state.setsToday, "serie")} · mañana: $tomorrow"
        Kind.REST -> "Descanso" to if (state.tomorrow.items.isEmpty()) "Mañana: descanso" else "Mañana toca $tomorrow"
        Kind.EMPTY -> "Arma tu rutina" to "Toca para empezar"
    }
    val done = state.week.count { it }
    val bitmap = drawWeek(
        context, width, height, state.week, today.dayOfWeek.value - 1, "$done de ${maxOf(state.planned, done)}",
        heading, detail, button = state.kind == Kind.PENDING, finished = state.kind == Kind.DONE,
    )
    val tab = when (state.kind) { Kind.PENDING -> 2; Kind.EMPTY -> 1; else -> 0 }
    return views(context, listOf(bitmap), tab, "$heading. $detail")
}

fun muscleViews(context: Context, data: AppData, byId: Map<String, Exercise>, today: LocalDate, width: Int, height: Int): RemoteViews {
    val level = muscleSets(data.logs, today) { id -> byId[id]?.let { it.primaryMuscles to it.secondaryMuscles } }
        .mapValues { muscleLevel(it.value) }
    return views(context, listOf(drawMuscles(context, width, height, level)), 0, "Músculos entrenados en los últimos 7 días")
}
