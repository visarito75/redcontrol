package com.victorsr.redcontrol.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.victorsr.redcontrol.data.local.DeviceEntity
import com.victorsr.redcontrol.data.local.DeviceState
import com.victorsr.redcontrol.data.local.stateAt
import com.victorsr.redcontrol.ui.MainViewModel
import com.victorsr.redcontrol.ui.connection.LaunchedSnack
import com.victorsr.redcontrol.ui.devices.DeviceCard
import com.victorsr.redcontrol.ui.rememberNowTicker
import com.victorsr.redcontrol.ui.theme.EstadoActivo
import com.victorsr.redcontrol.ui.theme.EstadoCortado
import com.victorsr.redcontrol.ui.theme.EstadoLibre
import com.victorsr.redcontrol.ui.theme.EstadoPorVencer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IpMapScreen(
    viewModel: MainViewModel,
    onAddDevice: () -> Unit,
    onScanner: () -> Unit,
    onSettings: () -> Unit,
) {
    val devices by viewModel.devices.collectAsState()
    val subnet by viewModel.subnet.collectAsState()
    val now by rememberNowTicker()
    val snackbar = remember { SnackbarHostState() }
    LaunchedSnack(viewModel, snackbar)

    val byIp = remember(devices) { devices.associateBy { it.ip } }
    val activos = devices.count { it.stateAt(now) == DeviceState.ACTIVO || it.stateAt(now) == DeviceState.ILIMITADO }
    val porVencer = devices.count { it.stateAt(now) == DeviceState.POR_VENCER }
    val cortados = devices.count { it.stateAt(now) == DeviceState.CORTADO }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("RedControl") },
                actions = {
                    IconButton(onClick = { viewModel.fillBlackhole() }) {
                        Icon(Icons.Default.Wifi, contentDescription = "Ocupar IPs libres")
                    }
                    IconButton(onClick = onScanner) {
                        Icon(Icons.Default.Refresh, contentDescription = "Escanear red")
                    }
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Vinculación")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddDevice,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Dispositivo") },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad).padding(horizontal = 12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Stat("Activos", activos, EstadoActivo, Modifier.weight(1f))
                    Stat("Por vencer", porVencer, EstadoPorVencer, Modifier.weight(1f))
                    Stat("Cortados", cortados, EstadoCortado, Modifier.weight(1f))
                }
            }
            item {
                Text("Mapa de IPs", style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(vertical = 4.dp))
                IpGrid(subnetBase = subnet?.base ?: "192.168.1",
                    start = subnet?.rangeStart ?: 2, end = subnet?.rangeEnd ?: 254,
                    byIp = byIp, now = now)
            }
            item {
                Text("Dispositivos registrados", style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            }
            items(devices, key = { it.id }) { device ->
                DeviceCard(
                    device = device,
                    now = now,
                    onRenew = { viewModel.renew(device, it) },
                    onCut = { viewModel.cutNow(device) },
                    onReactivate = { viewModel.reactivate(device) },
                    onRemove = { viewModel.remove(device) },
                )
            }
            item { Box(modifier = Modifier.padding(40.dp)) {} } // espacio para el FAB
        }
    }
}

@Composable
private fun Stat(label: String, value: Int, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.12f)).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$value", color = color, style = MaterialTheme.typography.headlineMedium)
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun IpGrid(
    subnetBase: String,
    start: Int,
    end: Int,
    byIp: Map<String, DeviceEntity>,
    now: Long,
) {
    val ips = remember(subnetBase, start, end) { (start..end).map { "$subnetBase.$it" } }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 40.dp),
        modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
        contentPadding = PaddingValues(2.dp),
    ) {
        gridItems(ips) { ip ->
            val dev = byIp[ip]
            val color = when (dev?.stateAt(now)) {
                DeviceState.ACTIVO, DeviceState.ILIMITADO -> EstadoActivo
                DeviceState.POR_VENCER -> EstadoPorVencer
                DeviceState.CORTADO -> EstadoCortado
                null -> EstadoLibre.copy(alpha = 0.25f)
            }
            Box(
                modifier = Modifier.padding(2.dp).aspectRatio(1f)
                    .clip(RoundedCornerShape(6.dp)).background(color),
                contentAlignment = Alignment.Center,
            ) {
                Text(ip.substringAfterLast('.'), fontSize = 9.sp,
                    color = Color.White, textAlign = TextAlign.Center)
            }
        }
    }
}
