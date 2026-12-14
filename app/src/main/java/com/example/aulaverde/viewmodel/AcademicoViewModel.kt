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
    private val cursoDao = AulaVerdeDatabase
        .obtenerInstancia(application).cursoDao()

    private var token: String? = null
    private var usuario: UsuarioDTO? = null
    private var trabajo: Job? = null
    private var observadorDatos: Job? = null
    private var todasLasMatriculas = emptyList<MatriculaDTO>()

    val esDocenteOInstructor: Boolean
        get() = usuario?.rol?.nombre in listOf("DOCENTE", "INSTRUCTOR")

    // Datos académicos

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

    // Selecciones

    var cursoSeleccionado by mutableStateOf<CursoDTO?>(null)
        private set
    var rubricaSeleccionada by mutableStateOf<RubricaDTO?>(null)
        private set
    var evaluacionSeleccionada by mutableStateOf<EvaluacionDTO?>(null)
        private set

    // Estados

    var cargando by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var mensaje by mutableStateOf<String?>(null)
        private set

    // Sincronización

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

    val totalPendientes: Int
        get() = cursosPendientes + rubricasPendientes + matriculasPendientes

    val totalEnRevision: Int
        get() = cursosEnRevision + rubricasEnRevision + matriculasEnRevision

    // ==================== SESIÓN ====================

    fun configurarSesion(token: String, usuario: UsuarioDTO) {
        cerrarSesion(cancelarSync = this.usuario?.id != usuario.id)

        this.token = token
        this.usuario = usuario

        observarDatosLocales(usuario.id)

        if (esDocenteOInstructor) {
            SyncManager.programarSincronizacion(
                getApplication<Application>(), usuario.id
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

        limpiarSeleccionCurso()

        cursosPendientes = 0
        cursosEnRevision = 0
        rubricasPendientes = 0
        rubricasEnRevision = 0
        matriculasPendientes = 0
        matriculasEnRevision = 0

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
                repository.observarCursosLocales(cuentaId).collect { lista ->
                    cursos = lista
                    actualizarSeleccionCurso(cuentaId, lista)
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

            if (esDocenteOInstructor) {

                launch {
                    repository.observarEstudiantesLocales(cuentaId).collect {
                        estudiantes = it
                    }
                }

                launch {
                    repository.observarMatriculasLocales(cuentaId).collect {
                        todasLasMatriculas = it
                        actualizarMatriculasSeleccionadas()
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
                    repository.observarRubricasLocales(cuentaId).collect { lista ->
                        rubricas = lista

                        val seleccionada = rubricaSeleccionada

                        if (seleccionada != null &&
                            evaluacionSeleccionada == null
                        ) {
                            rubricaSeleccionada = lista.find {
                                it.id == seleccionada.id
                            }
                        }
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
            }
        }
    }

    private suspend fun actualizarSeleccionCurso(
        cuentaId: Int,
        lista: List<CursoDTO>
    ) {
        val seleccionado = cursoSeleccionado ?: return
        val id = seleccionado.id ?: return

        var actualizado = lista.find { it.id == id }

        // Recuperar el identificador remoto después de sincronizar.

        if (actualizado == null && id < 0) {
            val local = cursoDao.buscarPorIdLocal(-id, cuentaId)

            actualizado = local?.idRemoto?.let { remoto ->
                lista.find { it.id == remoto }
            }
        }

        // Evitar modificar una selección que cambió durante la consulta.

        if (cursoSeleccionado?.id != id ||
            usuario?.id != cuentaId
        ) return

        if (actualizado == null) {
            limpiarSeleccionCurso()
        } else {
            cursoSeleccionado = actualizado

            if (esDocenteOInstructor) {
                actualizarMatriculasSeleccionadas()
            }
        }
    }

    private fun actualizarMatriculasSeleccionadas() {
        val cursoId = cursoSeleccionado?.id

        matriculas = todasLasMatriculas.filter {
            it.cursoId == cursoId && it.activo != false
        }
    }

    fun esCursoLocal(curso: CursoDTO) =
        (curso.id ?: 0) < 0

    fun esRubricaLocal(rubrica: RubricaDTO) =
        (rubrica.id ?: 0) < 0

    fun esMatriculaLocal(matricula: MatriculaDTO) =
        (matricula.id ?: 0) < 0

    private fun limpiarSeleccionCurso() {
        cursoSeleccionado = null
        rubricaSeleccionada = null
        evaluacionSeleccionada = null

        matriculas = emptyList()
        evaluaciones = emptyList()
        calificaciones = emptyList()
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
                comprobarRespuesta(
                    repository.listarEstudiantes(tokenActual, cuentaId)
                )

                estudiantes = repository
                    .obtenerEstudiantesLocales(cuentaId)
                    .filter { it.activo }

                mensaje = "Estudiantes actualizados"
            } else {
                mensaje = "Mostrando estudiantes almacenados sin conexión"
            }
        }
    }

    // ==================== CARGA DE DATOS ====================

    fun cargarDatos() {
        val usuarioActual = usuario ?: return
        val cuentaId = usuarioActual.id

        ejecutar { tokenActual ->

            cursos = repository.obtenerCursosLocales(cuentaId)

            if (esDocenteOInstructor) {
                rubricas = repository.obtenerRubricasLocales(cuentaId)

                estudiantes = repository
                    .obtenerEstudiantesLocales(cuentaId)
                    .filter { it.activo }
            }

            if (!hayConexion()) {
                mensaje = if (
                    cursos.isEmpty() &&
                    rubricas.isEmpty() &&
                    estudiantes.isEmpty()
                ) {
                    "No hay datos almacenados localmente"
                } else {
                    "Mostrando datos almacenados sin conexión"
                }

                return@ejecutar
            }

            if (esDocenteOInstructor) {

                cursos = obtenerDatos(
                    repository.listarCursosPorUsuario(
                        tokenActual, cuentaId
                    )
                ).filter { it.activo != false }

                comprobarRespuesta(
                    repository.listarEstudiantes(
                        tokenActual, cuentaId
                    )
                )

                estudiantes = repository
                    .obtenerEstudiantesLocales(cuentaId)
                    .filter { it.activo }

                comprobarRespuesta(
                    repository.listarRubricasPorUsuario(
                        tokenActual, cuentaId
                    )
                )

                rubricas = repository.obtenerRubricasLocales(cuentaId)

                // Descargar las matrículas de todos los cursos remotos.

                for (curso in cursos) {
                    val id = curso.id ?: continue

                    if (id > 0) {
                        comprobarRespuesta(
                            repository.listarMatriculasPorCurso(
                                tokenActual, cuentaId, id
                            )
                        )
                    }
                }

            } else {

                cursos = obtenerDatos(
                    repository.listarCursosPorEstudiante(
                        tokenActual, cuentaId
                    )
                ).filter { it.activo != false }

                matriculas = obtenerDatos(
                    repository.listarMatriculasPorEstudiante(
                        tokenActual, cuentaId
                    )
                )

                val notas = mutableListOf<CalificacionDTO>()

                matriculas.forEach { matricula ->
                    matricula.id?.let { id ->
                        notas.addAll(
                            obtenerDatos(
                                repository.listarCalificacionesPorMatricula(
                                    tokenActual, id
                                )
                            )
                        )
                    }
                }

                calificaciones = notas
            }
        }
    }

    // ==================== CURSOS ====================

    fun crearCurso(nombre: String, descripcion: String = "") {
        if (!comprobarPermisos()) return

        val cuentaId = usuario?.id ?: return

        if (nombre.isBlank()) {
            error = "Ingresa el nombre del curso"
            return
        }

        ejecutar { tokenActual ->

            val nuevo = CursoDTO(
                nombre = nombre.trim(),
                descripcion = descripcion.trim()
            )

            if (!hayConexion()) {
                repository.crearCursoLocal(cuentaId, nuevo)
                mensaje = "Curso guardado sin conexión"
            } else {
                obtenerDatos(
                    repository.crearCurso(tokenActual, cuentaId, nuevo)
                )

                mensaje = "Curso creado correctamente"
            }

            cursos = repository.obtenerCursosLocales(cuentaId)
        }
    }

    fun actualizarCurso(
        curso: CursoDTO,
        nombre: String,
        descripcion: String
    ) {
        if (!comprobarPermisos()) return

        val id = curso.id ?: return
        val cuentaId = usuario?.id ?: return

        if (nombre.isBlank()) {
            error = "Ingresa el nombre del curso"
            return
        }

        ejecutar { tokenActual ->

            val usarLocal = id < 0 || !hayConexion() ||
                    repository.cursoTieneCambiosPendientes(cuentaId, id)

            val actualizado = if (usarLocal) {

                repository.actualizarCursoLocal(
                    cuentaId, id, nombre, descripcion
                ).also {
                    mensaje = "Cambios guardados localmente"
                }

            } else {

                obtenerDatos(
                    repository.actualizarCurso(
                        tokenActual,
                        id,
                        curso.copy(
                            nombre = nombre.trim(),
                            descripcion = descripcion.trim()
                        ),
                        cuentaId
                    )
                ).also {
                    mensaje = "Curso actualizado correctamente"
                }
            }

            cursos = repository.obtenerCursosLocales(cuentaId)

            if (cursoSeleccionado?.id == id) {
                cursoSeleccionado = actualizado
            }
        }
    }

    fun eliminarCurso(curso: CursoDTO) {
        if (!comprobarPermisos()) return

        val id = curso.id ?: return
        val cuentaId = usuario?.id ?: return

        ejecutar { tokenActual ->

            val usarLocal = id < 0 || !hayConexion() ||
                    repository.cursoTieneCambiosPendientes(cuentaId, id)

            if (usarLocal) {
                repository.eliminarCursoLocal(cuentaId, id)
                mensaje = "Curso eliminado localmente"
            } else {
                comprobarRespuesta(
                    repository.desactivarCurso(
                        tokenActual, id, cuentaId
                    )
                )

                mensaje = "Curso desactivado correctamente"
            }

            cursos = repository.obtenerCursosLocales(cuentaId)

            if (cursoSeleccionado?.id == id) {
                limpiarSeleccionCurso()
            }
        }
    }

    fun seleccionarCurso(curso: CursoDTO) {
        if (cargando) return

        val id = curso.id ?: return
        val cuentaId = usuario?.id ?: return

        cursoSeleccionado = curso
        rubricaSeleccionada = null
        evaluacionSeleccionada = null
        evaluaciones = emptyList()

        if (esDocenteOInstructor) {
            calificaciones = emptyList()
            actualizarMatriculasSeleccionadas()
        }

        ejecutar { tokenActual ->

            if (esDocenteOInstructor) {

                val idActual = cursoSeleccionado?.id ?: id

                val locales = repository.obtenerMatriculasLocales(
                    cuentaId, idActual
                )

                if (cursoSeleccionado?.id == idActual) {
                    matriculas = locales
                }
            }

            val idActual = cursoSeleccionado?.id ?: return@ejecutar

            if (idActual < 0 || !hayConexion()) {

                mensaje = if (idActual < 0) {
                    "Curso pendiente de sincronización"
                } else {
                    "Mostrando curso y matrículas sin conexión"
                }

                return@ejecutar
            }

            if (esDocenteOInstructor) {

                val lista = obtenerDatos(
                    repository.listarMatriculasPorCurso(
                        tokenActual, cuentaId, idActual
                    )
                )

                if (cursoSeleccionado?.id == idActual) {
                    matriculas = lista.filter { it.activo != false }
                }
            }

            val listaEvaluaciones = obtenerDatos(
                repository.listarEvaluacionesPorCurso(
                    tokenActual, idActual
                )
            ).filter { it.activo != false }

            if (cursoSeleccionado?.id == idActual) {
                evaluaciones = listaEvaluaciones
            }
        }
    }

    // ==================== MATRÍCULAS OFFLINE ====================

    fun matricularEstudiante(estudianteId: Int) {
        if (!comprobarPermisos()) return

        val cuentaId = usuario?.id ?: return

        if (cursoSeleccionado?.id == null) {
            error = "Selecciona un curso"
            return
        }

        ejecutar {

            val cursoId = cursoSeleccionado?.id
                ?: kotlin.error("Selecciona un curso")

            repository.crearMatriculaLocal(
                cuentaId, cursoId, estudianteId
            )

            mensaje = mensajeGuardado("Matrícula")
        }
    }

    fun eliminarMatricula(matricula: MatriculaDTO) {
        if (!comprobarPermisos()) return

        val id = matricula.id ?: return
        val cuentaId = usuario?.id ?: return

        ejecutar {

            repository.desactivarMatriculaLocal(cuentaId, id)

            mensaje = if (id < 0) {
                "Matrícula local eliminada correctamente"
            } else {
                "Matrícula desactivada. Pendiente de sincronización."
            }
        }
    }

    fun recargarMatriculas() {
        if (!comprobarPermisos()) return

        val cuentaId = usuario?.id ?: return
        val cursoId = cursoSeleccionado?.id ?: return

        ejecutar { tokenActual ->

            val locales = repository.obtenerMatriculasLocales(
                cuentaId, cursoId
            )

            if (cursoSeleccionado?.id == cursoId) {
                matriculas = locales
            }

            if (cursoId > 0 && hayConexion()) {

                val lista = obtenerDatos(
                    repository.listarMatriculasPorCurso(
                        tokenActual, cuentaId, cursoId
                    )
                )

                if (cursoSeleccionado?.id == cursoId) {
                    matriculas = lista.filter { it.activo != false }
                }

                mensaje = "Matrículas actualizadas"

            } else {
                mensaje = "Mostrando matrículas almacenadas localmente"
            }
        }
    }

    // ==================== RÚBRICAS OFFLINE ====================

    fun crearRubrica(
        nombre: String,
        descripcion: String,
        criterios: List<CriterioDTO>
    ) {
        if (!comprobarPermisos()) return

        val cuentaId = usuario?.id ?: return

        if (nombre.isBlank()) {
            error = "Ingresa el nombre de la rúbrica"
            return
        }

        if (criterios.isEmpty()) {
            error = "Agrega al menos un criterio"
            return
        }

        if (criterios.any {
                it.nombre.isBlank() ||
                        it.niveles.isEmpty() ||
                        it.puntajeMaximo <= 0
            }
        ) {
            error = "Revisa los criterios de la rúbrica"
            return
        }

        ejecutar {

            val nueva = RubricaDTO(
                nombre = nombre.trim(),
                descripcion = descripcion.trim(),
                puntajeTotal = criterios.sumOf { it.puntajeMaximo },
                criterios = criterios
            )

            repository.crearRubricaLocal(cuentaId, nueva)

            rubricas = repository.obtenerRubricasLocales(cuentaId)

            mensaje = mensajeGuardado("Rúbrica")
        }
    }

    fun seleccionarRubrica(rubrica: RubricaDTO) {
        rubricaSeleccionada = rubrica

        if (esRubricaLocal(rubrica)) {
            mensaje = "Esta rúbrica está pendiente de sincronización"
        }
    }

    fun eliminarRubrica(rubrica: RubricaDTO) {
        if (!comprobarPermisos()) return

        val id = rubrica.id ?: return
        val cuentaId = usuario?.id ?: return

        ejecutar {

            repository.desactivarRubricaLocal(cuentaId, id)

            rubricas = repository.obtenerRubricasLocales(cuentaId)

            if (rubricaSeleccionada?.id == id) {
                rubricaSeleccionada = null
            }

            mensaje = if (id < 0) {
                "Rúbrica local eliminada correctamente"
            } else {
                "Rúbrica desactivada. Pendiente de sincronización."
            }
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
                mensaje = "Rúbricas actualizadas"

            } else {
                mensaje = "Mostrando rúbricas almacenadas sin conexión"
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

        if (cursoId <= 0 || rubricaId <= 0) {
            error = "Debes sincronizar el curso y la rúbrica primero"
            return
        }

        if (!comprobarConexion()) return

        if (nombre.isBlank()) {
            error = "Ingresa el nombre de la evaluación"
            return
        }

        if (exigencia !in 1..100) {
            error = "La exigencia debe estar entre 1 y 100"
            return
        }

        try {
            LocalDate.parse(fecha)
        } catch (e: Exception) {
            error = "La fecha debe tener formato yyyy-MM-dd"
            return
        }

        ejecutar { tokenActual ->

            check(!repository.cursoTieneCambiosPendientes(
                cuentaId, cursoId
            )) {
                "Debes sincronizar los cambios del curso primero"
            }

            check(!repository.rubricaTieneCambiosPendientes(
                cuentaId, rubricaId
            )) {
                "Debes sincronizar los cambios de la rúbrica primero"
            }

            val nueva = EvaluacionDTO(
                nombre = nombre.trim(),
                descripcion = descripcion.trim(),
                fechaEvaluacion = fecha,
                exigencia = exigencia,
                cursoId = cursoId,
                rubricaId = rubricaId
            )

            val creada = obtenerDatos(
                repository.crearEvaluacion(tokenActual, nueva)
            )

            evaluaciones = evaluaciones + creada
            mensaje = "Evaluación creada correctamente"
        }
    }

    fun seleccionarEvaluacion(evaluacion: EvaluacionDTO) {
        if (!comprobarConexion()) return

        val id = evaluacion.id ?: return

        ejecutar { tokenActual ->

            evaluacionSeleccionada = evaluacion
            rubricaSeleccionada = null

            rubricaSeleccionada = obtenerDatos(
                repository.buscarRubricaPorEvaluacion(tokenActual, id)
            )

            if (esDocenteOInstructor) {
                calificaciones = emptyList()

                calificaciones = obtenerDatos(
                    repository.listarCalificacionesPorEvaluacion(
                        tokenActual, id
                    )
                )
            }
        }
    }

    fun eliminarEvaluacion(evaluacion: EvaluacionDTO) {
        if (!comprobarPermisos() || !comprobarConexion()) return

        val id = evaluacion.id ?: return

        ejecutar { tokenActual ->

            comprobarRespuesta(
                repository.desactivarEvaluacion(tokenActual, id)
            )

            evaluaciones = evaluaciones.filterNot { it.id == id }

            if (evaluacionSeleccionada?.id == id) {
                evaluacionSeleccionada = null
                rubricaSeleccionada = null
                calificaciones = emptyList()
            }

            mensaje = "Evaluación desactivada correctamente"
        }
    }

    // ==================== CALIFICACIONES ====================

    fun registrarCalificacion(
        matriculaId: Int,
        nivelesSeleccionados: Map<Int, Int>,
        observacion: String = ""
    ) {
        if (!comprobarPermisos() || !comprobarConexion()) return

        val cuentaId = usuario?.id ?: return

        val evaluacionId = evaluacionSeleccionada?.id ?: run {
            error = "Selecciona una evaluación"
            return
        }

        val rubrica = rubricaSeleccionada ?: run {
            error = "No hay una rúbrica seleccionada"
            return
        }

        if (
            evaluacionId <= 0 ||
            matriculaId <= 0 ||
            (rubrica.id ?: 0) <= 0
        ) {
            error = "Debes sincronizar los datos antes de calificar"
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

        val detalles = mutableListOf<DetalleCalificacionDTO>()

        for (criterio in rubrica.criterios) {

            val criterioId = criterio.id ?: run {
                error = "Criterio inválido"
                return
            }

            val nivelId = nivelesSeleccionados[criterioId]
            val nivel = criterio.niveles.find { it.id == nivelId }

            if (nivelId == null || nivel == null) {
                error = "Selecciona un nivel para ${criterio.nombre}"
                return
            }

            if (criterioId <= 0 || nivelId <= 0) {
                error = "Los criterios y niveles deben estar sincronizados"
                return
            }

            detalles.add(
                DetalleCalificacionDTO(
                    criterioId = criterioId,
                    nivelDesempenoId = nivelId,
                    puntajeObtenido = nivel.puntaje
                )
            )
        }

        ejecutar { tokenActual ->

            check(!repository.matriculaTieneCambiosPendientes(
                cuentaId, matriculaId
            )) {
                "Debes sincronizar la matrícula antes de calificar"
            }

            val nueva = CalificacionDTO(
                evaluacionId = evaluacionId,
                matriculaId = matriculaId,
                observacion = observacion.trim(),
                detalles = detalles
            )

            val creada = obtenerDatos(
                repository.crearCalificacion(tokenActual, nueva)
            )

            calificaciones = calificaciones + creada
            mensaje = "Calificación registrada: ${creada.nota}"
        }
    }

    fun obtenerMisCalificaciones(cursoId: Int): List<CalificacionDTO> {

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

    private fun mensajeGuardado(elemento: String) =
        if (hayConexion()) {
            "$elemento guardada. Se sincronizará automáticamente."
        } else {
            "$elemento guardada sin conexión. Pendiente de sincronización."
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

    private fun ejecutar(accion: suspend (String) -> Unit) {
        if (cargando) return

        val tokenActual = token ?: run {
            error = "Debes iniciar sesión"
            return
        }

        cargando = true
        limpiarMensajes()

        trabajo = viewModelScope.launch(start = CoroutineStart.LAZY) {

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

    private fun <T> obtenerDatos(respuesta: Response<T>): T {
        comprobarRespuesta(respuesta)

        return respuesta.body()
            ?: kotlin.error("El servidor no devolvió datos")
    }

    private fun comprobarRespuesta(respuesta: Response<*>) {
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