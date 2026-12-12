package com.example.aulaverde.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.aulaverde.api.RetrofitClient
import com.example.aulaverde.data.*
import com.example.aulaverde.local.database.AulaVerdeDatabase
import com.example.aulaverde.local.entity.CursoEntity
import com.example.aulaverde.sync.SyncManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.map
import retrofit2.Response
import java.io.IOException
import java.time.LocalDate

class ApiAcademicoRepository(context: Context) {

    private val appContext = context.applicationContext

    private val api = RetrofitClient.apiService

    private val database =
        AulaVerdeDatabase.obtenerInstancia(context)

    private val cursoDao = database.cursoDao()

    // ========================================
    // CONVERSIÓN DE DATOS
    // ========================================

    private fun convertirAEntity(
        curso: CursoDTO,
        cuentaId: Int,
        idLocal: Int = 0
    ): CursoEntity {

        return CursoEntity(
            idLocal = idLocal,
            idRemoto = curso.id,
            nombre = curso.nombre,
            descripcion = curso.descripcion,
            fechaCreacion = curso.fechaCreacion,
            activo = curso.activo,
            usuarioId = curso.usuarioId,
            cuentaId = cuentaId,
            sincronizado = true,
            operacionPendiente = null
        )
    }

    private fun convertirADTO(
        curso: CursoEntity
    ): CursoDTO {

        return CursoDTO(
            id = curso.idRemoto ?: -curso.idLocal,
            nombre = curso.nombre,
            descripcion = curso.descripcion,
            fechaCreacion = curso.fechaCreacion,
            activo = curso.activo,
            usuarioId = curso.usuarioId
        )
    }

    // ========================================
    // ALMACENAMIENTO LOCAL
    // ========================================

    private suspend fun guardarCursoLocal(
        curso: CursoDTO,
        cuentaId: Int
    ) {

        val idRemoto = curso.id ?: return

        database.withTransaction {

            val existente = cursoDao.buscarPorIdRemoto(
                idRemoto,
                cuentaId
            )

            if (existente == null) {

                cursoDao.insertarCurso(
                    convertirAEntity(curso, cuentaId)
                )

            } else if (existente.sincronizado) {

                cursoDao.actualizarCurso(
                    convertirAEntity(
                        curso,
                        cuentaId,
                        existente.idLocal
                    )
                )
            }
        }
    }

    private suspend fun guardarCursosLocales(
        cursos: List<CursoDTO>,
        cuentaId: Int
    ) {

        database.withTransaction {

            val idsRemotos = cursos.mapNotNull {
                it.id
            }.toSet()

            val cursosLocales =
                cursoDao.listarCursos(cuentaId)

            cursosLocales.forEach { cursoLocal ->

                if (
                    cursoLocal.sincronizado &&
                    cursoLocal.idRemoto !in idsRemotos
                ) {

                    cursoDao.eliminarCurso(
                        cursoLocal.idLocal,
                        cuentaId
                    )
                }
            }

            cursos.forEach { curso ->

                guardarCursoLocal(
                    curso,
                    cuentaId
                )
            }
        }
    }

    suspend fun obtenerCursosLocales(
        cuentaId: Int
    ): List<CursoDTO> {

        return cursoDao.listarCursosActivos(cuentaId)
            .map { convertirADTO(it) }
    }

    fun observarCursosLocales(cuentaId: Int) =
        cursoDao.observarCursosActivos(cuentaId)
            .map { cursos ->
                cursos.map { convertirADTO(it) }
            }

    fun observarCursosPendientes(cuentaId: Int) =
        cursoDao.contarPendientes(cuentaId)

    suspend fun obtenerCursosPendientes(
        cuentaId: Int
    ): List<CursoEntity> {

        return cursoDao.obtenerPendientes(cuentaId)
    }

    // ========================================
    // CREACIÓN OFFLINE
    // ========================================

