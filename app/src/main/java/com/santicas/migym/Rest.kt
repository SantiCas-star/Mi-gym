package com.santicas.migym

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun formatTime(seconds: Int) = "%d:%02d".format(seconds / 60, seconds % 60)

/** Vibra al terminar el descanso, sin sonido, aunque la pantalla esté apagada. */
class RestReceiver : BroadcastReceiver() {
    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent) {
        val vibrator = context.getSystemService(Vibrator::class.java)
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 500, 200, 500, 200, 700), -1)
        // Uso "alarma": Android permite vibrar en segundo plano
        if (Build.VERSION.SDK_INT >= 33) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            vibrator.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        }
    }
}

private fun alarmIntent(context: Context) = PendingIntent.getBroadcast(
    context, 1, Intent(context, RestReceiver::class.java),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
)

/** [end] se mide con SystemClock.elapsedRealtime(). */
fun scheduleRest(context: Context, end: Long) {
    val alarms = context.getSystemService(AlarmManager::class.java)
    val intent = alarmIntent(context)
    if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
        alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, end, intent)
    } else {
        alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, end, intent)
    }
}

fun cancelRest(context: Context) = context.getSystemService(AlarmManager::class.java).cancel(alarmIntent(context))

@Composable
fun RestScreen(end: Long, total: Int, onAdd: () -> Unit, onSkip: () -> Unit, onFinished: () -> Unit) {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(end) {
        while (now < end) {
            withFrameMillis {}
            now = SystemClock.elapsedRealtime()
        }
        onFinished()
    }
    BackHandler(onBack = onSkip)
    // Solo cambia una vez por segundo; el anillo se redibuja solo
    val left by remember(end) { derivedStateOf { ((end - now + 999) / 1000).coerceAtLeast(0).toInt() } }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Descanso", color = Accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = { ((end - now).toFloat() / (total * 1000f)).coerceIn(0f, 1f) },
                modifier = Modifier.size(260.dp), strokeWidth = 10.dp,
                // Lo que falta en color y lo que ya pasó en gris oscuro; al final, en blanco
                color = if (left <= 10) Color(0xFFF5F5F5) else Accent,
                trackColor = Color(0xFF262626), gapSize = 0.dp,
            )
            Text(formatTime(left), fontSize = 64.sp, fontWeight = FontWeight.ExtraBold)
        }
        TextButton(onAdd) { Text("+15 segundos", fontSize = 16.sp) }
        MainButton("Saltar descanso", onSkip)
    }
}
