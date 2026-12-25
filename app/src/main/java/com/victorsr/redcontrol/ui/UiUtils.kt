package com.victorsr.redcontrol.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

/** Reloj que avanza cada segundo, para contadores en vivo. */
@Composable
fun rememberNowTicker(): State<Long> {
    val now = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now.longValue = System.currentTimeMillis()
            delay(1000)
        }
    }
    return now
}

/** Formatea milisegundos restantes como "2d 3h", "45m 12s", etc. */
fun formatRemaining(ms: Long): String {
    if (ms <= 0) return "0s"
    val d = TimeUnit.MILLISECONDS.toDays(ms)
    val h = TimeUnit.MILLISECONDS.toHours(ms) % 24
    val m = TimeUnit.MILLISECONDS.toMinutes(ms) % 60
    val s = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
    return when {
        d > 0 -> "${d}d ${h}h"
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m ${s}s"
        else -> "${s}s"
    }
}