    suspend fun crearCursoLocal(
        cuentaId: Int,
        curso: CursoDTO
    ): CursoDTO {

        require(curso.nombre.isNotBlank()) {
            "El nombre del curso es obligatorio"
        }

        val nuevoCurso = CursoEntity(
            idRemoto = null,
            nombre = curso.nombre.trim(),
            descripcion = curso.descripcion?.trim(),
            fechaCreacion = LocalDate.now().toString(),
            activo = true,
            usuarioId = cuentaId,
            cuentaId = cuentaId,
            sincronizado = false,
            operacionPendiente = "CREAR"
        )

        val idLocal = cursoDao.insertarCurso(
            nuevoCurso
        ).toInt()

        SyncManager.programarSincronizacion(
            appContext,
            cuentaId
        )

        return convertirADTO(
            nuevoCurso.copy(idLocal = idLocal)
        )
    }

    // ========================================
    // ACTUALIZACIÓN OFFLINE
    // ========================================

    suspend fun actualizarCursoLocal(
        cuentaId: Int,
        id: Int,
        nombre: String,
        descripcion: String?
    ): CursoDTO {

        require(nombre.isNotBlank()) {
            "El nombre del curso es obligatorio"
        }

        val resultado = database.withTransaction {

            val curso = if (id < 0) {

                cursoDao.buscarPorIdLocal(
                    -id,
                    cuentaId
                )

            } else {

                cursoDao.buscarPorIdRemoto(
                    id,
                    cuentaId
                )
            } ?: throw IllegalStateException(
                "No se encontró el curso local"
            )

            check(
                curso.operacionPendiente != "REVISAR_CREACION"
            ) {
                "La creación está pendiente de confirmación. No se puede editar todavía."
            }

            check(curso.activo != false) {
                "El curso está desactivado"
            }

            cursoDao.actualizarCursoPendiente(
                idLocal = curso.idLocal,
                cuentaId = cuentaId,
                nombre = nombre.trim(),
                descripcion = descripcion?.trim()
            )

            val actualizado = cursoDao.buscarPorIdLocal(
                curso.idLocal,
                cuentaId
            ) ?: throw IllegalStateException(
                "No se pudo actualizar el curso"
            )

            convertirADTO(actualizado)
        }

        SyncManager.programarSincronizacion(
            appContext,
            cuentaId
        )

        return resultado
    }

    // ========================================
    // ELIMINACIÓN OFFLINE
    // ========================================

    suspend fun eliminarCursoLocal(
        cuentaId: Int,
        id: Int
    ) {

        database.withTransaction {

            val curso = if (id < 0) {

                cursoDao.buscarPorIdLocal(
                    -id,
                    cuentaId
                )

            } else {

                cursoDao.buscarPorIdRemoto(
                    id,
                    cuentaId
                )
            } ?: throw IllegalStateException(
                "No se encontró el curso local"
            )

            check(
                curso.operacionPendiente != "REVISAR_CREACION"
            ) {
                "La creación está pendiente de confirmación. No se puede eliminar todavía."
            }

            if (curso.idRemoto == null) {

                cursoDao.eliminarCursoNoSincronizado(
                    curso.idLocal,
                    cuentaId
                )

            } else {

                cursoDao.desactivarCursoPendiente(
                    curso.idLocal,
                    cuentaId
                )
            }
        }

        SyncManager.programarSincronizacion(
            appContext,
            cuentaId
        )
    }

    // ========================================
    // ESTADOS DE SINCRONIZACIÓN
    // ========================================

    fun observarCursosEnRevision(cuentaId: Int) =
        cursoDao.observarCursos(cuentaId).map { cursos ->
            cursos.count {
                it.operacionPendiente == "REVISAR_CREACION"
            }
        }

    suspend fun cursoTieneCambiosPendientes(
        cuentaId: Int,
        id: Int
    ): Boolean {

        val curso = if (id < 0) {

            cursoDao.buscarPorIdLocal(
                -id,
                cuentaId
            )

        } else {

            cursoDao.buscarPorIdRemoto(
                id,
                cuentaId
            )
        }

        return curso?.sincronizado == false
    }

