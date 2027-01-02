package com.santicas.migym

import android.Manifest
import android.content.Intent
import android.os.Build
import android.graphics.Color as AndroidColor
import android.os.SystemClock
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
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
import com.santicas.migym.data.widgetState
import com.santicas.migym.widget.EXTRA_TAB
import com.santicas.migym.widget.refreshWidgets
import com.santicas.migym.library.Exercise
import com.santicas.migym.library.loadExercises
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

class MainActivity : ComponentActivity() {
    // Pestaña pedida desde un widget
    private var requested by mutableStateOf<Int?>(null)

    private fun readTab(intent: Intent) {
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0 && intent.hasExtra(EXTRA_TAB)) {
            requested = intent.getIntExtra(EXTRA_TAB, 0)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readTab(intent)
    }

    private fun askForNotifications() {
        val prefs = Alerts.prefs(this)
        if (Build.VERSION.SDK_INT >= 33 && Alerts.needsPermission(this) && !prefs.getBoolean("pedido", false)) {
            prefs.edit().putBoolean("pedido", true).apply()
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onStop() {
        super.onStop()
        refreshWidgets(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        val store = Store(applicationContext)
        Rest.load(applicationContext)
        Music.listen(applicationContext)
        Alerts.schedule(applicationContext)
        if (savedInstanceState == null) {
            readTab(intent)
            askForNotifications()
        }
        setContent {
            MaterialTheme(colorScheme = GymColors, typography = GymTypography) { Surface(Modifier.fillMaxSize()) { App(store, requested) { requested = null } } }
        }
    }
}

@Composable
private fun App(store: Store, requested: Int?, onRequestDone: () -> Unit) {
    val context = LocalContext.current
    val loaded by produceState<List<Exercise>?>(null) {
        value = withContext(Dispatchers.IO) { loadExercises(context) }
    }
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now()
        onPauseOrDispose {}
    }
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

    val pager = rememberPagerState { 3 }
    val scope = rememberCoroutineScope()
    val screens = rememberSaveableStateHolder()
    val song = rememberSong()
    val restEnd = Rest.end
    // La notificación del entrenamiento sigue lo que pasa en la app
    LaunchedEffect(store.data, started, restEnd) {
        if (started.startsWith("$today|")) Alerts.setSession(context, started)
        Alerts.training(context, store.data, byId)
    }
    fun openLibrary(mode: String, zone: String? = null) {
        screens.removeState("library")
        libraryZone = zone
        library = mode
    }

    LaunchedEffect(requested) {
        val tab = requested ?: return@LaunchedEffect
        detail = null
        library = ""
        if (tab == TAB_RESUME) {
            val key = Alerts.session(context)
            val day = key.split("|").getOrNull(1)?.toIntOrNull()
            if (key.startsWith("${LocalDate.now()}|") && day != null) {
                trainDay = day
                started = key
            }
        }
        if (tab == 2) {
            // El play del widget entra directo al entrenamiento de hoy
            val now = LocalDate.now()
            trainDay = widgetState(store.data, now).dayIndex
            started = "$now|$trainDay|${store.data.active}"
        }
        pager.scrollToPage(minOf(tab, 2))
        onRequestDone()
    }

    val route = when {
        restEnd != 0L -> "rest"
        detail != null -> "detail:$detail"
        library.isNotEmpty() -> "library:$library"
        else -> "main"
    }
    // Las pantallas entran desde abajo sobre las pestañas
    AnimatedContent(
        route, label = "route",
        transitionSpec = {
            (slideInVertically(tween(300)) { it / 8 } + fadeIn(tween(300))) togetherWith fadeOut(tween(150))
        },
    ) { target ->
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            when {
                target == "rest" -> RestScreen(
                    song, restEnd, Rest.total,
                    onAdd = { Rest.start(context, Rest.end + 15_000, Rest.total + 15) },
                    onSkip = { Rest.stop(context) },
                    onFinished = { Rest.finished(context) },
                )
                target.startsWith("detail:") -> byId[target.removePrefix("detail:")]?.let {
                    BackHandler { detail = null }
                    Detail(it, null) { detail = null }
                }
                target.startsWith("library:") -> screens.SaveableStateProvider("library") {
                    val mode = target.removePrefix("library:")
                    BackHandler { library = "" }
                    val pick: ((String) -> Unit)? = if (mode == "browse") null else { id ->
                        if (mode == "add") {
                            store.updateDay(routineDay) { it.copy(items = it.items + Item(UUID.randomUUID().toString(), id)) }
                        } else {
                            val key = "$today|${mode.removePrefix("swap:")}"
                            store.update { it.copy(swaps = it.swaps + (key to id)) }
                        }
                        library = ""
                    }
                    LibraryScreen(exercises, libraryZone, pick) { library = "" }
                }
                else -> screens.SaveableStateProvider("main") {
                    Column(Modifier.fillMaxSize()) {
                        HorizontalPager(pager, Modifier.weight(1f), beyondViewportPageCount = 2) { page ->
                            when (page) {
                                0 -> HomeScreen(store, byId, today) { scope.launch { pager.animateScrollToPage(2) } }
                                1 -> RoutineScreen(
                                    store, byId, routineDay, { routineDay = it },
                                    onAdd = { openLibrary("add") }, onLibrary = { openLibrary("browse") },
                                )
                                else -> TrainScreen(
                                    store, byId, today, trainDay, { trainDay = it },
                                    started, { started = it },
                                    onSwap = { uid, current -> openLibrary("swap:$uid", current.zones.firstOrNull()) },
                                    onDetail = { detail = it },
                                    visible = pager.settledPage == 2,
                                    song = song,
                                    onRest = { seconds ->
                                        Rest.start(context, SystemClock.elapsedRealtime() + seconds * 1000L, seconds)
                                    },
                                )
                            }
                        }
                        BottomBar({ pager.currentPage + pager.currentPageOffsetFraction }, pager.currentPage) {
                            scope.launch { pager.animateScrollToPage(it, animationSpec = tween(350)) }
                        }
                    }
                }
            }
        }
    }
}

/** Barra inferior con un indicador que sigue el dedo entre pestañas. */
@Composable
private fun BottomBar(position: () -> Float, selected: Int, onSelect: (Int) -> Unit) {
    val tabs = listOf("Inicio" to R.drawable.ic_home, "Mi rutina" to R.drawable.ic_list, "Entrenar" to R.drawable.ic_train)
    HorizontalDivider(color = Color(0xFF262626))
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = maxWidth / tabs.size
        Box(Modifier.offset { IntOffset((width * position() + (width - 32.dp) / 2).roundToPx(), 0) }.size(32.dp, 3.dp).background(Accent, RoundedCornerShape(2.dp)))
        Row {
            tabs.forEachIndexed { i, (label, icon) ->
                val color by animateColorAsState(if (i == selected) Accent else Muted, label = "tab")
                Column(
                    Modifier.weight(1f).clickable { onSelect(i) }.padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(painterResource(icon), null, Modifier.size(24.dp), tint = color)
                    Text(label, color = color, fontSize = 12.sp, fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }
}
