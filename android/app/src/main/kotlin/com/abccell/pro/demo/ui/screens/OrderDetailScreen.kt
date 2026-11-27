package com.abccell.pro.demo.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.abccell.pro.demo.bridge.AbcellCore
import kotlinx.coroutines.launch
import com.abccell.pro.demo.ui.Routes
import com.abccell.pro.demo.ui.common.AppData
import com.abccell.pro.demo.ui.common.EstatusChip
import com.abccell.pro.demo.ui.common.SelectionField
import org.json.JSONObject

private val TIPOS_WA = listOf("recibido", "listo", "recordatorio")
private val TIPOS_WA_LABEL = mapOf("recibido" to "Mensaje «Recibido»", "listo" to "Mensaje «Listo»", "recordatorio" to "Recordatorio")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderDetailScreen(folio: Int, navController: NavController) {
    var orden by remember { mutableStateOf<JSONObject?>(null) }
    var pagos by remember { mutableStateOf<List<JSONObject>>(emptyList()) }

    // Diálogos
    var dialogPago by remember { mutableStateOf(false) }
    var dialogActualizar by remember { mutableStateOf(false) }
    var dialogWa by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pagoMonto by remember { mutableStateOf("") }
    var pagoMetodo by remember { mutableStateOf("Efectivo") }
    var upEstatus by remember { mutableStateOf("") }
    var upUbicacion by remember { mutableStateOf("") }
    var upNotas by remember { mutableStateOf("") }
    var upLiquidar by remember { mutableStateOf(true) }
    var upMetodo by remember { mutableStateOf("Efectivo") }
    var waTipo by remember { mutableStateOf("recibido") }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val recargar = suspend {
        val o = AbcellCore.callObject("order_get", folio)
        orden = o.takeIf { it.length() > 0 }
        pagos = AbcellCore.callArray("pagos_historial", folio).toList().map { it as JSONObject }
    }

    LaunchedEffect(folio) { recargar() }

    val o = orden
    if (o == null) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text("Cargando orden…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    Column {
        TopAppBar(
            title = { Text("Folio #${o.optInt("folio")}") },
            navigationIcon = {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Atrás")
                }
            },
            actions = {
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Eliminar")
                }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                EstatusChip(o.optString("estatus"))
                Text(
                    "Ingreso: ${o.optString("fecha_ingreso").ifBlank { "—" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }

            Seccion("Cliente") {
                Field("Nombre", o.optString("cliente_nombre"))
                Field("Teléfono", o.optString("cliente_tel"))
            }
            Seccion("Equipo") {
                Field("Categoría", o.optString("categoria"))
                Field("Marca", o.optString("marca"))
                Field("Modelo", o.optString("modelo"))
                Field("Color", o.optString("color"))
                Field("IMEI", o.optString("imei"))
                Field("PIN / Contraseña", o.optString("pin_pass"))
                Field("Patrón", o.optString("patron"))
                Field("Estado físico", o.optString("estado_fisico"))
            }
            Seccion("Servicio") {
                Field("Falla", o.optString("falla"))
                Field("Servicio", o.optString("servicio_nombre"))
                Field("Ubicación", o.optString("ubicacion"))
            }
            Seccion("Finanzas") {
                Row(horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Costo repuesto", style = MaterialTheme.typography.bodyMedium)
                    Text(AppData.money(o.opt("costo_repuesto")))
                }
                Row(horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Costo total", style = MaterialTheme.typography.bodyMedium,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Text(AppData.money(o.opt("costo_total")),
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Anticipo", style = MaterialTheme.typography.bodyMedium)
                    Text(AppData.money(o.opt("anticipo")))
                }
                Row(horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Saldo", style = MaterialTheme.typography.bodyMedium,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Text(AppData.money(o.opt("saldo")),
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        color = if (o.optDouble("saldo", 0.0) > 0)
                            MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                }
            }
            o.optString("notas_internas").takeIf { it.isNotBlank() }?.let { notas ->
                Seccion("Notas internas") { Text(notas) }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        pagoMonto = ""
                        pagoMetodo = "Efectivo"
                        dialogPago = true
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Registrar pago") }
                Button(
                    onClick = {
                        upEstatus = o.optString("estatus")
                        upUbicacion = o.optString("ubicacion")
                        upNotas = o.optString("notas_internas")
                        upLiquidar = true
                        upMetodo = o.optString("metodo_pago")
                        dialogActualizar = true
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Actualizar") }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        scope.launch {
                            AbcellCore.call("order_update_detalle", folio, "Entregado",
                                o.optString("ubicacion").ifBlank { "Sin asignar" },
                                o.optString("notas_internas"), true, "Efectivo")
                            recargar()
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Entregar y liquidar") }
                Button(
                    onClick = {
                        waTipo = "recibido"
                        dialogWa = true
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.Chat, contentDescription = null)
                    Text("WhatsApp", modifier = Modifier.padding(start = 6.dp))
                }
            }

            Seccion("Pagos registrados") {
                if (pagos.isEmpty()) {
                    Text("Sin pagos registrados.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium)
                } else {
                    pagos.forEach { p ->
                        Row(horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            Text("${p.optString("fecha")} · ${p.optString("metodo_pago")}",
                                style = MaterialTheme.typography.bodyMedium)
                            Text(AppData.money(p.opt("monto")),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // --- Diálogos ---
    if (dialogPago) {
        AlertDialog(
            onDismissRequest = { dialogPago = false },
            title = { Text("Registrar pago") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pagoMonto,
                        onValueChange = { pagoMonto = it },
                        label = { Text("Monto") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    SelectionField("Método", pagoMetodo,
                        listOf("Efectivo", "Tarjeta", "Transferencia"),
                        onPick = { pagoMetodo = it })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val monto = pagoMonto.toDoubleOrNull() ?: 0.0
                    scope.launch {
                        AbcellCore.call("pago_registrar", folio, monto, pagoMetodo)
                        dialogPago = false
                        recargar()
                    }
                }) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { dialogPago = false }) { Text("Cancelar") }
            },
        )
    }

    if (dialogActualizar) {
        val estatusOptions = listOf("Recibido", "En diagnóstico", "En reparación",
            "Listo para entregar", "Entregado", "Cancelado")
        AlertDialog(
            onDismissRequest = { dialogActualizar = false },
            title = { Text("Actualizar orden") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectionField("Estatus", upEstatus, estatusOptions, onPick = { upEstatus = it })
                    SelectionField("Ubicación", upUbicacion,
                        listOf("Sin asignar", "Mostrador", "Estante A-1", "Estante B-1",
                            "Gaveta 1"),
                        onPick = { upUbicacion = it })
                    OutlinedTextField(
                        value = upNotas,
                        onValueChange = { upNotas = it },
                        label = { Text("Notas internas") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(
                            checked = upLiquidar,
                            onCheckedChange = { upLiquidar = it },
                        )
                        Text("Liquidar saldo al entregar")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        AbcellCore.call("order_update_detalle", folio, upEstatus,
                            upUbicacion.ifBlank { "Sin asignar" }, upNotas, upLiquidar,
                            upMetodo)
                        dialogActualizar = false
                        recargar()
                    }
                }) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { dialogActualizar = false }) { Text("Cancelar") }
            },
        )
    }

    if (dialogWa) {
        AlertDialog(
            onDismissRequest = { dialogWa = false },
            title = { Text("Enviar por WhatsApp") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectionField("Mensaje", waTipo, TIPOS_WA,
                        onPick = { waTipo = it })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    dialogWa = false
                    scope.launch {
                        sendWa(context, folio, waTipo)
                    }
                }) { Text("Enviar") }
            },
            dismissButton = {
                TextButton(onClick = { dialogWa = false }) { Text("Cancelar") }
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Eliminar orden") },
            text = { Text("Se borrará la orden #$folio con sus pagos. ¿Continuar?") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        AbcellCore.call("order_delete", folio)
                        confirmDelete = false
                        navController.popBackStack()
                    }
                }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") }
            },
        )
    }
}

private suspend fun sendWa(context: android.content.Context, folio: Int, tipo: String) {
    val wa = AbcellCore.callObject("wa_mensaje", tipo, folio)
    val url = wa.optString("url")
    val intent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse(url)
        putExtra(Intent.EXTRA_TEXT, wa.optString("mensaje"))
    }
    if (intent.resolveActivity(context.packageManager) != null) {
        context.startActivity(intent)
    } else {
        // Fallback: compartir el texto por la selección del sistema.
        context.startActivity(Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                putExtra(Intent.EXTRA_TEXT, wa.optString("mensaje"))
            }, "Compartir mensaje"
        ))
    }
}

@Composable
private fun Seccion(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.fillMaxWidth()
                    .padding(top = 8.dp, bottom = 2.dp),
            )
            content()
        }
    }
}

@Composable
private fun Field(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value.ifBlank { "—" }, style = MaterialTheme.typography.bodyMedium,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
    }
}
