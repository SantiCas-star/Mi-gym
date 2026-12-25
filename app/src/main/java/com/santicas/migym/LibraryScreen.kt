package com.santicas.migym

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
    var bodyPart by rememberSaveable { mutableStateOf<String?>(null) }
    var equipment by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    val all = exercises
    if (all == null) {
        Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val selected = all.firstOrNull { it.id == selectedId }
    if (selected != null) {
        BackHandler { selectedId = null }
        Detail(selected) { selectedId = null }
        return
    }

    val words = normalize(query).split(" ").filter { it.isNotBlank() }
    val results = remember(all, query, bodyPart, equipment) {
        all.filter { e ->
            (bodyPart == null || e.bodyPart == bodyPart) &&
                (equipment == null || e.equipment == equipment) &&
                words.all { it in e.searchKey }
        }
    }
    LaunchedEffect(query, bodyPart, equipment) { listState.scrollToItem(0) }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            label = { Text("Buscar ejercicio") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Filter("Músculo", bodyPartLabels, all.map { it.bodyPart }.toSet(), bodyPart) { bodyPart = it }
            Filter("Equipo", equipmentLabels, all.map { it.equipment }.toSet(), equipment) { equipment = it }
        }
        Text("${results.size} ejercicios", style = MaterialTheme.typography.labelMedium)
        LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
            items(results, key = { it.id }) { e ->
                Row(
                    Modifier.fillMaxWidth().clickable { selectedId = e.id }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AssetImage(e.images.first(), null, Modifier.size(72.dp), sample = 2)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(e.name, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${bodyPartLabels.label(e.bodyPart)} · ${equipmentLabels.label(e.equipment)}",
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            e.images.forEach { AssetImage(it, e.name, Modifier.weight(1f).aspectRatio(1f)) }
        }
        Text("Equipo: ${equipmentLabels.label(e.equipment)}")
        Text("Principales: ${e.primaryMuscles.joinToString { muscleLabels.label(it) }}")
        if (e.secondaryMuscles.isNotEmpty()) {
            Text("Secundarios: ${e.secondaryMuscles.joinToString { muscleLabels.label(it) }}")
        }
        Text(e.description)
        Text("Instrucciones", style = MaterialTheme.typography.titleMedium)
        e.instructions.forEachIndexed { i, step -> Text("${i + 1}. $step") }
        if (e.tips.isNotEmpty()) {
            Text("Consejos", style = MaterialTheme.typography.titleMedium)
            e.tips.forEach { Text("• $it") }
        }
        Credit()
    }
}

@Composable
private fun Credit() {
    val uri = LocalUriHandler.current
    TextButton(onClick = { uri.openUri("https://repdb.co") }) { Text("Exercise data by RepDB (repdb.co)") }
}
