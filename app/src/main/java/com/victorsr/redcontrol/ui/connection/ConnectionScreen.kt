package com.victorsr.redcontrol.ui.connection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.victorsr.redcontrol.data.local.SubnetConfigEntity
import com.victorsr.redcontrol.router.RouterConfig
import com.victorsr.redcontrol.ui.MainViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectionScreen(viewModel: MainViewModel, onLinked: () -> Unit) {
    val existing = remember { viewModel.currentConfig() }
    val existingSubnet by viewModel.subnet.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var host by remember { mutableStateOf(existing?.host ?: "192.168.1.1") }
    var port by remember { mutableStateOf((existing?.port ?: 8728).toString()) }
    var user by remember { mutableStateOf(existing?.user ?: "admin") }
    var pass by remember { mutableStateOf(existing?.password ?: "") }
    var useTls by remember { mutableStateOf(existing?.useTls ?: false) }
    var v7 by remember { mutableStateOf(existing?.routerOsV7 ?: true) }
    var lan by remember { mutableStateOf(existing?.lanInterface ?: "bridge") }
    var wan by remember { mutableStateOf(existing?.wanInterface ?: "ether1") }

    var base by remember { mutableStateOf("192.168.1") }
    var rangeStart by remember { mutableStateOf("2") }
    var rangeEnd by remember { mutableStateOf("254") }
    var gateway by remember { mutableStateOf("192.168.1.1") }

    LaunchedSnack(viewModel, snackbar)
    var subnetSeeded by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(existingSubnet) {
        val s = existingSubnet
        if (s != null && !subnetSeeded) {
            base = s.base; rangeStart = s.rangeStart.toString()
            rangeEnd = s.rangeEnd.toString(); gateway = s.gateway
            subnetSeeded = true
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Vincular con el MikroTik") }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Datos del router", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
            OutlinedTextField(host, { host = it }, label = { Text("IP del router") },
                modifier = Modifier.fillMaxWidth())
            OutlinedTextField(port, { port = it }, label = { Text("Puerto API (8728, o 8729 TLS)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth())
            OutlinedTextField(user, { user = it }, label = { Text("Usuario") },
                modifier = Modifier.fillMaxWidth())
            OutlinedTextField(pass, { pass = it }, label = { Text("Contraseña") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth())

            SwitchRow("Usar TLS (API-SSL)", useTls) { useTls = it }
            SwitchRow("RouterOS v7 (desactiva si es v6)", v7) { v7 = it }

            OutlinedTextField(lan, { lan = it }, label = { Text("Interfaz LAN (ej. bridge)") },
                modifier = Modifier.fillMaxWidth())
            OutlinedTextField(wan, { wan = it }, label = { Text("Interfaz WAN (ej. ether1)") },
                modifier = Modifier.fillMaxWidth())

            HorizontalDivider()
            Text("Rango de la red", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
            OutlinedTextField(base, { base = it }, label = { Text("Base (3 primeros octetos)") },
                modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(rangeStart, { rangeStart = it }, label = { Text("Desde") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f))
                OutlinedTextField(rangeEnd, { rangeEnd = it }, label = { Text("Hasta") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f))
            }
            OutlinedTextField(gateway, { gateway = it }, label = { Text("Gateway") },
                modifier = Modifier.fillMaxWidth())

            Button(
                onClick = {
                    viewModel.saveSubnet(
                        SubnetConfigEntity(
                            base = base.trim(),
                            rangeStart = rangeStart.toIntOrNull() ?: 2,
                            rangeEnd = rangeEnd.toIntOrNull() ?: 254,
                            gateway = gateway.trim(),
                        )
                    )
                    val cfg = RouterConfig(
                        host = host.trim(),
                        port = port.toIntOrNull() ?: 8728,
                        user = user.trim(),
                        password = pass,
                        useTls = useTls,
                        routerOsV7 = v7,
                        lanInterface = lan.trim(),
                        wanInterface = wan.trim(),
                    )
                    viewModel.testAndLink(cfg) { ok -> if (ok) scope.launch { onLinked() } }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (busy) CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp))
                Text("Probar y vincular")
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label)
        Switch(checked = value, onCheckedChange = onChange)
    }
}

@Composable
fun LaunchedSnack(viewModel: MainViewModel, snackbar: SnackbarHostState) {
    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbar.showSnackbar(it) }
    }
}