    // ========================================
    // CONSULTA DE CURSOS
    // ========================================

    private suspend fun consultarCursos(
        cuentaId: Int,
        solicitud: suspend () -> Response<List<CursoDTO>>
    ): Response<List<CursoDTO>> {

        val respuesta = try {

            solicitud()

        } catch (e: CancellationException) {

            throw e

        } catch (e: IOException) {

            val cursosLocales =
                obtenerCursosLocales(cuentaId)

            if (cursosLocales.isEmpty()) {
                throw e
            }

            return Response.success(cursosLocales)
        }

        if (respuesta.isSuccessful) {

            respuesta.body()?.let { cursos ->

                guardarCursosLocales(
                    cursos,
                    cuentaId
                )

                return Response.success(
                    obtenerCursosLocales(cuentaId)
                )
            }

        } else if (respuesta.code() in 500..599) {

            val cursosLocales =
                obtenerCursosLocales(cuentaId)

            if (cursosLocales.isNotEmpty()) {

                return Response.success(
                    cursosLocales
                )
            }
        }

        return respuesta
    }

    // ========================================
    // ESTUDIANTES
    // ========================================

    suspend fun listarEstudiantes(token: String) =
        api.listarEstudiantes("Bearer $token")

    // ========================================
    // CURSOS REMOTOS
    // ========================================

    suspend fun listarCursosPorUsuario(
        token: String,
        usuarioId: Int
    ): Response<List<CursoDTO>> {

        return consultarCursos(usuarioId) {

            api.listarCursosPorUsuario(
                "Bearer $token",
                usuarioId
            )
        }
    }

    suspend fun listarCursosPorEstudiante(
        token: String,
        estudianteId: Int
    ): Response<List<CursoDTO>> {

        return consultarCursos(estudianteId) {

            api.listarCursosPorEstudiante(
                "Bearer $token",
                estudianteId
            )
        }
    }

    suspend fun buscarCurso(
        token: String,
        id: Int
    ) = api.buscarCurso("Bearer $token", id)

    suspend fun crearCurso(
        token: String,
        usuarioId: Int,
        curso: CursoDTO
    ): Response<CursoDTO> {

        val respuesta = api.crearCurso(
            "Bearer $token",
            usuarioId,
            curso.copy(id = null)
        )

        if (respuesta.isSuccessful) {

            respuesta.body()?.let {

                guardarCursoLocal(
                    it,
                    usuarioId
                )
            }
        }

        return respuesta
    }

    suspend fun actualizarCurso(
        token: String,
        id: Int,
        curso: CursoDTO,
        cuentaId: Int? = null
    ): Response<CursoDTO> {

        require(id > 0)

        val respuesta = api.actualizarCurso(
            "Bearer $token",
            id,
            curso
        )

        if (respuesta.isSuccessful && cuentaId != null) {

            respuesta.body()?.let {

                guardarCursoLocal(
                    it,
                    cuentaId
                )
            }
        }

        return respuesta
    }

    suspend fun activarCurso(
        token: String,
        id: Int
    ) = api.activarCurso("Bearer $token", id)

    suspend fun desactivarCurso(
        token: String,
        id: Int,
        cuentaId: Int? = null
    ): Response<*> {

        require(id > 0)

        val respuesta = api.desactivarCurso(
            "Bearer $token",
            id
        )

        if (respuesta.isSuccessful && cuentaId != null) {

            database.withTransaction {

                val curso = cursoDao.buscarPorIdRemoto(
                    id,
                    cuentaId
                )

                if (curso != null && curso.sincronizado) {

                    cursoDao.actualizarCurso(
                        curso.copy(
                            activo = false,
                            sincronizado = true,
                            operacionPendiente = null
                        )
                    )
                }
            }
        }

        return respuesta
    }

