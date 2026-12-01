package com.example.aulaverde.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aulaverde.data.*
import com.example.aulaverde.repository.ApiAcademicoRepository
import com.example.aulaverde.repository.ProfesorRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import retrofit2.Response
import java.time.LocalDate

class AcademicoViewModel : ViewModel() {

    private val repository = ApiAcademicoRepository()

    // Datos de la sesión

    private var token: String? = null

    private var usuario: UsuarioDTO? = null

    private var trabajo: Job? = null

    val esDocenteOInstructor: Boolean
        get() = usuario?.rol?.nombre in listOf(
            "DOCENTE",
            "INSTRUCTOR"
        )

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

    // Datos seleccionados

    var cursoSeleccionado by mutableStateOf<CursoDTO?>(null)
        private set

    var rubricaSeleccionada by mutableStateOf<RubricaDTO?>(null)
        private set

    var evaluacionSeleccionada by mutableStateOf<EvaluacionDTO?>(null)
        private set

    // Estados de carga y mensajes

    var cargando by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    var mensaje by mutableStateOf<String?>(null)
        private set

    // ========================================
    // SESIÓN
    // ========================================

    fun configurarSesion(
        token: String,
        usuario: UsuarioDTO
    ) {

        cerrarSesion()

        this.token = token
        this.usuario = usuario

        cargarDatos()
    }

    fun cerrarSesion() {

        trabajo?.cancel()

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

        cargando = false
        error = null
        mensaje = null
    }

    // Compatibilidad temporal con MainActivity

    fun configurarProfesorRepository(
        repo: ProfesorRepository
    ) {
        // Ya no se utiliza Room para los datos académicos
    }

    fun recargarEstudiantes() {

        if (!esDocenteOInstructor) return

        ejecutar {

            estudiantes = obtenerDatos(
                repository.listarEstudiantes(it)
            )
        }
    }

    // ========================================
    // CARGAR DATOS INICIALES
    // ========================================

    fun cargarDatos() {

        val usuarioActual = usuario ?: return

        ejecutar { tokenActual ->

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
                )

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

            val creado = obtenerDatos(
                repository.crearCurso(
                    tokenActual,
                    usuarioId,
                    nuevoCurso
                )
            )

            cursos = cursos + creado

            mensaje = "Curso creado correctamente"
        }
    }

    fun seleccionarCurso(curso: CursoDTO) {

        val cursoId = curso.id ?: return

        ejecutar { tokenActual ->

            cursoSeleccionado = curso

            evaluacionSeleccionada = null
            rubricaSeleccionada = null
            evaluaciones = emptyList()

            if (esDocenteOInstructor) {

                matriculas = emptyList()
                calificaciones = emptyList()

                matriculas = obtenerDatos(
                    repository.listarMatriculasPorCurso(
                        tokenActual,
                        cursoId
                    )
                ).filter { it.activo != false }
            }

            evaluaciones = obtenerDatos(
                repository.listarEvaluacionesPorCurso(
                    tokenActual,
                    cursoId
                )
            ).filter { it.activo != false }
        }
    }

    fun actualizarCurso(
        curso: CursoDTO,
        nombre: String,
        descripcion: String
    ) {

        if (!comprobarPermisos()) return

        val id = curso.id ?: return

        if (nombre.isBlank()) {
            error = "El nombre es obligatorio"
            return
        }

        ejecutar { tokenActual ->

            val actualizado = obtenerDatos(
                repository.actualizarCurso(
                    tokenActual,
                    id,
                    curso.copy(
                        nombre = nombre.trim(),
                        descripcion = descripcion.trim()
                    )
                )
            )

            cursos = cursos.map {
                if (it.id == id) actualizado else it
            }

            if (cursoSeleccionado?.id == id) {
                cursoSeleccionado = actualizado
            }

            mensaje = "Curso actualizado correctamente"
        }
    }

    fun eliminarCurso(curso: CursoDTO) {

        if (!comprobarPermisos()) return

        val id = curso.id ?: return

        ejecutar { tokenActual ->

            comprobarRespuesta(
                repository.desactivarCurso(
                    tokenActual,
                    id
                )
            )

            cursos = cursos.filterNot {
                it.id == id
            }

            if (cursoSeleccionado?.id == id) {

                cursoSeleccionado = null
                evaluacionSeleccionada = null
                rubricaSeleccionada = null

                matriculas = emptyList()
                evaluaciones = emptyList()
                calificaciones = emptyList()
            }

            mensaje = "Curso desactivado correctamente"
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

            obtenerDatos(
                repository.crearMatricula(
                    tokenActual,
                    nuevaMatricula
                )
            )

            matriculas = obtenerDatos(
                repository.listarMatriculasPorCurso(
                    tokenActual,
                    cursoId
                )
            ).filter { it.activo != false }

            mensaje = "Estudiante matriculado correctamente"
        }
    }

    fun eliminarMatricula(matricula: MatriculaDTO) {

        if (!comprobarPermisos()) return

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

            mensaje = "Matrícula desactivada correctamente"
        }
    }

    fun obtenerNombreEstudiante(
        estudianteId: Int
    ): String {

        val estudiante = estudiantes.find {
            it.id == estudianteId
        }

        return if (estudiante != null) {

            "${estudiante.nombre} ${estudiante.apellido}"

        } else {

            "Estudiante #$estudianteId"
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
                        it.puntajeMaximo <= 0 ||
                        it.niveles.isEmpty()
            }
        ) {
            error = "Revisa los criterios y niveles de desempeño"
            return
        }

        if (criterios.any { criterio ->

                criterio.niveles.any { nivel ->

                    nivel.nombre.isBlank() ||
                            nivel.descripcion.isBlank() ||
                            nivel.puntaje !in 0..criterio.puntajeMaximo
                }
            }
        ) {
            error = "Los niveles de desempeño no son válidos"
            return
        }

        ejecutar { tokenActual ->

            val nuevaRubrica = RubricaDTO(
                nombre = nombre.trim(),
                descripcion = descripcion.trim(),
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

            mensaje = "Rúbrica desactivada correctamente"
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

            mensaje = "Evaluación creada correctamente"
        }
    }

    fun seleccionarEvaluacion(
        evaluacion: EvaluacionDTO
    ) {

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

            mensaje = "Evaluación desactivada correctamente"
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
            error = "El estudiante ya tiene una calificación"
            return
        }

        val detalles =
            mutableListOf<DetalleCalificacionDTO>()

        for (criterio in rubrica.criterios) {

            val criterioId = criterio.id ?: run {
                error = "Criterio inválido"
                return
            }

            val nivelId = nivelesSeleccionados[criterioId]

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

            mensaje = "Calificación registrada: ${creada.nota}"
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

            error = "No tienes permiso para realizar esta acción"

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

        trabajo = viewModelScope.launch {

            try {

                accion(tokenActual)

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                error = e.message
                    ?: "No se pudo conectar con el servidor"

            } finally {

                cargando = false
            }
        }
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