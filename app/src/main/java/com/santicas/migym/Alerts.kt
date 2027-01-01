package com.santicas.migym

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.santicas.migym.data.*
import com.santicas.migym.library.Exercise
import com.santicas.migym.library.loadExercises
import com.santicas.migym.widget.EXTRA_TAB
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

private const val MORNING = "com.santicas.migym.MORNING"
private const val NIGHT = "com.santicas.migym.NIGHT"
private const val TRAINING_ID = 3
/** Pestaña que pide volver al entrenamiento en curso. */
const val TAB_RESUME = 3

/** Avisos propios de la app: mañana, noche y entrenamiento en curso. Todos sin sonido. */
object Alerts {
    fun prefs(context: Context) = context.getSharedPreferences("avisos", Context.MODE_PRIVATE)

    fun enabled(context: Context, key: String) = prefs(context).getBoolean(key, true)
    fun time(context: Context, key: String): LocalTime =
        LocalTime.ofSecondOfDay(prefs(context).getInt("$key-hora", if (key == "manana") 7 * 3600 else 21 * 3600).toLong())

    private fun manager(context: Context) = context.getSystemService(NotificationManager::class.java)

    private fun builder(context: Context, channel: String): Notification.Builder {
        val manager = manager(context)
        if (channel == "entreno") {
            manager.createNotificationChannel(NotificationChannel(channel, "Mientras entrenas", NotificationManager.IMPORTANCE_LOW))
        } else {
            manager.createNotificationChannel(
                NotificationChannel(channel, "Rutina de hoy y de mañana", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    setSound(null, null)
                    enableVibration(false)
                },
            )
        }
        return Notification.Builder(context, channel).setSmallIcon(R.drawable.ic_train).setColor(0xFF8FA9C2.toInt())
    }

