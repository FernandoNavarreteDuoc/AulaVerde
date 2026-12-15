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
import com.example.aulaverde.repository.ProteccionDependencias
import com.example.aulaverde.session.SessionManager
import kotlinx.coroutines.CancellationException
import java.io.IOException

class SyncWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    private val database = AulaVerdeDatabase.obtenerInstancia(context)
    private val cursoDao = database.cursoDao()
    private val matriculaDao = database.matriculaDao()
    private val evaluacionDao = database.evaluacionDao()

    private val rubricaSync = RubricaSync(context)
    private val matriculaSync = MatriculaSync(context)
    private val evaluacionCalificacionSync =
        EvaluacionCalificacionSync(context)

    private val proteccion = ProteccionDependencias(context)
    private val sessionManager = SessionManager(context)
    private val api = RetrofitClient.apiSinReintentos

    companion object {
        private const val TAG = "AulaVerdeSync"
    }

    override suspend fun doWork(): Result {

        val cuentaId = inputData.getInt("cuentaId", -1)

        if (cuentaId <= 0) return Result.failure()

        try {

            val sesion = sessionManager.obtenerSesion()
                ?: return Result.success()

            if (!sesionValida(cuentaId, sesion.token))
                return Result.success()

            val token = "Bearer ${sesion.token}"
            var requiereReintento = false

            // 1. CURSOS

            for (curso in cursoDao.obtenerPendientes(cuentaId)) {

                if (isStopped) return Result.retry()

                if (!sesionValida(cuentaId, sesion.token))
                    return Result.success()

                val actual = cursoDao.buscarPorIdLocal(
                    curso.idLocal, cuentaId
                ) ?: continue

                if (actual.sincronizado) continue

                val resultado = when (actual.operacionPendiente) {

                    "CREAR" ->
                        sincronizarCreacion(token, actual)

                    "ACTUALIZAR" ->
                        sincronizarActualizacion(token, actual)

                    "DESACTIVAR" ->
                        sincronizarDesactivacion(token, actual)

                    else -> EstadoSync.OMITIR
                }

                when (resultado) {
                    EstadoSync.REINTENTAR ->
                        requiereReintento = true

                    EstadoSync.SESION_INVALIDA ->
                        return Result.success()

                    else -> Unit
                }
            }

            // 2. RÚBRICAS

            if (isStopped) return Result.retry()

            if (!sesionValida(cuentaId, sesion.token))
                return Result.success()

            when (
                rubricaSync.sincronizar(cuentaId, sesion.token)
            ) {
                RubricaSync.EstadoSync.REINTENTAR ->
                    requiereReintento = true

                RubricaSync.EstadoSync.SESION_INVALIDA ->
                    return Result.success()

                else -> Unit
            }

            // 3. MATRÍCULAS

            if (isStopped) return Result.retry()

            if (!sesionValida(cuentaId, sesion.token))
                return Result.success()

            when (
                matriculaSync.sincronizar(cuentaId, sesion.token)
            ) {
                MatriculaSync.EstadoSync.REINTENTAR ->
                    requiereReintento = true

                MatriculaSync.EstadoSync.SESION_INVALIDA ->
                    return Result.success()

                else -> Unit
            }

            // 4 Y 5. EVALUACIONES Y CALIFICACIONES

            if (isStopped) return Result.retry()

            if (!sesionValida(cuentaId, sesion.token))
                return Result.success()

            when (
                evaluacionCalificacionSync.sincronizar(
                    cuentaId,
                    sesion.token
                )
            ) {
                EvaluacionCalificacionSync.EstadoSync.REINTENTAR ->
                    requiereReintento = true

                EvaluacionCalificacionSync.EstadoSync.SESION_INVALIDA ->
                    return Result.success()

                else -> Unit
            }

            return if (requiereReintento)
                Result.retry()
            else
                Result.success()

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

    // VALIDAR SESIÓN

    private suspend fun sesionValida(
        cuentaId: Int,
        token: String
    ): Boolean {

        val sesion = sessionManager.obtenerSesion()
            ?: return false

        return sesion.usuario.id == cuentaId &&
                sesion.token == token &&
                sesion.usuario.rol.nombre in
                listOf("DOCENTE", "INSTRUCTOR")
    }

    // CREAR CURSO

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
                actual.sincronizado ||
                actual.idRemoto != null ||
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

        if (!reservado) return EstadoSync.REINTENTAR

        try {

            val respuesta = api.crearCurso(
                token,
                curso.cuentaId,
                convertirDTO(curso)
            )

            if (respuesta.isSuccessful) {

                val remoto = respuesta.body()
                    ?: return EstadoSync.OMITIR

                val guardado = guardarSincronizado(
                    curso.copy(
                        operacionPendiente = "REVISAR_CREACION"
                    ),
                    remoto
                )

                return if (guardado) {

                    Log.d(TAG, "Curso creado: ${remoto.id}")
                    EstadoSync.COMPLETADO

                } else {
                    EstadoSync.OMITIR
                }
            }

            if (respuesta.code() in listOf(401, 403)) {

                restaurarCreacion(curso)

                return EstadoSync.SESION_INVALIDA
            }

            Log.w(TAG, "Creación pendiente de revisión")

            return EstadoSync.OMITIR

        } catch (e: CancellationException) {
            throw e

        } catch (e: IOException) {

            Log.w(TAG, "No se pudo confirmar la creación", e)

            return EstadoSync.OMITIR
        }
    }

    private suspend fun restaurarCreacion(curso: CursoEntity) {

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

    // ACTUALIZAR CURSO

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

            return if (guardarSincronizado(curso, remoto))
                EstadoSync.COMPLETADO
            else
                EstadoSync.REINTENTAR
        }

        return evaluarRespuesta(respuesta.code())
    }

    // DESACTIVAR CURSO

    private suspend fun sincronizarDesactivacion(
        token: String,
        curso: CursoEntity
    ): EstadoSync {

        val idRemoto = curso.idRemoto
            ?: return EstadoSync.OMITIR

        val matriculas = matriculaDao.listarMatriculasPorCurso(
            curso.cuentaId,
            curso.idLocal
        )

        val evaluaciones = evaluacionDao.listarPorCurso(
            curso.cuentaId,
            curso.idLocal
        )

        if (matriculas.any { it.activo != false }) {

            Log.w(TAG, "El curso tiene matrículas activas")

            return EstadoSync.OMITIR
        }

        if (evaluaciones.any { it.activo != false }) {

            Log.w(TAG, "El curso tiene evaluaciones activas")

            return EstadoSync.OMITIR
        }

        if (
            matriculas.any { !it.sincronizado } ||
            evaluaciones.any { !it.sincronizado }
        ) {
            return EstadoSync.REINTENTAR
        }

        val respuesta = api.desactivarCurso(token, idRemoto)

        if (!respuesta.isSuccessful)
            return evaluarRespuesta(respuesta.code())

        return database.withTransaction {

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

                EstadoSync.COMPLETADO

            } else {
                EstadoSync.REINTENTAR
            }
        }
    }

    // GUARDAR RESPUESTA DEL BACKEND

    private suspend fun guardarSincronizado(
        local: CursoEntity,
        remoto: CursoDTO
    ): Boolean {

        val idRemoto = remoto.id ?: return false

        if (idRemoto <= 0) return false

        if (
            local.idRemoto != null &&
            local.idRemoto != idRemoto
        ) return false

        return database.withTransaction {

            val actual = cursoDao.buscarPorIdLocal(
                local.idLocal,
                local.cuentaId
            ) ?: return@withTransaction false

            if (actual != local)
                return@withTransaction false

            val existente = cursoDao.buscarPorIdRemoto(
                idRemoto,
                local.cuentaId
            )

            if (
                existente != null &&
                existente.idLocal != local.idLocal
            ) {

                if (!existente.sincronizado)
                    return@withTransaction false

                // Proteger matrículas y evaluaciones asociadas.

                if (
                    proteccion.cursoTieneDependencias(
                        local.cuentaId,
                        existente.idLocal
                    )
                ) {

                    Log.w(
                        TAG,
                        "Curso duplicado con dependencias asociadas"
                    )

                    return@withTransaction false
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
                    usuarioId = remoto.usuarioId ?: local.cuentaId,
                    sincronizado = true,
                    operacionPendiente = null
                )
            )

            true
        }
    }

    // FUNCIONES AUXILIARES

    private fun convertirDTO(curso: CursoEntity) = CursoDTO(
        id = curso.idRemoto,
        nombre = curso.nombre,
        descripcion = curso.descripcion,
        fechaCreacion = curso.fechaCreacion,
        activo = curso.activo,
        usuarioId = curso.usuarioId
    )

    private fun evaluarRespuesta(codigo: Int) =
        when (codigo) {
            401, 403 -> EstadoSync.SESION_INVALIDA
            408, 429, in 500..599 -> EstadoSync.REINTENTAR
            else -> EstadoSync.OMITIR
        }

    private enum class EstadoSync {
        COMPLETADO,
        REINTENTAR,
        SESION_INVALIDA,
        OMITIR
    }
}