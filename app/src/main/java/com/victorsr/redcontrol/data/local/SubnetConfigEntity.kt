package com.victorsr.redcontrol.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Configuración de la subred administrada. Fila única (id = 0).
 * Ejemplo: base "192.168.1", rango 1..254, gateway "192.168.1.1".
 */
@Entity(tableName = "subnet_config")
data class SubnetConfigEntity(
    @PrimaryKey val id: Int = 0,
    val base: String = "192.168.1",   // los primeros 3 octetos
    val rangeStart: Int = 2,
    val rangeEnd: Int = 254,
    val gateway: String = "192.168.1.1",
) {
    /** Devuelve todas las IPs del rango, en orden. */
    fun allIps(): List<String> = (rangeStart..rangeEnd).map { "$base.$it" }
}
