package com.example.aulaverde.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aulaverde.data.*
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

class AcademicoViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ApiAcademicoRepository(application)
    private val networkMonitor = NetworkMonitor(application)

    private var token: String? = null
    private var usuario: UsuarioDTO? = null
    private var trabajo: Job? = null
    private var observadorDatos: Job? = null

    val esDocenteOInstructor: Boolean
        get() = usuario?.rol?.nombre in listOf("DOCENTE", "INSTRUCTOR")

    // ==================== DATOS ACADÉMICOS ====================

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

    val totalPendientes: Int
        get() = cursosPendientes + rubricasPendientes

    val totalEnRevision: Int
        get() = cursosEnRevision + rubricasEnRevision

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
        matriculas = emptyList()
        rubricas = emptyList()
        evaluaciones = emptyList()
        calificaciones = emptyList()

        cursoSeleccionado = null
        rubricaSeleccionada = null
        evaluacionSeleccionada = null

        cursosPendientes = 0
        cursosEnRevision = 0
        rubricasPendientes = 0
        rubricasEnRevision = 0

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

                    cursoSeleccionado?.let { seleccionado ->
                        cursoSeleccionado = lista.find { it.id == seleccionado.id }

                        if (cursoSeleccionado == null) {
                            limpiarSeleccionCurso()
                        }
                    }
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
                    repository.observarRubricasLocales(cuentaId).collect { lista ->
                        rubricas = lista

                        val seleccionada = rubricaSeleccionada

                        if (seleccionada != null && evaluacionSeleccionada == null) {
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

    fun esCursoLocal(curso: CursoDTO): Boolean =
        (curso.id ?: 0) < 0

    fun esRubricaLocal(rubrica: RubricaDTO): Boolean =
        (rubrica.id ?: 0) < 0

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
        if (!comprobarPermisos() || !comprobarConexion()) return

        ejecutar {
            estudiantes = obtenerDatos(repository.listarEstudiantes(it))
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
            }

            if (!networkMonitor.comprobarConexion()) {
                mensaje = if (cursos.isEmpty() && rubricas.isEmpty()) {
                    "No hay datos almacenados localmente"
                } else {
                    "Mostrando datos almacenados sin conexión"
                }

                return@ejecutar
            }

            if (esDocenteOInstructor) {

                cursos = obtenerDatos(
                    repository.listarCursosPorUsuario(tokenActual, cuentaId)
                ).filter { it.activo != false }

                comprobarRespuesta(
                    repository.listarRubricasPorUsuario(tokenActual, cuentaId)
                )

                rubricas = repository.obtenerRubricasLocales(cuentaId)

                estudiantes = obtenerDatos(
                    repository.listarEstudiantes(tokenActual)
                )

            } else {

                cursos = obtenerDatos(
                    repository.listarCursosPorEstudiante(tokenActual, cuentaId)
                ).filter { it.activo != false }

                matriculas = obtenerDatos(
                    repository.listarMatriculasPorEstudiante(tokenActual, cuentaId)
                )

                val listaCalificaciones = mutableListOf<CalificacionDTO>()

                matriculas.forEach { matricula ->
                    matricula.id?.let { id ->
                        listaCalificaciones.addAll(
                            obtenerDatos(
                                repository.listarCalificacionesPorMatricula(
                                    tokenActual, id
                                )
                            )
                        )
                    }
                }

                calificaciones = listaCalificaciones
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

            if (!networkMonitor.comprobarConexion()) {

                repository.crearCursoLocal(cuentaId, nuevo)

                mensaje = "Curso guardado sin conexión. Pendiente de sincronización."

            } else {

                obtenerDatos(
                    repository.crearCurso(tokenActual, cuentaId, nuevo)
                )

                mensaje = "Curso creado correctamente"
            }

            cursos = repository.obtenerCursosLocales(cuentaId)
        }
    }

    fun actualizarCurso(curso: CursoDTO, nombre: String, descripcion: String) {
        if (!comprobarPermisos()) return

        val id = curso.id ?: return
        val cuentaId = usuario?.id ?: return

        if (nombre.isBlank()) {
            error = "Ingresa el nombre del curso"
            return
        }

        ejecutar { tokenActual ->

            val usarLocal = id < 0 ||
                    repository.cursoTieneCambiosPendientes(cuentaId, id) ||
                    !networkMonitor.comprobarConexion()

            val actualizado = if (usarLocal) {

                val resultado = repository.actualizarCursoLocal(
                    cuentaId, id, nombre, descripcion
                )

                mensaje = "Cambios guardados localmente. Pendientes de sincronización."
                resultado

            } else {

                val resultado = obtenerDatos(
                    repository.actualizarCurso(
                        tokenActual,
                        id,
                        curso.copy(
                            nombre = nombre.trim(),
                            descripcion = descripcion.trim()
                        ),
                        cuentaId
                    )
                )

                mensaje = "Curso actualizado correctamente"
                resultado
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

            val usarLocal = id < 0 ||
                    repository.cursoTieneCambiosPendientes(cuentaId, id) ||
                    !networkMonitor.comprobarConexion()

            if (usarLocal) {

                repository.eliminarCursoLocal(cuentaId, id)
                mensaje = "Curso eliminado localmente"

            } else {

                comprobarRespuesta(
                    repository.desactivarCurso(tokenActual, id, cuentaId)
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
        val id = curso.id ?: return

        cursoSeleccionado = curso
        rubricaSeleccionada = null
        evaluacionSeleccionada = null
        evaluaciones = emptyList()

        if (esDocenteOInstructor) {
            matriculas = emptyList()
            calificaciones = emptyList()
        }

        if (id < 0) {
            mensaje = "Este curso está pendiente de sincronización"
            return
        }

        if (!networkMonitor.comprobarConexion()) {
            mensaje = "Mostrando curso almacenado sin conexión"
            return
        }

        ejecutar { tokenActual ->

            if (esDocenteOInstructor) {
                matriculas = obtenerDatos(
                    repository.listarMatriculasPorCurso(tokenActual, id)
                ).filter { it.activo != false }
            }

            evaluaciones = obtenerDatos(
                repository.listarEvaluacionesPorCurso(tokenActual, id)
            ).filter { it.activo != false }
        }
    }

    // ==================== MATRÍCULAS ====================

    fun matricularEstudiante(estudianteId: Int) {
        if (!comprobarPermisos()) return

        val cursoId = cursoSeleccionado?.id ?: run {
            error = "Selecciona un curso"
            return
        }

        if (cursoId <= 0) {
            error = "Debes sincronizar el curso primero"
            return
        }

        if (!comprobarConexion()) return

        if (matriculas.any {
                it.estudianteId == estudianteId &&
                        it.cursoId == cursoId &&
                        it.activo != false
            }
        ) {
            error = "El estudiante ya está matriculado"
            return
        }

        ejecutar { tokenActual ->

            val nueva = MatriculaDTO(
                estudianteId = estudianteId,
                cursoId = cursoId
            )

            val creada = obtenerDatos(
                repository.crearMatricula(tokenActual, nueva)
            )

            matriculas = matriculas + creada
            mensaje = "Estudiante matriculado correctamente"
        }
    }

    fun eliminarMatricula(matricula: MatriculaDTO) {
        if (!comprobarPermisos() || !comprobarConexion()) return

        val id = matricula.id ?: return

        ejecutar { tokenActual ->

            comprobarRespuesta(
                repository.desactivarMatricula(tokenActual, id)
            )

            matriculas = matriculas.filterNot { it.id == id }
            mensaje = "Matrícula desactivada correctamente"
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

            mensaje = if (networkMonitor.comprobarConexion()) {
                "Rúbrica guardada. Se sincronizará automáticamente."
            } else {
                "Rúbrica guardada sin conexión. Pendiente de sincronización."
            }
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
                "Rúbrica desactivada. El cambio se sincronizará automáticamente."
            }
        }
    }

    fun recargarRubricas() {
        if (!comprobarPermisos()) return

        val cuentaId = usuario?.id ?: return

        ejecutar { tokenActual ->

            rubricas = repository.obtenerRubricasLocales(cuentaId)

            if (networkMonitor.comprobarConexion()) {

                comprobarRespuesta(
                    repository.listarRubricasPorUsuario(tokenActual, cuentaId)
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

        if (cursoId <= 0) {
            error = "Debes sincronizar el curso primero"
            return
        }

        if (rubricaId <= 0) {
            error = "Debes sincronizar la rúbrica primero"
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

            check(!repository.rubricaTieneCambiosPendientes(cuentaId, rubricaId)) {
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
                    repository.listarCalificacionesPorEvaluacion(tokenActual, id)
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

        val evaluacionId = evaluacionSeleccionada?.id ?: run {
            error = "Selecciona una evaluación"
            return
        }

        val rubrica = rubricaSeleccionada ?: run {
            error = "No hay una rúbrica seleccionada"
            return
        }

        if (evaluacionId <= 0 || matriculaId <= 0 || (rubrica.id ?: 0) <= 0) {
            error = "Debes sincronizar los datos antes de calificar"
            return
        }

        if (matriculas.none {
                it.id == matriculaId &&
                        it.cursoId == evaluacionSeleccionada?.cursoId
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

        return calificaciones.filter {
            it.matriculaId in idsMatriculas
        }
    }

    // ==================== FUNCIONES AUXILIARES ====================

    fun limpiarMensajes() {
        error = null
        mensaje = null
    }

    private fun comprobarPermisos(): Boolean {
        if (!esDocenteOInstructor) {
            error = "No tienes permiso para realizar esta acción"
            return false
        }

        return true
    }

    private fun comprobarConexion(): Boolean {
        if (!networkMonitor.comprobarConexion()) {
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
                            "El servidor está tardando en responder. Intenta nuevamente."

                        is UnknownHostException ->
                            "No se pudo establecer conexión con el servidor"

                        else ->
                            e.message ?: "No se pudo conectar con el servidor"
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
            ?: error("El servidor no devolvió datos")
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