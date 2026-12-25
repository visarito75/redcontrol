package com.victorsr.redcontrol.data.repo

import com.victorsr.redcontrol.data.local.DeviceDao
import com.victorsr.redcontrol.data.local.DeviceEntity
import com.victorsr.redcontrol.data.local.SubnetConfigEntity
import com.victorsr.redcontrol.data.secure.CredentialStore
import com.victorsr.redcontrol.domain.TimePlan
import com.victorsr.redcontrol.router.RouterClient
import com.victorsr.redcontrol.router.RouterConfig
import com.victorsr.redcontrol.router.RouterResult
import kotlinx.coroutines.flow.Flow

/**
 * Única fuente de verdad: coordina la base local (inventario) con el router
 * (que ejecuta de verdad). El patrón general es: aplicar en el router y, si
 * sale bien, reflejarlo en la base local.
 */
class DeviceRepository(
    private val dao: DeviceDao,
    private val credentials: CredentialStore,
    private val router: RouterClient,
) {
    fun observeDevices(): Flow<List<DeviceEntity>> = dao.observeAll()
    fun observeSubnet(): Flow<SubnetConfigEntity?> = dao.observeSubnet()

    suspend fun subnet(): SubnetConfigEntity = dao.getSubnet() ?: SubnetConfigEntity()
    suspend fun saveSubnet(config: SubnetConfigEntity) = dao.upsertSubnet(config)

    fun routerConfig(): RouterConfig? = credentials.load()
    fun isLinked(): Boolean = credentials.isLinked()

    // --- vinculación con el router -----------------------------------------

    suspend fun testConnection(config: RouterConfig): RouterResult<String> =
        router.testConnection(config)

    /** Guarda credenciales y crea las reglas base del router. */
    suspend fun link(config: RouterConfig): RouterResult<String> {
        return when (val test = router.testConnection(config)) {
            is RouterResult.Error -> test
            is RouterResult.Ok -> {
                when (val base = router.ensureBaseRules(config)) {
                    is RouterResult.Error -> base
                    is RouterResult.Ok -> {
                        credentials.save(config)
                        RouterResult.Ok(test.value)
                    }
                }
            }
        }
    }

    // --- gestión de dispositivos -------------------------------------------

    suspend fun registerDevice(
        ip: String, mac: String, alias: String, plan: TimePlan, note: String? = null,
    ): RouterResult<Unit> {
        val config = credentials.load() ?: return RouterResult.Error("El router no está vinculado")
        val expiry = plan.resolveExpiry()
        // Reusar la fila si la IP ya existía.
        val existing = dao.getByIp(ip)
        val device = (existing ?: DeviceEntity(ip = ip, mac = mac, alias = alias)).copy(
            ip = ip, mac = mac, alias = alias,
            unlimited = plan is TimePlan.Unlimited,
            expiresAtUtc = expiry, blocked = false, note = note,
        )
        val id = dao.insert(device)
        val saved = device.copy(id = if (existing != null) device.id else id)
        return router.registerDevice(config, saved).also { if (it is RouterResult.Ok) dao.update(saved) }
    }

    suspend fun renew(device: DeviceEntity, plan: TimePlan): RouterResult<Unit> {
        val config = credentials.load() ?: return RouterResult.Error("El router no está vinculado")
        val updated = device.copy(
            unlimited = plan is TimePlan.Unlimited,
            expiresAtUtc = plan.resolveExpiry(),
            blocked = false,
        )
        dao.update(updated)
        return router.renewDevice(config, updated)
    }

    suspend fun cutNow(device: DeviceEntity): RouterResult<Unit> {
        val config = credentials.load() ?: return RouterResult.Error("El router no está vinculado")
        return router.cutNow(config, device).also {
            if (it is RouterResult.Ok) dao.update(device.copy(blocked = true))
        }
    }

    suspend fun reactivate(device: DeviceEntity): RouterResult<Unit> {
        val config = credentials.load() ?: return RouterResult.Error("El router no está vinculado")
        val updated = device.copy(blocked = false)
        return router.reactivate(config, updated).also {
            if (it is RouterResult.Ok) dao.update(updated)
        }
    }

    suspend fun remove(device: DeviceEntity): RouterResult<Unit> {
        val config = credentials.load() ?: return RouterResult.Error("El router no está vinculado")
        return router.removeDevice(config, device).also {
            if (it is RouterResult.Ok) dao.delete(device.id)
        }
    }

    suspend fun fillBlackhole(): RouterResult<Int> {
        val config = credentials.load() ?: return RouterResult.Error("El router no está vinculado")
        val subnet = subnet()
        val registered = dao.getAll().map { it.ip }.toSet()
        return router.fillBlackhole(config, subnet.allIps(), registered)
    }

    suspend fun scanHosts() = credentials.load()?.let { router.scanHosts(it) }
        ?: RouterResult.Error("El router no está vinculado")

    /**
     * Reconciliación: vuelve a empujar al router lo que debería estar activo.
     * La llama el worker periódico y tras un reinicio del router.
     */
    suspend fun reconcile(): RouterResult<Unit> {
        val config = credentials.load() ?: return RouterResult.Error("El router no está vinculado")
        router.ensureBaseRules(config)
        val now = System.currentTimeMillis()
        for (d in dao.getAll()) {
            val vigente = d.unlimited || (d.expiresAtUtc != null && d.expiresAtUtc > now)
            if (vigente && !d.blocked) {
                router.renewDevice(config, d)
            }
        }
        return RouterResult.Ok(Unit)
    }
}
