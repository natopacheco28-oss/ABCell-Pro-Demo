package com.abccell.pro.demo.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.abccell.pro.demo.bridge.AbcellCore
import com.abccell.pro.demo.ui.common.AppData
import com.abccell.pro.demo.ui.common.SelectionField
import kotlinx.coroutines.launch
import org.json.JSONObject

private val METODOS_PAGO = listOf("Efectivo", "Tarjeta", "Transferencia")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewOrderScreen(onDone: () -> Unit) {
    val scope = rememberCoroutineScope()

    var clienteNombre by remember { mutableStateOf("") }
    var clienteTel by remember { mutableStateOf("") }
    var categoria by remember { mutableStateOf("Celulares") }
    var marca by remember { mutableStateOf("") }
    var modelo by remember { mutableStateOf("") }
    var color by remember { mutableStateOf("") }
    var imei by remember { mutableStateOf("") }
    var pinPass by remember { mutableStateOf("") }
    var patron by remember { mutableStateOf("Sin patrón") }
    var estadoFisico by remember { mutableStateOf("") }
    var falla by remember { mutableStateOf("") }
    var servicio by remember { mutableStateOf("") }
    var ubicacion by remember { mutableStateOf("Sin asignar") }
    var costoRep by remember { mutableStateOf("") }
    var costoTotal by remember { mutableStateOf("") }
    var anticipo by remember { mutableStateOf("") }
    var metodoPago by remember { mutableStateOf("Efectivo") }
    var notas by remember { mutableStateOf("") }

    var categorias by remember { mutableStateOf<List<String>>(emptyList()) }
    var servicios by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var ubicaciones by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(Unit) {
        categorias = AbcellCore.callArray("equipo_categorias").toList()
            .map { it.toString() }
        servicios = AbcellCore.callArray("catalogo_listar", true).toList().map { row ->
            val o = row as JSONObject
            "${o.optString("nombre")} (${AppData.money(o.opt("precio"))})" to
                o.optString("nombre")
        }
        ubicaciones = AbcellCore.callArray("ubicaciones_listar", true).toList()
            .map { it.toString() }
    }

    val servicioNombre = servicios.firstOrNull { it.first == servicio }?.second ?: ""

    fun guardar() {
        val datos = JSONObject()
            .put("cliente_nombre", clienteNombre)
            .put("cliente_tel", clienteTel)
            .put("categoria", categoria)
            .put("marca", marca)
            .put("modelo", modelo)
            .put("color", color)
            .put("imei", imei)
            .put("pin_pass", pinPass)
            .put("patron", patron)
            .put("estado_fisico", estadoFisico)
            .put("falla", falla)
            .put("servicio_nombre", servicioNombre)
            .put("ubicacion", ubicacion)
            .put("costo_repuesto", costoRep.toDoubleOrNull() ?: 0.0)
            .put("costo_total", costoTotal.toDoubleOrNull() ?: 0.0)
            .put("anticipo", anticipo.toDoubleOrNull() ?: 0.0)
            .put("metodo_pago", metodoPago)
            .put("notas_internas", notas)
        scope.launch {
            AbcellCore.call("order_create", datos.toString())
            onDone()
        }
    }

    Column {
        TopAppBar(
            title = { Text("Nueva orden") },
            navigationIcon = {
                IconButton(onClick = onDone) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Atrás")
                }
            },
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Seccion("Cliente") {
                OutlinedTextField(clienteNombre, { clienteNombre = it },
                    label = { Text("Nombre") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                OutlinedTextField(clienteTel, { clienteTel = it },
                    label = { Text("Teléfono") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
            }
            Seccion("Equipo") {
                SelectionField("Categoría", categoria, categorias, onPick = { categoria = it })
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(marca, { marca = it }, label = { Text("Marca") },
                        singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(modelo, { modelo = it }, label = { Text("Modelo") },
                        singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(color, { color = it }, label = { Text("Color") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(imei, { imei = it }, label = { Text("IMEI") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(pinPass, { pinPass = it },
                    label = { Text("PIN / Contraseña") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                OutlinedTextField(patron, { patron = it }, label = { Text("Patrón") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(estadoFisico, { estadoFisico = it },
                    label = { Text("Estado físico") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                OutlinedTextField(falla, { falla = it }, label = { Text("Falla") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            Seccion("Servicio") {
                SelectionField("Servicio", servicio.ifBlank { "—" },
                    servicios.map { it.first }, onPick = { picked ->
                        val (label, _) = servicios.first { it.first == picked }
                        servicio = label
                    })
                SelectionField("Ubicación", ubicacion, ubicaciones, onPick = { ubicacion = it })
            }
            Seccion("Cobro") {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(costoRep, { costoRep = it },
                        label = { Text("Costo repuesto") }, singleLine = true,
                        modifier = Modifier.weight(1f))
                    OutlinedTextField(costoTotal, { costoTotal = it },
                        label = { Text("Costo total") }, singleLine = true,
                        modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(anticipo, { anticipo = it },
                        label = { Text("Anticipo") }, singleLine = true,
                        modifier = Modifier.weight(1f))
                    SelectionField("Método de pago", metodoPago, METODOS_PAGO,
                        onPick = { metodoPago = it }, modifier = Modifier.weight(1f))
                }
            }
            Seccion("Notas") {
                OutlinedTextField(notas, { notas = it }, label = { Text("Notas internas") },
                    modifier = Modifier.fillMaxWidth())
            }
            Button(onClick = { guardar() }, modifier = Modifier.fillMaxWidth()) {
                Text("Guardar orden")
            }
        }
    }
}

@Composable
private fun Seccion(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
            )
            content()
        }
    }
}
