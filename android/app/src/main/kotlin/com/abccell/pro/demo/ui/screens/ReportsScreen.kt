package com.abccell.pro.demo.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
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
import com.abccell.pro.demo.bridge.AbcellCore
import com.abccell.pro.demo.ui.common.AppData
import com.abccell.pro.demo.ui.common.MetricCard
import com.abccell.pro.demo.ui.common.ScreenTitle
import com.abccell.pro.demo.ui.common.Tone
import org.json.JSONObject

@Composable
fun ReportsScreen() {
    var reporte by remember { mutableStateOf<JSONObject?>(null) }

    LaunchedEffect(Unit) {
        reporte = AbcellCore.callObject("reporte_financiero")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenTitle("Reportes")

        val r = reporte
        if (r != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MetricCard("Ingresos hoy", AppData.money(r.opt("ingresos_diarios")))
                MetricCard("Ingresos del mes", AppData.money(r.opt("ingresos_mensuales")))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MetricCard("Ganancia neta del mes",
                    AppData.money(r.opt("ganancia_neta_mes")), Tone.WARNING)
                MetricCard("Saldos pendientes",
                    AppData.money(r.opt("saldos_pendientes")), Tone.DANGER)
            }

            val porCategoria = r.optJSONObject("por_categoria")
            if (porCategoria != null && porCategoria.keys().asSequence().any()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Por categoría", style = MaterialTheme.typography.titleSmall,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        LazyColumn(
                            modifier = Modifier.padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(porCategoria.keys().asSequence().toList()) { cat ->
                                val info = porCategoria.optJSONObject(cat)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column {
                                        Text(cat, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "${info.optInt("ordenes")} órdenes · " +
                                                "facturado ${AppData.money(info.opt("facturado"))}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        "Ganancia ${AppData.money(info.opt("ganancia"))}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Text("Cargando…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
