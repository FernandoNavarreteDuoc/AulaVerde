package com.example.aulaverde.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.aulaverde.data.EvaluacionDTO
import com.example.aulaverde.local.database.AulaVerdeDatabase
import com.example.aulaverde.local.entity.EvaluacionEntity
import com.example.aulaverde.sync.SyncManager
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

class EvaluacionRepository(context: Context) {

    private val appContext = context.applicationContext
    private val database = AulaVerdeDatabase.obtenerInstancia(appContext)

    private val dao = database.evaluacionDao()
    private val cursoDao = database.cursoDao()
    private val rubricaDao = database.rubricaDao()
    private val calificacionDao = database.calificacionDao()

    private suspend fun buscarCurso(cuentaId: Int, id: Int) =
        if (id < 0)
            cursoDao.buscarPorIdLocal(-id, cuentaId)
        else
            cursoDao.buscarPorIdRemoto(id, cuentaId)

    private suspend fun buscarRubrica(cuentaId: Int, id: Int) =
        if (id < 0)
            rubricaDao.buscarPorIdLocal(-id, cuentaId)
        else
            rubricaDao.buscarPorIdRemoto(id, cuentaId)

    private suspend fun buscarEvaluacion(cuentaId: Int, id: Int) =
        if (id < 0)
            dao.buscarPorIdLocal(-id, cuentaId)
        else
            dao.buscarPorIdRemoto(id, cuentaId)

    private fun convertirADTO(
        evaluacion: EvaluacionEntity,
        cursoId: Int,
        rubricaId: Int
    ) = EvaluacionDTO(
        id = evaluacion.idRemoto ?: -evaluacion.idLocal,
        nombre = evaluacion.nombre,
        descripcion = evaluacion.descripcion,
        fechaEvaluacion = evaluacion.fechaEvaluacion,
        exigencia = evaluacion.exigencia,
        activo = evaluacion.activo,
        cursoId = cursoId,
        rubricaId = rubricaId
    )

    fun observarLocales(cuentaId: Int) = combine(
        dao.observarEvaluaciones(cuentaId),
        cursoDao.observarCursos(cuentaId),
        rubricaDao.observarRubricas(cuentaId)
    ) { evaluaciones, cursos, rubricas ->

        val cursosMap = cursos.associateBy { it.idLocal }
        val rubricasMap = rubricas.associateBy { it.rubrica.idLocal }

        evaluaciones.filter { it.activo != false }.mapNotNull { evaluacion ->

            val curso = cursosMap[evaluacion.cursoIdLocal]
                ?: return@mapNotNull null

            val rubrica = rubricasMap[evaluacion.rubricaIdLocal]?.rubrica
                ?: return@mapNotNull null

            convertirADTO(
                evaluacion,
                curso.idRemoto ?: -curso.idLocal,
                rubrica.idRemoto ?: -rubrica.idLocal
            )
        }
    }

    suspend fun obtenerLocales(
        cuentaId: Int,
        cursoId: Int
    ): List<EvaluacionDTO> {

        val curso = buscarCurso(cuentaId, cursoId)
            ?: return emptyList()

        return dao.listarPorCurso(cuentaId, curso.idLocal)
            .filter { it.activo != false }
            .mapNotNull { evaluacion ->

                val rubrica = rubricaDao.buscarPorIdLocal(
                    evaluacion.rubricaIdLocal,
                    cuentaId
                )?.rubrica ?: return@mapNotNull null

                convertirADTO(
                    evaluacion,
                    curso.idRemoto ?: -curso.idLocal,
                    rubrica.idRemoto ?: -rubrica.idLocal
                )
            }
    }

    fun observarPendientes(cuentaId: Int) =
        dao.contarPendientes(cuentaId)

    fun observarEnRevision(cuentaId: Int) =
        dao.contarEnRevision(cuentaId)

    suspend fun obtenerPendientes(cuentaId: Int) =
        dao.obtenerPendientes(cuentaId)

    suspend fun tieneCambiosPendientes(
        cuentaId: Int,
        id: Int
    ): Boolean =
        buscarEvaluacion(cuentaId, id)?.sincronizado == false

