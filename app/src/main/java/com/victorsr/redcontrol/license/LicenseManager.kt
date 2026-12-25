package com.victorsr.redcontrol.license

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.OffsetDateTime
import java.util.UUID

/**
 * Maneja la licencia de la app contra el backend de RedControl:
 * demo de 15 dias, validacion al abrir y activacion de un plan Pro con su llave.
 * La direccion del servidor es editable desde la app (sin recompilar).
 */
class LicenseManager(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("redcontrol_license", Context.MODE_PRIVATE)

    /** ID unico de este equipo (se crea una vez y se conserva). */
    fun deviceId(): String {
        var id = prefs.getString("device_id", null)
        if (id == null) {
            id = "rc-" + UUID.randomUUID().toString()
            prefs.edit().putString("device_id", id).apply()
        }
        return id
    }

    data class Estado(
        val valida: Boolean,
        val plan: String?,
        val planNombre: String?,
        val diasRestantes: Int,
        val mensaje: String? = null,
    )

    private fun guardar(key: String?, expiraEpoch: Long, plan: String?, planNombre: String?) {
        prefs.edit().apply {
            if (key != null) putString("key", key)
            putLong("expira", expiraEpoch)
            putString("plan", plan)
            putString("plan_nombre", planNombre)
        }.apply()
    }

    fun keyGuardada(): String? = prefs.getString("key", null)

    /** Direccion del servidor (editable desde la app, sin recompilar). */
    fun baseUrl(): String = prefs.getString("base_url", null) ?: DEFAULT_BASE_URL

    fun setBaseUrl(url: String) {
        val limpio = url.trim().trimEnd('/')
        if (limpio.isNotBlank()) prefs.edit().putString("base_url", limpio).apply()
    }

    /** Chequeo local rapido (para abrir la app sin consultar al servidor). */
    fun esValidaEnCache(): Boolean {
        val expira = prefs.getLong("expira", 0)
        return expira > System.currentTimeMillis()
    }

    fun estadoEnCache(): Estado {
        val expira = prefs.getLong("expira", 0)
        val dias = ((expira - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0).toInt()
        return Estado(
            valida = expira > System.currentTimeMillis(),
            plan = prefs.getString("plan", null),
            planNombre = prefs.getString("plan_nombre", null),
            diasRestantes = dias,
        )
    }

    suspend fun pedirDemo(nombre: String?): Result<Estado> =
        post("/demo", JSONObject().apply {
            put("device_id", deviceId())
            if (!nombre.isNullOrBlank()) put("nombre", nombre)
        })

    suspend fun validar(): Result<Estado> {
        val key = keyGuardada() ?: return Result.failure(Exception("No hay licencia guardada"))
        return post("/validate", JSONObject().apply {
            put("key", key)
            put("device_id", deviceId())
        })
    }

    suspend fun activar(key: String): Result<Estado> =
        post("/activate", JSONObject().apply {
            put("key", key.trim())
            put("device_id", deviceId())
        })

    private suspend fun post(ruta: String, cuerpo: JSONObject): Result<Estado> =
        withContext(Dispatchers.IO) {
            try {
                val con = (URL(baseUrl() + ruta).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 8000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "application/json")
                }
                con.outputStream.use { it.write(cuerpo.toString().toByteArray()) }

                val codigo = con.responseCode
                val texto = (if (codigo in 200..299) con.inputStream else con.errorStream)
                    ?.bufferedReader()?.readText().orEmpty()
                con.disconnect()

                val json = if (texto.isBlank()) JSONObject() else JSONObject(texto)
                val lic = json.optJSONObject("licencia") ?: json
                val estado = parsear(lic, json.optString("mensaje", null), json.optString("key", null))
                Result.success(estado)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun parsear(lic: JSONObject, mensaje: String?, key: String?): Estado {
        val expiraIso = lic.optString("expira", "")
        val expiraEpoch = runCatching {
            if (expiraIso.isBlank()) 0L
            else OffsetDateTime.parse(expiraIso).toInstant().toEpochMilli()
        }.getOrDefault(0L)
        val plan = lic.optString("plan", null)
        val planNombre = lic.optString("plan_nombre", plan)
        val valida = lic.optBoolean("valida", false)

        if (expiraEpoch > 0) guardar(key, expiraEpoch, plan, planNombre)

        val dias = lic.optInt(
            "dias_restantes",
            ((expiraEpoch - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0).toInt()
        )
        return Estado(valida, plan, planNombre, dias, mensaje)
    }

    companion object {
        // Valor inicial. Se puede cambiar desde la app (campo "Direccion del servidor").
        // Pruebas en Laragon:  php artisan serve --host=0.0.0.0 --port=8000
        const val DEFAULT_BASE_URL = "http://192.168.1.100:8000/api"
    }
}
