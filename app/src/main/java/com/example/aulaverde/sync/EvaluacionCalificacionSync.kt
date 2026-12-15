package com.example.aulaverde.sync

import android.content.Context
import androidx.room.withTransaction
import com.example.aulaverde.api.RetrofitClient
import com.example.aulaverde.data.*
import com.example.aulaverde.local.database.AulaVerdeDatabase
import com.example.aulaverde.local.entity.EvaluacionEntity
import com.example.aulaverde.local.relation.CalificacionCompleta
import com.example.aulaverde.session.SessionManager
import kotlinx.coroutines.CancellationException
import java.io.IOException

class EvaluacionCalificacionSync(context: Context) {

    private val database =
        AulaVerdeDatabase.obtenerInstancia(context)

    private val evaluacionDao = database.evaluacionDao()
    private val calificacionDao = database.calificacionDao()
    private val cursoDao = database.cursoDao()
    private val rubricaDao = database.rubricaDao()
    private val matriculaDao = database.matriculaDao()

    private val api = RetrofitClient.apiSinReintentos
    private val sessionManager = SessionManager(context)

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

        var reintentar = false

        for (evaluacion in evaluacionDao.obtenerPendientes(cuentaId)) {

            if (!sesionValida(cuentaId, token))
                return EstadoSync.SESION_INVALIDA

            val actual = evaluacionDao.buscarPorIdLocal(
                evaluacion.idLocal,
                cuentaId
            ) ?: continue

            if (actual.sincronizado) continue

            val resultado = when (actual.operacionPendiente) {

                "CREAR" ->
                    sincronizarEvaluacion(token, actual)

                "DESACTIVAR" ->
                    desactivarEvaluacion(token, actual)

                else -> EstadoSync.OMITIR
            }

            when (resultado) {
                EstadoSync.REINTENTAR -> reintentar = true

                EstadoSync.SESION_INVALIDA ->
                    return EstadoSync.SESION_INVALIDA

                else -> Unit
            }
        }

        for (completa in calificacionDao.obtenerPendientes(cuentaId)) {

            if (!sesionValida(cuentaId, token))
                return EstadoSync.SESION_INVALIDA

            val actual = calificacionDao.buscarPorIdLocal(
                completa.calificacion.idLocal,
                cuentaId
            ) ?: continue

            if (
                actual.calificacion.sincronizado ||
                actual.calificacion.operacionPendiente != "CREAR"
            ) continue

            when (sincronizarCalificacion(token, actual)) {

                EstadoSync.REINTENTAR -> reintentar = true

                EstadoSync.SESION_INVALIDA ->
                    return EstadoSync.SESION_INVALIDA

                else -> Unit
            }
        }

