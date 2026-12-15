package com.example.aulaverde.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aulaverde.data.*
import com.example.aulaverde.local.database.AulaVerdeDatabase
import com.example.aulaverde.network.NetworkMonitor
import com.example.aulaverde.repository.ApiAcademicoRepository
import com.example.aulaverde.repository.ProfesorRepository
import com.example.aulaverde.sync.SyncManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import retrofit2.Response
import java.time.LocalDate
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class AcademicoViewModel(application: Application) :
    AndroidViewModel(application) {

    private val repository = ApiAcademicoRepository(application)
    private val networkMonitor = NetworkMonitor(application)
    private val database = AulaVerdeDatabase.obtenerInstancia(application)
    private val cursoDao = database.cursoDao()
    private val rubricaDao = database.rubricaDao()
    private val evaluacionDao = database.evaluacionDao()

    private var token: String? = null
    private var usuario: UsuarioDTO? = null
    private var trabajo: Job? = null
    private var observadorDatos: Job? = null

    private var todasLasMatriculas = emptyList<MatriculaDTO>()
    private var todasLasEvaluaciones = emptyList<EvaluacionDTO>()
    private var todasLasCalificaciones = emptyList<CalificacionDTO>()

    val esDocenteOInstructor: Boolean
        get() = usuario?.rol?.nombre in listOf("DOCENTE", "INSTRUCTOR")

    // ==================== DATOS ====================

    var cursos by mutableStateOf<List<CursoDTO>>(emptyList())
        private set

    var estudiantes by mutableStateOf<List<UsuarioDTO>>(emptyList())
        private set

    var matriculas by mutableStateOf<List<MatriculaDTO>>(emptyList())
        private set

    var rubricas by mutableStateOf<List<RubricaDTO>>(emptyList())
        private set

    var evaluaciones by mutableStateOf<List<EvaluacionDTO>>(emptyList())
        private set

    var calificaciones by mutableStateOf<List<CalificacionDTO>>(emptyList())
        private set

    // ==================== SELECCIONES ====================

    var cursoSeleccionado by mutableStateOf<CursoDTO?>(null)
        private set

    var rubricaSeleccionada by mutableStateOf<RubricaDTO?>(null)
        private set

    var evaluacionSeleccionada by mutableStateOf<EvaluacionDTO?>(null)
        private set

    // ==================== ESTADOS ====================

    var cargando by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    var mensaje by mutableStateOf<String?>(null)
        private set

    // ==================== SINCRONIZACIÓN ====================

    var cursosPendientes by mutableStateOf(0)
        private set

    var cursosEnRevision by mutableStateOf(0)
        private set

    var rubricasPendientes by mutableStateOf(0)
        private set

    var rubricasEnRevision by mutableStateOf(0)
        private set

    var matriculasPendientes by mutableStateOf(0)
        private set

    var matriculasEnRevision by mutableStateOf(0)
        private set

    var evaluacionesPendientes by mutableStateOf(0)
        private set

    var evaluacionesEnRevision by mutableStateOf(0)
        private set

    var calificacionesPendientes by mutableStateOf(0)
        private set

    var calificacionesEnRevision by mutableStateOf(0)
        private set

    val totalPendientes: Int
        get() = cursosPendientes +
                rubricasPendientes +
                matriculasPendientes +
                evaluacionesPendientes +
                calificacionesPendientes

    val totalEnRevision: Int
        get() = cursosEnRevision +
                rubricasEnRevision +
                matriculasEnRevision +
                evaluacionesEnRevision +
                calificacionesEnRevision

    // ==================== SESIÓN ====================

    fun configurarSesion(token: String, usuario: UsuarioDTO) {

        cerrarSesion(
            cancelarSync = this.usuario?.id != usuario.id
        )

        this.token = token
        this.usuario = usuario

        observarDatosLocales(usuario.id)

        if (esDocenteOInstructor) {
            SyncManager.programarSincronizacion(
                getApplication<Application>(),
                usuario.id
            )
        }

        cargarDatos()
    }

    fun cerrarSesion(cancelarSync: Boolean = true) {

        if (cancelarSync) {
            usuario?.id?.let {
                SyncManager.cancelarSincronizacion(
                    getApplication<Application>(), it
                )
            }
        }

        trabajo?.cancel()
        observadorDatos?.cancel()

        trabajo = null
        observadorDatos = null

        token = null
        usuario = null

        cursos = emptyList()
        estudiantes = emptyList()
        rubricas = emptyList()

        todasLasMatriculas = emptyList()
        todasLasEvaluaciones = emptyList()
        todasLasCalificaciones = emptyList()

        limpiarSeleccionCurso()

        cursosPendientes = 0
        cursosEnRevision = 0
        rubricasPendientes = 0
        rubricasEnRevision = 0
        matriculasPendientes = 0
        matriculasEnRevision = 0
        evaluacionesPendientes = 0
        evaluacionesEnRevision = 0
        calificacionesPendientes = 0
        calificacionesEnRevision = 0

        cargando = false
        limpiarMensajes()
    }

    fun configurarProfesorRepository(repo: ProfesorRepository) {
        // Compatibilidad con MainActivity.
    }

    // ==================== OBSERVADORES ROOM ====================

    private fun observarDatosLocales(cuentaId: Int) {

        observadorDatos?.cancel()

        observadorDatos = viewModelScope.launch {

            launch {
                repository.observarCursosLocales(cuentaId).collect {
                    cursos = it
                    actualizarSeleccionCurso(cuentaId, it)
                }
            }

            if (esDocenteOInstructor) {

                launch {
                    repository.observarEstudiantesLocales(cuentaId).collect {
                        estudiantes = it.filter { estudiante ->
                            estudiante.activo
                        }
                    }
                }

                launch {
                    repository.observarRubricasLocales(cuentaId).collect {
                        rubricas = it
                        actualizarRubricaSeleccionada(cuentaId)
                    }
                }

                launch {
                    repository.observarMatriculasLocales(cuentaId).collect {
                        todasLasMatriculas = it
                        actualizarMatriculasSeleccionadas()
                    }
                }

                launch {
                    repository.observarEvaluacionesLocales(cuentaId).collect {
                        todasLasEvaluaciones = it
                        actualizarEvaluacionesSeleccionadas(cuentaId)
                    }
                }

                launch {
                    repository.observarCalificacionesLocales(cuentaId).collect {
                        todasLasCalificaciones = it
                        actualizarCalificacionesSeleccionadas()
                    }
                }

                launch {
                    repository.observarCursosPendientes(cuentaId).collect {
                        cursosPendientes = it
                    }
                }

                launch {
                    repository.observarCursosEnRevision(cuentaId).collect {
                        cursosEnRevision = it
                    }
                }

                launch {
                    repository.observarRubricasPendientes(cuentaId).collect {
                        rubricasPendientes = it
                    }
                }

                launch {
                    repository.observarRubricasEnRevision(cuentaId).collect {
                        rubricasEnRevision = it
                    }
                }

                launch {
                    repository.observarMatriculasPendientes(cuentaId).collect {
                        matriculasPendientes = it
                    }
                }

                launch {
                    repository.observarMatriculasEnRevision(cuentaId).collect {
                        matriculasEnRevision = it
                    }
                }

                launch {
                    repository.observarEvaluacionesPendientes(cuentaId).collect {
                        evaluacionesPendientes = it
                    }
                }

                launch {
                    repository.observarEvaluacionesEnRevision(cuentaId).collect {
                        evaluacionesEnRevision = it
                    }
                }

                launch {
                    repository.observarCalificacionesPendientes(cuentaId).collect {
                        calificacionesPendientes = it
                    }
                }

                launch {
                    repository.observarCalificacionesEnRevision(cuentaId).collect {
                        calificacionesEnRevision = it
                    }
                }
            }
        }
    }

    // ==================== ACTUALIZAR SELECCIONES ====================

    private suspend fun actualizarSeleccionCurso(
        cuentaId: Int,
        lista: List<CursoDTO>
    ) {

        val seleccionado = cursoSeleccionado ?: return
        val id = seleccionado.id ?: return

        var actualizado = lista.find { it.id == id }

        if (actualizado == null && id < 0) {

            val local = cursoDao.buscarPorIdLocal(-id, cuentaId)

            actualizado = local?.idRemoto?.let { remoto ->
                lista.find { it.id == remoto }
            }
        }

        if (
            usuario?.id != cuentaId ||
            cursoSeleccionado?.id != id
        ) return

        if (actualizado == null) {

            limpiarSeleccionCurso()

        } else {

            cursoSeleccionado = actualizado

            if (esDocenteOInstructor) {
                actualizarMatriculasSeleccionadas()
                actualizarEvaluacionesSeleccionadas(cuentaId)
            }
        }
    }

    private suspend fun actualizarRubricaSeleccionada(
        cuentaId: Int
    ) {

        val seleccionada = rubricaSeleccionada ?: return
        val id = seleccionada.id ?: return

        var actualizada = rubricas.find { it.id == id }

        if (actualizada == null && id < 0) {

            val local = rubricaDao.buscarPorIdLocal(
                -id, cuentaId
            )

            actualizada = local?.rubrica?.idRemoto?.let { remoto ->
                rubricas.find { it.id == remoto }
            }
        }

        if (
            usuario?.id != cuentaId ||
            rubricaSeleccionada?.id != id
        ) return

        if (actualizada != null) {
            rubricaSeleccionada = actualizada
        }
    }

    private fun actualizarMatriculasSeleccionadas() {

        val cursoId = cursoSeleccionado?.id

        matriculas = todasLasMatriculas.filter {
            it.cursoId == cursoId && it.activo != false
        }
    }

    private suspend fun actualizarEvaluacionesSeleccionadas(
        cuentaId: Int
    ) {

        val cursoId = cursoSeleccionado?.id

        evaluaciones = todasLasEvaluaciones.filter {
            it.cursoId == cursoId && it.activo != false
        }

        val seleccionada = evaluacionSeleccionada ?: return
        val id = seleccionada.id ?: return

        var actualizada = evaluaciones.find { it.id == id }

        if (actualizada == null && id < 0) {

            val local = evaluacionDao.buscarPorIdLocal(
                -id, cuentaId
            )

            actualizada = local?.idRemoto?.let { remoto ->
                evaluaciones.find { it.id == remoto }
            }
        }

        if (
            usuario?.id != cuentaId ||
            evaluacionSeleccionada?.id != id ||
            cursoSeleccionado?.id != cursoId
        ) return

        if (actualizada != null) {

            evaluacionSeleccionada = actualizada

            rubricaSeleccionada = repository.buscarRubricaLocal(
                cuentaId, actualizada.rubricaId
            )

            actualizarCalificacionesSeleccionadas()

        } else {

            val local = if (id < 0) {
                evaluacionDao.buscarPorIdLocal(-id, cuentaId)
            } else {
                evaluacionDao.buscarPorIdRemoto(id, cuentaId)
            }

            if (local == null || local.activo == false) {
                limpiarSeleccionEvaluacion()
            }
        }
    }

    private fun actualizarCalificacionesSeleccionadas() {

        val evaluacionId = evaluacionSeleccionada?.id

        calificaciones = todasLasCalificaciones.filter {
            it.evaluacionId == evaluacionId
        }
    }

    fun esCursoLocal(curso: CursoDTO) =
        (curso.id ?: 0) < 0

    fun esRubricaLocal(rubrica: RubricaDTO) =
        (rubrica.id ?: 0) < 0

    fun esMatriculaLocal(matricula: MatriculaDTO) =
        (matricula.id ?: 0) < 0

    fun esEvaluacionLocal(evaluacion: EvaluacionDTO) =
        (evaluacion.id ?: 0) < 0

    fun esCalificacionLocal(calificacion: CalificacionDTO) =
        (calificacion.id ?: 0) < 0

    private fun limpiarSeleccionEvaluacion() {

        evaluacionSeleccionada = null
        rubricaSeleccionada = null
        calificaciones = emptyList()
    }

    private fun limpiarSeleccionCurso() {

        cursoSeleccionado = null
        matriculas = emptyList()
        evaluaciones = emptyList()

        limpiarSeleccionEvaluacion()
    }

    // ==================== CARGAR DATOS ====================

    fun cargarDatos() {

        val cuentaId = usuario?.id ?: return

        ejecutar { tokenActual ->

            cursos = repository.obtenerCursosLocales(cuentaId)

            if (esDocenteOInstructor) {

                estudiantes = repository
                    .obtenerEstudiantesLocales(cuentaId)
                    .filter { it.activo }

                rubricas = repository.obtenerRubricasLocales(cuentaId)

                if (!hayConexion()) {

                    mensaje = "Mostrando datos almacenados sin conexión"

                    return@ejecutar
                }

                cursos = obtenerDatos(
                    repository.listarCursosPorUsuario(
                        tokenActual, cuentaId
                    )
                )

                estudiantes = obtenerDatos(
                    repository.listarEstudiantes(
                        tokenActual, cuentaId
                    )
                ).filter { it.activo }

                comprobarRespuesta(
                    repository.listarRubricasPorUsuario(
                        tokenActual, cuentaId
                    )
                )

                rubricas = repository.obtenerRubricasLocales(cuentaId)

                // Descargar matrículas, evaluaciones y notas.

                for (curso in cursos) {

                    val cursoId = curso.id ?: continue

                    if (cursoId <= 0) continue

                    comprobarRespuesta(
                        repository.listarMatriculasPorCurso(
                            tokenActual, cuentaId, cursoId
                        )
                    )

                    val evaluacionesCurso = obtenerDatos(
                        repository.listarEvaluacionesPorCurso(
                            tokenActual, cuentaId, cursoId
                        )
                    )

                    for (evaluacion in evaluacionesCurso) {

                        val evaluacionId = evaluacion.id ?: continue

                        if (evaluacionId <= 0) continue

                        comprobarRespuesta(
                            repository.listarCalificacionesPorEvaluacion(
                                tokenActual,
                                cuentaId,
                                evaluacionId
                            )
                        )
                    }
                }

                actualizarSeleccionCurso(cuentaId, cursos)

            } else {

                if (!hayConexion()) {

                    mensaje = "Sin conexión a Internet"

                    return@ejecutar
                }

                cursos = obtenerDatos(
                    repository.listarCursosPorEstudiante(
                        tokenActual, cuentaId
                    )
                )

                matriculas = obtenerDatos(
                    repository.listarMatriculasPorEstudiante(
                        tokenActual, cuentaId
                    )
                ).filter { it.activo != false }

                val notas = mutableListOf<CalificacionDTO>()

                for (matricula in matriculas) {

                    val id = matricula.id ?: continue

                    notas.addAll(
                        obtenerDatos(
                            repository.listarCalificacionesPorMatricula(
                                tokenActual, id
                            )
                        )
                    )
                }

                calificaciones = notas
            }
        }
    }

    // ==================== ESTUDIANTES ====================

    fun obtenerNombreEstudiante(estudianteId: Int): String =
        estudiantes.find { it.id == estudianteId }?.let {
            "${it.nombre} ${it.apellido}".trim()
        } ?: "Estudiante #$estudianteId"

    fun recargarEstudiantes() {

        if (!comprobarPermisos()) return

        val cuentaId = usuario?.id ?: return

        ejecutar { tokenActual ->

            estudiantes = repository
                .obtenerEstudiantesLocales(cuentaId)
                .filter { it.activo }

            if (hayConexion()) {

                estudiantes = obtenerDatos(
                    repository.listarEstudiantes(
                        tokenActual, cuentaId
                    )
                ).filter { it.activo }

            } else {

                mensaje = "Mostrando estudiantes almacenados"
            }
        }
    }

    // ==================== CURSOS ====================

    fun crearCurso(
        nombre: String,
        descripcion: String
    ) {

        if (!comprobarPermisos()) return

        val cuentaId = usuario?.id ?: return

        if (nombre.isBlank()) {

            error = "Ingresa el nombre del curso"

            return
        }

        ejecutar {

            val nuevo = CursoDTO(
                nombre = nombre.trim(),
                descripcion = descripcion.trim(),
                fechaCreacion = LocalDate.now().toString(),
                activo = true,
                usuarioId = cuentaId
            )

            repository.crearCursoLocal(cuentaId, nuevo)

            mensaje = mensajeGuardado("Curso")
        }
    }

    fun actualizarCurso(
        curso: CursoDTO,
        nombre: String,
        descripcion: String
    ) {

        if (!comprobarPermisos()) return

        val cuentaId = usuario?.id ?: return
        val id = curso.id ?: return

        if (nombre.isBlank()) {

            error = "Ingresa el nombre del curso"

            return
        }

        ejecutar {

            repository.actualizarCursoLocal(
                cuentaId,
                id,
                nombre,
                descripcion
            )

            mensaje = "Curso actualizado. Se sincronizará automáticamente."
        }
    }

    fun eliminarCurso(curso: CursoDTO) {

        if (!comprobarPermisos()) return

        val cuentaId = usuario?.id ?: return
        val id = curso.id ?: return

        ejecutar {

            repository.eliminarCursoLocal(cuentaId, id)

            if (cursoSeleccionado?.id == id) {
                limpiarSeleccionCurso()
            }

            mensaje = "Curso desactivado correctamente"
        }
    }

    fun seleccionarCurso(curso: CursoDTO) {

        val cuentaId = usuario?.id ?: return
        val cursoId = curso.id ?: return

        if (cargando) return

        cursoSeleccionado = curso
        evaluaciones = emptyList()

        if (esDocenteOInstructor) {

            limpiarSeleccionEvaluacion()
            actualizarMatriculasSeleccionadas()

            ejecutar { tokenActual ->

                matriculas = repository.obtenerMatriculasLocales(
                    cuentaId, cursoId
                )

                evaluaciones = repository.obtenerEvaluacionesLocales(
                    cuentaId, cursoId
                )

                if (cursoId > 0 && hayConexion()) {

                    matriculas = obtenerDatos(
                        repository.listarMatriculasPorCurso(
                            tokenActual, cuentaId, cursoId
                        )
                    )

                    evaluaciones = obtenerDatos(
                        repository.listarEvaluacionesPorCurso(
                            tokenActual, cuentaId, cursoId
                        )
                    )
                }
            }

        } else {

            evaluacionSeleccionada = null
            rubricaSeleccionada = null

            if (!hayConexion()) return

            ejecutar { tokenActual ->

                evaluaciones = obtenerDatos(
                    repository.listarEvaluacionesPorCurso(
                        tokenActual, cursoId
                    )
                )
            }
        }
    }

    // ==================== MATRÍCULAS ====================

    fun matricularEstudiante(estudianteId: Int) {

        if (!comprobarPermisos()) return

        val cuentaId = usuario?.id ?: return

        val cursoId = cursoSeleccionado?.id ?: run {

            error = "Selecciona un curso"

            return
        }

        ejecutar {

            repository.crearMatriculaLocal(
                cuentaId, cursoId, estudianteId
            )

            mensaje = mensajeGuardado("Matrícula")
        }
    }

    fun eliminarMatricula(matricula: MatriculaDTO) {

        if (!comprobarPermisos()) return

        val cuentaId = usuario?.id ?: return
        val id = matricula.id ?: return

        ejecutar {

            repository.desactivarMatriculaLocal(
                cuentaId, id
            )

            mensaje = "Matrícula desactivada correctamente"
        }
    }

    fun recargarMatriculas() {

        if (!comprobarPermisos()) return

        val cuentaId = usuario?.id ?: return
        val cursoId = cursoSeleccionado?.id ?: return

        ejecutar { tokenActual ->

            matriculas = repository.obtenerMatriculasLocales(
                cuentaId, cursoId
            )

            if (cursoId > 0 && hayConexion()) {

                matriculas = obtenerDatos(
                    repository.listarMatriculasPorCurso(
                        tokenActual, cuentaId, cursoId
                    )
                )
            }
        }
    }

    // ==================== RÚBRICAS ====================

    fun crearRubrica(rubrica: RubricaDTO) {

        if (!comprobarPermisos()) return

        val cuentaId = usuario?.id ?: return

        ejecutar {

            repository.crearRubricaLocal(
                cuentaId, rubrica
            )

            mensaje = mensajeGuardado("Rúbrica")
        }
    }

    fun seleccionarRubrica(rubrica: RubricaDTO) {

        rubricaSeleccionada = rubrica
    }

    fun eliminarRubrica(rubrica: RubricaDTO) {

        if (!comprobarPermisos()) return

        val cuentaId = usuario?.id ?: return
        val id = rubrica.id ?: return

        ejecutar {

            repository.desactivarRubricaLocal(
                cuentaId, id
            )

            if (rubricaSeleccionada?.id == id) {
                rubricaSeleccionada = null
            }

            mensaje = "Rúbrica desactivada correctamente"
        }
    }

    fun recargarRubricas() {

        if (!comprobarPermisos()) return

        val cuentaId = usuario?.id ?: return

        ejecutar { tokenActual ->

            rubricas = repository.obtenerRubricasLocales(cuentaId)

            if (hayConexion()) {

                comprobarRespuesta(
                    repository.listarRubricasPorUsuario(
                        tokenActual, cuentaId
                    )
                )

                rubricas = repository.obtenerRubricasLocales(cuentaId)
            }
        }
    }

    // ==================== EVALUACIONES ====================

    fun crearEvaluacion(
        nombre: String,
        descripcion: String,
        rubricaId: Int,
        exigencia: Int = 60,
        fecha: String = LocalDate.now().toString()
    ) {

        if (!comprobarPermisos()) return

        val cuentaId = usuario?.id ?: return

        val cursoId = cursoSeleccionado?.id ?: run {

            error = "Selecciona un curso"

            return
        }

        if (nombre.isBlank()) {

            error = "Ingresa el nombre de la evaluación"

            return
        }

        if (exigencia !in 1..99) {

            error = "La exigencia debe estar entre 1 y 99"

            return
        }

        try {

            LocalDate.parse(fecha)

        } catch (e: Exception) {

            error = "La fecha debe tener formato yyyy-MM-dd"

            return
        }

        ejecutar {

            repository.crearEvaluacionLocal(
                cuentaId = cuentaId,
                cursoId = cursoId,
                rubricaId = rubricaId,
                nombre = nombre.trim(),
                descripcion = descripcion.trim(),
                exigencia = exigencia,
                fecha = fecha
            )

            mensaje = mensajeGuardado("Evaluación")
        }
    }

    fun seleccionarEvaluacion(evaluacion: EvaluacionDTO) {

        val cuentaId = usuario?.id ?: return
        val id = evaluacion.id ?: return

        if (cargando) return

        if (esDocenteOInstructor) {

            ejecutar { tokenActual ->

                evaluacionSeleccionada = evaluacion

                rubricaSeleccionada = repository.buscarRubricaLocal(
                    cuentaId,
                    evaluacion.rubricaId
                )

                calificaciones = repository.obtenerCalificacionesLocales(
                    cuentaId, id
                )

                if (id > 0 && hayConexion()) {

                    if (rubricaSeleccionada == null) {

                        comprobarRespuesta(
                            repository.listarRubricasPorUsuario(
                                tokenActual, cuentaId
                            )
                        )

                        rubricaSeleccionada =
                            repository.buscarRubricaLocal(
                                cuentaId,
                                evaluacion.rubricaId
                            )
                    }

                    calificaciones = obtenerDatos(
                        repository.listarCalificacionesPorEvaluacion(
                            tokenActual, cuentaId, id
                        )
                    )
                }

                if (rubricaSeleccionada == null) {
                    error = "La rúbrica no está disponible localmente"
                }
            }

        } else {

            if (!comprobarConexion()) return

            ejecutar { tokenActual ->

                evaluacionSeleccionada = evaluacion

                rubricaSeleccionada = obtenerDatos(
                    repository.buscarRubricaPorEvaluacion(
                        tokenActual, id
                    )
                )
            }
        }
    }

    fun eliminarEvaluacion(evaluacion: EvaluacionDTO) {

        if (!comprobarPermisos()) return

        val cuentaId = usuario?.id ?: return
        val id = evaluacion.id ?: return

        ejecutar {

            repository.desactivarEvaluacionLocal(
                cuentaId, id
            )

            if (evaluacionSeleccionada?.id == id) {
                limpiarSeleccionEvaluacion()
            }

            mensaje = "Evaluación desactivada correctamente"
        }
    }

    fun recargarEvaluaciones() {

        if (!comprobarPermisos()) return

        val cuentaId = usuario?.id ?: return
        val cursoId = cursoSeleccionado?.id ?: return

        ejecutar { tokenActual ->

            evaluaciones = repository.obtenerEvaluacionesLocales(
                cuentaId, cursoId
            )

            if (cursoId > 0 && hayConexion()) {

                evaluaciones = obtenerDatos(
                    repository.listarEvaluacionesPorCurso(
                        tokenActual, cuentaId, cursoId
                    )
                )
            }
        }
    }

    // ==================== CALIFICACIONES ====================

    fun registrarCalificacion(
        matriculaId: Int,
        nivelesSeleccionados: Map<Int, Int>,
        observacion: String = ""
    ) {

        if (!comprobarPermisos()) return

        val cuentaId = usuario?.id ?: return

        val evaluacionId = evaluacionSeleccionada?.id ?: run {

            error = "Selecciona una evaluación"

            return
        }

        val rubrica = rubricaSeleccionada ?: run {

            error = "No hay una rúbrica seleccionada"

            return
        }

        if (matriculas.none {

                it.id == matriculaId &&
                        it.cursoId == evaluacionSeleccionada?.cursoId &&
                        it.activo != false
            }
        ) {

            error = "Selecciona una matrícula válida"

            return
        }

        if (calificaciones.any {

                it.matriculaId == matriculaId &&
                        it.evaluacionId == evaluacionId
            }
        ) {

            error = "El estudiante ya tiene una calificación"

            return
        }

        for (criterio in rubrica.criterios) {

            val criterioId = criterio.id ?: run {

                error = "Criterio inválido"

                return
            }

            val nivelId = nivelesSeleccionados[criterioId]

            if (
                nivelId == null ||
                criterio.niveles.none { it.id == nivelId }
            ) {

                error = "Selecciona un nivel para ${criterio.nombre}"

                return
            }
        }

        ejecutar {

            repository.crearCalificacionLocal(
                cuentaId = cuentaId,
                evaluacionId = evaluacionId,
                matriculaId = matriculaId,
                nivelesSeleccionados = nivelesSeleccionados,
                observacion = observacion.trim()
            )

            mensaje = "Calificación guardada. Nota provisional hasta sincronizar."
        }
    }

    fun eliminarCalificacion(calificacion: CalificacionDTO) {

        if (!comprobarPermisos()) return

        val cuentaId = usuario?.id ?: return
        val id = calificacion.id ?: return

        if (id >= 0) {

            error = "Solo puedes eliminar calificaciones locales no sincronizadas"

            return
        }

        ejecutar {

            repository.eliminarCalificacionLocal(
                cuentaId, id
            )

            mensaje = "Calificación local eliminada"
        }
    }

    fun recargarCalificaciones() {

        if (!comprobarPermisos()) return

        val cuentaId = usuario?.id ?: return
        val evaluacionId = evaluacionSeleccionada?.id ?: return

        ejecutar { tokenActual ->

            calificaciones = repository.obtenerCalificacionesLocales(
                cuentaId, evaluacionId
            )

            if (evaluacionId > 0 && hayConexion()) {

                calificaciones = obtenerDatos(
                    repository.listarCalificacionesPorEvaluacion(
                        tokenActual,
                        cuentaId,
                        evaluacionId
                    )
                )
            }
        }
    }

    fun obtenerMisCalificaciones(
        cursoId: Int
    ): List<CalificacionDTO> {

        val idsMatriculas = matriculas
            .filter { it.cursoId == cursoId }
            .mapNotNull { it.id }
            .toSet()

        return calificaciones.filter {
            it.matriculaId in idsMatriculas
        }
    }

    // ==================== FUNCIONES AUXILIARES ====================

    fun limpiarMensajes() {

        error = null
        mensaje = null
    }

    private fun hayConexion() =
        networkMonitor.comprobarConexion()

    private fun mensajeGuardado(elemento: String): String =
        if (hayConexion()) {

            "$elemento: registro guardado. Se sincronizará automáticamente."

        } else {

            "$elemento: registro guardado sin conexión."
        }

    private fun comprobarPermisos(): Boolean {

        if (!esDocenteOInstructor) {

            error = "No tienes permiso para realizar esta acción"

            return false
        }

        return true
    }

    private fun comprobarConexion(): Boolean {

        if (!hayConexion()) {

            error = "Esta función requiere conexión a Internet"

            return false
        }

        return true
    }

    private fun ejecutar(
        accion: suspend (String) -> Unit
    ) {

        if (cargando) return

        val tokenActual = token ?: run {

            error = "Debes iniciar sesión"

            return
        }

        cargando = true

        limpiarMensajes()

        trabajo = viewModelScope.launch(
            start = CoroutineStart.LAZY
        ) {

            val trabajoActual = coroutineContext[Job]

            try {

                accion(tokenActual)

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                if (trabajo === trabajoActual) {

                    error = when (e) {

                        is SocketTimeoutException ->
                            "El servidor está tardando en responder"

                        is UnknownHostException ->
                            "No se pudo establecer conexión con el servidor"

                        else ->
                            e.message ?: "No se pudo completar la operación"
                    }
                }

            } finally {

                if (trabajo === trabajoActual) {

                    cargando = false
                    trabajo = null
                }
            }
        }

        trabajo?.start()
    }

    private fun <T> obtenerDatos(
        respuesta: Response<T>
    ): T {

        comprobarRespuesta(respuesta)

        return respuesta.body()
            ?: kotlin.error("El servidor no devolvió datos")
    }

    private fun comprobarRespuesta(
        respuesta: Response<*>
    ) {

        if (respuesta.isSuccessful) return

        val mensajeError = when (respuesta.code()) {

            400 -> "Los datos ingresados no son válidos"
            401 -> "Tu sesión ha expirado"
            403 -> "No tienes permiso para realizar esta acción"
            404 -> "No se encontró el recurso"
            409 -> "El registro ya existe o presenta un conflicto"
            500 -> "Error interno del servidor"
            503 -> "Servidor temporalmente no disponible"

            else -> "Error del servidor (${respuesta.code()})"
        }

        throw IllegalStateException(mensajeError)
    }
}