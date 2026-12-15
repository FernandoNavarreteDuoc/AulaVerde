package com.example.aulaverde.sync

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.example.aulaverde.api.RetrofitClient
import com.example.aulaverde.data.MatriculaDTO
import com.example.aulaverde.local.database.AulaVerdeDatabase
import com.example.aulaverde.local.entity.MatriculaEntity
import com.example.aulaverde.session.SessionManager
import kotlinx.coroutines.CancellationException
import java.io.IOException

class MatriculaSync(context: Context) {

    private val database = AulaVerdeDatabase.obtenerInstancia(context)
    private val dao = database.matriculaDao()
    private val cursoDao = database.cursoDao()
    private val calificacionDao = database.calificacionDao()
    private val api = RetrofitClient.apiSinReintentos
    private val sessionManager = SessionManager(context)

    companion object {
        private const val TAG = "AulaVerdeMatriculaSync"
    }

    enum class EstadoSync {
        COMPLETADO,
        REINTENTAR,
        SESION_INVALIDA,
        OMITIR
    }

    suspend fun sincronizar(
        cuentaId: Int,
        token: String
    ): EstadoSync {

        var requiereReintento = false

        for (pendiente in dao.obtenerPendientes(cuentaId)) {

            val sesion = sessionManager.obtenerSesion()
                ?: return EstadoSync.SESION_INVALIDA

            if (
                sesion.usuario.id != cuentaId ||
                sesion.token != token ||
                sesion.usuario.rol.nombre !in
                listOf("DOCENTE", "INSTRUCTOR")
            ) return EstadoSync.SESION_INVALIDA

            val actual = dao.buscarPorIdLocal(
                pendiente.idLocal, cuentaId
            ) ?: continue

            if (actual.sincronizado) continue

            val resultado = when (actual.operacionPendiente) {

                "CREAR" -> sincronizarCreacion(
                    "Bearer $token", actual
                )

                "ACTIVAR", "DESACTIVAR" -> sincronizarEstado(
                    "Bearer $token", actual
                )

                else -> EstadoSync.OMITIR
            }

            when (resultado) {
                EstadoSync.REINTENTAR ->
                    requiereReintento = true

                EstadoSync.SESION_INVALIDA ->
                    return EstadoSync.SESION_INVALIDA

                else -> Unit
            }
        }

        return if (requiereReintento)
            EstadoSync.REINTENTAR
        else EstadoSync.COMPLETADO
    }

    // Crear matrícula

    private suspend fun sincronizarCreacion(
        token: String,
        matricula: MatriculaEntity
    ): EstadoSync {

        val curso = cursoDao.buscarPorIdLocal(
            matricula.cursoIdLocal,
            matricula.cuentaId
        ) ?: return EstadoSync.OMITIR

        if (curso.activo == false)
            return EstadoSync.OMITIR

        if (curso.operacionPendiente == "REVISAR_CREACION")
            return EstadoSync.OMITIR

        val cursoId = curso.idRemoto
            ?: return EstadoSync.REINTENTAR

        val reservado = database.withTransaction {

            val actual = dao.buscarPorIdLocal(
                matricula.idLocal,
                matricula.cuentaId
            )

            val cursoActual = cursoDao.buscarPorIdLocal(
                matricula.cursoIdLocal,
                matricula.cuentaId
            )

            if (
                actual != matricula ||
                cursoActual == null ||
                cursoActual.idRemoto != cursoId ||
                cursoActual.activo == false
            ) {
                false
            } else {
                dao.marcarCreacionParaRevision(
                    matricula.idLocal,
                    matricula.cuentaId
                ) == 1
            }
        }

        if (!reservado) return EstadoSync.REINTENTAR

        try {

            val respuesta = api.crearMatricula(
                token,
                MatriculaDTO(
                    id = null,
                    fechaMatricula = matricula.fechaMatricula,
                    activo = true,
                    estudianteId = matricula.estudianteId,
                    cursoId = cursoId
                )
            )

            if (respuesta.isSuccessful) {

                val remoto = respuesta.body()
                    ?: return EstadoSync.OMITIR

                return if (
                    guardarSincronizada(
                        matricula, remoto, cursoId
                    )
                ) EstadoSync.COMPLETADO
                else EstadoSync.OMITIR
            }

            if (respuesta.code() in listOf(401, 403)) {

                restaurarCreacion(matricula)

                return EstadoSync.SESION_INVALIDA
            }

            Log.w(
                TAG,
                "Matrícula en revisión: ${respuesta.code()}"
            )

            return EstadoSync.OMITIR

        } catch (e: CancellationException) {
            throw e

        } catch (e: IOException) {

            Log.w(TAG, "Creación no confirmada", e)

            return EstadoSync.OMITIR
        }
    }

