package com.santicas.migym

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.santicas.migym.data.AppData
import com.santicas.migym.data.Store
import com.santicas.migym.data.fromJson
import com.santicas.migym.data.toJson
import java.time.LocalDate

@Composable
fun BackupPanel(store: Store) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("copia", Context.MODE_PRIVATE) }
    var lastDate by remember { mutableStateOf(prefs.getString("fecha", null)) }
    var toRestore by remember { mutableStateOf<AppData?>(null) }
    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(toJson(store.data).toByteArray()) }
        }.onSuccess {
            lastDate = LocalDate.now().toString()
            prefs.edit().putString("fecha", lastDate).apply()
            toast("Copia guardada")
        }.onFailure { toast("No se pudo guardar la copia") }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching { context.contentResolver.openInputStream(uri)!!.use { fromJson(String(it.readBytes())) } }
            .onSuccess { toRestore = it }
            .onFailure { toast("Ese archivo no es una copia de Mi Gym") }
    }

    Panel {
        Text("Copia de seguridad", fontWeight = FontWeight.SemiBold)
        Text(lastDate?.let { "Última copia: $it" } ?: "Aún no has guardado ninguna.", color = Muted)
        Row(Modifier.fillMaxWidth()) {
            TextButton({ save.launch("mi-gym-${LocalDate.now()}.json") }) { Text("Guardar copia") }
            TextButton({ open.launch(arrayOf("*/*")) }) { Text("Restaurar") }
        }
    }

    toRestore?.let { data ->
        AlertDialog(
            onDismissRequest = { toRestore = null },
            title = { Text("¿Restaurar esta copia?") },
            text = {
                Text("Tiene ${data.logs.size} series registradas. Reemplazará tu rutina y las " +
                    "${store.data.logs.size} series que hay ahora.")
            },
            confirmButton = { TextButton({ store.update { data }; toRestore = null; toast("Copia restaurada") }) { Text("Restaurar") } },
            dismissButton = { TextButton({ toRestore = null }) { Text("Cancelar") } },
        )
    }
}
