package com.victorsr.redcontrol.router.mikrotik

/**
 * Constantes y utilidades para construir los comandos de RouterOS.
 *
 * Estrategia de corte EXACTO sin depender del celular:
 * cada cliente con tiempo entra en la lista [LIST_ACTIVE] con un `timeout`.
 * El propio router (su reloj NTP) borra la entrada al cumplirse el plazo, y
 * como el firewall solo deja salir a quien está en esa lista, el corte es
 * automático y al segundo, aunque el teléfono esté apagado.
 */
object Rc {
    const val LIST_ACTIVE = "rc_activos"
    const val COMMENT_PREFIX = "rc-"            // rc-<id> por cliente
    const val COMMENT_BLACKHOLE = "rc-bh"       // IPs libres ocupadas virtualmente

    // Comentarios de las reglas base (para crearlas una sola vez, idempotente).
    const val RULE_ESTAB = "rc-estab"
    const val RULE_ALLOW = "rc-allow"
    const val RULE_DROP = "rc-drop"

    fun commentFor(id: Long) = "$COMMENT_PREFIX$id"

    /** MAC dummy a partir del último octeto de la IP: 00:00:00:00:00:XX. */
    fun dummyMacFor(ip: String): String {
        val last = ip.substringAfterLast('.').toIntOrNull() ?: 0
        return "00:00:00:00:00:%02X".format(last and 0xFF)
    }

    /**
     * Convierte segundos a un formato de duración de RouterOS SIN espacios
     * (ej. 3600 -> "1h", 5430 -> "1h30m30s"). Mínimo "1s".
     */
    fun formatDuration(totalSeconds: Long): String {
        var s = totalSeconds.coerceAtLeast(1)
        val d = s / 86400; s %= 86400
        val h = s / 3600; s %= 3600
        val m = s / 60; s %= 60
        val sb = StringBuilder()
        if (d > 0) sb.append("${d}d")
        if (h > 0) sb.append("${h}h")
        if (m > 0) sb.append("${m}m")
        if (s > 0 || sb.isEmpty()) sb.append("${s}s")
        return sb.toString()
    }
}
