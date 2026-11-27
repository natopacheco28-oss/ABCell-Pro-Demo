package com.abccell.pro.demo.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.util.Locale

/** Estado compartido de la app (configuración y estado de la prueba). */
object AppData {
    var dataDir: String = ""
    var config: JSONObject = JSONObject()
    var trial: JSONObject = JSONObject()
    var blockedMessage: String = ""

    fun simboloMoneda(): String =
        config.optJSONObject("regional")?.optString("simbolo_moneda", "\$") ?: "\$"

    fun money(value: Any?): String {
        val amount = (value as? Number)?.toDouble() ?: 0.0
        return "${simboloMoneda()}${String.format(Locale.US, "%,.2f", amount)}"
    }
}

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
fun SectionCard(content: @Composable () -> Unit) {
    Card(
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) { content() }
    }
}

@Composable
fun MetricCard(label: String, value: String, tone: Tone = Tone.PRIMARY) {
    val container = when (tone) {
        Tone.PRIMARY -> MaterialTheme.colorScheme.primaryContainer
        Tone.WARNING -> MaterialTheme.colorScheme.tertiaryContainer
        Tone.DANGER -> MaterialTheme.colorScheme.errorContainer
        Tone.NEUTRAL -> MaterialTheme.colorScheme.surfaceVariant
    }
    Card(
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = container),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
                    .takeIf { tone != Tone.NEUTRAL }
                    ?: MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
                    .takeIf { tone != Tone.NEUTRAL }
                    ?: MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

enum class Tone { PRIMARY, WARNING, DANGER, NEUTRAL }

@Composable
fun EmptyState(text: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun RowEqual(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) { content() }
}

/** Chip con color según el estatus de la orden. */
@Composable
fun EstatusChip(estatus: String) {
    val (bg, onBg) = when (estatus) {
        "Recibido" -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
        "En diagnóstico" -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        "En reparación" -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        "Listo para entregar" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        "Entregado" -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        "Cancelado" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    ) {
        Text(
            estatus,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = onBg,
        )
    }
}

/** Campo tap-to-pick: muestra el valor y al tocarlo abre un selector. */
@Composable
fun SelectionField(
    label: String,
    value: String,
    options: List<String>,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            trailingIcon = {
                Icon(Icons.Default.ArrowDropDown, contentDescription = "Seleccionar")
            },
        )
    }
    if (expanded) {
        AlertDialog(
            onDismissRequest = { expanded = false },
            title = { Text(label) },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    options.forEach { opt ->
                        ListItem(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onPick(opt)
                                    expanded = false
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            colors = ListItemDefaults.ListItemColors(),
                            headlineContent = { Text(opt) },
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { expanded = false }) { Text("Cerrar") } },
        )
    }
}
