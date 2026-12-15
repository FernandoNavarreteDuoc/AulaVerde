package com.example.aulaverde.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.aulaverde.api.RetrofitClient
import com.example.aulaverde.data.*
import com.example.aulaverde.local.database.AulaVerdeDatabase
import com.example.aulaverde.local.entity.*
import com.example.aulaverde.local.relation.*
import com.example.aulaverde.sync.SyncManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.map
import retrofit2.Response
import java.io.IOException
import java.time.LocalDate

class ApiAcademicoRepository(context: Context) {

    private val appContext = context.applicationContext
    private val api = RetrofitClient.apiService
    private val database = AulaVerdeDatabase.obtenerInstancia(context)

    private val cursoDao = database.cursoDao()
    private val rubricaDao = database.rubricaDao()

    private val estudiantesRepo = EstudianteRepository(context)
    private val matriculasRepo = MatriculaRepository(context)
    private val proteccion = ProteccionDependencias(context)

    val offline = AcademicoOfflineRepository(context)

    private fun programarSync(cuentaId: Int) =
        SyncManager.programarSincronizacion(appContext, cuentaId)

    // ==================== ESTUDIANTES ====================

    suspend fun listarEstudiantes(token: String) =
        api.listarEstudiantes("Bearer $token")

    suspend fun listarEstudiantes(token: String, cuentaId: Int) =
        estudiantesRepo.listarRemotos(token, cuentaId)

    suspend fun obtenerEstudiantesLocales(cuentaId: Int) =
        estudiantesRepo.obtenerLocales(cuentaId)

    fun observarEstudiantesLocales(cuentaId: Int) =
        estudiantesRepo.observarLocales(cuentaId)

    suspend fun buscarEstudianteLocal(cuentaId: Int, id: Int) =
        estudiantesRepo.buscarLocal(cuentaId, id)

    // ==================== CONVERSIONES DE CURSOS ====================

