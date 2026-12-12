
package com.example.aulaverde.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

object SyncManager {

    private fun nombreTrabajo(cuentaId: Int): String {

        return "sincronizacion_cursos_$cuentaId"
    }

    fun programarSincronizacion(
        context: Context,
        cuentaId: Int
    ) {

        val restricciones = Constraints.Builder()
            .setRequiredNetworkType(
                NetworkType.CONNECTED
            )
            .build()

        val solicitud =
            OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(restricciones)
                .setInputData(
                    workDataOf(
                        "cuentaId" to cuentaId
                    )
                )
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    30,
                    TimeUnit.SECONDS
                )
                .build()

        WorkManager
            .getInstance(context.applicationContext)
            .enqueueUniqueWork(
                nombreTrabajo(cuentaId),
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                solicitud
            )
    }

    fun cancelarSincronizacion(
        context: Context,
        cuentaId: Int
    ) {

        WorkManager
            .getInstance(context.applicationContext)
            .cancelUniqueWork(
                nombreTrabajo(cuentaId)
            )
    }
}