        return if (reintentar)
            EstadoSync.REINTENTAR
        else
            EstadoSync.COMPLETADO
    }

    // ==================== EVALUACIONES ====================

    private suspend fun sincronizarEvaluacion(
        token: String,
        evaluacion: EvaluacionEntity
    ): EstadoSync {

        val cuentaId = evaluacion.cuentaId

        val curso = cursoDao.buscarPorIdLocal(
            evaluacion.cursoIdLocal,
            cuentaId
        ) ?: return EstadoSync.OMITIR

        val rubrica = rubricaDao.buscarPorIdLocal(
            evaluacion.rubricaIdLocal,
            cuentaId
        )?.rubrica ?: return EstadoSync.OMITIR

        if (
            curso.activo == false ||
            rubrica.activo == false ||
            curso.operacionPendiente == "REVISAR_CREACION" ||
            rubrica.operacionPendiente == "REVISAR_CREACION"
        ) return EstadoSync.OMITIR

        val cursoId = curso.idRemoto
            ?: return EstadoSync.REINTENTAR

        val rubricaId = rubrica.idRemoto
            ?: return EstadoSync.REINTENTAR

        if (!curso.sincronizado || !rubrica.sincronizado)
            return EstadoSync.REINTENTAR

        val dto = EvaluacionDTO(
            nombre = evaluacion.nombre,
            descripcion = evaluacion.descripcion,
            fechaEvaluacion = evaluacion.fechaEvaluacion,
            exigencia = evaluacion.exigencia,
            activo = true,
            cursoId = cursoId,
            rubricaId = rubricaId
        )

        val reservada = database.withTransaction {

            val actual = evaluacionDao.buscarPorIdLocal(
                evaluacion.idLocal,
                cuentaId
            )

            if (actual != evaluacion)
                return@withTransaction false

            val cursoActual = cursoDao.buscarPorIdLocal(
                curso.idLocal,
                cuentaId
            )

            val rubricaActual = rubricaDao.buscarPorIdLocal(
                rubrica.idLocal,
                cuentaId
            )?.rubrica

            if (
                cursoActual != curso ||
                rubricaActual != rubrica
            ) return@withTransaction false

            evaluacionDao.marcarCreacionParaRevision(
                evaluacion.idLocal,
                cuentaId
            ) == 1
        }

        if (!reservada) return EstadoSync.REINTENTAR

        val enRevision = evaluacion.copy(
            operacionPendiente = "REVISAR_CREACION"
        )

        return try {

            val respuesta = api.crearEvaluacion(
                "Bearer $token",
                dto
            )

            if (respuesta.isSuccessful) {

                val remota = respuesta.body()
                    ?: return EstadoSync.OMITIR

                val id = remota.id
                    ?: return EstadoSync.OMITIR

                if (
                    id <= 0 ||
                    remota.cursoId != cursoId ||
                    remota.rubricaId != rubricaId
                ) return EstadoSync.OMITIR

                val guardada = database.withTransaction {

                    val actual = evaluacionDao.buscarPorIdLocal(
                        evaluacion.idLocal,
                        cuentaId
                    )

                    if (actual != enRevision)
                        return@withTransaction false

                    val duplicada = evaluacionDao.buscarPorIdRemoto(
                        id,
                        cuentaId
                    )

                    if (
                        duplicada != null &&
                        duplicada.idLocal != evaluacion.idLocal
                    ) return@withTransaction false

                    evaluacionDao.actualizarEvaluacion(
                        evaluacion.copy(
                            idRemoto = id,
                            nombre = remota.nombre,
                            descripcion = remota.descripcion,
                            fechaEvaluacion = remota.fechaEvaluacion,
                            exigencia = remota.exigencia,
                            activo = remota.activo,
                            sincronizado = true,
                            operacionPendiente = null
                        )
                    )

                    true
                }

                if (guardada)
                    EstadoSync.COMPLETADO
                else
                    EstadoSync.OMITIR

            } else if (respuesta.code() in listOf(401, 403)) {

                database.withTransaction {

                    val actual = evaluacionDao.buscarPorIdLocal(
                        evaluacion.idLocal,
                        cuentaId
                    )

                    if (actual == enRevision) {
                        evaluacionDao.actualizarEvaluacion(
                            evaluacion
                        )
                    }
                }

                EstadoSync.SESION_INVALIDA

            } else {
                EstadoSync.OMITIR
            }

        } catch (e: CancellationException) {
            throw e

        } catch (e: IOException) {
            EstadoSync.OMITIR
        }
    }

    private suspend fun desactivarEvaluacion(
        token: String,
        evaluacion: EvaluacionEntity
    ): EstadoSync {

        val id = evaluacion.idRemoto
            ?: return EstadoSync.OMITIR

        val cuentaId = evaluacion.cuentaId

        if (
            calificacionDao.listarPorEvaluacion(
                cuentaId,
                evaluacion.idLocal
            ).isNotEmpty()
        ) return EstadoSync.OMITIR

        return try {

            val respuesta = api.desactivarEvaluacion(
                "Bearer $token",
                id
            )

            if (respuesta.isSuccessful) {

                val guardada = database.withTransaction {

                    val actual = evaluacionDao.buscarPorIdLocal(
                        evaluacion.idLocal,
                        cuentaId
                    )

                    if (actual != evaluacion)
                        return@withTransaction false

                    evaluacionDao.actualizarEvaluacion(
                        evaluacion.copy(
                            activo = false,
                            sincronizado = true,
                            operacionPendiente = null
                        )
                    )

                    true
                }

                if (guardada)
                    EstadoSync.COMPLETADO
                else
                    EstadoSync.REINTENTAR

            } else {
                estadoRespuesta(respuesta.code())
            }

        } catch (e: CancellationException) {
            throw e

        } catch (e: IOException) {
            EstadoSync.REINTENTAR
        }
    }

    // ==================== CALIFICACIONES ====================

    private suspend fun sincronizarCalificacion(
        token: String,
        completa: CalificacionCompleta
    ): EstadoSync {

        val calificacion = completa.calificacion
        val cuentaId = calificacion.cuentaId

        val evaluacion = evaluacionDao.buscarPorIdLocal(
            calificacion.evaluacionIdLocal,
            cuentaId
        ) ?: return EstadoSync.OMITIR

        val matricula = matriculaDao.buscarPorIdLocal(
            calificacion.matriculaIdLocal,
            cuentaId
        ) ?: return EstadoSync.OMITIR

        val rubrica = rubricaDao.buscarPorIdLocal(
            evaluacion.rubricaIdLocal,
            cuentaId
        ) ?: return EstadoSync.OMITIR

        val curso = cursoDao.buscarPorIdLocal(
            evaluacion.cursoIdLocal,
            cuentaId
        ) ?: return EstadoSync.OMITIR

        if (
            evaluacion.activo == false ||
            matricula.activo == false ||
            curso.activo == false ||
            matricula.cursoIdLocal != evaluacion.cursoIdLocal
        ) return EstadoSync.OMITIR

        if (
            listOf(
                evaluacion.operacionPendiente,
                matricula.operacionPendiente,
                rubrica.rubrica.operacionPendiente,
                curso.operacionPendiente
            ).any { it == "REVISAR_CREACION" }
        ) return EstadoSync.OMITIR

        val evaluacionId = evaluacion.idRemoto
            ?: return EstadoSync.REINTENTAR

        val matriculaId = matricula.idRemoto
            ?: return EstadoSync.REINTENTAR

        if (
            !evaluacion.sincronizado ||
            !matricula.sincronizado ||
            !rubrica.rubrica.sincronizado ||
            !curso.sincronizado
        ) return EstadoSync.REINTENTAR

        val detalles = completa.detalles.map { detalle ->

            val criterio = rubrica.criterios.singleOrNull {
                it.criterio.orden == detalle.criterioOrden
            } ?: return EstadoSync.OMITIR

            val nivel = criterio.niveles.singleOrNull {
                it.orden == detalle.nivelOrden
            } ?: return EstadoSync.OMITIR

            if (nivel.puntaje != detalle.puntajeObtenido)
                return EstadoSync.OMITIR

            DetalleCalificacionDTO(
                criterioId = criterio.criterio.idRemoto
                    ?: return EstadoSync.REINTENTAR,

                nivelDesempenoId = nivel.idRemoto
                    ?: return EstadoSync.REINTENTAR,

                puntajeObtenido = detalle.puntajeObtenido,
                observacion = detalle.observacion
            )
        }

        if (detalles.size != rubrica.criterios.size)
            return EstadoSync.OMITIR

        val dto = CalificacionDTO(
            evaluacionId = evaluacionId,
            matriculaId = matriculaId,
            observacion = calificacion.observacion,
            detalles = detalles
        )

        val reservada = database.withTransaction {

            val actual = calificacionDao.buscarPorIdLocal(
                calificacion.idLocal,
                cuentaId
            )

            if (actual != completa)
                return@withTransaction false

            val evaluacionActual =
                evaluacionDao.buscarPorIdLocal(
                    evaluacion.idLocal,
                    cuentaId
                )

            val matriculaActual =
                matriculaDao.buscarPorIdLocal(
                    matricula.idLocal,
                    cuentaId
                )

            val rubricaActual =
                rubricaDao.buscarPorIdLocal(
                    rubrica.rubrica.idLocal,
                    cuentaId
                )

            val cursoActual =
                cursoDao.buscarPorIdLocal(
                    curso.idLocal,
                    cuentaId
                )

            if (
                evaluacionActual != evaluacion ||
                matriculaActual != matricula ||
                rubricaActual != rubrica ||
                cursoActual != curso
            ) return@withTransaction false

            calificacionDao.marcarCreacionParaRevision(
                calificacion.idLocal,
                cuentaId
            ) == 1
        }

        if (!reservada) return EstadoSync.REINTENTAR

        val enRevision = calificacion.copy(
            operacionPendiente = "REVISAR_CREACION"
        )

        return try {

            val respuesta = api.crearCalificacion(
                "Bearer $token",
                dto
            )

            if (respuesta.isSuccessful) {

                val remota = respuesta.body()
                    ?: return EstadoSync.OMITIR

                val id = remota.id
                    ?: return EstadoSync.OMITIR

                if (
                    id <= 0 ||
                    remota.evaluacionId != evaluacionId ||
                    remota.matriculaId != matriculaId ||
                    remota.nota == null ||
                    remota.puntajeObtenido == null ||
                    remota.detalles.size != detalles.size
                ) return EstadoSync.OMITIR

                val detallesActualizados =
                    completa.detalles.mapIndexed { indice, local ->

                        val enviado = detalles[indice]

                        val remoto = remota.detalles.singleOrNull {
                            it.criterioId == enviado.criterioId &&
                                    it.nivelDesempenoId ==
                                    enviado.nivelDesempenoId
                        } ?: return EstadoSync.OMITIR

                        val detalleId = remoto.id
                            ?: return EstadoSync.OMITIR

                        local.copy(
                            idRemoto = detalleId,
                            criterioIdRemoto = remoto.criterioId,
                            nivelIdRemoto = remoto.nivelDesempenoId,
                            puntajeObtenido = remoto.puntajeObtenido,
                            observacion = remoto.observacion
                        )
                    }

                val guardada = database.withTransaction {

                    val actual =
                        calificacionDao.buscarPorIdLocal(
                            calificacion.idLocal,
                            cuentaId
                        )

                    if (
                        actual?.calificacion != enRevision ||
                        actual.detalles != completa.detalles
                    ) return@withTransaction false

                    val duplicada =
                        calificacionDao.buscarPorIdRemoto(
                            id,
                            cuentaId
                        )

                    if (
                        duplicada != null &&
                        duplicada.calificacion.idLocal !=
                        calificacion.idLocal
                    ) return@withTransaction false

                    detallesActualizados.forEach {
                        calificacionDao.actualizarDetalle(it)
                    }

                    calificacionDao.actualizarCalificacion(
                        calificacion.copy(
                            idRemoto = id,
                            nota = remota.nota,
                            puntajeObtenido = remota.puntajeObtenido,
                            observacion = remota.observacion,
                            fechaCalificacion = remota.fechaCalificacion,
                            sincronizado = true,
                            operacionPendiente = null
                        )
                    )

                    true
                }

                if (guardada)
                    EstadoSync.COMPLETADO
                else
                    EstadoSync.OMITIR

            } else if (respuesta.code() in listOf(401, 403)) {

                database.withTransaction {

                    val actual =
                        calificacionDao.buscarPorIdLocal(
                            calificacion.idLocal,
                            cuentaId
                        )

                    if (actual?.calificacion == enRevision) {

                        calificacionDao.actualizarCalificacion(
                            calificacion
                        )
                    }
                }

                EstadoSync.SESION_INVALIDA

            } else {
                EstadoSync.OMITIR
            }

        } catch (e: CancellationException) {
            throw e

        } catch (e: IOException) {
            EstadoSync.OMITIR
        }
    }

    // ==================== UTILIDADES ====================

    private suspend fun sesionValida(
        cuentaId: Int,
        token: String
    ): Boolean {

        val sesion = sessionManager.obtenerSesion()
            ?: return false

        return sesion.usuario.id == cuentaId &&
                sesion.token == token &&
                sesion.usuario.rol.nombre in listOf(
            "DOCENTE",
            "INSTRUCTOR"
        )
    }

    private fun estadoRespuesta(codigo: Int): EstadoSync =
        when {
            codigo == 401 || codigo == 403 ->
                EstadoSync.SESION_INVALIDA

            codigo == 408 || codigo == 429 || codigo >= 500 ->
                EstadoSync.REINTENTAR

            else ->
                EstadoSync.OMITIR
        }
}