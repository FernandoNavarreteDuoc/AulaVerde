package com.example.aulaverde.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.aulaverde.api.RetrofitClient
import com.example.aulaverde.data.MatriculaDTO
import com.example.aulaverde.local.database.AulaVerdeDatabase
import com.example.aulaverde.local.entity.MatriculaEntity
import com.example.aulaverde.sync.SyncManager
import kotlinx.coroutines.flow.combine
import retrofit2.Response
import java.time.LocalDate

class MatriculaRepository(context: Context) {

    private val appContext = context.applicationContext
    private val api = RetrofitClient.apiService
    private val database = AulaVerdeDatabase.obtenerInstancia(context)
    private val dao = database.matriculaDao()
    private val cursoDao = database.cursoDao()
    private val estudianteDao = database.estudianteDao()
    private val proteccion = ProteccionDependencias(context)

    private fun programarSync(cuentaId: Int) =
        SyncManager.programarSincronizacion(appContext, cuentaId)

    private suspend fun buscarCurso(cuentaId: Int, id: Int) =
        if (id < 0) cursoDao.buscarPorIdLocal(-id, cuentaId)
        else cursoDao.buscarPorIdRemoto(id, cuentaId)

    private suspend fun buscarMatricula(cuentaId: Int, id: Int) =
        if (id < 0) dao.buscarPorIdLocal(-id, cuentaId)
        else dao.buscarPorIdRemoto(id, cuentaId)

    private fun convertirADTO(
        matricula: MatriculaEntity,
        cursoId: Int
    ) = MatriculaDTO(
        id = matricula.idRemoto ?: -matricula.idLocal,
        fechaMatricula = matricula.fechaMatricula,
        activo = matricula.activo,
        estudianteId = matricula.estudianteId,
        cursoId = cursoId
    )

    // Consultas locales

    suspend fun obtenerLocales(
        cuentaId: Int,
        cursoId: Int
    ): List<MatriculaDTO> {

        val curso = buscarCurso(cuentaId, cursoId)
            ?: return emptyList()

        return dao.listarMatriculasPorCurso(cuentaId, curso.idLocal)
            .filter { it.activo != false }
            .map {
                convertirADTO(it, curso.idRemoto ?: -curso.idLocal)
            }
    }

    fun observarLocales(cuentaId: Int) = combine(
        dao.observarMatriculas(cuentaId),
        cursoDao.observarCursos(cuentaId)
    ) { matriculas, cursos ->

        val cursosPorId = cursos.associateBy { it.idLocal }

        matriculas.filter { it.activo != false }.mapNotNull { m ->
            cursosPorId[m.cursoIdLocal]?.let { curso ->
                convertirADTO(m, curso.idRemoto ?: -curso.idLocal)
            }
        }
    }

    fun observarPendientes(cuentaId: Int) =
        dao.contarPendientes(cuentaId)

    fun observarEnRevision(cuentaId: Int) =
        dao.contarEnRevision(cuentaId)

    suspend fun obtenerPendientes(cuentaId: Int) =
        dao.obtenerPendientes(cuentaId)

    suspend fun tieneCambiosPendientes(cuentaId: Int, id: Int) =
        buscarMatricula(cuentaId, id)?.sincronizado == false

    // Crear matrícula offline

