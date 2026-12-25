package com.victorsr.redcontrol.domain

import java.util.concurrent.TimeUnit

/**
 * Cómo se asigna el tiempo a un dispositivo. Se traduce a un vencimiento
 * absoluto en epoch millis (UTC), que es lo que guarda y aplica el sistema.
 */
sealed interface TimePlan {
    data object Unlimited : TimePlan
    data class Duration(val amount: Long, val unit: TimeUnit) : TimePlan
    data class ExactInstant(val epochMillisUtc: Long) : TimePlan

    /** Devuelve el vencimiento absoluto, o null si es ilimitado. */
    fun resolveExpiry(nowUtc: Long = System.currentTimeMillis()): Long? = when (this) {
        Unlimited -> null
        is Duration -> nowUtc + unit.toMillis(amount)
        is ExactInstant -> epochMillisUtc
    }

    companion object {
        /** Atajos típicos para un WISP. */
        val QUICK = listOf(
            "15 min" to Duration(15, TimeUnit.MINUTES),
            "1 hora" to Duration(1, TimeUnit.HOURS),
            "3 horas" to Duration(3, TimeUnit.HOURS),
            "1 día" to Duration(1, TimeUnit.DAYS),
            "15 días" to Duration(15, TimeUnit.DAYS),
            "30 días" to Duration(30, TimeUnit.DAYS),
        )
    }
}
