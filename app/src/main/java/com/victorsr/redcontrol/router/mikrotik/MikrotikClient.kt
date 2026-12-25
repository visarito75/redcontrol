package com.victorsr.redcontrol.router.mikrotik

import com.victorsr.redcontrol.data.local.DeviceEntity
import com.victorsr.redcontrol.router.LiveHost
import com.victorsr.redcontrol.router.RouterClient
import com.victorsr.redcontrol.router.RouterConfig
import com.victorsr.redcontrol.router.RouterResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.legrange.mikrotik.ApiConnection
import javax.net.SocketFactory
import javax.net.ssl.SSLSocketFactory

/**
 * Implementacion de [RouterClient] para MikroTik (RouterOS v6 y v7) usando la
 * libreria mikrotik-java sobre la API (puerto 8728, o 8729 con TLS).
 */
class MikrotikClient : RouterClient {

    private inline fun <T> withConn(
        config: RouterConfig,
        block: (ApiConnection) -> T,
    ): RouterResult<T> = try {
        val con = if (config.useTls) {
            ApiConnection.connect(
                SSLSocketFactory.getDefault(),
                config.host,
                if (config.port != 8728) config.port else ApiConnection.DEFAULT_TLS_PORT,
                CONNECT_TIMEOUT_MS,
            )
        } else {
            ApiConnection.connect(
                SocketFactory.getDefault(),
                config.host,
                config.port,
                CONNECT_TIMEOUT_MS,
            )
        }
        try {
            con.login(config.user, config.password)
            RouterResult.Ok(block(con))
        } finally {
            runCatching { con.close() }
        }
    } catch (e: Exception) {
        RouterResult.Error(e.message ?: "Error de conexion con el router", e)
    }

    private fun ApiConnection.cmd(command: String): List<Map<String, String>> = execute(command)

    private fun ApiConnection.removeByComment(menu: String, comment: String) {
        val rows = cmd("$menu/print where comment=$comment return .id")
        for (r in rows) r[".id"]?.let { id -> cmd("$menu/remove .id=$id") }
    }

    override suspend fun testConnection(config: RouterConfig): RouterResult<String> =
        withContext(Dispatchers.IO) {
            withConn(config) { con ->
                val id = con.cmd("/system/identity/print").firstOrNull()?.get("name") ?: "MikroTik"
                val ver = con.cmd("/system/resource/print").firstOrNull()?.get("version") ?: "?"
                "Conectado a \"$id\" (RouterOS $ver)"
            }
        }

    override suspend fun ensureBaseRules(config: RouterConfig): RouterResult<Unit> =
        withContext(Dispatchers.IO) {
            withConn(config) { con ->
                if (!ruleExists(con, Rc.RULE_ESTAB)) {
                    con.cmd(
                        "/ip/firewall/filter/add chain=forward " +
                            "connection-state=established,related action=accept comment=${Rc.RULE_ESTAB}"
                    )
                }
                if (!ruleExists(con, Rc.RULE_ALLOW)) {
                    con.cmd(
                        "/ip/firewall/filter/add chain=forward " +
                            "src-address-list=${Rc.LIST_ACTIVE} action=accept comment=${Rc.RULE_ALLOW}"
                    )
                }
                if (!ruleExists(con, Rc.RULE_DROP)) {
                    con.cmd(
                        "/ip/firewall/filter/add chain=forward " +
                            "in-interface=${config.lanInterface} action=drop comment=${Rc.RULE_DROP}"
                    )
                }
                Unit
            }
        }

    private fun ruleExists(con: ApiConnection, comment: String): Boolean =
        con.cmd("/ip/firewall/filter/print where comment=$comment return .id").isNotEmpty()

    override suspend fun registerDevice(config: RouterConfig, device: DeviceEntity): RouterResult<Unit> =
        withContext(Dispatchers.IO) {
            withConn(config) { con ->
                val c = Rc.commentFor(device.id)
                con.removeByComment("/ip/firewall/address-list", c)
                con.removeByComment("/ip/arp", c)
                con.removeByComment("/ip/dhcp-server/lease", c)

                runCatching {
                    con.cmd(
                        "/ip/dhcp-server/lease/add address=${device.ip} " +
                            "mac-address=${device.mac} comment=$c"
                    )
                }
                con.cmd(
                    "/ip/arp/add address=${device.ip} mac-address=${device.mac} " +
                        "interface=${config.lanInterface} comment=$c"
                )
                addToActive(con, device)
                Unit
            }
        }

