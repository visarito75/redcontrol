package com.victorsr.redcontrol.ui.devices

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.victorsr.redcontrol.data.local.DeviceEntity
import com.victorsr.redcontrol.data.local.DeviceState
import com.victorsr.redcontrol.data.local.remainingMillis
import com.victorsr.redcontrol.data.local.stateAt
import com.victorsr.redcontrol.domain.TimePlan
import com.victorsr.redcontrol.ui.formatRemaining
import com.victorsr.redcontrol.ui.theme.EstadoActivo
import com.victorsr.redcontrol.ui.theme.EstadoCortado
import com.victorsr.redcontrol.ui.theme.EstadoLibre
import com.victorsr.redcontrol.ui.theme.EstadoPorVencer

@Composable
fun DeviceCard(
    device: DeviceEntity,
    now: Long,
    onRenew: (TimePlan) -> Unit,
    onCut: () -> Unit,
    onReactivate: () -> Unit,
    onRemove: () -> Unit,
) {
    val state = device.stateAt(now)
    val color = when (state) {
        DeviceState.ILIMITADO -> EstadoActivo
        DeviceState.ACTIVO -> EstadoActivo
        DeviceState.POR_VENCER -> EstadoPorVencer
        DeviceState.CORTADO -> EstadoCortado
    }

    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(color))
                Column(modifier = Modifier.padding(start = 10.dp).weight(1f)) {
                    Text(device.alias.ifBlank { device.ip },
                        style = MaterialTheme.typography.titleMedium)
                    Text("${device.ip} · ${device.mac}",
                        style = MaterialTheme.typography.bodySmall)
                }
                CountdownLabel(device, now, color)
            }
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                RenewMenu(onRenew)
                if (state == DeviceState.CORTADO) {
                    IconButton(onClick = onReactivate) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Reactivar")
                    }
                } else {
                    IconButton(onClick = onCut) {
                        Icon(Icons.Default.Block, contentDescription = "Cortar ahora")
                    }
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Default.Delete, contentDescription = "Eliminar")
                }
            }
        }
    }
}

@Composable
private fun CountdownLabel(device: DeviceEntity, now: Long, color: Color) {
    val text = when {
        device.blocked -> "Cortado"
        device.unlimited || device.expiresAtUtc == null -> "Ilimitado"
        else -> formatRemaining(device.remainingMillis(now))
    }
    Text(text, color = color, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun RenewMenu(onRenew: (TimePlan) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) {
            Icon(Icons.Default.Add, contentDescription = null)
            Text("Tiempo")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            TimePlan.QUICK.forEach { (label, plan) ->
                DropdownMenuItem(text = { Text(label) }, onClick = { open = false; onRenew(plan) })
            }
            DropdownMenuItem(
                text = { Text("Ilimitado") },
                onClick = { open = false; onRenew(TimePlan.Unlimited) },
            )
        }
    }
}
