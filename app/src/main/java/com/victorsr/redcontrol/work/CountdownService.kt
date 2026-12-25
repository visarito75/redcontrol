package com.victorsr.redcontrol.work

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.victorsr.redcontrol.R
import com.victorsr.redcontrol.RedControlApp
import com.victorsr.redcontrol.data.local.DeviceEntity
import com.victorsr.redcontrol.data.local.DeviceState
import com.victorsr.redcontrol.data.local.remainingMillis
import com.victorsr.redcontrol.data.local.stateAt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/**
 * Servicio en primer plano: mantiene viva la cuenta regresiva y las
 * notificaciones de "por vencer" mientras la app no esté en pantalla.
 * Es respaldo/aviso; el corte real lo hace el router por sí solo.
 */
class CountdownService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loop: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIF_ID, buildNotification("Vigilando la red…"))
        if (loop == null) loop = scope.launch { watch() }
        return START_STICKY
    }

    private suspend fun watch() {
        val repo = (applicationContext as RedControlApp).repository
        val dao = repoDao()
        while (scope.isActive) {
            val devices = dao.getAll()
            val now = System.currentTimeMillis()
            val timed = devices.filter { !it.unlimited && it.expiresAtUtc != null && !it.blocked }
            val next = timed.minByOrNull { it.remainingMillis(now) }
            val activos = devices.count { it.stateAt(now) == DeviceState.ACTIVO }
            val porVencer = devices.count { it.stateAt(now) == DeviceState.POR_VENCER }

            val text = buildString {
                append("$activos activos")
                if (porVencer > 0) append(" · $porVencer por vencer")
                next?.let { append(" · próximo corte: ${format(it.remainingMillis(now))}") }
            }
            notify(buildNotification(text))
            delay(REFRESH_MS)
        }
    }

    private fun repoDao() =
        com.victorsr.redcontrol.data.local.AppDatabase.get(this).deviceDao()

    private fun buildNotification(text: String): Notification =
        NotificationCompat.Builder(this, RedControlApp.CHANNEL_ID)
            .setContentTitle("RedControl")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

    private fun notify(n: Notification) {
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        mgr.notify(NOTIF_ID, n)
    }

    private fun format(ms: Long): String {
        if (ms == Long.MAX_VALUE) return "—"
        val h = TimeUnit.MILLISECONDS.toHours(ms)
        val m = TimeUnit.MILLISECONDS.toMinutes(ms) % 60
        val s = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
        return when {
            h > 0 -> "%dh %02dm".format(h, m)
            m > 0 -> "%dm %02ds".format(m, s)
            else -> "%ds".format(s)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NOTIF_ID = 1001
        private val REFRESH_MS = TimeUnit.SECONDS.toMillis(30)

        fun start(context: Context) {
            val i = Intent(context, CountdownService::class.java)
            context.startForegroundService(i)
        }
    }
}