    private fun open(context: Context, tab: Int): PendingIntent = PendingIntent.getActivity(
        context, 30 + tab,
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_TAB, tab),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Deja programados (o cancelados) el aviso de la mañana y el de la noche. */
    fun schedule(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        listOf("manana" to MORNING, "noche" to NIGHT).forEachIndexed { i, (key, action) ->
            val intent = PendingIntent.getBroadcast(
                context, 20 + i, Intent(context, AlertReceiver::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            if (!enabled(context, key)) {
                alarms.cancel(intent)
                return@forEachIndexed
            }
            var next = LocalDateTime.of(LocalDate.now(), time(context, key))
            if (!next.isAfter(LocalDateTime.now())) next = next.plusDays(1)
            val millis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent)
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent)
            }
        }
    }

    fun daily(context: Context, morning: Boolean, data: AppData, byId: Map<String, Exercise>) {
        val title = { day: Day -> dayTitle(day, byId).ifBlank { "entrenar" } }
        val text = if (morning) morningText(data, LocalDate.now(), title) { byId[it]?.name ?: it }
        else nightText(data, LocalDate.now(), title)
        val (heading, detail) = text ?: return
        val train = morning && heading.startsWith("Hoy toca")
        val builder = builder(context, "diarios")
            .setContentTitle(heading).setContentText(detail).setStyle(Notification.BigTextStyle().bigText(detail))
            .setContentIntent(open(context, if (train) 2 else 0)).setAutoCancel(true)
            .setTimeoutAfter(12 * 3600_000L)
        if (train) {
            builder.addAction(Notification.Action.Builder(null as Icon?, "Empezar", open(context, 2)).build())
        }
        manager(context).notify(if (morning) 1 else 2, builder.build())
    }

    /** El entrenamiento que está en curso, con la forma "fecha|día|rutina". */
    fun session(context: Context): String = prefs(context).getString("sesion", "")!!

    fun setSession(context: Context, key: String) = prefs(context).edit().putString("sesion", key).apply()

    /** Pone al día (o quita) la notificación del entrenamiento en curso. */
    fun training(context: Context, data: AppData, byId: Map<String, Exercise>) {
        val parts = session(context).split("|")
        val date = LocalDate.now().toString()
        val dayIndex = parts.getOrNull(1)?.toIntOrNull()
        val current = if (parts.size == 3 && parts[0] == date && parts[2] == "${data.active}" && dayIndex != null) {
            currentSet(data, date, dayIndex)
        } else null
        if (current == null || !enabled(context, "entreno")) {
            manager(context).cancel(TRAINING_ID)
            return
        }
        val name = byId[current.exerciseId]?.name ?: current.exerciseId
        val sets = "serie ${current.number} de ${current.item.sets}"
        val builder = builder(context, "entreno")
            .setContentIntent(open(context, TAB_RESUME))
            .setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PUBLIC)
            .setTimeoutAfter(2 * 3600_000L)
        val left = Rest.end - SystemClock.elapsedRealtime()
        if (Rest.end != 0L && left > 0) {
            builder.setContentTitle("Descanso")
                .setContentText("Sigue: ${sets} de ${name.replaceFirstChar(Char::lowercase)}")
                .setWhen(System.currentTimeMillis() + left).setShowWhen(true)
                .setUsesChronometer(true).setChronometerCountDown(true)
            listOf("+15 s" to REST_ADD, "Saltar" to REST_SKIP).forEach { (label, action) ->
                builder.addAction(Notification.Action.Builder(null as Icon?, label, restAction(context, action)).build())
            }
        } else {
            val previous = lastSession(data.logs, current.exerciseId, date)
            val last = previous.getOrNull(current.number - 1) ?: previous.lastOrNull()
            builder.setContentTitle("$name · ${sets.replaceFirstChar(Char::uppercase)}")
                .setContentText(
                    if (last == null) "Meta: ${current.item.reps} reps"
                    else "La vez pasada: ${formatWeight(last.weight)} ${last.unit} × ${last.reps}",
                )
                .setShowWhen(false)
        }
        manager(context).notify(TRAINING_ID, builder.build())
    }

    /** Lee los datos en el hilo principal y arma el aviso en otro, sin bloquear. */
    fun inBackground(context: Context, pending: BroadcastReceiver.PendingResult, post: (AppData, Map<String, Exercise>) -> Unit) {
        val data = Store(context).data
        Thread {
            try {
                post(data, loadExercises(context).associateBy { it.id })
            } finally {
                pending.finish()
            }
        }.start()
    }

    fun needsPermission(context: Context) = Build.VERSION.SDK_INT >= 33 &&
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
}

class AlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Alerts.schedule(context)
        val morning = intent.action == MORNING
        if (!morning && intent.action != NIGHT) return // reinicio, actualización o cambio de hora
        Alerts.inBackground(context, goAsync()) { data, byId -> Alerts.daily(context, morning, data, byId) }
    }
}

/** Ajustes de los avisos, al final de Inicio. */
@Composable
fun AlertsSettings() {
    val context = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxWidth()) {
        Text("Avisos", fontWeight = FontWeight.Bold)
        listOf("manana" to "Por la mañana", "entreno" to "Mientras entrenas", "noche" to "Por la noche").forEach { (key, label) ->
            key(version) {
                var on by remember { mutableStateOf(Alerts.enabled(context, key)) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, Modifier.weight(1f), color = Muted, fontSize = 14.sp)
                    if (key != "entreno") {
                        val time = Alerts.time(context, key)
                        TextButton({
                            TimePickerDialog(context, android.R.style.Theme_DeviceDefault_Dialog_Alert, { _, hour, minute ->
                                Alerts.prefs(context).edit().putInt("$key-hora", hour * 3600 + minute * 60).apply()
                                Alerts.schedule(context)
                                version++
                            }, time.hour, time.minute, false).show()
                        }) { Text("%d:%02d %s".format((time.hour + 11) % 12 + 1, time.minute, if (time.hour < 12) "a. m." else "p. m.")) }
                    }
                    Switch(on, {
                        on = it
                        Alerts.prefs(context).edit().putBoolean(key, it).apply()
                        Alerts.schedule(context)
                    })
                }
            }
        }
    }
}