    suspend fun crearLocal(
        cuentaId: Int,
        cursoId: Int,
        rubricaId: Int,
        nombre: String,
        descripcion: String,
        exigencia: Int = 60,
        fecha: String = LocalDate.now().toString()
    ): EvaluacionDTO {

        require(nombre.isNotBlank()) {
            "Ingresa el nombre de la evaluación."
        }

        require(exigencia in 1..99) {
            "La exigencia debe estar entre 1 y 99."
        }

        LocalDate.parse(fecha)

        val resultado = database.withTransaction {

            val curso = buscarCurso(cuentaId, cursoId)
                ?: error("Curso no encontrado.")

            val rubrica = buscarRubrica(cuentaId, rubricaId)?.rubrica
                ?: error("Rúbrica no encontrada.")

            check(curso.activo != false) {
                "El curso está desactivado."
            }

            check(rubrica.activo != false) {
                "La rúbrica está desactivada."
            }

            check(curso.operacionPendiente != "REVISAR_CREACION") {
                "El curso necesita revisión."
            }

            check(rubrica.operacionPendiente != "REVISAR_CREACION") {
                "La rúbrica necesita revisión."
            }

            val evaluacion = EvaluacionEntity(
                nombre = nombre.trim(),
                descripcion = descripcion.trim(),
                fechaEvaluacion = fecha,
                exigencia = exigencia,
                cursoIdLocal = curso.idLocal,
                rubricaIdLocal = rubrica.idLocal,
                cuentaId = cuentaId
            )

            val idLocal = dao.insertarEvaluacion(evaluacion).toInt()

            convertirADTO(
                evaluacion.copy(idLocal = idLocal),
                curso.idRemoto ?: -curso.idLocal,
                rubrica.idRemoto ?: -rubrica.idLocal
            )
        }

        SyncManager.programarSincronizacion(appContext, cuentaId)

        return resultado
    }

    suspend fun desactivarLocal(
        cuentaId: Int,
        id: Int
    ) {
        database.withTransaction {

            val evaluacion = buscarEvaluacion(cuentaId, id)
                ?: error("Evaluación no encontrada.")

            check(evaluacion.operacionPendiente != "REVISAR_CREACION") {
                "La evaluación necesita revisión."
            }

            val calificaciones = calificacionDao.listarPorEvaluacion(
                cuentaId,
                evaluacion.idLocal
            )

            check(calificaciones.isEmpty()) {
                "No puedes desactivar una evaluación con calificaciones."
            }

            if (evaluacion.idRemoto == null) {

                check(evaluacion.operacionPendiente == "CREAR")

                dao.eliminarEvaluacionNoSincronizada(
                    evaluacion.idLocal,
                    cuentaId
                )

            } else {
                dao.desactivarEvaluacionPendiente(
                    evaluacion.idLocal,
                    cuentaId
                )
            }
        }

        SyncManager.programarSincronizacion(appContext, cuentaId)
    }

    suspend fun guardarRemotas(
        cuentaId: Int,
        cursoId: Int,
        evaluaciones: List<EvaluacionDTO>
    ) {
        database.withTransaction {

            val curso = buscarCurso(cuentaId, cursoId)
                ?: return@withTransaction

            evaluaciones.forEach { dto ->

                val id = dto.id ?: return@forEach

                if (id <= 0 || dto.cursoId != cursoId)
                    return@forEach

                val rubrica = buscarRubrica(
                    cuentaId,
                    dto.rubricaId
                )?.rubrica ?: return@forEach

                val existente = dao.buscarPorIdRemoto(id, cuentaId)

                if (existente != null && !existente.sincronizado)
                    return@forEach

                val entity = EvaluacionEntity(
                    idLocal = existente?.idLocal ?: 0,
                    idRemoto = id,
                    nombre = dto.nombre,
                    descripcion = dto.descripcion,
                    fechaEvaluacion = dto.fechaEvaluacion,
                    exigencia = dto.exigencia,
                    activo = dto.activo,
                    cursoIdLocal = curso.idLocal,
                    rubricaIdLocal = rubrica.idLocal,
                    cuentaId = cuentaId,
                    sincronizado = true,
                    operacionPendiente = null
                )

                if (existente == null)
                    dao.insertarEvaluacion(entity)
                else
                    dao.actualizarEvaluacion(entity)
            }
        }
    }
}