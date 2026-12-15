package com.example.aulaverde.sync

import android.content.Context
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

object SyncManager {

    private fun nombreTrabajo(cuentaId: Int) =
        "sincronizacion_cursos_$cuentaId"

    fun programarSincronizacion(context: Context, cuentaId: Int) {
        val restricciones = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val solicitud = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(restricciones)
            .setInputData(workDataOf("cuentaId" to cuentaId))
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                30,
                TimeUnit.SECONDS
            )
            .build()

        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(
                nombreTrabajo(cuentaId),
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                solicitud
            )
    }

    fun cancelarSincronizacion(context: Context, cuentaId: Int) {
        WorkManager.getInstance(context.applicationContext)
            .cancelUniqueWork(nombreTrabajo(cuentaId))
    }

    suspend fun estaSincronizando(
        context: Context,
        cuentaId: Int
    ): Boolean = withContext(Dispatchers.IO) {

        WorkManager.getInstance(context.applicationContext)
            .getWorkInfosForUniqueWork(nombreTrabajo(cuentaId))
            .get()
            .any { it.state == WorkInfo.State.RUNNING }
    }

    suspend fun tieneTrabajoPendiente(
        context: Context,
        cuentaId: Int
    ): Boolean = withContext(Dispatchers.IO) {

        WorkManager.getInstance(context.applicationContext)
            .getWorkInfosForUniqueWork(nombreTrabajo(cuentaId))
            .get()
            .any { !it.state.isFinished }
    }
}