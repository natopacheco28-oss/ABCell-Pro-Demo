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
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.abccell.pro.demo.bridge.AbcellCore
import com.abccell.pro.demo.ui.Routes
import com.abccell.pro.demo.ui.common.AppData
import com.abccell.pro.demo.ui.common.EmptyState
import com.abccell.pro.demo.ui.common.MetricCard
import com.abccell.pro.demo.ui.common.RowEqual
import com.abccell.pro.demo.ui.common.ScreenTitle
import com.abccell.pro.demo.ui.common.SectionCard
import com.abccell.pro.demo.ui.common.Tone
import org.json.JSONArray
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(navController: NavController) {
    var metrics by remember { mutableStateOf<JSONObject?>(null) }

    LaunchedEffect(Unit) {
        metrics = AbcellCore.callObject("dashboard")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenTitle("Inicio")

        val m = metrics
        if (m != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MetricCard("Órdenes activas", m.optInt("activas", 0).toString())
                MetricCard("Por entregar", m.optInt("por_entregar", 0).toString(), Tone.WARNING)
                MetricCard("Guardados 7+ días", m.optInt("guardados_7", 0).toString(), Tone.NEUTRAL)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MetricCard("Anticipos totales", AppData.money(m.opt("anticipos_totales")), Tone.PRIMARY)
                MetricCard("Saldos pendientes", AppData.money(m.opt("saldos_pendientes")), Tone.DANGER)
            }

            SectionCard {
                Text("Actividad reciente", style = MaterialTheme.typography.titleSmall,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                m.optJSONArray("actividad_reciente")?.let { reciente ->
                    if (reciente.length() == 0) {
                        Text("Sin órdenes registradas todavía.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp))
                    } else {
                        LazyColumn(modifier = Modifier.padding(top = 8.dp)) {
                            items(reciente.toList()) { row ->
                                val o = row as JSONObject
                                OrdenResumenRow(o, onClick = {
                                    navController.navigate(Routes.orderDetail(o.optInt("folio")))
                                })
                            }
                        }
                    }
                }
            }
        } else {
            Text("Cargando…", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun OrdenResumenRow(orden: JSONObject, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Folio #${orden.optInt("folio")}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                )
                Text(
                    "${orden.optString("cliente_nombre")} · " +
                        "${orden.optString("marca")} ${orden.optString("modelo")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                Text(
                    AppData.money(orden.opt("saldo")),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    color = if (orden.optDouble("saldo", 0.0) > 0)
                        MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                Text(orden.optString("estatus"), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
