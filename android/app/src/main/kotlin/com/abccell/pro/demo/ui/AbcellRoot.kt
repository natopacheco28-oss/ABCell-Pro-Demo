package com.abccell.pro.demo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.abccell.pro.demo.bridge.AbcellCore
import com.abccell.pro.demo.trial.TrialPrefs
import com.abccell.pro.demo.ui.common.AppData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private sealed interface Phase {
    data object Loading : Phase
    data object Ready : Phase
    data class Blocked(val message: String) : Phase
    data class Error(val message: String) : Phase
}

@Composable
fun AbcellRoot() {
    var phase by remember { mutableStateOf<Phase>(Phase.Loading) }

    // LocalContext es @Composable: se lee en el contexto composable, no
    // dentro del lambda de LaunchedEffect (que es un coroutine, no composable).
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        phase = try {
            val dataDir = context.filesDir.absolutePath
            val (spTrial, spEnroll) = TrialPrefs.mirror(context)
            val status = AbcellCore.init(
                dataDir, TrialPrefs.hwidComponents(context), spTrial, spEnroll,
            )
            AppData.dataDir = dataDir
            AppData.trial = status
            TrialPrefs.saveMirror(
                context,
                readText(File(dataDir, "trial/trial.json")),
                readText(File(dataDir, "trial/enrollment.json")),
            )
            loadConfig()
            Phase.Ready
        } catch (e: Throwable) {
            if (AbcellCore.isTrialBlocked(e)) {
                AppData.blockedMessage = AbcellCore.blockedMessage(e)
                Phase.Blocked(AppData.blockedMessage)
            } else {
                Phase.Error(e.message ?: "Error al iniciar la app.")
            }
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        when (val current = phase) {
            is Phase.Loading -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator()
                Text(
                    "ABCell Pro — cargando taller…",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }

            is Phase.Blocked -> BlockedScreen(current.message, innerPadding)
            is Phase.Error -> ErrorScreen(current.message, innerPadding)
            is Phase.Ready -> AbcellApp(innerPadding)
        }
    }
}

@Composable
private fun BlockedScreen(message: String, innerPadding: PaddingValues) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "Prueba finalizada",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
private fun ErrorScreen(message: String, innerPadding: PaddingValues) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "No se pudo iniciar",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp),
        )
        Button(onClick = { /* reintentar al volver a la app */ },
            modifier = Modifier.padding(top = 16.dp)) {
            Text("Reintentar")
        }
    }
}

private suspend fun loadConfig() {
    withContext(Dispatchers.IO) {
        AppData.config = AbcellCore.callObject("config_get")
    }
}

private fun readText(file: File): String =
    runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
