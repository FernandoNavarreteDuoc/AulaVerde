package com.example.aulaverde.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.aulaverde.data.*
import com.example.aulaverde.local.database.AulaVerdeDatabase
import com.example.aulaverde.local.entity.*
import com.example.aulaverde.local.relation.*
import com.example.aulaverde.sync.SyncManager
import com.example.aulaverde.util.CalculadoraNota
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

class CalificacionRepository(context: Context) {

    private val appContext = context.applicationContext
    private val database = AulaVerdeDatabase.obtenerInstancia(appContext)

    private val dao = database.calificacionDao()
    private val evaluacionDao = database.evaluacionDao()
    private val matriculaDao = database.matriculaDao()
    private val rubricaDao = database.rubricaDao()
    private val cursoDao = database.cursoDao()

    private suspend fun buscarEvaluacion(cuentaId: Int, id: Int) =
        if (id < 0)
            evaluacionDao.buscarPorIdLocal(-id, cuentaId)
        else
            evaluacionDao.buscarPorIdRemoto(id, cuentaId)

    private suspend fun buscarMatricula(cuentaId: Int, id: Int) =
        if (id < 0)
            matriculaDao.buscarPorIdLocal(-id, cuentaId)
        else
            matriculaDao.buscarPorIdRemoto(id, cuentaId)

    private fun convertirADTO(
        completa: CalificacionCompleta,
        evaluacion: EvaluacionEntity,
        matricula: MatriculaEntity,
        rubrica: RubricaCompleta
    ): CalificacionDTO? {

        val calificacion = completa.calificacion

        val detalles = completa.detalles.map { detalle ->

            val criterio = rubrica.criterios.find {
                it.criterio.orden == detalle.criterioOrden
            } ?: return null

            val nivel = criterio.niveles.find {
                it.orden == detalle.nivelOrden
            } ?: return null

            DetalleCalificacionDTO(
                id = detalle.idRemoto ?: -detalle.idLocal,
                puntajeObtenido = detalle.puntajeObtenido,
                observacion = detalle.observacion,
                criterioId = criterio.criterio.idRemoto
                    ?: -criterio.criterio.idLocal,
                nivelDesempenoId = nivel.idRemoto
                    ?: -nivel.idLocal
            )
        }

        return CalificacionDTO(
            id = calificacion.idRemoto ?: -calificacion.idLocal,
            puntajeObtenido = calificacion.puntajeObtenido,
            nota = calificacion.nota,
            observacion = calificacion.observacion,
            fechaCalificacion = calificacion.fechaCalificacion,
            evaluacionId = evaluacion.idRemoto ?: -evaluacion.idLocal,
            matriculaId = matricula.idRemoto ?: -matricula.idLocal,
            detalles = detalles
        )
    }

    fun observarLocales(cuentaId: Int) = combine(
        dao.observarCalificaciones(cuentaId),
        evaluacionDao.observarEvaluaciones(cuentaId),
        matriculaDao.observarMatriculas(cuentaId),
        rubricaDao.observarRubricas(cuentaId)
    ) { calificaciones, evaluaciones, matriculas, rubricas ->

        val evaluacionesMap = evaluaciones.associateBy { it.idLocal }
        val matriculasMap = matriculas.associateBy { it.idLocal }
        val rubricasMap = rubricas.associateBy { it.rubrica.idLocal }

        calificaciones.mapNotNull { completa ->

            val calificacion = completa.calificacion

            val evaluacion = evaluacionesMap[
                calificacion.evaluacionIdLocal
            ] ?: return@mapNotNull null

            val matricula = matriculasMap[
                calificacion.matriculaIdLocal
            ] ?: return@mapNotNull null

            val rubrica = rubricasMap[
                evaluacion.rubricaIdLocal
            ] ?: return@mapNotNull null

            convertirADTO(
                completa,
                evaluacion,
                matricula,
                rubrica
            )
        }
    }

    suspend fun obtenerLocales(
        cuentaId: Int,
        evaluacionId: Int
    ): List<CalificacionDTO> {

        val evaluacion = buscarEvaluacion(
            cuentaId,
            evaluacionId
        ) ?: return emptyList()

        val rubrica = rubricaDao.buscarPorIdLocal(
            evaluacion.rubricaIdLocal,
            cuentaId
        ) ?: return emptyList()

        return dao.listarPorEvaluacion(
            cuentaId,
            evaluacion.idLocal
        ).mapNotNull { completa ->

            val matricula = matriculaDao.buscarPorIdLocal(
                completa.calificacion.matriculaIdLocal,
                cuentaId
            ) ?: return@mapNotNull null

            convertirADTO(
                completa,
                evaluacion,
                matricula,
                rubrica
            )
        }
    }

