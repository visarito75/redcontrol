package com.victorsr.redcontrol.data.secure

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.victorsr.redcontrol.router.RouterConfig

/**
 * Guarda las credenciales del router CIFRADAS con una llave del Android Keystore.
 * Nada de esto queda en texto plano en el dispositivo.
 */
class CredentialStore(context: Context) {

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs = EncryptedSharedPreferences.create(
        context,
        "router_credentials",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    fun save(config: RouterConfig) {
        prefs.edit()
            .putString("host", config.host)
            .putInt("port", config.port)
            .putString("user", config.user)
            .putString("pass", config.password)
            .putBoolean("useTls", config.useTls)
            .putBoolean("routerOsV7", config.routerOsV7)
            .putString("wanInterface", config.wanInterface)
            .putString("lanInterface", config.lanInterface)
            .apply()
    }

    fun load(): RouterConfig? {
        val host = prefs.getString("host", null) ?: return null
        return RouterConfig(
            host = host,
            port = prefs.getInt("port", 8728),
            user = prefs.getString("user", "") ?: "",
            password = prefs.getString("pass", "") ?: "",
            useTls = prefs.getBoolean("useTls", false),
            routerOsV7 = prefs.getBoolean("routerOsV7", true),
            wanInterface = prefs.getString("wanInterface", "ether1") ?: "ether1",
            lanInterface = prefs.getString("lanInterface", "bridge") ?: "bridge",
        )
    }

    fun isLinked(): Boolean = prefs.contains("host")

    fun clear() = prefs.edit().clear().apply()

    /** PIN de acceso a la app (hash simple; la biometría es la vía principal). */
    fun savePin(pin: String) = prefs.edit().putString("app_pin", pin.hashCode().toString()).apply()
    fun checkPin(pin: String): Boolean = prefs.getString("app_pin", null) == pin.hashCode().toString()
    fun hasPin(): Boolean = prefs.contains("app_pin")
}