    private fun addToActive(con: ApiConnection, device: DeviceEntity) {
        val c = Rc.commentFor(device.id)
        con.removeByComment("/ip/firewall/address-list", c)
        if (device.unlimited || device.expiresAtUtc == null) {
            con.cmd(
                "/ip/firewall/address-list/add list=${Rc.LIST_ACTIVE} " +
                    "address=${device.ip} comment=$c"
            )
        } else {
            val remainingSec = (device.expiresAtUtc - System.currentTimeMillis()) / 1000
            if (remainingSec > 0) {
                con.cmd(
                    "/ip/firewall/address-list/add list=${Rc.LIST_ACTIVE} " +
                        "address=${device.ip} timeout=${Rc.formatDuration(remainingSec)} comment=$c"
                )
            }
        }
    }

    override suspend fun renewDevice(config: RouterConfig, device: DeviceEntity): RouterResult<Unit> =
        withContext(Dispatchers.IO) {
            withConn(config) { con -> addToActive(con, device) }
        }

    override suspend fun cutNow(config: RouterConfig, device: DeviceEntity): RouterResult<Unit> =
        withContext(Dispatchers.IO) {
            withConn(config) { con ->
                con.removeByComment("/ip/firewall/address-list", Rc.commentFor(device.id))
            }
        }

    override suspend fun reactivate(config: RouterConfig, device: DeviceEntity): RouterResult<Unit> =
        withContext(Dispatchers.IO) {
            withConn(config) { con -> addToActive(con, device) }
        }

    override suspend fun removeDevice(config: RouterConfig, device: DeviceEntity): RouterResult<Unit> =
        withContext(Dispatchers.IO) {
            withConn(config) { con ->
                val c = Rc.commentFor(device.id)
                con.removeByComment("/ip/firewall/address-list", c)
                con.removeByComment("/ip/arp", c)
                con.removeByComment("/ip/dhcp-server/lease", c)
            }
        }

    override suspend fun fillBlackhole(
        config: RouterConfig,
        allIps: List<String>,
        registeredIps: Set<String>,
    ): RouterResult<Int> = withContext(Dispatchers.IO) {
        withConn(config) { con ->
            con.removeByComment("/ip/dhcp-server/lease", Rc.COMMENT_BLACKHOLE)
            var count = 0
            for (ip in allIps) {
                if (ip in registeredIps) continue
                runCatching {
                    con.cmd(
                        "/ip/dhcp-server/lease/add address=$ip " +
                            "mac-address=${Rc.dummyMacFor(ip)} comment=${Rc.COMMENT_BLACKHOLE}"
                    )
                    count++
                }
            }
            count
        }
    }

    override suspend fun scanHosts(config: RouterConfig): RouterResult<List<LiveHost>> =
        withContext(Dispatchers.IO) {
            withConn(config) { con ->
                val byIp = LinkedHashMap<String, LiveHost>()
                con.cmd("/ip/arp/print").forEach { r ->
                    val ip = r["address"] ?: return@forEach
                    val mac = r["mac-address"] ?: return@forEach
                    val comment = r["comment"].orEmpty()
                    byIp[ip] = LiveHost(
                        ip = ip,
                        mac = mac,
                        hostname = null,
                        registered = comment.startsWith(Rc.COMMENT_PREFIX) &&
                            comment != Rc.COMMENT_BLACKHOLE,
                    )
                }
                con.cmd("/ip/dhcp-server/lease/print").forEach { r ->
                    val ip = r["address"] ?: return@forEach
                    val host = r["host-name"]
                    val comment = r["comment"].orEmpty()
                    if (comment == Rc.COMMENT_BLACKHOLE) return@forEach
                    val existing = byIp[ip]
                    if (existing != null) {
                        byIp[ip] = existing.copy(hostname = host ?: existing.hostname)
                    } else {
                        byIp[ip] = LiveHost(
                            ip = ip,
                            mac = r["mac-address"].orEmpty(),
                            hostname = host,
                            registered = comment.startsWith(Rc.COMMENT_PREFIX),
                        )
                    }
                }
                byIp.values.sortedBy { host ->
                    host.ip.substringAfterLast('.').toIntOrNull() ?: 0
                }
            }
        }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 8000
    }
}