    fun observarPendientes(cuentaId: Int) =
        dao.contarPendientes(cuentaId)

    fun observarEnRevision(cuentaId: Int) =
        dao.contarEnRevision(cuentaId)

    suspend fun obtenerPendientes(cuentaId: Int) =
        dao.obtenerPendientes(cuentaId)

    suspend fun crearLocal(
        cuentaId: Int,
        evaluacionId: Int,
        matriculaId: Int,
        nivelesSeleccionados: Map<Int, Int>,
        observacion: String = ""
    ): CalificacionDTO {

        val resultado = database.withTransaction {

            val evaluacion = buscarEvaluacion(
                cuentaId,
                evaluacionId
            ) ?: error("Evaluación no encontrada.")

            val matricula = buscarMatricula(
                cuentaId,
                matriculaId
            ) ?: error("Matrícula no encontrada.")

            val rubrica = rubricaDao.buscarPorIdLocal(
                evaluacion.rubricaIdLocal,
                cuentaId
            ) ?: error("Rúbrica no encontrada.")

            val curso = cursoDao.buscarPorIdLocal(
                evaluacion.cursoIdLocal,
                cuentaId
            ) ?: error("Curso no encontrado.")

            check(curso.activo != false) {
                "El curso está desactivado."
            }

            check(evaluacion.activo != false) {
                "La evaluación está desactivada."
            }

            check(matricula.activo != false) {
                "La matrícula está desactivada."
            }

            check(matricula.cursoIdLocal == evaluacion.cursoIdLocal) {
                "El estudiante no pertenece al curso."
            }

            check(
                listOf(
                    curso.operacionPendiente,
                    evaluacion.operacionPendiente,
                    matricula.operacionPendiente,
                    rubrica.rubrica.operacionPendiente
                ).none { it == "REVISAR_CREACION" }
            ) {
                "Hay dependencias que necesitan revisión."
            }

            check(
                dao.buscarCalificacion(
                    cuentaId,
                    evaluacion.idLocal,
                    matricula.idLocal
                ) == null
            ) {
                "El estudiante ya tiene una calificación."
            }

            check(rubrica.criterios.isNotEmpty()) {
                "La rúbrica no contiene criterios."
            }

            check(
                nivelesSeleccionados.size == rubrica.criterios.size
            ) {
                "Debes seleccionar un nivel para cada criterio."
            }

            val detalles = rubrica.criterios.map { item ->

                val criterio = item.criterio

                val criterioId = criterio.idRemoto
                    ?: -criterio.idLocal

                val nivelId = nivelesSeleccionados[criterioId]
                    ?: error("Falta seleccionar ${criterio.nombre}.")

                val nivel = item.niveles.find {
                    (it.idRemoto ?: -it.idLocal) == nivelId
                } ?: error("Nivel de desempeño inválido.")

                check(nivel.puntaje in 0..criterio.puntajeMaximo) {
                    "El puntaje del nivel no es válido."
                }

                DetalleCalificacionEntity(
                    puntajeObtenido = nivel.puntaje,
                    criterioIdRemoto = criterio.idRemoto,
                    nivelIdRemoto = nivel.idRemoto,
                    criterioOrden = criterio.orden,
                    nivelOrden = nivel.orden,
                    calificacionIdLocal = 0
                )
            }

            val puntaje = detalles.sumOf {
                it.puntajeObtenido ?: 0
            }

            val puntajeMaximo = rubrica.criterios.sumOf {
                it.criterio.puntajeMaximo
            }

            val nota = CalculadoraNota.calcular(
                puntaje,
                puntajeMaximo,
                evaluacion.exigencia
            )

            val completa = CalificacionCompleta(
                calificacion = CalificacionEntity(
                    puntajeObtenido = puntaje,
                    nota = nota,
                    observacion = observacion.trim(),
                    fechaCalificacion = LocalDate.now().toString(),
                    evaluacionIdLocal = evaluacion.idLocal,
                    matriculaIdLocal = matricula.idLocal,
                    cuentaId = cuentaId
                ),
                detalles = detalles
            )

            val idLocal = dao.insertarCalificacionCompleta(
                completa
            ).toInt()

            val guardada = dao.buscarPorIdLocal(
                idLocal,
                cuentaId
            ) ?: error("No se pudo recuperar la calificación.")

            convertirADTO(
                guardada,
                evaluacion,
                matricula,
                rubrica
            ) ?: error("No se pudo convertir la calificación.")
        }

        SyncManager.programarSincronizacion(
            appContext,
            cuentaId
        )

        return resultado
    }