    suspend fun crearLocal(
        cuentaId: Int,
        cursoId: Int,
        estudianteId: Int
    ): MatriculaDTO {

        val resultado = database.withTransaction {

            val curso = buscarCurso(cuentaId, cursoId)
                ?: error("No se encontró el curso local")

            check(curso.activo != false) {
                "El curso está desactivado"
            }

            check(curso.operacionPendiente != "REVISAR_CREACION") {
                "El curso está pendiente de confirmación"
            }

            val estudiante = estudianteDao.buscarPorIdRemoto(
                estudianteId, cuentaId
            ) ?: error("El estudiante no está almacenado localmente")

            check(estudiante.activo) {
                "El estudiante está desactivado"
            }

            val existente = dao.buscarMatricula(
                cuentaId, curso.idLocal, estudianteId
            )

            val guardada = if (existente != null) {

                check(existente.operacionPendiente != "REVISAR_CREACION") {
                    "La matrícula está pendiente de confirmación"
                }

                check(existente.activo == false) {
                    "El estudiante ya está matriculado"
                }

                check(existente.idRemoto != null) {
                    "La matrícula local tiene un estado inválido"
                }

                dao.activarMatriculaPendiente(
                    existente.idLocal, cuentaId
                )

                dao.buscarPorIdLocal(existente.idLocal, cuentaId)
                    ?: error("No se pudo reactivar la matrícula")

            } else {

                val nueva = MatriculaEntity(
                    fechaMatricula = LocalDate.now().toString(),
                    activo = true,
                    estudianteId = estudianteId,
                    cursoIdLocal = curso.idLocal,
                    cuentaId = cuentaId
                )

                val id = dao.insertarMatricula(nueva).toInt()
                nueva.copy(idLocal = id)
            }

            convertirADTO(
                guardada, curso.idRemoto ?: -curso.idLocal
            )
        }

        programarSync(cuentaId)
        return resultado
    }

    // Desactivar matrícula offline

    suspend fun desactivarLocal(cuentaId: Int, id: Int) {

        database.withTransaction {

            val matricula = buscarMatricula(cuentaId, id)
                ?: error("No se encontró la matrícula")

            check(matricula.operacionPendiente != "REVISAR_CREACION") {
                "La matrícula está pendiente de confirmación"
            }

            proteccion.comprobarMatricula(
                cuentaId, matricula.idLocal
            )

            if (matricula.idRemoto == null) {

                check(matricula.operacionPendiente == "CREAR")

                dao.eliminarMatriculaNoSincronizada(
                    matricula.idLocal, cuentaId
                )

            } else {

                dao.desactivarMatriculaPendiente(
                    matricula.idLocal, cuentaId
                )
            }
        }

        programarSync(cuentaId)
    }

    // Almacenar matrículas descargadas

    private suspend fun guardarRemotas(
        cuentaId: Int,
        cursoId: Int,
        matriculas: List<MatriculaDTO>
    ) {

        database.withTransaction {

            val curso = buscarCurso(cuentaId, cursoId)
                ?: return@withTransaction

            matriculas.forEach { m ->

                val idRemoto = m.id ?: return@forEach

                if (m.cursoId != cursoId || idRemoto <= 0)
                    return@forEach

                val existente = dao.buscarMatricula(
                    cuentaId, curso.idLocal, m.estudianteId
                )

                val porId = dao.buscarPorIdRemoto(
                    idRemoto, cuentaId
                )

                if (
                    porId != null &&
                    porId.idLocal != existente?.idLocal
                ) return@forEach

                val entity = MatriculaEntity(
                    idLocal = existente?.idLocal ?: 0,
                    idRemoto = idRemoto,
                    fechaMatricula = m.fechaMatricula,
                    activo = m.activo,
                    estudianteId = m.estudianteId,
                    cursoIdLocal = curso.idLocal,
                    cuentaId = cuentaId,
                    sincronizado = true,
                    operacionPendiente = null
                )

                when {
                    existente == null ->
                        dao.insertarMatricula(entity)

                    existente.sincronizado ->
                        dao.actualizarMatricula(entity)
                }
            }

            val idsRemotos = matriculas.mapNotNull { it.id }.toSet()

            dao.listarMatriculasPorCurso(cuentaId, curso.idLocal)
                .filter {
                    it.sincronizado && it.idRemoto !in idsRemotos
                }
                .forEach {
                    dao.actualizarMatricula(it.copy(activo = false))
                }
        }
    }

    // Consultas remotas

    suspend fun listarRemotas(
        token: String,
        cuentaId: Int,
        cursoId: Int
    ): Response<List<MatriculaDTO>> {

        if (cursoId < 0) {
            return Response.success(
                obtenerLocales(cuentaId, cursoId)
            )
        }

        val respuesta = api.listarMatriculasPorCurso(
            "Bearer $token", cursoId
        )

        if (respuesta.isSuccessful) {
            respuesta.body()?.let {
                guardarRemotas(cuentaId, cursoId, it)

                return Response.success(
                    obtenerLocales(cuentaId, cursoId)
                )
            }
        }

        return respuesta
    }
}