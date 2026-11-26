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
import androidx.compose.material.icons.filled.Plus
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import com.abccell.pro.demo.ui.common.MetricCard
import com.abccell.pro.demo.ui.common.ScreenTitle
import com.abccell.pro.demo.ui.common.SelectionField
import com.abccell.pro.demo.ui.common.Tone
import kotlinx.coroutines.launch
import org.json.JSONObject

private val FILTROS_STOCK = listOf("Todos", "Disponible", "Stock bajo", "Agotado")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen() {
    val scope = rememberCoroutineScope()
    var busqueda by remember { mutableStateOf("") }
    var filtro by remember { mutableStateOf("Todos") }
    var productos by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var resumen by remember { mutableStateOf<JSONObject?>(null) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var confirmDelete by remember { mutableStateOf<JSONObject?>(null) }

    val recargar = suspend {
        productos = AbcellCore.callArray(
            "inventario_listar", busqueda, "Todas", filtro,
        ).toList().map { it as JSONObject }
        resumen = AbcellCore.callObject("inventario_resumen")
    }

    LaunchedEffect(busqueda, filtro) { recargar() }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { editing = JSONObject() }) {
                Icon(Icons.Filled.Add, contentDescription = "Nuevo producto")
            }
        },
    ) { contentPadding ->
        Column(
            modifier = contentPadding.modifier
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ScreenTitle("Inventario")

            resumen?.let { r ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MetricCard("Productos", r.optInt("total_productos", 0).toString())
                    MetricCard("Unidades", r.optInt("total_unidades", 0).toString(), Tone.NEUTRAL)
                    MetricCard("Stock bajo", r.optInt("stock_bajo", 0).toString(), Tone.WARNING)
                    MetricCard("Agotado", r.optInt("agotados", 0).toString(), Tone.DANGER)
                }
            }

            OutlinedTextField(
                value = busqueda,
                onValueChange = { busqueda = it },
                label = { Text("Buscar producto…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FILTROS_STOCK.forEach { f ->
                    FilterChip(selected = filtro == f, onClick = { filtro = f },
                        label = { Text(f) })
                }
            }

            if (productos.isEmpty()) {
                EmptyState("No hay productos en inventario.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(productos, key = { it.optInt("id", 0) }) { p ->
                        ProductRow(p, onEdit = { editing = p },
                            onAdjust = { delta ->
                                scope.launch {
                                    AbcellCore.call("inventario_ajustar", p.optInt("id"), delta)
                                    recargar()
                                }
                            },
                            onDelete = { confirmDelete = p })
                    }
                }
            }
        }
    }

    if (editing != null) {
        ProductDialog(
            producto = editing,
            onDismiss = { editing = null },
            onSave = { datos ->
                scope.launch {
                    if (editing?.optInt("id", 0) == 0) {
                        AbcellCore.call("inventario_guardar", datos.toString())
                    } else {
                        AbcellCore.call("inventario_actualizar", editing!!.optInt("id"),
                            datos.toString())
                    }
                    editing = null
                    recargar()
                }
            },
        )
    }

    confirmDelete?.let { p ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Eliminar producto") },
            text = { Text("Se borrará «${p.optString("nombre")}» del inventario. ¿Continuar?") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        AbcellCore.call("inventario_eliminar", p.optInt("id"))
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
private fun ProductRow(
    p: JSONObject,
    onEdit: () -> Unit,
    onAdjust: (Int) -> Unit,
    onDelete: () -> Unit,
) {
    val stock = p.optInt("stock", 0)
    val minimo = p.optInt("stock_minimo", 2)
    val agotado = stock <= 0
    val bajo = !agotado && stock <= minimo
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(p.optString("nombre"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Text(p.optString("codigo").ifBlank { "Sin código" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (bajo) {
                        Text("Stock bajo", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error)
                    } else if (agotado) {
                        Text("Agotado", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error)
                    }
                    IconButton(onClick = { onAdjust(-1) }) {
                        Icon(Icons.Filled.Remove, contentDescription = "Restar")
                    }
                    Text(stock.toString(), style = MaterialTheme.typography.bodyLarge,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    IconButton(onClick = { onAdjust(1) }) {
                        Icon(Icons.Filled.Plus, contentDescription = "Sumar")
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "${p.optString("categoria")} · ${p.optString("marca_modelo")}"
                        .ifBlank { p.optString("categoria") },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Compra ${AppData.money(p.opt("costo_compra"))} · " +
                        "Venta ${AppData.money(p.opt("precio_venta"))}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Button(onClick = onEdit, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Edit, contentDescription = null)
                    Text("Editar", modifier = Modifier.padding(start = 6.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Eliminar")
                }
            }
        }
    }
}

@Composable
private fun ProductDialog(
    producto: JSONObject?,
    onDismiss: () -> Unit,
    onSave: (JSONObject) -> Unit,
) {
    val esNuevo = producto == null || producto.optInt("id", 0) == 0
    var nombre by remember { mutableStateOf(producto?.optString("nombre", "") ?: "") }
    var codigo by remember { mutableStateOf(producto?.optString("codigo", "") ?: "") }
    var categoria by remember { mutableStateOf(producto?.optString("categoria", "Refacciones") ?: "Refacciones") }
    var marcaModelo by remember { mutableStateOf(producto?.optString("marca_modelo", "") ?: "") }
    var stock by remember { mutableStateOf(producto?.optInt("stock", 0)?.toString() ?: "0") }
    var stockMin by remember { mutableStateOf(producto?.optInt("stock_minimo", 2)?.toString() ?: "2") }
    var costo by remember {
        mutableStateOf(
            (producto?.opt("costo_compra") as? Number)?.toString() ?: "0",
        )
    }
    var precio by remember {
        mutableStateOf(
            (producto?.opt("precio_venta") as? Number)?.toString() ?: "0",
        )
    }
    var ubicacion by remember { mutableStateOf(producto?.optString("ubicacion", "") ?: "") }
    var notas by remember { mutableStateOf(producto?.optString("notas", "") ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (esNuevo) "Nuevo producto" else "Editar producto") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(codigo, { codigo = it }, label = { Text("Código") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(categoria, { categoria = it }, label = { Text("Categoría") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(marcaModelo, { marcaModelo = it },
                    label = { Text("Marca / modelo") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(stock, { stock = it }, label = { Text("Stock") },
                        singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(stockMin, { stockMin = it },
                        label = { Text("Stock mín.") }, singleLine = true,
                        modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(costo, { costo = it },
                        label = { Text("Costo compra") }, singleLine = true,
                        modifier = Modifier.weight(1f))
                    OutlinedTextField(precio, { precio = it },
                        label = { Text("Precio venta") }, singleLine = true,
                        modifier = Modifier.weight(1f))
                }
                OutlinedTextField(ubicacion, { ubicacion = it },
                    label = { Text("Ubicación") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                OutlinedTextField(notas, { notas = it }, label = { Text("Notas") },
                    modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val datos = JSONObject()
                    .put("nombre", nombre)
                    .put("codigo", codigo)
                    .put("categoria", categoria)
                    .put("marca_modelo", marcaModelo)
                    .put("stock", stock.toIntOrNull() ?: 0)
                    .put("stock_minimo", stockMin.toIntOrNull() ?: 2)
                    .put("costo_compra", costo.toDoubleOrNull() ?: 0.0)
                    .put("precio_venta", precio.toDoubleOrNull() ?: 0.0)
                    .put("ubicacion", ubicacion)
                    .put("notas", notas)
                onSave(datos)
            }) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}