    suspend fun eliminarLocal(
        cuentaId: Int,
        id: Int
    ) {
        database.withTransaction {

            check(id < 0) {
                "Solo puedes eliminar calificaciones locales."
            }

            val completa = dao.buscarPorIdLocal(
                -id,
                cuentaId
            ) ?: error("Calificación no encontrada.")

            val calificacion = completa.calificacion

            check(
                calificacion.idRemoto == null &&
                        calificacion.operacionPendiente == "CREAR"
            ) {
                "La calificación no se puede eliminar."
            }

            dao.eliminarCalificacionNoSincronizada(
                calificacion.idLocal,
                cuentaId
            )
        }
    }

    suspend fun guardarRemotas(
        cuentaId: Int,
        evaluacionId: Int,
        calificaciones: List<CalificacionDTO>
    ) {
        database.withTransaction {

            val evaluacion = buscarEvaluacion(
                cuentaId,
                evaluacionId
            ) ?: return@withTransaction

            val rubrica = rubricaDao.buscarPorIdLocal(
                evaluacion.rubricaIdLocal,
                cuentaId
            ) ?: return@withTransaction

            calificaciones.forEach { dto ->

                val id = dto.id ?: return@forEach

                if (id <= 0 || dto.evaluacionId != evaluacionId)
                    return@forEach

                val matricula = buscarMatricula(
                    cuentaId,
                    dto.matriculaId
                ) ?: return@forEach

                if (
                    matricula.cursoIdLocal != evaluacion.cursoIdLocal
                ) return@forEach

                val existente = dao.buscarCalificacion(
                    cuentaId,
                    evaluacion.idLocal,
                    matricula.idLocal
                )

                if (
                    existente != null &&
                    !existente.calificacion.sincronizado
                ) return@forEach

                val porIdRemoto = dao.buscarPorIdRemoto(
                    id,
                    cuentaId
                )

                if (
                    porIdRemoto != null &&
                    porIdRemoto.calificacion.idLocal !=
                    existente?.calificacion?.idLocal
                ) return@forEach

                val detalles = dto.detalles.mapNotNull { detalle ->

                    val criterio = rubrica.criterios.find {
                        it.criterio.idRemoto == detalle.criterioId
                    } ?: return@mapNotNull null

                    val nivel = criterio.niveles.find {
                        it.idRemoto == detalle.nivelDesempenoId
                    } ?: return@mapNotNull null

                    DetalleCalificacionEntity(
                        idRemoto = detalle.id,
                        puntajeObtenido = detalle.puntajeObtenido,
                        observacion = detalle.observacion,
                        criterioIdRemoto = detalle.criterioId,
                        nivelIdRemoto = detalle.nivelDesempenoId,
                        criterioOrden = criterio.criterio.orden,
                        nivelOrden = nivel.orden,
                        calificacionIdLocal = 0
                    )
                }

                if (detalles.size != dto.detalles.size)
                    return@forEach

                if (detalles.size != rubrica.criterios.size)
                    return@forEach

                if (
                    detalles.map { it.criterioOrden }.distinct().size
                    != detalles.size
                ) return@forEach

                val entity = CalificacionEntity(
                    idLocal = existente?.calificacion?.idLocal ?: 0,
                    idRemoto = id,
                    puntajeObtenido = dto.puntajeObtenido,
                    nota = dto.nota,
                    observacion = dto.observacion,
                    fechaCalificacion = dto.fechaCalificacion,
                    evaluacionIdLocal = evaluacion.idLocal,
                    matriculaIdLocal = matricula.idLocal,
                    cuentaId = cuentaId,
                    sincronizado = true,
                    operacionPendiente = null
                )

                if (existente == null) {

                    dao.insertarCalificacionCompleta(
                        CalificacionCompleta(
                            calificacion = entity,
                            detalles = detalles
                        )
                    )

                } else {

                    dao.actualizarCalificacion(entity)

                    dao.eliminarDetalles(
                        entity.idLocal,
                        cuentaId
                    )

                    dao.insertarDetalles(
                        detalles.map {
                            it.copy(
                                calificacionIdLocal = entity.idLocal
                            )
                        }
                    )
                }
            }
        }
    }
}