    private fun convertirAEntity(
        curso: CursoDTO,
        cuentaId: Int,
        idLocal: Int = 0
    ) = CursoEntity(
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

    private fun convertirADTO(curso: CursoEntity) = CursoDTO(
        id = curso.idRemoto ?: -curso.idLocal,
        nombre = curso.nombre,
        descripcion = curso.descripcion,
        fechaCreacion = curso.fechaCreacion,
        activo = curso.activo,
        usuarioId = curso.usuarioId
    )

    private suspend fun buscarCursoEntity(cuentaId: Int, id: Int) =
        if (id < 0) cursoDao.buscarPorIdLocal(-id, cuentaId)
        else cursoDao.buscarPorIdRemoto(id, cuentaId)

    // ==================== CACHÉ DE CURSOS ====================

    private suspend fun guardarCursoLocal(
        curso: CursoDTO,
        cuentaId: Int
    ) {
        val idRemoto = curso.id ?: return
        if (idRemoto <= 0) return

        database.withTransaction {

            val existente = cursoDao.buscarPorIdRemoto(
                idRemoto, cuentaId
            )

            when {
                existente == null ->
                    cursoDao.insertarCurso(
                        convertirAEntity(curso, cuentaId)
                    )

                existente.sincronizado ->
                    cursoDao.actualizarCurso(
                        convertirAEntity(
                            curso, cuentaId, existente.idLocal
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

            val idsRemotos = cursos.mapNotNull { it.id }.toSet()

            cursoDao.listarCursos(cuentaId)
                .filter {
                    it.sincronizado && it.idRemoto !in idsRemotos
                }
                .forEach { curso ->

                    if (
                        proteccion.cursoTieneDependencias(
                            cuentaId, curso.idLocal
                        )
                    ) {
                        cursoDao.actualizarCurso(
                            curso.copy(activo = false)
                        )
                    } else {
                        cursoDao.eliminarCurso(
                            curso.idLocal, cuentaId
                        )
                    }
                }

            cursos.forEach {
                guardarCursoLocal(it, cuentaId)
            }
        }
    }

    // ==================== CONSULTAS LOCALES DE CURSOS ====================

    suspend fun obtenerCursosLocales(cuentaId: Int) =
        cursoDao.listarCursosActivos(cuentaId)
            .map { convertirADTO(it) }

    fun observarCursosLocales(cuentaId: Int) =
        cursoDao.observarCursosActivos(cuentaId).map { cursos ->
            cursos.map { convertirADTO(it) }
        }

    fun observarCursosPendientes(cuentaId: Int) =
        cursoDao.contarPendientes(cuentaId)

    suspend fun obtenerCursosPendientes(cuentaId: Int) =
        cursoDao.obtenerPendientes(cuentaId)

    fun observarCursosEnRevision(cuentaId: Int) =
        cursoDao.observarCursos(cuentaId).map { cursos ->
            cursos.count {
                it.operacionPendiente == "REVISAR_CREACION"
            }
        }

    suspend fun cursoTieneCambiosPendientes(
        cuentaId: Int,
        id: Int
    ) = buscarCursoEntity(cuentaId, id)?.sincronizado == false

    // ==================== CURSOS OFFLINE ====================

    suspend fun crearCursoLocal(
        cuentaId: Int,
        curso: CursoDTO
    ): CursoDTO {

        require(curso.nombre.isNotBlank()) {
            "El nombre del curso es obligatorio"
        }

        val nuevo = CursoEntity(
            nombre = curso.nombre.trim(),
            descripcion = curso.descripcion?.trim(),
            fechaCreacion = LocalDate.now().toString(),
            activo = true,
            usuarioId = cuentaId,
            cuentaId = cuentaId
        )

        val idLocal = cursoDao.insertarCurso(nuevo).toInt()

        programarSync(cuentaId)

        return convertirADTO(nuevo.copy(idLocal = idLocal))
    }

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

            val curso = buscarCursoEntity(cuentaId, id)
                ?: error("No se encontró el curso local")

            check(curso.operacionPendiente != "REVISAR_CREACION") {
                "La creación está pendiente de confirmación"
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
                curso.idLocal, cuentaId
            ) ?: error("No se pudo actualizar el curso")

            convertirADTO(actualizado)
        }

        programarSync(cuentaId)
        return resultado
    }

    private suspend fun comprobarMatriculasCurso(
        cuentaId: Int,
        cursoIdLocal: Int
    ) = proteccion.comprobarCurso(cuentaId, cursoIdLocal)

    suspend fun eliminarCursoLocal(cuentaId: Int, id: Int) {

        database.withTransaction {

            val curso = buscarCursoEntity(cuentaId, id)
                ?: error("No se encontró el curso local")

            check(curso.operacionPendiente != "REVISAR_CREACION") {
                "La creación está pendiente de confirmación"
            }

            comprobarMatriculasCurso(cuentaId, curso.idLocal)

            if (curso.idRemoto == null) {

                check(
                    !proteccion.cursoTieneDependencias(
                        cuentaId, curso.idLocal
                    )
                ) {
                    "El curso tiene registros asociados"
                }

                cursoDao.eliminarCursoNoSincronizado(
                    curso.idLocal, cuentaId
                )

            } else {

                cursoDao.desactivarCursoPendiente(
                    curso.idLocal, cuentaId
                )
            }
        }

        programarSync(cuentaId)
    }

    // ==================== CURSOS REMOTOS ====================

    private suspend fun consultarCursos(
        cuentaId: Int,
        solicitud: suspend () -> Response<List<CursoDTO>>
    ): Response<List<CursoDTO>> {

        val respuesta = try {
            solicitud()
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {

            val locales = obtenerCursosLocales(cuentaId)

            if (locales.isEmpty()) throw e

            return Response.success(locales)
        }

        if (respuesta.isSuccessful) {

            respuesta.body()?.let {

                guardarCursosLocales(it, cuentaId)

                return Response.success(
                    obtenerCursosLocales(cuentaId)
                )
            }

        } else if (respuesta.code() in 500..599) {

            val locales = obtenerCursosLocales(cuentaId)

            if (locales.isNotEmpty()) {
                return Response.success(locales)
            }
        }

        return respuesta
    }

    suspend fun listarCursosPorUsuario(
        token: String,
        usuarioId: Int
    ) = consultarCursos(usuarioId) {
        api.listarCursosPorUsuario("Bearer $token", usuarioId)
    }

    suspend fun listarCursosPorEstudiante(
        token: String,
        estudianteId: Int
    ) = consultarCursos(estudianteId) {
        api.listarCursosPorEstudiante(
            "Bearer $token", estudianteId
        )
    }

    suspend fun buscarCurso(token: String, id: Int) =
        api.buscarCurso("Bearer $token", id)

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
                guardarCursoLocal(it, usuarioId)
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
            "Bearer $token", id, curso
        )

        if (respuesta.isSuccessful && cuentaId != null) {
            respuesta.body()?.let {
                guardarCursoLocal(it, cuentaId)
            }
        }

        return respuesta
    }

    suspend fun activarCurso(token: String, id: Int) =
        api.activarCurso("Bearer $token", id)

    suspend fun desactivarCurso(
        token: String,
        id: Int,
        cuentaId: Int? = null
    ): Response<*> {

        require(id > 0)

        if (cuentaId != null) {

            database.withTransaction {

                cursoDao.buscarPorIdRemoto(id, cuentaId)?.let {
                    comprobarMatriculasCurso(cuentaId, it.idLocal)
                }
            }
        }

        val respuesta = api.desactivarCurso("Bearer $token", id)

        if (respuesta.isSuccessful && cuentaId != null) {

            database.withTransaction {

                val curso = cursoDao.buscarPorIdRemoto(
                    id, cuentaId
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

    // ==================== MATRÍCULAS OFFLINE ====================

    suspend fun obtenerMatriculasLocales(
        cuentaId: Int,
        cursoId: Int
    ) = matriculasRepo.obtenerLocales(cuentaId, cursoId)

    fun observarMatriculasLocales(cuentaId: Int) =
        matriculasRepo.observarLocales(cuentaId)

    fun observarMatriculasPendientes(cuentaId: Int) =
        matriculasRepo.observarPendientes(cuentaId)

    fun observarMatriculasEnRevision(cuentaId: Int) =
        matriculasRepo.observarEnRevision(cuentaId)

    suspend fun obtenerMatriculasPendientes(cuentaId: Int) =
        matriculasRepo.obtenerPendientes(cuentaId)

    suspend fun matriculaTieneCambiosPendientes(
        cuentaId: Int,
        id: Int
    ) = matriculasRepo.tieneCambiosPendientes(cuentaId, id)

    suspend fun crearMatriculaLocal(
        cuentaId: Int,
        cursoId: Int,
        estudianteId: Int
    ) = matriculasRepo.crearLocal(
        cuentaId, cursoId, estudianteId
    )

    suspend fun desactivarMatriculaLocal(
        cuentaId: Int,
        id: Int
    ) = matriculasRepo.desactivarLocal(cuentaId, id)

    // ==================== MATRÍCULAS REMOTAS ====================

    suspend fun listarMatriculasPorCurso(
        token: String,
        cursoId: Int
    ) = api.listarMatriculasPorCurso(
        "Bearer $token", cursoId
    )

    suspend fun listarMatriculasPorCurso(
        token: String,
        cuentaId: Int,
        cursoId: Int
    ) = matriculasRepo.listarRemotas(
        token, cuentaId, cursoId
    )

    suspend fun listarMatriculasPorEstudiante(
        token: String,
        estudianteId: Int
    ) = api.listarMatriculasPorEstudiante(
        "Bearer $token", estudianteId
    )

    suspend fun crearMatricula(
        token: String,
        matricula: MatriculaDTO
    ) = api.crearMatricula("Bearer $token", matricula)

    suspend fun activarMatricula(token: String, id: Int) =
        api.activarMatricula("Bearer $token", id)

    suspend fun desactivarMatricula(token: String, id: Int) =
        api.desactivarMatricula("Bearer $token", id)

    // ==================== CONVERSIONES DE RÚBRICAS ====================

    private fun convertirRubricaADTO(
        completa: RubricaCompleta
    ): RubricaDTO {

        val rubrica = completa.rubrica

        return RubricaDTO(
            id = rubrica.idRemoto ?: -rubrica.idLocal,
            nombre = rubrica.nombre,
            descripcion = rubrica.descripcion,
            puntajeTotal = rubrica.puntajeTotal,
            fechaCreacion = rubrica.fechaCreacion,
            activo = rubrica.activo,
            usuarioId = rubrica.usuarioId,

            criterios = completa.criterios
                .sortedBy { it.criterio.orden }
                .map { item ->

                    val criterio = item.criterio

                    CriterioDTO(
                        id = criterio.idRemoto ?: -criterio.idLocal,
                        nombre = criterio.nombre,
                        descripcion = criterio.descripcion,
                        puntajeMaximo = criterio.puntajeMaximo,
                        orden = criterio.orden,

                        niveles = item.niveles
                            .sortedBy { it.orden }
                            .map { nivel ->

                                NivelDesempenoDTO(
                                    id = nivel.idRemoto
                                        ?: -nivel.idLocal,
                                    nombre = nivel.nombre,
                                    descripcion = nivel.descripcion,
                                    puntaje = nivel.puntaje,
                                    orden = nivel.orden
                                )
                            }
                    )
                }
        )
    }

    private fun convertirRubricaAEntity(
        rubrica: RubricaDTO,
        cuentaId: Int,
        idLocal: Int = 0,
        sincronizado: Boolean = true
    ) = RubricaCompleta(

        rubrica = RubricaEntity(
            idLocal = idLocal,
            idRemoto = rubrica.id.takeIf { sincronizado },
            nombre = rubrica.nombre,
            descripcion = rubrica.descripcion,
            puntajeTotal = rubrica.puntajeTotal,
            fechaCreacion = rubrica.fechaCreacion,
            activo = rubrica.activo,
            usuarioId = rubrica.usuarioId,
            cuentaId = cuentaId,
            sincronizado = sincronizado,
            operacionPendiente = if (sincronizado) null else "CREAR"
        ),

        criterios = rubrica.criterios.map { criterio ->

            CriterioConNiveles(

                criterio = CriterioEntity(
                    idRemoto = criterio.id.takeIf { sincronizado },
                    nombre = criterio.nombre,
                    descripcion = criterio.descripcion,
                    puntajeMaximo = criterio.puntajeMaximo,
                    orden = criterio.orden,
                    rubricaIdLocal = idLocal
                ),

                niveles = criterio.niveles.map { nivel ->

                    NivelDesempenoEntity(
                        idRemoto = nivel.id.takeIf { sincronizado },
                        nombre = nivel.nombre,
                        descripcion = nivel.descripcion,
                        puntaje = nivel.puntaje,
                        orden = nivel.orden,
                        criterioIdLocal = 0
                    )
                }
            )
        }
    )

    private suspend fun buscarRubricaEntity(
        cuentaId: Int,
        id: Int
    ) = if (id < 0) {
        rubricaDao.buscarPorIdLocal(-id, cuentaId)
    } else {
        rubricaDao.buscarPorIdRemoto(id, cuentaId)
    }

    // ==================== CACHÉ DE RÚBRICAS ====================

    private suspend fun guardarRubricaLocal(
        rubrica: RubricaDTO,
        cuentaId: Int
    ) {
        val idRemoto = rubrica.id ?: return
        if (idRemoto <= 0) return

        database.withTransaction {

            val existente = rubricaDao.buscarPorIdRemoto(
                idRemoto, cuentaId
            )

            if (existente == null) {

                rubricaDao.insertarRubricaCompleta(
                    convertirRubricaAEntity(rubrica, cuentaId)
                )

            } else if (existente.rubrica.sincronizado) {

                val idLocal = existente.rubrica.idLocal

                // Conservar los criterios de rúbricas utilizadas.

                if (
                    proteccion.rubricaTieneDependencias(
                        cuentaId, idLocal
                    )
                ) {
                    rubricaDao.actualizarRubrica(
                        existente.rubrica.copy(
                            activo = rubrica.activo
                        )
                    )

                    return@withTransaction
                }

                val completa = convertirRubricaAEntity(
                    rubrica, cuentaId, idLocal
                )

                rubricaDao.actualizarRubrica(completa.rubrica)

                rubricaDao.eliminarCriteriosDeRubrica(
                    idLocal, cuentaId
                )

                completa.criterios.forEach { item ->

                    val criterioId = rubricaDao.insertarCriterio(
                        item.criterio.copy(
                            rubricaIdLocal = idLocal
                        )
                    ).toInt()

                    rubricaDao.insertarNiveles(
                        item.niveles.map {
                            it.copy(criterioIdLocal = criterioId)
                        }
                    )
                }
            }
        }
    }

    private suspend fun guardarRubricasLocales(
        rubricas: List<RubricaDTO>,
        cuentaId: Int
    ) {
        database.withTransaction {

            rubricas.forEach {
                guardarRubricaLocal(it, cuentaId)
            }
        }
    }

    // ==================== CONSULTAS LOCALES DE RÚBRICAS ====================

    suspend fun obtenerRubricasLocales(cuentaId: Int) =
        rubricaDao.listarRubricas(cuentaId)
            .filter { it.rubrica.activo != false }
            .map { convertirRubricaADTO(it) }

    fun observarRubricasLocales(cuentaId: Int) =
        rubricaDao.observarRubricasActivas(cuentaId).map { rubricas ->
            rubricas.map { convertirRubricaADTO(it) }
        }

    fun observarRubricasPendientes(cuentaId: Int) =
        rubricaDao.contarPendientes(cuentaId)

    suspend fun obtenerRubricasPendientes(cuentaId: Int) =
        rubricaDao.obtenerPendientes(cuentaId)

    fun observarRubricasEnRevision(cuentaId: Int) =
        rubricaDao.observarRubricas(cuentaId).map { rubricas ->
            rubricas.count {
                it.rubrica.operacionPendiente == "REVISAR_CREACION"
            }
        }

    suspend fun buscarRubricaLocal(cuentaId: Int, id: Int) =
        buscarRubricaEntity(cuentaId, id)?.let {
            convertirRubricaADTO(it)
        }

    suspend fun rubricaTieneCambiosPendientes(
        cuentaId: Int,
        id: Int
    ) = buscarRubricaEntity(cuentaId, id)
        ?.rubrica?.sincronizado == false

    // ==================== RÚBRICAS OFFLINE ====================

    suspend fun crearRubricaLocal(
        cuentaId: Int,
        rubrica: RubricaDTO
    ): RubricaDTO {

        require(rubrica.nombre.isNotBlank()) {
            "El nombre de la rúbrica es obligatorio"
        }

        require(rubrica.criterios.isNotEmpty()) {
            "Agrega al menos un criterio"
        }

        require(rubrica.criterios.all {
            it.nombre.isNotBlank() &&
                    it.niveles.isNotEmpty() &&
                    it.puntajeMaximo > 0
        }) {
            "Revisa los criterios de la rúbrica"
        }

        require(
            rubrica.criterios.distinctBy { it.orden }.size ==
                    rubrica.criterios.size
        ) {
            "Los criterios deben tener órdenes diferentes"
        }

        require(rubrica.criterios.all {
            it.niveles.distinctBy { nivel -> nivel.orden }.size ==
                    it.niveles.size
        }) {
            "Los niveles deben tener órdenes diferentes"
        }

        require(rubrica.criterios.all { criterio ->
            criterio.niveles.all { nivel ->
                nivel.puntaje in 0..criterio.puntajeMaximo
            }
        }) {
            "Los puntajes de los niveles no son válidos"
        }

        val nueva = rubrica.copy(
            id = null,
            nombre = rubrica.nombre.trim(),
            descripcion = rubrica.descripcion?.trim(),
            puntajeTotal = rubrica.criterios.sumOf {
                it.puntajeMaximo
            },
            fechaCreacion = LocalDate.now().toString(),
            activo = true,
            usuarioId = cuentaId
        )

        val resultado = database.withTransaction {

            val completa = convertirRubricaAEntity(
                nueva, cuentaId, sincronizado = false
            )

            val idLocal = rubricaDao.insertarRubricaCompleta(
                completa
            ).toInt()

            val guardada = rubricaDao.buscarPorIdLocal(
                idLocal, cuentaId
            ) ?: error("No se pudo recuperar la rúbrica local")

            convertirRubricaADTO(guardada)
        }

        programarSync(cuentaId)
        return resultado
    }

    suspend fun desactivarRubricaLocal(
        cuentaId: Int,
        id: Int
    ) {
        database.withTransaction {

            val rubrica = buscarRubricaEntity(
                cuentaId, id
            )?.rubrica ?: error("No se encontró la rúbrica local")

            check(rubrica.operacionPendiente != "REVISAR_CREACION") {
                "La creación está pendiente de confirmación"
            }

            proteccion.comprobarRubrica(
                cuentaId, rubrica.idLocal
            )

            if (rubrica.idRemoto == null) {

                check(rubrica.operacionPendiente == "CREAR") {
                    "La rúbrica tiene una operación pendiente"
                }

                check(
                    !proteccion.rubricaTieneDependencias(
                        cuentaId, rubrica.idLocal
                    )
                ) {
                    "La rúbrica tiene evaluaciones asociadas"
                }

                rubricaDao.eliminarRubricaNoSincronizada(
                    rubrica.idLocal, cuentaId
                )

            } else {

                rubricaDao.desactivarRubricaPendiente(
                    rubrica.idLocal, cuentaId
                )
            }
        }

        programarSync(cuentaId)
    }

    // ==================== RÚBRICAS REMOTAS ====================

    suspend fun listarRubricasPorUsuario(
        token: String,
        usuarioId: Int
    ): Response<List<RubricaDTO>> {

        val respuesta = api.listarRubricasPorUsuario(
            "Bearer $token", usuarioId
        )

        if (respuesta.isSuccessful) {
            respuesta.body()?.let {
                guardarRubricasLocales(it, usuarioId)
            }
        }

        return respuesta
    }

    suspend fun buscarRubrica(token: String, id: Int) =
        api.buscarRubrica("Bearer $token", id)

    suspend fun buscarRubricaPorEvaluacion(
        token: String,
        evaluacionId: Int
    ) = api.buscarRubricaPorEvaluacion(
        "Bearer $token", evaluacionId
    )

    suspend fun crearRubrica(
        token: String,
        usuarioId: Int,
        rubrica: RubricaDTO
    ) = api.crearRubrica(
        "Bearer $token", usuarioId, rubrica
    )

    suspend fun activarRubrica(token: String, id: Int) =
        api.activarRubrica("Bearer $token", id)

    suspend fun desactivarRubrica(token: String, id: Int) =
        api.desactivarRubrica("Bearer $token", id)

    // ==================== EVALUACIONES OFFLINE ====================

    fun observarEvaluacionesLocales(cuentaId: Int) =
        offline.observarEvaluacionesLocales(cuentaId)

    fun observarEvaluacionesPendientes(cuentaId: Int) =
        offline.observarEvaluacionesPendientes(cuentaId)

    fun observarEvaluacionesEnRevision(cuentaId: Int) =
        offline.observarEvaluacionesEnRevision(cuentaId)

    suspend fun obtenerEvaluacionesPendientes(cuentaId: Int) =
        offline.obtenerEvaluacionesPendientes(cuentaId)

    suspend fun obtenerEvaluacionesLocales(
        cuentaId: Int,
        cursoId: Int
    ) = offline.obtenerEvaluacionesLocales(cuentaId, cursoId)

    suspend fun evaluacionTieneCambiosPendientes(
        cuentaId: Int,
        id: Int
    ) = offline.evaluacionTieneCambiosPendientes(cuentaId, id)

    suspend fun crearEvaluacionLocal(
        cuentaId: Int,
        cursoId: Int,
        rubricaId: Int,
        nombre: String,
        descripcion: String,
        exigencia: Int = 60,
        fecha: String = LocalDate.now().toString()
    ) = offline.crearEvaluacionLocal(
        cuentaId, cursoId, rubricaId,
        nombre, descripcion, exigencia, fecha
    )

    suspend fun desactivarEvaluacionLocal(
        cuentaId: Int,
        id: Int
    ) = offline.desactivarEvaluacionLocal(cuentaId, id)

    suspend fun listarEvaluacionesPorCurso(
        token: String,
        cuentaId: Int,
        cursoId: Int
    ) = offline.listarEvaluacionesPorCurso(
        token, cuentaId, cursoId
    )

    // ==================== EVALUACIONES REMOTAS ====================

    suspend fun listarEvaluacionesPorCurso(
        token: String,
        cursoId: Int
    ) = api.listarEvaluacionesPorCurso(
        "Bearer $token", cursoId
    )

    suspend fun buscarEvaluacion(token: String, id: Int) =
        api.buscarEvaluacion("Bearer $token", id)

    suspend fun crearEvaluacion(
        token: String,
        evaluacion: EvaluacionDTO
    ) = api.crearEvaluacion("Bearer $token", evaluacion)

    suspend fun actualizarEvaluacion(
        token: String,
        id: Int,
        evaluacion: EvaluacionDTO
    ) = api.actualizarEvaluacion(
        "Bearer $token", id, evaluacion
    )

    suspend fun activarEvaluacion(token: String, id: Int) =
        api.activarEvaluacion("Bearer $token", id)

    suspend fun desactivarEvaluacion(token: String, id: Int) =
        api.desactivarEvaluacion("Bearer $token", id)

    // ==================== CALIFICACIONES OFFLINE ====================

    fun observarCalificacionesLocales(cuentaId: Int) =
        offline.observarCalificacionesLocales(cuentaId)

    fun observarCalificacionesPendientes(cuentaId: Int) =
        offline.observarCalificacionesPendientes(cuentaId)

    fun observarCalificacionesEnRevision(cuentaId: Int) =
        offline.observarCalificacionesEnRevision(cuentaId)

    suspend fun obtenerCalificacionesPendientes(cuentaId: Int) =
        offline.obtenerCalificacionesPendientes(cuentaId)

    suspend fun obtenerCalificacionesLocales(
        cuentaId: Int,
        evaluacionId: Int
    ) = offline.obtenerCalificacionesLocales(
        cuentaId, evaluacionId
    )

    suspend fun crearCalificacionLocal(
        cuentaId: Int,
        evaluacionId: Int,
        matriculaId: Int,
        nivelesSeleccionados: Map<Int, Int>,
        observacion: String = ""
    ) = offline.crearCalificacionLocal(
        cuentaId, evaluacionId, matriculaId,
        nivelesSeleccionados, observacion
    )

    suspend fun eliminarCalificacionLocal(
        cuentaId: Int,
        id: Int
    ) = offline.eliminarCalificacionLocal(cuentaId, id)

    suspend fun listarCalificacionesPorEvaluacion(
        token: String,
        cuentaId: Int,
        evaluacionId: Int
    ) = offline.listarCalificacionesPorEvaluacion(
        token, cuentaId, evaluacionId
    )

    // ==================== CALIFICACIONES REMOTAS ====================

    suspend fun buscarCalificacion(token: String, id: Int) =
        api.buscarCalificacion("Bearer $token", id)

    suspend fun listarCalificacionesPorEvaluacion(
        token: String,
        evaluacionId: Int
    ) = api.listarCalificacionesPorEvaluacion(
        "Bearer $token", evaluacionId
    )

    suspend fun listarCalificacionesPorMatricula(
        token: String,
        matriculaId: Int
    ) = api.listarCalificacionesPorMatricula(
        "Bearer $token", matriculaId
    )

    suspend fun crearCalificacion(
        token: String,
        calificacion: CalificacionDTO
    ) = api.crearCalificacion("Bearer $token", calificacion)
}