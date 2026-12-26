package com.santicas.migym

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.santicas.migym.data.Item
import com.santicas.migym.data.Store
import com.santicas.migym.library.Exercise
import com.santicas.migym.library.loadExercises
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        val store = Store(applicationContext)
        setContent {
            MaterialTheme(colorScheme = GymColors) { Surface(Modifier.fillMaxSize()) { App(store) } }
        }
    }
}

@Composable
private fun App(store: Store) {
    val context = LocalContext.current
    val loaded by produceState<List<Exercise>?>(null) {
        value = withContext(Dispatchers.IO) { loadExercises(context) }
    }
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now()
        onPauseOrDispose {}
    }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var routineDay by rememberSaveable { mutableIntStateOf(LocalDate.now().dayOfWeek.value - 1) }
    var trainDay by rememberSaveable(today.toString()) { mutableIntStateOf(today.dayOfWeek.value - 1) }
    var started by rememberSaveable { mutableStateOf("") }
    // "" = cerrada, "browse" = ver, "add" = agregar, "swap:<item>" = cambiar
    var library by rememberSaveable { mutableStateOf("") }
    var libraryZone by rememberSaveable { mutableStateOf<String?>(null) }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }

    val exercises = loaded
    if (exercises == null) {
        Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val byId = remember(exercises) { exercises.associateBy { it.id } }

    detail?.let { id ->
        byId[id]?.let {
            BackHandler { detail = null }
            Detail(it, null) { detail = null }
            return
        }
    }
    if (library.isNotEmpty()) {
        BackHandler { library = "" }
        val pick: ((String) -> Unit)? = if (library == "browse") null else { id ->
            if (library == "add") {
                store.updateDay(routineDay) { it.copy(items = it.items + Item(UUID.randomUUID().toString(), id)) }
            } else {
                val key = "$today|${library.removePrefix("swap:")}"
                store.update { it.copy(swaps = it.swaps + (key to id)) }
            }
            library = ""
        }
        LibraryScreen(exercises, libraryZone, pick) { library = "" }
        return
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> HomeScreen(store.data, byId, today) { tab = 2 }
                1 -> RoutineScreen(
                    store, byId, routineDay, { routineDay = it },
                    onAdd = { libraryZone = null; library = "add" },
                    onLibrary = { libraryZone = null; library = "browse" },
                )
                else -> TrainScreen(
                    store, byId, today, trainDay, { trainDay = it },
                    started, { started = it },
                    onSwap = { uid, current -> libraryZone = current.zones.firstOrNull(); library = "swap:$uid" },
                    onDetail = { detail = it },
                )
            }
        }
        HorizontalDivider(color = androidx.compose.ui.graphics.Color(0xFF262626))
        Row(Modifier.fillMaxWidth()) {
            listOf("Inicio", "Mi rutina", "Entrenar").forEachIndexed { i, label ->
                Text(
                    label, textAlign = TextAlign.Center,
                    color = if (i == tab) Accent else Muted,
                    fontWeight = if (i == tab) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.weight(1f).clickable { tab = i }.padding(vertical = 22.dp),
                )
            }
        }
    }
}
