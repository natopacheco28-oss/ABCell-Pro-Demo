package com.abccell.pro.demo.ui.screens

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.abccell.pro.demo.ui.Routes
import com.abccell.pro.demo.ui.common.ScreenTitle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UtilsScreen(navController: NavController) {
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxWidth()) {
        TopAppBar(
            title = { Text("Más") },
            navigationIcon = {
                androidx.compose.material3.IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás")
                }
            },
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ScreenTitle("Acceso rápido")

            NavigationCard(Icons.Filled.LocationOn, "Ubicaciones",
                "Gestionar estantes, mostradores y gavetas") {
                navController.navigate(Routes.LOCATIONS)
            }
            NavigationCard(Icons.Filled.Report, "Reportes",
                "Ingresos, ganancias y saldos por categoría") {
                navController.navigate(Routes.REPORTS)
            }
            NavigationCard(Icons.Filled.Chat, "Historial de WhatsApp",
                "Mensajes enviados desde la app") {
                navController.navigate(Routes.WA_HISTORY)
            }
            NavigationCard(Icons.Filled.Settings, "Configuración del taller",
                "Datos del negocio y estado de la prueba") {
                navController.navigate(Routes.SETTINGS)
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Información del dispositivo", style = MaterialTheme.typography.titleSmall,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Column(modifier = Modifier.padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        InfoRow("Dispositivo", "${Build.MANUFACTURER} ${Build.MODEL}")
                        InfoRow("Marca / Sistema", "${Build.BRAND} · Android ${Build.VERSION.RELEASE}")
                        InfoRow(
                            "ANDROID_ID",
                            Settings.Secure.getString(
                                context.contentResolver, Settings.Secure.ANDROID_ID,
                            ) ?: "—",
                        )
                        InfoRow("Datos de la app", AppDataDir())
                    }
                }
            }
        }
    }
}

@Composable
private fun NavigationCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null,
                tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value.ifBlank { "—" }, style = MaterialTheme.typography.bodyMedium,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
    }
}

@Composable
private fun AppDataDir(): String = com.abccell.pro.demo.ui.common.AppData.dataDir
