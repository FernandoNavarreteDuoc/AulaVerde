package com.example.aulaverde.sync

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.aulaverde.api.RetrofitClient
import com.example.aulaverde.data.CursoDTO
import com.example.aulaverde.local.database.AulaVerdeDatabase
import com.example.aulaverde.local.entity.CursoEntity
import com.example.aulaverde.session.SessionManager
import kotlinx.coroutines.CancellationException
import java.io.IOException

class SyncWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    private val database =
        AulaVerdeDatabase.obtenerInstancia(context)

    private val cursoDao = database.cursoDao()

    private val rubricaSync = RubricaSync(context)

    private val sessionManager =
        SessionManager(context)

    private val api = RetrofitClient.apiSinReintentos

    companion object {
        private const val TAG = "AulaVerdeSync"
    }

    override suspend fun doWork(): Result {

        val cuentaId = inputData.getInt("cuentaId", -1)

        if (cuentaId <= 0) {
            return Result.failure()
        }

        try {

            val sesion = sessionManager.obtenerSesion()
                ?: return Result.success()

            if (sesion.usuario.id != cuentaId) {
                return Result.success()
            }

            if (
                sesion.usuario.rol.nombre !in
                listOf("DOCENTE", "INSTRUCTOR")
            ) {
                return Result.success()
            }

            val token = "Bearer ${sesion.token}"

            val pendientes =
                cursoDao.obtenerPendientes(cuentaId)

            var requiereReintento = false

            // ========================================
            // SINCRONIZAR CURSOS
            // ========================================

            for (curso in pendientes) {

                if (isStopped) {
                    return Result.retry()
                }

                val sesionActual =
                    sessionManager.obtenerSesion()
                        ?: return Result.success()

                if (
                    sesionActual.usuario.id != cuentaId ||
                    sesionActual.token != sesion.token
                ) {
                    return Result.success()
                }

                val actual = cursoDao.buscarPorIdLocal(
                    curso.idLocal,
                    cuentaId
                ) ?: continue

                if (actual.sincronizado) continue

                val resultado = when (
                    actual.operacionPendiente
                ) {

                    "CREAR" -> sincronizarCreacion(
                        token,
                        actual
                    )

                    "ACTUALIZAR" -> sincronizarActualizacion(
                        token,
                        actual
                    )

                    "DESACTIVAR" -> sincronizarDesactivacion(
                        token,
                        actual
                    )

                    else -> EstadoSync.OMITIR
                }

                when (resultado) {

                    EstadoSync.REINTENTAR -> {
                        requiereReintento = true
                    }

                    EstadoSync.SESION_INVALIDA -> {
                        return Result.success()
                    }

                    else -> Unit
                }
            }

            // ========================================
            // SINCRONIZAR RÚBRICAS
            // ========================================

            if (isStopped) {
                return Result.retry()
            }

            val resultadoRubricas = rubricaSync.sincronizar(
                cuentaId,
                sesion.token
            )

            when (resultadoRubricas) {

                RubricaSync.EstadoSync.REINTENTAR -> {
                    requiereReintento = true
                }

                RubricaSync.EstadoSync.SESION_INVALIDA -> {
                    return Result.success()
                }

                else -> Unit
            }

            return if (requiereReintento) {
                Result.retry()
            } else {
                Result.success()
            }

        } catch (e: CancellationException) {

            throw e

        } catch (e: IOException) {

            Log.e(TAG, "Error de conexión", e)

            return Result.retry()

        } catch (e: Exception) {

            Log.e(TAG, "Error de sincronización", e)

            return Result.failure()
        }
    }

    // ========================================
    // CREAR CURSO
    // ========================================

    private suspend fun sincronizarCreacion(
        token: String,
        curso: CursoEntity
    ): EstadoSync {

        val reservado = database.withTransaction {

            val actual = cursoDao.buscarPorIdLocal(
                curso.idLocal,
                curso.cuentaId
            )

            if (
                actual == null ||
                actual != curso ||
                actual.operacionPendiente != "CREAR"
            ) {

                false

            } else {

                cursoDao.actualizarCurso(
                    actual.copy(
                        operacionPendiente = "REVISAR_CREACION"
                    )
                )

                true
            }
        }

        if (!reservado) {
            return EstadoSync.REINTENTAR
        }

        try {

            val respuesta = api.crearCurso(
                token,
                curso.cuentaId,
                convertirDTO(curso)
            )

            if (respuesta.isSuccessful) {

                val remoto = respuesta.body()

                if (remoto?.id == null) {
                    return EstadoSync.OMITIR
                }

                guardarSincronizado(
                    curso.copy(
                        operacionPendiente = "REVISAR_CREACION"
                    ),
                    remoto
                )

                Log.d(TAG, "Curso creado: ${remoto.id}")

                return EstadoSync.COMPLETADO
            }

            if (
                respuesta.code() == 401 ||
                respuesta.code() == 403
            ) {

                restaurarCreacion(curso)

                return EstadoSync.SESION_INVALIDA
            }

            Log.w(TAG, "Creación pendiente de revisión")

            return EstadoSync.OMITIR

        } catch (e: CancellationException) {

            throw e

        } catch (e: IOException) {

            Log.w(
                TAG,
                "No se pudo confirmar la creación",
                e
            )

            // No repetir automáticamente el POST.
            // El servidor podría haber guardado el curso.

            return EstadoSync.OMITIR
        }
    }

    private suspend fun restaurarCreacion(
        curso: CursoEntity
    ) {

        database.withTransaction {

            val actual = cursoDao.buscarPorIdLocal(
                curso.idLocal,
                curso.cuentaId
            )

            if (
                actual == curso.copy(
                    operacionPendiente = "REVISAR_CREACION"
                )
            ) {

                cursoDao.actualizarCurso(curso)
            }
        }
    }

    // ========================================
    // ACTUALIZAR CURSO
    // ========================================

    private suspend fun sincronizarActualizacion(
        token: String,
        curso: CursoEntity
    ): EstadoSync {

        val idRemoto = curso.idRemoto
            ?: return EstadoSync.OMITIR

        val respuesta = api.actualizarCurso(
            token,
            idRemoto,
            convertirDTO(curso)
        )

        if (respuesta.isSuccessful) {

            val remoto = respuesta.body()
                ?: return EstadoSync.REINTENTAR

            guardarSincronizado(curso, remoto)

            return EstadoSync.COMPLETADO
        }

        return evaluarRespuesta(respuesta.code())
    }

    // ========================================
    // DESACTIVAR CURSO
    // ========================================

    private suspend fun sincronizarDesactivacion(
        token: String,
        curso: CursoEntity
    ): EstadoSync {

        val idRemoto = curso.idRemoto
            ?: return EstadoSync.OMITIR

        val respuesta = api.desactivarCurso(
            token,
            idRemoto
        )

        if (respuesta.isSuccessful) {

            database.withTransaction {

                val actual = cursoDao.buscarPorIdLocal(
                    curso.idLocal,
                    curso.cuentaId
                )

                if (actual == curso) {

                    cursoDao.actualizarCurso(
                        curso.copy(
                            activo = false,
                            sincronizado = true,
                            operacionPendiente = null
                        )
                    )
                }
            }

            return EstadoSync.COMPLETADO
        }

        return evaluarRespuesta(respuesta.code())
    }

    // ========================================
    // GUARDAR RESPUESTA DEL BACKEND
    // ========================================

    private suspend fun guardarSincronizado(
        local: CursoEntity,
        remoto: CursoDTO
    ) {

        val idRemoto = remoto.id ?: return

        database.withTransaction {

            val actual = cursoDao.buscarPorIdLocal(
                local.idLocal,
                local.cuentaId
            ) ?: return@withTransaction

            if (actual != local) {
                return@withTransaction
            }

            val existente = cursoDao.buscarPorIdRemoto(
                idRemoto,
                local.cuentaId
            )

            if (
                existente != null &&
                existente.idLocal != local.idLocal
            ) {

                if (!existente.sincronizado) {
                    return@withTransaction
                }

                cursoDao.eliminarCurso(
                    existente.idLocal,
                    local.cuentaId
                )
            }

            cursoDao.actualizarCurso(
                actual.copy(
                    idRemoto = idRemoto,
                    nombre = remoto.nombre,
                    descripcion = remoto.descripcion,
                    fechaCreacion = remoto.fechaCreacion,
                    activo = remoto.activo,
                    usuarioId = remoto.usuarioId
                        ?: local.cuentaId,
                    sincronizado = true,
                    operacionPendiente = null
                )
            )
        }
    }

    // ========================================
    // FUNCIONES AUXILIARES
    // ========================================

    private fun convertirDTO(
        curso: CursoEntity
    ): CursoDTO {

        return CursoDTO(
            id = curso.idRemoto,
            nombre = curso.nombre,
            descripcion = curso.descripcion,
            fechaCreacion = curso.fechaCreacion,
            activo = curso.activo,
            usuarioId = curso.usuarioId
        )
    }

    private fun evaluarRespuesta(
        codigo: Int
    ): EstadoSync {

        return when (codigo) {

            401, 403 ->
                EstadoSync.SESION_INVALIDA

            408, 429 ->
                EstadoSync.REINTENTAR

            in 500..599 ->
                EstadoSync.REINTENTAR

            else ->
                EstadoSync.OMITIR
        }
    }

    private enum class EstadoSync {

        COMPLETADO,
        REINTENTAR,
        SESION_INVALIDA,
        OMITIR
    }
}