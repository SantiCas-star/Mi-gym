package com.santicas.migym

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.santicas.migym.library.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun LibraryScreen() {
    val context = LocalContext.current
    val exercises by produceState<List<Exercise>?>(null) {
        value = withContext(Dispatchers.IO) { loadExercises(context) }
    }
    var query by rememberSaveable { mutableStateOf("") }
    var zone by rememberSaveable { mutableStateOf<String?>(null) }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var equipment by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    val all = exercises
    if (all == null) {
        Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val words = normalize(query).split(" ").filter { it.isNotBlank() }
    val results = remember(all, query, zone, equipment, category) {
        all.filter { e ->
            (zone == null || zone in e.zones) &&
                (equipment == null || equipment in e.equipment) &&
                (category == null || e.category == category) &&
                words.all { it in e.searchKey }
        }
    }
    val filters = listOf(query, zone, equipment, category).toString()
    var lastFilters by rememberSaveable { mutableStateOf(filters) }
    LaunchedEffect(filters) {
        if (filters != lastFilters) {
            lastFilters = filters
            listState.scrollToItem(0)
        }
    }

    val selected = all.firstOrNull { it.id == selectedId }
    if (selected != null) {
        BackHandler { selectedId = null }
        Detail(selected) { selectedId = null }
        return
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            label = { Text("Buscar ejercicio") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Filter("Músculo", zoneLabels, all.flatMap { it.zones }.toSet(), zone) { zone = it }
            Filter("Equipo", equipmentLabels, all.flatMap { it.equipment }.toSet(), equipment) { equipment = it }
            Filter("Categoría", categoryLabels, all.map { it.category }.toSet(), category) { category = it }
        }
        Text("${results.size} ejercicios", style = MaterialTheme.typography.labelMedium)
        LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
            items(results, key = { it.id }) { e ->
                Row(
                    Modifier.fillMaxWidth().clickable { selectedId = e.id }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AssetImage(e.frames.first().path, null, Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)), sample = 4)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(e.name, fontWeight = FontWeight.SemiBold)
                        Text(e.nameEn, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "${e.primaryMuscles.joinToString { muscleLabels.label(it) }} · " +
                                e.equipment.joinToString { equipmentLabels.label(it) },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            item { Credit() }
        }
    }
}

@Composable
private fun Filter(
    title: String, labels: Map<String, String>, keys: Set<String>,
    current: String?, onSelect: (String?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = current != null, onClick = { open = true },
            label = { Text(current?.let { labels.label(it) } ?: title) },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Todos") }, onClick = { onSelect(null); open = false })
            keys.sortedBy { normalize(labels.label(it)) }.forEach { key ->
                DropdownMenuItem(text = { Text(labels.label(key)) }, onClick = { onSelect(key); open = false })
            }
        }
    }
}

@Composable
private fun Detail(e: Exercise, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TextButton(onClick = onBack) { Text("← Volver") }
        Text(e.name, style = MaterialTheme.typography.headlineSmall)
        Text(e.nameEn, style = MaterialTheme.typography.bodyMedium)
        Frames(e)
        if (e.note.isNotBlank()) Text("Variante: ${e.note} Las imágenes muestran el ejercicio base.")
        Text("Equipo: ${e.equipment.joinToString { equipmentLabels.label(it) }}")
        Text("Principales: ${e.primaryMuscles.joinToString { muscleLabels.label(it) }}")
        if (e.secondaryMuscles.isNotEmpty()) {
            Text("Secundarios: ${e.secondaryMuscles.joinToString { muscleLabels.label(it) }}")
        }
        Text("Categoría: ${categoryLabels.label(e.category)} · ${levelLabels.label(e.level)}")
        if (e.unilateral) Text("Se hace un lado a la vez: repite con el otro.")
        if (e.description.isNotBlank()) Text(e.description)
        Text("Instrucciones", style = MaterialTheme.typography.titleMedium)
        if (e.instructions.isEmpty()) Text("Todavía no hay instrucciones para este ejercicio.")
        e.instructions.forEachIndexed { i, step -> Text("${i + 1}. $step") }
        if (e.tips.isNotEmpty()) {
            Text("Consejos", style = MaterialTheme.typography.titleMedium)
            e.tips.forEach { Text("• $it") }
        }
        Credit()
    }
}

@Composable
private fun Frames(e: Exercise) {
    // Las imágenes horizontales van una debajo de otra para que se vean grandes
    val image: @Composable (Frame, Modifier) -> Unit = { frame, modifier ->
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            AssetImage(
                frame.path, "${e.name}: ${frameLabels.label(frame.type)}",
                Modifier.fillMaxWidth().aspectRatio(e.aspectRatio).clip(RoundedCornerShape(12.dp)),
            )
            Text(frameLabels.label(frame.type), style = MaterialTheme.typography.labelMedium)
        }
    }
    if (e.aspectRatio > 1f) {
        e.frames.forEach { image(it, Modifier.fillMaxWidth()) }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            e.frames.forEach { image(it, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun Credit() {
    val uri = LocalUriHandler.current
    Column {
        TextButton(onClick = { uri.openUri("https://github.com/hitmanrepo/open-exercise-illustrations") }) {
            Text("Ilustraciones: Open Exercise Illustrations (hechas con IA, CC0)")
        }
        TextButton(onClick = { uri.openUri("https://repdb.co") }) {
            Text("Exercise data by RepDB (repdb.co)")
        }
    }
}
