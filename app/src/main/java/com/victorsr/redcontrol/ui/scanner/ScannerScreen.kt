package com.victorsr.redcontrol.ui.scanner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.victorsr.redcontrol.ui.MainViewModel
import com.victorsr.redcontrol.ui.connection.LaunchedSnack
import com.victorsr.redcontrol.ui.theme.EstadoActivo
import com.victorsr.redcontrol.ui.theme.EstadoCortado

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen(
    viewModel: MainViewModel,
    onRegister: (ip: String, mac: String) -> Unit,
    onBack: () -> Unit,
) {
    val hosts by viewModel.scanResult.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    LaunchedSnack(viewModel, snackbar)
    LaunchedEffect(Unit) { viewModel.scan() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Equipos en la red") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    TextButton(onClick = { viewModel.scan() }, enabled = !busy) { Text("Reescanear") }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(hosts) { host ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(host.hostname ?: host.ip, fontWeight = FontWeight.Bold)
                        Text("${host.ip} · ${host.mac}", style = MaterialTheme.typography.bodySmall)
                        if (host.registered) {
                            Text("Registrado", color = EstadoActivo,
                                style = MaterialTheme.typography.labelMedium)
                        } else {
                            Text("No registrado (posible intruso)", color = EstadoCortado,
                                style = MaterialTheme.typography.labelMedium)
                            TextButton(onClick = { onRegister(host.ip, host.mac) }) {
                                Text("Registrar este equipo")
                            }
                        }
                    }
                }
            }
            if (hosts.isEmpty()) {
                item { Text("Sin resultados todavía. Toca \"Reescanear\".",
                    modifier = Modifier.padding(16.dp)) }
            }
        }
    }
}
