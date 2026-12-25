package com.victorsr.redcontrol.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.victorsr.redcontrol.data.local.DeviceEntity
import com.victorsr.redcontrol.data.local.SubnetConfigEntity
import com.victorsr.redcontrol.data.repo.DeviceRepository
import com.victorsr.redcontrol.domain.TimePlan
import com.victorsr.redcontrol.router.LiveHost
import com.victorsr.redcontrol.router.RouterConfig
import com.victorsr.redcontrol.router.RouterResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(private val repo: DeviceRepository) : ViewModel() {

    val devices: StateFlow<List<DeviceEntity>> =
        repo.observeDevices().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subnet: StateFlow<SubnetConfigEntity?> =
        repo.observeSubnet().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** Mensajes efímeros para la UI (snackbar). */
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 4)

    val busy = MutableStateFlow(false)
    val scanResult = MutableStateFlow<List<LiveHost>>(emptyList())

    fun isLinked() = repo.isLinked()
    fun currentConfig() = repo.routerConfig()

    private fun emit(msg: String) = viewModelScope.launch { messages.emit(msg) }

    private fun <T> handle(result: RouterResult<T>, okMsg: String) {
        when (result) {
            is RouterResult.Ok -> emit(okMsg)
            is RouterResult.Error -> emit("Error: ${result.message}")
        }
    }

    fun testAndLink(config: RouterConfig, onDone: (Boolean) -> Unit) = launchBusy {
        when (val r = repo.link(config)) {
            is RouterResult.Ok -> { emit(r.value); onDone(true) }
            is RouterResult.Error -> { emit("No se pudo vincular: ${r.message}"); onDone(false) }
        }
    }

    fun saveSubnet(config: SubnetConfigEntity) = launchBusy {
        repo.saveSubnet(config); emit("Rango de red guardado")
    }

    fun registerDevice(ip: String, mac: String, alias: String, plan: TimePlan, note: String?) =
        launchBusy { handle(repo.registerDevice(ip, mac, alias, plan, note), "Dispositivo registrado y amarrado") }

    fun renew(device: DeviceEntity, plan: TimePlan) =
        launchBusy { handle(repo.renew(device, plan), "Tiempo actualizado") }

    fun cutNow(device: DeviceEntity) =
        launchBusy { handle(repo.cutNow(device), "Servicio cortado") }

    fun reactivate(device: DeviceEntity) =
        launchBusy { handle(repo.reactivate(device), "Servicio reactivado") }

    fun remove(device: DeviceEntity) =
        launchBusy { handle(repo.remove(device), "Dispositivo eliminado") }

    fun fillBlackhole() = launchBusy {
        when (val r = repo.fillBlackhole()) {
            is RouterResult.Ok -> emit("IPs libres ocupadas: ${r.value}")
            is RouterResult.Error -> emit("Error: ${r.message}")
        }
    }

    fun scan() = launchBusy {
        when (val r = repo.scanHosts()) {
            is RouterResult.Ok -> { scanResult.value = r.value; emit("${r.value.size} equipos en la red") }
            is RouterResult.Error -> emit("Error: ${r.message}")
        }
    }

    private fun launchBusy(block: suspend () -> Unit) = viewModelScope.launch {
        busy.value = true
        try { block() } finally { busy.value = false }
    }

    class Factory(private val repo: DeviceRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MainViewModel(repo) as T
    }
}
