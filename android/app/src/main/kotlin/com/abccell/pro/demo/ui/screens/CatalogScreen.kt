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
import com.abccell.pro.demo.ui.common.AppData
import com.abccell.pro.demo.ui.common.EmptyState
import com.abccell.pro.demo.ui.common.ScreenTitle
import kotlinx.coroutines.launch
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen() {
    val scope = rememberCoroutineScope()
    var servicios by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var confirmDelete by remember { mutableStateOf<JSONObject?>(null) }

    val recargar = suspend {
        servicios = AbcellCore.callArray("catalogo_listar", false).toList()
            .map { it as JSONObject }
    }
    LaunchedEffect(Unit) { recargar() }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { editing = JSONObject() }) {
                Icon(Icons.Filled.Add, contentDescription = "Nuevo servicio")
            }
        },
    ) { contentPadding ->
        Column(
            modifier = contentPadding.modifier
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ScreenTitle("Catálogo de servicios")
            if (servicios.isEmpty()) {
                EmptyState("El catálogo está vacío. Añade tu primer servicio.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(servicios, key = { it.optInt("id", 0) }) { s ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(s.optString("nombre"),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                                        Text(
                                            "${s.optString("categoria")}" +
                                                s.optString("marca").ifBlank { "" }
                                                .let { m -> if (m.isBlank()) "" else " · $m" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(AppData.money(s.opt("precio")),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary)
                                }
                                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                    Button(onClick = { editing = s },
                                        modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Filled.Edit, contentDescription = null)
                                        Text("Editar", modifier = Modifier.padding(start = 6.dp))
                                    }
                                    IconButton(onClick = { confirmDelete = s }) {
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
        ServiceDialog(
            servicio = editing,
            onDismiss = { editing = null },
            onSave = { datos ->
                scope.launch {
                    if (editing?.optInt("id", 0) == 0) {
                        AbcellCore.call("catalogo_guardar", datos.toString())
                    } else {
                        AbcellCore.call("catalogo_actualizar", editing!!.optInt("id"),
                            datos.toString())
                    }
                    editing = null
                    recargar()
                }
            },
        )
    }

    confirmDelete?.let { s ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Eliminar servicio") },
            text = { Text("Se borrará «${s.optString("nombre")}» del catálogo. ¿Continuar?") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        AbcellCore.call("catalogo_eliminar", s.optInt("id"))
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
private fun ServiceDialog(
    servicio: JSONObject?,
    onDismiss: () -> Unit,
    onSave: (JSONObject) -> Unit,
) {
    val esNuevo = servicio == null || servicio.optInt("id", 0) == 0
    var categoria by remember {
        mutableStateOf(servicio?.optString("categoria", "Celulares") ?: "Celulares")
    }
    var marca by remember { mutableStateOf(servicio?.optString("marca", "") ?: "") }
    var modelo by remember { mutableStateOf(servicio?.optString("modelo", "") ?: "") }
    var nombre by remember { mutableStateOf(servicio?.optString("nombre", "") ?: "") }
    var precio by remember {
        mutableStateOf((servicio?.opt("precio") as? Number)?.toString() ?: "0")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (esNuevo) "Nuevo servicio" else "Editar servicio") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(categoria, { categoria = it }, label = { Text("Categoría") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre del servicio") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(marca, { marca = it }, label = { Text("Marca") },
                        singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(modelo, { modelo = it }, label = { Text("Modelo") },
                        singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(precio, { precio = it }, label = { Text("Precio") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(JSONObject()
                    .put("categoria", categoria)
                    .put("marca", marca)
                    .put("modelo", modelo)
                    .put("nombre", nombre)
                    .put("precio", precio.toDoubleOrNull() ?: 0.0)
                    .put("activo", true))
            }) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}
