package com.victorsr.redcontrol.router

import com.victorsr.redcontrol.data.local.DeviceEntity

/**
 * Datos para vincular el celular con el router.
 * routerOsV7 cambia el formato de fecha del scheduler (ISO en v7, mmm/dd/yyyy en v6).
 */
data class RouterConfig(
    val host: String,
    val port: Int = 8728,
    val user: String,
    val password: String,
    val useTls: Boolean = false,
    val routerOsV7: Boolean = true,
    val wanInterface: String = "ether1",
    val lanInterface: String = "bridge",
)

/** Resultado uniforme de cualquier operación contra el router. */
sealed interface RouterResult<out T> {
    data class Ok<T>(val value: T) : RouterResult<T>
    data class Error(val message: String, val cause: Throwable? = null) : RouterResult<Nothing>
}

/** Un equipo visto en la red por el router (lease DHCP / ARP). */
data class LiveHost(
    val ip: String,
    val mac: String,
    val hostname: String?,
    val registered: Boolean,
)

/**
 * Contrato que abstrae AL ROUTER. Hoy lo implementa MikroTik (RouterOS);
 * mañana podría implementarlo OpenWrt o un servidor Linux sin tocar la app.
 */
interface RouterClient {

    /** Prueba la conexión y las credenciales. */
    suspend fun testConnection(config: RouterConfig): RouterResult<String>

    /** Crea una sola vez las reglas base (listas, firewall zero-trust, ARP reply-only). */
    suspend fun ensureBaseRules(config: RouterConfig): RouterResult<Unit>

    /**
     * Amarra IP+MAC del dispositivo (lease estático + ARP estático) y, si tiene
     * tiempo, programa el corte EXACTO en el router (scheduler). Si es ilimitado,
     * solo lo deja en la lista de activos.
     */
    suspend fun registerDevice(config: RouterConfig, device: DeviceEntity): RouterResult<Unit>

    /** Renueva/cambia el vencimiento: reprograma el scheduler (no crea duplicados). */
    suspend fun renewDevice(config: RouterConfig, device: DeviceEntity): RouterResult<Unit>

    /** Corta ahora mismo (lo pasa a bloqueados). */
    suspend fun cutNow(config: RouterConfig, device: DeviceEntity): RouterResult<Unit>

    /** Reactiva (lo saca de bloqueados y lo vuelve a activos). */
    suspend fun reactivate(config: RouterConfig, device: DeviceEntity): RouterResult<Unit>

    /** Elimina todo rastro del dispositivo en el router. */
    suspend fun removeDevice(config: RouterConfig, device: DeviceEntity): RouterResult<Unit>

    /**
     * Rellena todas las IPs del rango NO registradas como "ocupadas virtualmente"
     * (lease con MAC dummy + ARP bloqueado), para que ningún intruso tome IP.
     */
    suspend fun fillBlackhole(
        config: RouterConfig,
        allIps: List<String>,
        registeredIps: Set<String>,
    ): RouterResult<Int>

    /** Lista lo que el router ve conectado (para el escáner / detección de intrusos). */
    suspend fun scanHosts(config: RouterConfig): RouterResult<List<LiveHost>>
}
