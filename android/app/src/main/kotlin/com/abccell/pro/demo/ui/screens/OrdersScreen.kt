package com.abccell.pro.demo.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.abccell.pro.demo.bridge.AbcellCore
import com.abccell.pro.demo.ui.Routes
import com.abccell.pro.demo.ui.common.AppData
import com.abccell.pro.demo.ui.common.EstatusChip
import com.abccell.pro.demo.ui.common.EmptyState
import com.abccell.pro.demo.ui.common.ScreenTitle
import org.json.JSONArray
import org.json.JSONObject

private val ESTATUOS = listOf(
    "Todos", "Recibido", "En diagnóstico", "En reparación",
    "Listo para entregar", "Entregado", "Cancelado",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrdersScreen(navController: NavController) {
    var busqueda by remember { mutableStateOf("") }
    var estatus by remember { mutableStateOf("Todos") }
    var ordenes by remember { mutableStateOf<JSONArray>(JSONArray()) }

    LaunchedEffect(busqueda, estatus) {
        ordenes = AbcellCore.callArray("orders_list", busqueda, estatus, "Todas")
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { navController.navigate(Routes.NEW_ORDER) }) {
                Icon(Icons.Filled.Add, contentDescription = "Nueva orden")
            }
        },
    ) { contentPadding ->
        Column(
            modifier = contentPadding.modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ScreenTitle("Órdenes")
            OutlinedTextField(
                value = busqueda,
                onValueChange = { busqueda = it },
                label = { Text("Buscar folio, cliente, equipo…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ESTATUOS.forEach { estado ->
                    FilterChip(
                        selected = estatus == estado,
                        onClick = { estatus = estado },
                        label = { Text(estado) },
                    )
                }
            }

            if (ordenes.isEmpty()) {
                EmptyState("No hay órdenes que cumplan la búsqueda.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ordenes.toList()) { row ->
                        val o = row as JSONObject
                        OrderRow(o, onClick = {
                            navController.navigate(Routes.orderDetail(o.optInt("folio")))
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderRow(orden: JSONObject, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Folio #${orden.optInt("folio")}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                EstatusChip(orden.optString("estatus"))
            }
            Text(
                orden.optString("cliente_nombre"),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                "${orden.optString("marca")} ${orden.optString("modelo")} · " +
                    "${orden.optString("categoria")}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Falla: ${orden.optString("falla").ifBlank { "—" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Ubicación: ${orden.optString("ubicacion").ifBlank { "Sin asignar" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Total ${AppData.money(orden.opt("costo_total"))} · " +
                        "Saldo ${AppData.money(orden.opt("saldo"))}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    color = if (orden.optDouble("saldo", 0.0) > 0)
                        MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
