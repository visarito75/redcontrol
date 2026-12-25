package com.victorsr.redcontrol.ui.devices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.victorsr.redcontrol.domain.TimePlan
import com.victorsr.redcontrol.ui.MainViewModel
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DeviceFormScreen(
    viewModel: MainViewModel,
    prefillIp: String,
    prefillMac: String,
    onDone: () -> Unit,
) {
    var alias by remember { mutableStateOf("") }
    var ip by remember { mutableStateOf(prefillIp) }
    var mac by remember { mutableStateOf(prefillMac) }
    var note by remember { mutableStateOf("") }

    // -1 = ilimitado, -2 = personalizado, >=0 índice de TimePlan.QUICK
    var planSel by remember { mutableIntStateOf(1) } // por defecto "1 hora"
    var customDays by remember { mutableStateOf("0") }
    var customHours by remember { mutableStateOf("0") }
    var customMins by remember { mutableStateOf("30") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Registrar dispositivo") },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
            )
        },
    ) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(alias, { alias = it }, label = { Text("Nombre / cliente") },
                modifier = Modifier.fillMaxWidth())
            OutlinedTextField(ip, { ip = it }, label = { Text("IP estática") },
                modifier = Modifier.fillMaxWidth())
            OutlinedTextField(mac, { mac = it }, label = { Text("Dirección MAC (AA:BB:CC:DD:EE:FF)") },
                modifier = Modifier.fillMaxWidth())

            Text("Tiempo de acceso", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimePlan.QUICK.forEachIndexed { index, (label, _) ->
                    FilterChip(selected = planSel == index, onClick = { planSel = index },
                        label = { Text(label) })
                }
                FilterChip(selected = planSel == -1, onClick = { planSel = -1 },
                    label = { Text("Ilimitado") })
                FilterChip(selected = planSel == -2, onClick = { planSel = -2 },
                    label = { Text("Personalizado") })
            }

            if (planSel == -2) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(customDays, { customDays = it }, label = { Text("Días") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f))
                    OutlinedTextField(customHours, { customHours = it }, label = { Text("Horas") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f))
                    OutlinedTextField(customMins, { customMins = it }, label = { Text("Min") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f))
                }
            }

            OutlinedTextField(note, { note = it }, label = { Text("Nota (opcional)") },
                modifier = Modifier.fillMaxWidth())

            Button(
                onClick = {
                    val plan = buildPlan(planSel, customDays, customHours, customMins)
                    viewModel.registerDevice(ip.trim(), mac.trim().uppercase(), alias.trim(), plan,
                        note.ifBlank { null })
                    onDone()
                },
                enabled = ip.isNotBlank() && mac.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Guardar y amarrar") }
        }
    }
}

private fun buildPlan(sel: Int, days: String, hours: String, mins: String): TimePlan = when (sel) {
    -1 -> TimePlan.Unlimited
    -2 -> {
        val totalMin = (days.toLongOrNull() ?: 0) * 24 * 60 +
            (hours.toLongOrNull() ?: 0) * 60 + (mins.toLongOrNull() ?: 0)
        TimePlan.Duration(totalMin.coerceAtLeast(1), TimeUnit.MINUTES)
    }
    else -> TimePlan.QUICK[sel].second
}
