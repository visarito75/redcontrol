package com.victorsr.redcontrol.ui.license

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.victorsr.redcontrol.license.LicenseManager
import com.victorsr.redcontrol.ui.theme.EstadoActivo
import kotlinx.coroutines.launch

private data class PlanInfo(val nombre: String, val periodo: String, val detalle: String)

private val PLANES = listOf(
    PlanInfo("Demo", "15 dias gratis", "Prueba completa, hasta 10 clientes"),
    PlanInfo("Pro 3 meses", "3 meses", "Clientes ilimitados + panel web"),
    PlanInfo("Pro 6 meses", "6 meses", "Clientes ilimitados + panel web"),
    PlanInfo("Pro 1 anio", "12 meses", "Todo + soporte prioritario"),
)

@Composable
fun LicenseScreen(license: LicenseManager, onContinue: () -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf<String?>(null) }
    var estado by remember { mutableStateOf(license.estadoEnCache()) }
    var llave by remember { mutableStateOf("") }
    var server by remember { mutableStateOf(license.baseUrl()) }

    fun correr(bloque: suspend () -> Result<LicenseManager.Estado>) {
        scope.launch {
            busy = true; mensaje = null
            val r = bloque()
            busy = false
            r.onSuccess {
                estado = it
                mensaje = it.mensaje
                if (it.valida) onContinue()
            }.onFailure {
                mensaje = "No se pudo conectar con el servidor. Revisa tu conexion."
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("RedControl", style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary)
        Text("Activa tu licencia para empezar", style = MaterialTheme.typography.bodyLarge)

        OutlinedTextField(
            value = server, onValueChange = { server = it },
            label = { Text("Direccion del servidor") },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
        )

        if (estado.valida) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(estado.planNombre ?: "Licencia activa", fontWeight = FontWeight.Bold,
                        color = EstadoActivo, style = MaterialTheme.typography.titleMedium)
                    Text("Te quedan ${estado.diasRestantes} dias")
                }
            }
            Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) { Text("Continuar") }
        }

        Text("Planes", style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 6.dp))
        PLANES.forEach { p ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(p.nombre, fontWeight = FontWeight.Bold)
                        Text(p.detalle, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(p.periodo, style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        OutlinedButton(
            onClick = { license.setBaseUrl(server); correr { license.pedirDemo(null) } },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Activar demo gratis (15 dias)") }

        Text("Compraste un plan? Ingresa tu llave:",
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
        OutlinedTextField(
            value = llave, onValueChange = { llave = it },
            label = { Text("Llave (RC-XXXX-XXXX-XXXX)") },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { license.setBaseUrl(server); correr { license.activar(llave) } },
            enabled = !busy && llave.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Activar plan") }

        if (busy) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.padding(end = 10.dp))
                Text("Conectando...")
            }
        }
        mensaje?.let {
            Text(it, color = MaterialTheme.colorScheme.error,
                modifier = Modifier.border(0.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(8.dp)))
        }
    }
}
