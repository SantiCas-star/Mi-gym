package com.santicas.migym

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.service.notification.NotificationListenerService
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
import androidx.lifecycle.compose.LifecycleResumeEffect

private const val PLAYER = "com.spotify.music"

/**
 * Android exige este servicio activado para saber qué está sonando.
 * No lee notificaciones: en el manifiesto se le quitan todos los tipos.
 */
class MusicListener : NotificationListenerService()

fun musicAllowed(context: Context): Boolean {
    val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
    val mine = ComponentName(context, MusicListener::class.java)
    return enabled.split(":").any { ComponentName.unflattenFromString(it) == mine }
}

data class Song(val title: String, val artist: String, val playing: Boolean, val controller: MediaController)

/** Lo que suena en Spotify, o null. Aparece al sonar y se queda si se pausa. */
@Composable
fun rememberSong(): Song? {
    val context = LocalContext.current
    var song by remember { mutableStateOf<Song?>(null) }
    LifecycleResumeEffect(Unit) {
        var controller: MediaController? = null
        fun read() {
            val current = controller
            val metadata = current?.metadata
            val state = current?.playbackState?.state
            val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            val playing = state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
            val inactive = state == null || state == PlaybackState.STATE_STOPPED || state == PlaybackState.STATE_NONE
            song = if (current == null || title == null || inactive || (!playing && song == null)) null
            else Song(title, metadata.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "", playing, current)
        }
        val callback = object : MediaController.Callback() {
            override fun onMetadataChanged(metadata: MediaMetadata?) = read()
            override fun onPlaybackStateChanged(state: PlaybackState?) = read()
        }
        fun follow(all: List<MediaController>?) {
            controller?.unregisterCallback(callback)
            controller = all?.firstOrNull { it.packageName == PLAYER }
            controller?.registerCallback(callback)
            read()
        }
        val sessions = context.getSystemService(MediaSessionManager::class.java)
        val component = ComponentName(context, MusicListener::class.java)
        val listener = MediaSessionManager.OnActiveSessionsChangedListener { follow(it) }
        if (musicAllowed(context)) {
            try {
                sessions.addOnActiveSessionsChangedListener(listener, component)
                follow(sessions.getActiveSessions(component))
            } catch (e: SecurityException) {
                song = null
            }
        } else {
            song = null
        }
        onPauseOrDispose {
            sessions.removeOnActiveSessionsChangedListener(listener)
            controller?.unregisterCallback(callback)
        }
    }
    return song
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
            val controls = shown.controller.transportControls
            @Composable
            fun button(icon: Int, label: String, onClick: () -> Unit) = IconButton(onClick, Modifier.size(42.dp)) {
                Icon(painterResource(icon), label, Modifier.size(24.dp), tint = ink)
            }
            button(R.drawable.ic_prev, "Canción anterior") { controls.skipToPrevious() }
            if (shown.playing) button(R.drawable.ic_pause, "Pausar") { controls.pause() }
            else button(R.drawable.ic_play, "Continuar") { controls.play() }
            button(R.drawable.ic_next, "Siguiente canción") { controls.skipToNext() }
        }
    }
}

/** Fila para activar la música; desaparece al concederse el permiso. */
@Composable
fun MusicSetting() {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(musicAllowed(context)) }
    LifecycleResumeEffect(Unit) {
        allowed = musicAllowed(context)
        onPauseOrDispose {}
    }
    if (allowed) return
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Música al entrenar", Modifier.weight(1f), color = Muted, fontSize = 14.sp)
        TextButton({ context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) { Text("Activar") }
    }
}