    // ========================================
    // MATRÍCULAS
    // ========================================

    suspend fun listarMatriculasPorCurso(
        token: String,
        cursoId: Int
    ) = api.listarMatriculasPorCurso(
        "Bearer $token",
        cursoId
    )

    suspend fun listarMatriculasPorEstudiante(
        token: String,
        estudianteId: Int
    ) = api.listarMatriculasPorEstudiante(
        "Bearer $token",
        estudianteId
    )

    suspend fun buscarMatricula(
        token: String,
        id: Int
    ) = api.buscarMatricula("Bearer $token", id)

    suspend fun crearMatricula(
        token: String,
        matricula: MatriculaDTO
    ) = api.crearMatricula(
        "Bearer $token",
        matricula
    )

    suspend fun activarMatricula(
        token: String,
        id: Int
    ) = api.activarMatricula("Bearer $token", id)

    suspend fun desactivarMatricula(
        token: String,
        id: Int
    ) = api.desactivarMatricula("Bearer $token", id)

    // ========================================
    // RÚBRICAS
    // ========================================

    suspend fun listarRubricasPorUsuario(
        token: String,
        usuarioId: Int
    ) = api.listarRubricasPorUsuario(
        "Bearer $token",
        usuarioId
    )

    suspend fun buscarRubrica(
        token: String,
        id: Int
    ) = api.buscarRubrica("Bearer $token", id)

    suspend fun buscarRubricaPorEvaluacion(
        token: String,
        evaluacionId: Int
    ) = api.buscarRubricaPorEvaluacion(
        "Bearer $token",
        evaluacionId
    )

    suspend fun crearRubrica(
        token: String,
        usuarioId: Int,
        rubrica: RubricaDTO
    ) = api.crearRubrica(
        "Bearer $token",
        usuarioId,
        rubrica
    )

    suspend fun activarRubrica(
        token: String,
        id: Int
    ) = api.activarRubrica("Bearer $token", id)

    suspend fun desactivarRubrica(
        token: String,
        id: Int
    ) = api.desactivarRubrica("Bearer $token", id)

    // ========================================
    // EVALUACIONES
    // ========================================

    suspend fun listarEvaluacionesPorCurso(
        token: String,
        cursoId: Int
    ) = api.listarEvaluacionesPorCurso(
        "Bearer $token",
        cursoId
    )

    suspend fun buscarEvaluacion(
        token: String,
        id: Int
    ) = api.buscarEvaluacion("Bearer $token", id)

    suspend fun crearEvaluacion(
        token: String,
        evaluacion: EvaluacionDTO
    ) = api.crearEvaluacion(
        "Bearer $token",
        evaluacion
    )

    suspend fun actualizarEvaluacion(
        token: String,
        id: Int,
        evaluacion: EvaluacionDTO
    ) = api.actualizarEvaluacion(
        "Bearer $token",
        id,
        evaluacion
    )

    suspend fun activarEvaluacion(
        token: String,
        id: Int
    ) = api.activarEvaluacion("Bearer $token", id)

    suspend fun desactivarEvaluacion(
        token: String,
        id: Int
    ) = api.desactivarEvaluacion("Bearer $token", id)

    // ========================================
    // CALIFICACIONES
    // ========================================

    suspend fun buscarCalificacion(
        token: String,
        id: Int
    ) = api.buscarCalificacion("Bearer $token", id)

    suspend fun listarCalificacionesPorEvaluacion(
        token: String,
        evaluacionId: Int
    ) = api.listarCalificacionesPorEvaluacion(
        "Bearer $token",
        evaluacionId
    )

    suspend fun listarCalificacionesPorMatricula(
        token: String,
        matriculaId: Int
    ) = api.listarCalificacionesPorMatricula(
        "Bearer $token",
        matriculaId
    )

    suspend fun crearCalificacion(
        token: String,
        calificacion: CalificacionDTO
    ) = api.crearCalificacion(
        "Bearer $token",
        calificacion
    )
}