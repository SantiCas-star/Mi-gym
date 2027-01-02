package com.santicas.migym

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

private const val PLAYER = "com.spotify.music"

/**
 * Lo que suena, sin permisos delicados: Spotify lo anuncia si está activa su opción
 * "Mostrar lo que escuchas", y los botones se mandan como los de unos audífonos.
 */
object Music {
    var title by mutableStateOf<String?>(null)
        private set
    var artist by mutableStateOf("")
        private set
    var playing by mutableStateOf(false)
    /** La barra aparece al sonar algo y se queda si se pausa. */
    var visible by mutableStateOf(false)
    /** Último cambio avisado o pedido, para no contradecirlo enseguida. */
    var changed = 0L
        private set
    private var listening = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            intent.getStringExtra("track")?.let {
                title = it
                artist = intent.getStringExtra("artist") ?: ""
            }
            if (intent.hasExtra("playing")) {
                playing = intent.getBooleanExtra("playing", false)
                changed = SystemClock.elapsedRealtime()
                if (playing) visible = true
            }
        }
    }

    fun listen(context: Context) {
        if (listening) return
        listening = true
        val filter = IntentFilter().apply {
            addAction("$PLAYER.metadatachanged")
            addAction("$PLAYER.playbackstatechanged")
        }
        ContextCompat.registerReceiver(context.applicationContext, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
    }

    fun press(audio: AudioManager, code: Int) {
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        if (code == KeyEvent.KEYCODE_MEDIA_PAUSE) playing = false
        if (code == KeyEvent.KEYCODE_MEDIA_PLAY) playing = true
        changed = SystemClock.elapsedRealtime()
    }
}

data class Song(val title: String, val artist: String, val playing: Boolean)

@Composable
fun rememberSong(): Song? {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        val audio = context.getSystemService(AudioManager::class.java)
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                // Por si la app se abrió con la música ya puesta o Spotify se cerró
                if (SystemClock.elapsedRealtime() - Music.changed > 3000) Music.playing = audio.isMusicActive
                if (Music.playing) Music.visible = true
                delay(1500)
            }
        }
    }
    if (!Music.visible) return null
    val title = Music.title
    return Song(
        title ?: "Música sonando",
        if (title == null) "El nombre sale al cambiar de canción" else Music.artist,
        Music.playing,
    )
}

/** Aviso de un solo color que baja desde arriba cuando hay música. */
@Composable
fun MusicBar(song: Song?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    // Se conserva la última canción para que la salida también se anime
    var last by remember { mutableStateOf(song) }
    if (song != null) last = song
    AnimatedVisibility(
        song != null, modifier,
        enter = expandVertically() + slideInVertically { -it } + fadeIn(),
        exit = shrinkVertically() + slideOutVertically { -it } + fadeOut(),
    ) {
        val shown = song ?: last ?: return@AnimatedVisibility
        val ink = Color(0xFF0A0A0A)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Accent).padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                Modifier.weight(1f).clickable {
                    context.packageManager.getLaunchIntentForPackage(PLAYER)
                        ?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }.padding(vertical = 10.dp),
            ) {
                Text(shown.title, color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(shown.artist, color = ink, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val controls = context.getSystemService(AudioManager::class.java)
            @Composable
            fun button(icon: Int, label: String, onClick: () -> Unit) = IconButton(onClick, Modifier.size(42.dp)) {
                Icon(painterResource(icon), label, Modifier.size(24.dp), tint = ink)
            }
            button(R.drawable.ic_prev, "Canción anterior") { Music.press(controls, KeyEvent.KEYCODE_MEDIA_PREVIOUS) }
            if (shown.playing) button(R.drawable.ic_pause, "Pausar") { Music.press(controls, KeyEvent.KEYCODE_MEDIA_PAUSE) }
            else button(R.drawable.ic_play, "Continuar") { Music.press(controls, KeyEvent.KEYCODE_MEDIA_PLAY) }
            button(R.drawable.ic_next, "Siguiente canción") { Music.press(controls, KeyEvent.KEYCODE_MEDIA_NEXT) }
        }
    }
}
