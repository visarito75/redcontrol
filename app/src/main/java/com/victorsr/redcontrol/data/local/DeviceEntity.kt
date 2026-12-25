package com.victorsr.redcontrol.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Un dispositivo/cliente administrado. El amarre es IP + MAC + alias.
 *
 * - [unlimited] = acceso sin límite de tiempo (plan fijo).
 * - [expiresAtUtc] = momento exacto de corte en epoch millis (UTC). null si es ilimitado.
 * - [blocked] = el router lo tiene cortado ahora mismo (lista de bloqueados).
 *
 * El estado visual (ACTIVO / POR_VENCER / CORTADO) NO se guarda: se calcula
 * siempre contra el reloj, para que nunca quede desfasado.
 */
@Entity(tableName = "devices")
data class DeviceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ip: String,
    val mac: String,
    val alias: String,
    val unlimited: Boolean = false,
    val expiresAtUtc: Long? = null,
    val blocked: Boolean = false,
    val createdAtUtc: Long = System.currentTimeMillis(),
    val note: String? = null,
)

/** Estado calculado de un dispositivo en un instante dado. */
enum class DeviceState { ILIMITADO, ACTIVO, POR_VENCER, CORTADO }

/**
 * Calcula el estado contra el reloj actual.
 * @param warningMillis margen para marcar "por vencer" (por defecto 15 min).
 */
fun DeviceEntity.stateAt(
    nowUtc: Long = System.currentTimeMillis(),
    warningMillis: Long = 15 * 60 * 1000L,
): DeviceState {
    if (blocked) return DeviceState.CORTADO
    if (unlimited || expiresAtUtc == null) return DeviceState.ILIMITADO
    val restante = expiresAtUtc - nowUtc
    return when {
        restante <= 0 -> DeviceState.CORTADO
        restante <= warningMillis -> DeviceState.POR_VENCER
        else -> DeviceState.ACTIVO
    }
}

/** Milisegundos restantes (nunca negativo). 0 si ya venció o está cortado. */
fun DeviceEntity.remainingMillis(nowUtc: Long = System.currentTimeMillis()): Long {
    if (unlimited || expiresAtUtc == null) return Long.MAX_VALUE
    return (expiresAtUtc - nowUtc).coerceAtLeast(0)
}
