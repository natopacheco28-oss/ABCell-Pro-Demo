package com.abccell.pro.demo.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.abccell.pro.demo.ui.common.ScreenTitle
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen() {
    val scope = rememberCoroutineScope()
    var nombre by remember {
        mutableStateOf(AppData.config.optJSONObject("identidad")?.optString("nombre_establecimiento", "") ?: "")
    }
    var telefono by remember {
        mutableStateOf(AppData.config.optJSONObject("contacto")?.optString("telefono", "") ?: "")
    }
    var direccion by remember {
        mutableStateOf(AppData.config.optJSONObject("contacto")?.optString("direccion", "") ?: "")
    }
    var garantia by remember {
        mutableStateOf(AppData.config.optJSONObject("notas")?.optString("politicas_garantia", "") ?: "")
    }
    var simbolo by remember {
        mutableStateOf(AppData.config.optJSONObject("regional")?.optString("simbolo_moneda", "$") ?: "$")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenTitle("Configuración del taller")

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Datos del negocio", style = MaterialTheme.typography.titleSmall,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                Column(modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre del taller") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(telefono, { telefono = it },
                        label = { Text("Teléfono") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(direccion, { direccion = it },
                        label = { Text("Dirección") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(garantia, { garantia = it },
                        label = { Text("Política de garantía") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(simbolo, { simbolo = it },
                        label = { Text("Símbolo de moneda") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    Button(onClick = {
                        scope.launch {
                            AbcellCore.call(
                                "config_save_taller", nombre, telefono, direccion, "", garantia,
                            )
                            // JSON string con comillas: el facade lo descodifica como str.
                            AbcellCore.call("config_set", "regional", "simbolo_moneda",
                                JSONObject.quote(simbolo))
                            AppData.config = AbcellCore.callObject("config_get")
                        }
                    }) { Text("Guardar") }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Sobre la prueba", style = MaterialTheme.typography.titleSmall,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                val t = AppData.trial
                val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                Column(modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    InfoLine("Inicio de la prueba", fmt.format(Date(t.optLong("started_at", 0))))
                    InfoLine("Vence", fmt.format(Date(t.optLong("expires_at", 0))))
                    InfoLine("Días restantes", t.optInt("days_left", 0).toString())
                    Text(
                        "La demo dura 7 días naturales por dispositivo. Al vencer no se " +
                            "puede volver a abrir; los datos no se borran.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
    }
}
