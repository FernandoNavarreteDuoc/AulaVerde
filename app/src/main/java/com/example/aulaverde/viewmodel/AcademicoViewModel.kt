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

class AcademicoViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository =
        ApiAcademicoRepository(application)

    private val networkMonitor =
        NetworkMonitor(application)

    private var token: String? = null
    private var usuario: UsuarioDTO? = null
    private var trabajo: Job? = null

    private var observadorCursos: Job? = null
    private var observadorPendientes: Job? = null
    private var observadorRevision: Job? = null

    val esDocenteOInstructor: Boolean
        get() = usuario?.rol?.nombre in listOf(
            "DOCENTE",
            "INSTRUCTOR"
        )

    // ========================================
    // DATOS ACADÉMICOS
    // ========================================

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

    // ========================================
    // DATOS SELECCIONADOS
    // ========================================

    var cursoSeleccionado by mutableStateOf<CursoDTO?>(null)
        private set

    var rubricaSeleccionada by mutableStateOf<RubricaDTO?>(null)
        private set

    var evaluacionSeleccionada by mutableStateOf<EvaluacionDTO?>(null)
        private set

    // ========================================
    // ESTADOS
    // ========================================

    var cargando by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    var mensaje by mutableStateOf<String?>(null)
        private set

    // ========================================
    // SINCRONIZACIÓN
    // ========================================

    var cursosPendientes by mutableStateOf(0)
        private set

    var cursosEnRevision by mutableStateOf(0)
        private set

    // ========================================
    // SESIÓN
    // ========================================

    fun configurarSesion(
        token: String,
        usuario: UsuarioDTO
    ) {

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
                    getApplication<Application>(),
                    it
                )
            }
        }

        trabajo?.cancel()
        trabajo = null

        observadorCursos?.cancel()
        observadorCursos = null

        observadorPendientes?.cancel()
        observadorPendientes = null

        observadorRevision?.cancel()
        observadorRevision = null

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

        cargando = false
        error = null
        mensaje = null
    }

    fun configurarProfesorRepository(
        repo: ProfesorRepository
    ) {
        // Compatibilidad con MainActivity.
    }

    // ========================================
    // OBSERVAR ROOM
    // ========================================

    private fun observarDatosLocales(cuentaId: Int) {

        observadorCursos?.cancel()
        observadorPendientes?.cancel()
        observadorRevision?.cancel()

        observadorCursos = viewModelScope.launch {

            repository.observarCursosLocales(
                cuentaId
            ).collect { lista ->

                cursos = lista

                val seleccionado = cursoSeleccionado

                if (seleccionado != null) {

                    cursoSeleccionado = lista.find {
                        it.id == seleccionado.id
                    }

                    if (cursoSeleccionado == null) {

                        matriculas = emptyList()
                        evaluaciones = emptyList()
                        calificaciones = emptyList()

                        evaluacionSeleccionada = null
                        rubricaSeleccionada = null
                    }
                }
            }
        }

        observadorPendientes = viewModelScope.launch {

            repository.observarCursosPendientes(
                cuentaId
            ).collect { cantidad ->

                cursosPendientes = cantidad
            }
        }

        observadorRevision = viewModelScope.launch {

            repository.observarCursosEnRevision(
                cuentaId
            ).collect { cantidad ->

                cursosEnRevision = cantidad
            }
        }
    }

    fun esCursoLocal(curso: CursoDTO): Boolean {

        return (curso.id ?: 0) < 0
    }

    // ========================================
    // ESTUDIANTES
    // ========================================

    fun obtenerNombreEstudiante(
        estudianteId: Int
    ): String {

        val estudiante = estudiantes.find {
            it.id == estudianteId
        }

        return estudiante?.let {

            "${it.nombre} ${it.apellido}".trim()

        } ?: "Estudiante #$estudianteId"
    }

    fun recargarEstudiantes() {

        if (!comprobarPermisos()) return
        if (!comprobarConexion()) return

        ejecutar {

            estudiantes = obtenerDatos(
                repository.listarEstudiantes(it)
            )
        }
    }

    // ========================================
    // CARGAR DATOS
    // ========================================

    fun cargarDatos() {

        val usuarioActual = usuario ?: return

        ejecutar { tokenActual ->

            cursos = repository.obtenerCursosLocales(
                usuarioActual.id
            )

            if (!networkMonitor.comprobarConexion()) {

                mensaje = if (cursos.isEmpty()) {

                    "No hay cursos almacenados localmente"

                } else {

                    "Mostrando cursos almacenados sin conexión"
                }

                return@ejecutar
            }

            if (esDocenteOInstructor) {

                cursos = obtenerDatos(
                    repository.listarCursosPorUsuario(
                        tokenActual,
                        usuarioActual.id
                    )
                ).filter { it.activo != false }

                estudiantes = obtenerDatos(
                    repository.listarEstudiantes(
                        tokenActual
                    )
                )

                rubricas = obtenerDatos(
                    repository.listarRubricasPorUsuario(
                        tokenActual,
                        usuarioActual.id
                    )
                ).filter { it.activo != false }

            } else {

                cursos = obtenerDatos(
                    repository.listarCursosPorEstudiante(
                        tokenActual,
                        usuarioActual.id
                    )
                ).filter { it.activo != false }

                matriculas = obtenerDatos(
                    repository.listarMatriculasPorEstudiante(
                        tokenActual,
                        usuarioActual.id
                    )
                )

                val listaCalificaciones =
                    mutableListOf<CalificacionDTO>()

                matriculas.forEach { matricula ->

                    matricula.id?.let { id ->

                        listaCalificaciones.addAll(
                            obtenerDatos(
                                repository.listarCalificacionesPorMatricula(
                                    tokenActual,
                                    id
                                )
                            )
                        )
                    }
                }

                calificaciones = listaCalificaciones
            }
        }
    }

    // ========================================
    // CURSOS
    // ========================================

    fun crearCurso(
        nombre: String,
        descripcion: String = ""
    ) {

        if (!comprobarPermisos()) return

        val usuarioId = usuario?.id ?: return

        if (nombre.isBlank()) {

            error = "Ingresa el nombre del curso"
            return
        }

        ejecutar { tokenActual ->

            val nuevoCurso = CursoDTO(
                nombre = nombre.trim(),
                descripcion = descripcion.trim()
            )

            if (!networkMonitor.comprobarConexion()) {

                repository.crearCursoLocal(
                    usuarioId,
                    nuevoCurso
                )

                mensaje =
                    "Curso guardado sin conexión. Pendiente de sincronización."

            } else {

                obtenerDatos(
                    repository.crearCurso(
                        tokenActual,
                        usuarioId,
                        nuevoCurso
                    )
                )

                mensaje = "Curso creado correctamente"
            }

            cursos = repository.obtenerCursosLocales(
                usuarioId
            )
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

            val tienePendientes =
                repository.cursoTieneCambiosPendientes(
                    cuentaId,
                    id
                )

            val actualizado = if (
                id < 0 ||
                tienePendientes ||
                !networkMonitor.comprobarConexion()
            ) {

                val resultado =
                    repository.actualizarCursoLocal(
                        cuentaId,
                        id,
                        nombre,
                        descripcion
                    )

                mensaje =
                    "Cambios guardados localmente. Pendientes de sincronización."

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

            cursos = repository.obtenerCursosLocales(
                cuentaId
            )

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

            val tienePendientes =
                repository.cursoTieneCambiosPendientes(
                    cuentaId,
                    id
                )

            if (
                id < 0 ||
                tienePendientes ||
                !networkMonitor.comprobarConexion()
            ) {

                repository.eliminarCursoLocal(
                    cuentaId,
                    id
                )

                mensaje = "Curso eliminado localmente"

            } else {

                comprobarRespuesta(
                    repository.desactivarCurso(
                        tokenActual,
                        id,
                        cuentaId
                    )
                )

                mensaje = "Curso desactivado correctamente"
            }

            cursos = repository.obtenerCursosLocales(
                cuentaId
            )

            if (cursoSeleccionado?.id == id) {

                cursoSeleccionado = null
                rubricaSeleccionada = null
                evaluacionSeleccionada = null

                matriculas = emptyList()
                evaluaciones = emptyList()
                calificaciones = emptyList()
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

            mensaje =
                "Este curso está pendiente de sincronización"

            return
        }

        if (!networkMonitor.comprobarConexion()) {

            mensaje =
                "Mostrando curso almacenado sin conexión"

            return
        }

        ejecutar { tokenActual ->

            if (esDocenteOInstructor) {

                matriculas = obtenerDatos(
                    repository.listarMatriculasPorCurso(
                        tokenActual,
                        id
                    )
                ).filter { it.activo != false }
            }

            evaluaciones = obtenerDatos(
                repository.listarEvaluacionesPorCurso(
                    tokenActual,
                    id
                )
            ).filter { it.activo != false }
        }
    }

    // ========================================
    // MATRÍCULAS
    // ========================================

    fun matricularEstudiante(estudianteId: Int) {

        if (!comprobarPermisos()) return

        val cursoId = cursoSeleccionado?.id ?: run {

            error = "Selecciona un curso"
            return
        }

        if (cursoId < 0) {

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

            val nuevaMatricula = MatriculaDTO(
                estudianteId = estudianteId,
                cursoId = cursoId
            )

            val creada = obtenerDatos(
                repository.crearMatricula(
                    tokenActual,
                    nuevaMatricula
                )
            )

            matriculas = matriculas + creada

            mensaje =
                "Estudiante matriculado correctamente"
        }
    }

    fun eliminarMatricula(matricula: MatriculaDTO) {

        if (!comprobarPermisos()) return
        if (!comprobarConexion()) return

        val id = matricula.id ?: return

        ejecutar { tokenActual ->

            comprobarRespuesta(
                repository.desactivarMatricula(
                    tokenActual,
                    id
                )
            )

            matriculas = matriculas.filterNot {
                it.id == id
            }

            mensaje =
                "Matrícula desactivada correctamente"
        }
    }

    // ========================================
    // RÚBRICAS
    // ========================================

    fun crearRubrica(
        nombre: String,
        descripcion: String,
        criterios: List<CriterioDTO>
    ) {

        if (!comprobarPermisos()) return
        if (!comprobarConexion()) return

        val usuarioId = usuario?.id ?: return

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

        ejecutar { tokenActual ->

            val nuevaRubrica = RubricaDTO(
                nombre = nombre.trim(),
                descripcion = descripcion.trim(),
                puntajeTotal = criterios.sumOf {
                    it.puntajeMaximo
                },
                criterios = criterios
            )

            val creada = obtenerDatos(
                repository.crearRubrica(
                    tokenActual,
                    usuarioId,
                    nuevaRubrica
                )
            )

            rubricas = rubricas + creada

            mensaje = "Rúbrica creada correctamente"
        }
    }

    fun seleccionarRubrica(rubrica: RubricaDTO) {

        rubricaSeleccionada = rubrica
    }

    fun eliminarRubrica(rubrica: RubricaDTO) {

        if (!comprobarPermisos()) return
        if (!comprobarConexion()) return

        val id = rubrica.id ?: return

        ejecutar { tokenActual ->

            comprobarRespuesta(
                repository.desactivarRubrica(
                    tokenActual,
                    id
                )
            )

            rubricas = rubricas.filterNot {
                it.id == id
            }

            if (rubricaSeleccionada?.id == id) {

                rubricaSeleccionada = null
            }

            mensaje =
                "Rúbrica desactivada correctamente"
        }
    }

    // ========================================
    // EVALUACIONES
    // ========================================

    fun crearEvaluacion(
        nombre: String,
        descripcion: String,
        rubricaId: Int,
        exigencia: Int = 60,
        fecha: String = LocalDate.now().toString()
    ) {

        if (!comprobarPermisos()) return

        val cursoId = cursoSeleccionado?.id ?: run {

            error = "Selecciona un curso"
            return
        }

        if (cursoId < 0) {

            error = "Debes sincronizar el curso primero"
            return
        }

        if (!comprobarConexion()) return

        if (nombre.isBlank()) {

            error = "Ingresa el nombre de la evaluación"
            return
        }

        if (exigencia !in 1..100) {

            error =
                "La exigencia debe estar entre 1 y 100"

            return
        }

        try {

            LocalDate.parse(fecha)

        } catch (e: Exception) {

            error =
                "La fecha debe tener formato yyyy-MM-dd"

            return
        }

        ejecutar { tokenActual ->

            val nuevaEvaluacion = EvaluacionDTO(
                nombre = nombre.trim(),
                descripcion = descripcion.trim(),
                fechaEvaluacion = fecha,
                exigencia = exigencia,
                cursoId = cursoId,
                rubricaId = rubricaId
            )

            val creada = obtenerDatos(
                repository.crearEvaluacion(
                    tokenActual,
                    nuevaEvaluacion
                )
            )

            evaluaciones = evaluaciones + creada

            mensaje =
                "Evaluación creada correctamente"
        }
    }

    fun seleccionarEvaluacion(
        evaluacion: EvaluacionDTO
    ) {

        if (!comprobarConexion()) return

        val id = evaluacion.id ?: return

        ejecutar { tokenActual ->

            evaluacionSeleccionada = evaluacion
            rubricaSeleccionada = null

            rubricaSeleccionada = obtenerDatos(
                repository.buscarRubricaPorEvaluacion(
                    tokenActual,
                    id
                )
            )

            if (esDocenteOInstructor) {

                calificaciones = emptyList()

                calificaciones = obtenerDatos(
                    repository.listarCalificacionesPorEvaluacion(
                        tokenActual,
                        id
                    )
                )
            }
        }
    }

    fun eliminarEvaluacion(
        evaluacion: EvaluacionDTO
    ) {

        if (!comprobarPermisos()) return
        if (!comprobarConexion()) return

        val id = evaluacion.id ?: return

        ejecutar { tokenActual ->

            comprobarRespuesta(
                repository.desactivarEvaluacion(
                    tokenActual,
                    id
                )
            )

            evaluaciones = evaluaciones.filterNot {
                it.id == id
            }

            if (evaluacionSeleccionada?.id == id) {

                evaluacionSeleccionada = null
                rubricaSeleccionada = null
                calificaciones = emptyList()
            }

            mensaje =
                "Evaluación desactivada correctamente"
        }
    }

    // ========================================
    // CALIFICACIONES
    // ========================================

    fun registrarCalificacion(
        matriculaId: Int,
        nivelesSeleccionados: Map<Int, Int>,
        observacion: String = ""
    ) {

        if (!comprobarPermisos()) return
        if (!comprobarConexion()) return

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

            error =
                "El estudiante ya tiene una calificación"

            return
        }

        val detalles =
            mutableListOf<DetalleCalificacionDTO>()

        for (criterio in rubrica.criterios) {

            val criterioId = criterio.id ?: run {

                error = "Criterio inválido"
                return
            }

            val nivelId =
                nivelesSeleccionados[criterioId]

            val nivel = criterio.niveles.find {
                it.id == nivelId
            }

            if (nivelId == null || nivel == null) {

                error =
                    "Selecciona un nivel para ${criterio.nombre}"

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

            val nuevaCalificacion = CalificacionDTO(
                evaluacionId = evaluacionId,
                matriculaId = matriculaId,
                observacion = observacion.trim(),
                detalles = detalles
            )

            val creada = obtenerDatos(
                repository.crearCalificacion(
                    tokenActual,
                    nuevaCalificacion
                )
            )

            calificaciones = calificaciones + creada

            mensaje =
                "Calificación registrada: ${creada.nota}"
        }
    }

    fun obtenerMisCalificaciones(
        cursoId: Int
    ): List<CalificacionDTO> {

        val idsMatriculas = matriculas
            .filter { it.cursoId == cursoId }
            .mapNotNull { it.id }

        return calificaciones.filter {
            it.matriculaId in idsMatriculas
        }
    }

    // ========================================
    // FUNCIONES AUXILIARES
    // ========================================

    fun limpiarMensajes() {

        error = null
        mensaje = null
    }

    private fun comprobarPermisos(): Boolean {

        if (!esDocenteOInstructor) {

            error =
                "No tienes permiso para realizar esta acción"

            return false
        }

        return true
    }

    private fun comprobarConexion(): Boolean {

        if (!networkMonitor.comprobarConexion()) {

            error =
                "Esta función requiere conexión a Internet"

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
        error = null
        mensaje = null

        trabajo = viewModelScope.launch(
            start = CoroutineStart.LAZY
        ) {

            val trabajoActual = coroutineContext[Job]

            try {

                accion(tokenActual)

            } catch (e: CancellationException) {

                throw e

            } catch (e: SocketTimeoutException) {

                if (trabajo === trabajoActual) {

                    error =
                        "El servidor está tardando en responder. Intenta nuevamente."
                }

            } catch (e: UnknownHostException) {

                if (trabajo === trabajoActual) {

                    error =
                        "No se pudo establecer conexión con el servidor"
                }

            } catch (e: Exception) {

                if (trabajo === trabajoActual) {

                    error = e.message
                        ?: "No se pudo conectar con el servidor"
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
            ?: throw IllegalStateException(
                "El servidor no devolvió datos"
            )
    }

    private fun comprobarRespuesta(
        respuesta: Response<*>
    ) {

        if (respuesta.isSuccessful) return

        val mensajeError = when (respuesta.code()) {

            400 ->
                "Los datos ingresados no son válidos"

            401 ->
                "Tu sesión ha expirado"

            403 ->
                "No tienes permiso para realizar esta acción"

            404 ->
                "No se encontró el recurso"

            409 ->
                "El registro ya existe o presenta un conflicto"

            500 ->
                "Error interno del servidor"

            503 ->
                "Servidor temporalmente no disponible"

            else ->
                "Error del servidor (${respuesta.code()})"
        }

        throw IllegalStateException(mensajeError)
    }
}