package com.abccell.pro.demo.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.abccell.pro.demo.bridge.AbcellCore
import com.abccell.pro.demo.ui.common.EmptyState
import com.abccell.pro.demo.ui.common.ScreenTitle
import kotlinx.coroutines.launch
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationsScreen() {
    val scope = rememberCoroutineScope()
    var ubicaciones by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var confirmDelete by remember { mutableStateOf<JSONObject?>(null) }

    val recargar = suspend {
        ubicaciones = AbcellCore.callArray("ubicaciones_listar", false).toList()
            .map { it as JSONObject }
    }
    LaunchedEffect(Unit) { recargar() }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { editing = JSONObject() }) {
                Icon(Icons.Filled.Add, contentDescription = "Nueva ubicación")
            }
        },
    ) { contentPadding ->
        Column(
            modifier = Modifier.padding(contentPadding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ScreenTitle("Ubicaciones")
            if (ubicaciones.isEmpty()) {
                EmptyState("No hay ubicaciones registradas.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ubicaciones, key = { it.optInt("id", 0) }) { u ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(u.optString("nombre"),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                                        Text(
                                            "${u.optString("tipo")} · " +
                                                u.optString("descripcion").ifBlank { "Sin descripción" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (u.optInt("activo", 1) == 0) {
                                        Text("Inactiva", style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error)
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                    Button(onClick = { editing = u },
                                        modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Filled.Edit, contentDescription = null)
                                        Text("Editar", modifier = Modifier.padding(start = 6.dp))
                                    }
                                    IconButton(onClick = { confirmDelete = u }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Eliminar")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editing != null) {
        LocationDialog(
            ubicacion = editing,
            onDismiss = { editing = null },
            onSave = { (nombre, tipo, desc) ->
                scope.launch {
                    if (editing?.optInt("id", 0) == 0) {
                        AbcellCore.call("ubicacion_guardar", nombre, tipo, desc)
                    } else {
                        AbcellCore.call("ubicacion_actualizar", editing!!.optInt("id"),
                            nombre, tipo, desc)
                    }
                    editing = null
                    recargar()
                }
            },
        )
    }

    confirmDelete?.let { u ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Eliminar ubicación") },
            text = { Text("Se borrará «${u.optString("nombre")}». ¿Continuar?") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        AbcellCore.call("ubicacion_eliminar", u.optInt("id"))
                        confirmDelete = null
                        recargar()
                    }
                }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun LocationDialog(
    ubicacion: JSONObject?,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
) {
    val esNuevo = ubicacion == null || ubicacion.optInt("id", 0) == 0
    var nombre by remember { mutableStateOf(ubicacion?.optString("nombre", "") ?: "") }
    var tipo by remember { mutableStateOf(ubicacion?.optString("tipo", "General") ?: "General") }
    var desc by remember { mutableStateOf(ubicacion?.optString("descripcion", "") ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (esNuevo) "Nueva ubicación" else "Editar ubicación") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(tipo, { tipo = it }, label = { Text("Tipo") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(desc, { desc = it }, label = { Text("Descripción") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(nombre, tipo, desc) }) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}
