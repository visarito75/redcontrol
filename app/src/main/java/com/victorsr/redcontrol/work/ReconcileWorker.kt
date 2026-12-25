package com.victorsr.redcontrol.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.victorsr.redcontrol.RedControlApp
import com.victorsr.redcontrol.router.RouterResult

/**
 * Respaldo de la Capa 2: cada cierto tiempo vuelve a empujar al router lo que
 * debería estar activo. NO dispara el corte (eso lo hace el timeout en el
 * router), solo repara si algo se perdió, por ejemplo tras un reinicio.
 */
class ReconcileWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val repo = (applicationContext as RedControlApp).repository
        if (!repo.isLinked()) return Result.success()
        return when (repo.reconcile()) {
            is RouterResult.Ok -> Result.success()
            is RouterResult.Error -> Result.retry()
        }
    }
}
