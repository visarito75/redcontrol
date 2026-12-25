package com.victorsr.redcontrol

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.victorsr.redcontrol.data.local.AppDatabase
import com.victorsr.redcontrol.data.repo.DeviceRepository
import com.victorsr.redcontrol.data.secure.CredentialStore
import com.victorsr.redcontrol.license.LicenseManager
import com.victorsr.redcontrol.router.mikrotik.MikrotikClient
import com.victorsr.redcontrol.work.ReconcileWorker
import java.util.concurrent.TimeUnit

class RedControlApp : Application() {

    val repository: DeviceRepository by lazy {
        val db = AppDatabase.get(this)
        DeviceRepository(
            dao = db.deviceDao(),
            credentials = CredentialStore(this),
            router = MikrotikClient(),
        )
    }

    val licenseManager: LicenseManager by lazy { LicenseManager(this) }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        scheduleReconcile()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Estado de la red",
            NotificationManager.IMPORTANCE_LOW,
        ).apply { description = "Cuentas regresivas y avisos de vencimiento" }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun scheduleReconcile() {
        val work = PeriodicWorkRequestBuilder<ReconcileWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "rc-reconcile",
            ExistingPeriodicWorkPolicy.KEEP,
            work,
        )
    }

    companion object {
        const val CHANNEL_ID = "redcontrol_estado"
    }
}