    private suspend fun restaurarCreacion(
        matricula: MatriculaEntity
    ) {

        database.withTransaction {

            val actual = dao.buscarPorIdLocal(
                matricula.idLocal,
                matricula.cuentaId
            )

            if (
                actual == matricula.copy(
                    operacionPendiente = "REVISAR_CREACION"
                )
            ) {
                dao.actualizarMatricula(matricula)
            }
        }
    }

    // Activar o desactivar matrícula

    private suspend fun sincronizarEstado(
        token: String,
        matricula: MatriculaEntity
    ): EstadoSync {

        val idRemoto = matricula.idRemoto
            ?: return EstadoSync.OMITIR

        val activar = matricula.operacionPendiente == "ACTIVAR"

        if (activar) {

            val curso = cursoDao.buscarPorIdLocal(
                matricula.cursoIdLocal,
                matricula.cuentaId
            ) ?: return EstadoSync.OMITIR

            if (curso.activo == false)
                return EstadoSync.OMITIR

        } else {

            val calificaciones = calificacionDao.listarPorMatricula(
                matricula.cuentaId,
                matricula.idLocal
            )

            if (calificaciones.isNotEmpty()) {

                Log.w(
                    TAG,
                    "No se puede desactivar una matrícula con calificaciones"
                )

                return EstadoSync.OMITIR
            }
        }

        val respuesta = if (activar) {
            api.activarMatricula(token, idRemoto)
        } else {
            api.desactivarMatricula(token, idRemoto)
        }

        if (!respuesta.isSuccessful)
            return evaluarRespuesta(respuesta.code())

        return database.withTransaction {

            val actual = dao.buscarPorIdLocal(
                matricula.idLocal,
                matricula.cuentaId
            )

            if (actual == matricula) {

                dao.actualizarMatricula(
                    matricula.copy(
                        activo = activar,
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

    // Guardar identificador remoto

    private suspend fun guardarSincronizada(
        local: MatriculaEntity,
        remoto: MatriculaDTO,
        cursoId: Int
    ): Boolean {

        val idRemoto = remoto.id ?: return false

        if (
            idRemoto <= 0 ||
            remoto.estudianteId != local.estudianteId ||
            remoto.cursoId != cursoId
        ) return false

        return database.withTransaction {

            val actual = dao.buscarPorIdLocal(
                local.idLocal,
                local.cuentaId
            ) ?: return@withTransaction false

            if (
                actual != local.copy(
                    operacionPendiente = "REVISAR_CREACION"
                )
            ) return@withTransaction false

            val existente = dao.buscarPorIdRemoto(
                idRemoto,
                local.cuentaId
            )

            if (
                existente != null &&
                existente.idLocal != local.idLocal
            ) return@withTransaction false

            dao.actualizarMatricula(
                actual.copy(
                    idRemoto = idRemoto,
                    fechaMatricula = remoto.fechaMatricula
                        ?: local.fechaMatricula,
                    activo = remoto.activo ?: true,
                    sincronizado = true,
                    operacionPendiente = null
                )
            )

            true
        }
    }

    private fun evaluarRespuesta(codigo: Int) =
        when (codigo) {
            401, 403 -> EstadoSync.SESION_INVALIDA
            408, 429, in 500..599 -> EstadoSync.REINTENTAR
            else -> EstadoSync.OMITIR
        }
}