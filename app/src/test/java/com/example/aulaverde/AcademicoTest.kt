
package com.example.aulaverde

import android.app.Application
import com.example.aulaverde.data.*
import com.example.aulaverde.local.database.AulaVerdeDatabase
import com.example.aulaverde.network.NetworkMonitor
import com.example.aulaverde.repository.ApiAcademicoRepository
import com.example.aulaverde.sync.SyncManager
import com.example.aulaverde.viewmodel.AcademicoViewModel
import io.mockk.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AcademicoTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private lateinit var application: Application
    private lateinit var viewModel: AcademicoViewModel
    private lateinit var database: AulaVerdeDatabase

    // ==================== DATOS DE PRUEBA ====================

    private val docenteDemo = UsuarioDTO(
        id = 1,
        nombre = "Carlos",
        apellido = "Mendoza",
        correo = "carlos.docente@aulaverde.cl",
        activo = true,
        rol = RolDTO(
            id = 2,
            nombre = "DOCENTE"
        )
    )

    private val estudianteDemo = UsuarioDTO(
        id = 10,
        nombre = "Camila",
        apellido = "Torres",
        correo = "camila.estudiante@aulaverde.cl",
        activo = true,
        rol = RolDTO(
            id = 1,
            nombre = "ESTUDIANTE"
        )
    )

    private val cursoDemo = CursoDTO(
        id = 3,
        nombre = "Instrucción Policial",
        descripcion = "Fundamentos policiales",
        activo = true,
        usuarioId = 1
    )

    private val nivelDemo = NivelDesempenoDTO(
        id = 1,
        nombre = "Logrado",
        descripcion = "Cumple el procedimiento",
        puntaje = 10,
        orden = 1
    )

    private val criterioDemo = CriterioDTO(
        id = 1,
        nombre = "Procedimiento",
        descripcion = "Aplicación normativa",
        puntajeMaximo = 10,
        orden = 1,
        niveles = listOf(nivelDemo)
    )

    private val rubricaDemo = RubricaDTO(
        id = 12,
        nombre = "Rúbrica Flagrancia",
        descripcion = "Evaluación práctica",
        puntajeTotal = 10,
        activo = true,
        usuarioId = 1,
        criterios = listOf(criterioDemo)
    )

    private val matriculaDemo = MatriculaDTO(
        id = 100,
        activo = true,
        estudianteId = 10,
        cursoId = 3
    )

    private val evaluacionDemo = EvaluacionDTO(
        id = 20,
        nombre = "Control Práctico",
        descripcion = "Evaluación en terreno",
        fechaEvaluacion = "2026-12-01",
        exigencia = 60,
        activo = true,
        cursoId = 3,
        rubricaId = 12
    )

    // ==================== ESTADOS LOCALES ====================

    private val cursosLocales =
        MutableStateFlow<List<CursoDTO>>(emptyList())

    private val estudiantesLocales =
        MutableStateFlow<List<UsuarioDTO>>(emptyList())

    private val rubricasLocales =
        MutableStateFlow<List<RubricaDTO>>(emptyList())

    private val matriculasLocales =
        MutableStateFlow<List<MatriculaDTO>>(emptyList())

    private val evaluacionesLocales =
        MutableStateFlow<List<EvaluacionDTO>>(emptyList())

    private val calificacionesLocales =
        MutableStateFlow<List<CalificacionDTO>>(emptyList())

    private val cursosPendientes =
        MutableStateFlow(0)

    // ==================== CONFIGURACIÓN ====================

    @Before
    fun setUp() {

        Dispatchers.setMain(testDispatcher)

        application = RuntimeEnvironment.getApplication()

        cursosLocales.value = emptyList()
        estudiantesLocales.value = listOf(estudianteDemo)
        rubricasLocales.value = emptyList()
        matriculasLocales.value = emptyList()
        evaluacionesLocales.value = emptyList()
        calificacionesLocales.value = emptyList()
        cursosPendientes.value = 0

        configurarDatabase()
        configurarSincronizacion()
        configurarConexion()
        configurarRepositorio()

        viewModel = AcademicoViewModel(application)
    }

    private fun configurarDatabase() {

        database = mockk(relaxed = true)

        mockkObject(AulaVerdeDatabase.Companion)

        every {
            AulaVerdeDatabase.obtenerInstancia(any())
        } returns database
    }

    private fun configurarSincronizacion() {

        mockkObject(SyncManager)

        every {
            SyncManager.programarSincronizacion(any(), any())
        } just Runs

        every {
            SyncManager.cancelarSincronizacion(any(), any())
        } just Runs
    }

    private fun configurarConexion() {

        mockkConstructor(NetworkMonitor::class)

        every {
            anyConstructed<NetworkMonitor>()
                .comprobarConexion()
        } returns false
    }

    private fun configurarRepositorio() {

        mockkConstructor(ApiAcademicoRepository::class)

        // Observadores de cursos

        every {
            anyConstructed<ApiAcademicoRepository>()
                .observarCursosLocales(any())
        } returns cursosLocales

        // Observadores de estudiantes

        every {
            anyConstructed<ApiAcademicoRepository>()
                .observarEstudiantesLocales(any())
        } returns estudiantesLocales

        // Observadores de rúbricas

        every {
            anyConstructed<ApiAcademicoRepository>()
                .observarRubricasLocales(any())
        } returns rubricasLocales

        // Observadores de matrículas

        every {
            anyConstructed<ApiAcademicoRepository>()
                .observarMatriculasLocales(any())
        } returns matriculasLocales

        // Observadores de evaluaciones

        every {
            anyConstructed<ApiAcademicoRepository>()
                .observarEvaluacionesLocales(any())
        } returns evaluacionesLocales

        // Observadores de calificaciones

        every {
            anyConstructed<ApiAcademicoRepository>()
                .observarCalificacionesLocales(any())
        } returns calificacionesLocales

        // Cursos pendientes

        every {
            anyConstructed<ApiAcademicoRepository>()
                .observarCursosPendientes(any())
        } returns cursosPendientes

        every {
            anyConstructed<ApiAcademicoRepository>()
                .observarCursosEnRevision(any())
        } returns flowOf(0)

        // Rúbricas pendientes

        every {
            anyConstructed<ApiAcademicoRepository>()
                .observarRubricasPendientes(any())
        } returns flowOf(0)

        every {
            anyConstructed<ApiAcademicoRepository>()
                .observarRubricasEnRevision(any())
        } returns flowOf(0)

        // Matrículas pendientes

        every {
            anyConstructed<ApiAcademicoRepository>()
                .observarMatriculasPendientes(any())
        } returns flowOf(0)

        every {
            anyConstructed<ApiAcademicoRepository>()
                .observarMatriculasEnRevision(any())
        } returns flowOf(0)

        // Evaluaciones pendientes

        every {
            anyConstructed<ApiAcademicoRepository>()
                .observarEvaluacionesPendientes(any())
        } returns flowOf(0)

        every {
            anyConstructed<ApiAcademicoRepository>()
                .observarEvaluacionesEnRevision(any())
        } returns flowOf(0)

        // Calificaciones pendientes

        every {
            anyConstructed<ApiAcademicoRepository>()
                .observarCalificacionesPendientes(any())
        } returns flowOf(0)

        every {
            anyConstructed<ApiAcademicoRepository>()
                .observarCalificacionesEnRevision(any())
        } returns flowOf(0)

        // Consultas locales

        coEvery {
            anyConstructed<ApiAcademicoRepository>()
                .obtenerCursosLocales(any())
        } answers {
            cursosLocales.value
        }

        coEvery {
            anyConstructed<ApiAcademicoRepository>()
                .obtenerEstudiantesLocales(any())
        } answers {
            estudiantesLocales.value
        }

        coEvery {
            anyConstructed<ApiAcademicoRepository>()
                .obtenerRubricasLocales(any())
        } answers {
            rubricasLocales.value
        }

        coEvery {
            anyConstructed<ApiAcademicoRepository>()
                .obtenerMatriculasLocales(any(), any())
        } answers {

            val cursoId = secondArg<Int>()

            matriculasLocales.value.filter {
                it.cursoId == cursoId
            }
        }

        coEvery {
            anyConstructed<ApiAcademicoRepository>()
                .obtenerEvaluacionesLocales(any(), any())
        } answers {

            val cursoId = secondArg<Int>()

            evaluacionesLocales.value.filter {
                it.cursoId == cursoId
            }
        }

        coEvery {
            anyConstructed<ApiAcademicoRepository>()
                .obtenerCalificacionesLocales(any(), any())
        } answers {

            val evaluacionId = secondArg<Int>()

            calificacionesLocales.value.filter {
                it.evaluacionId == evaluacionId
            }
        }

        coEvery {
            anyConstructed<ApiAcademicoRepository>()
                .buscarRubricaLocal(any(), any())
        } answers {

            val rubricaId = secondArg<Int>()

            rubricasLocales.value.find {
                it.id == rubricaId
            }
        }
    }

    @After
    fun tearDown() {

        if (::viewModel.isInitialized) {
            viewModel.cerrarSesion()
        }

        unmockkAll()
        Dispatchers.resetMain()
    }

    // ==================== SESIÓN Y PERMISOS ====================

    @Test
    fun configurarSesion_docente_tienePermisos() {

        viewModel.configurarSesion(
            "token_docente",
            docenteDemo
        )

        assertTrue(viewModel.esDocenteOInstructor)
    }

    @Test
    fun configurarSesion_estudiante_noTienePermisos() {

        viewModel.configurarSesion(
            "token_estudiante",
            estudianteDemo
        )

        assertFalse(viewModel.esDocenteOInstructor)
    }

    @Test
    fun cerrarSesion_limpiaDatosYPermisos() {

        cursosLocales.value = listOf(cursoDemo)
        rubricasLocales.value = listOf(rubricaDemo)

        viewModel.configurarSesion(
            "token_docente",
            docenteDemo
        )

        viewModel.cerrarSesion()

        assertFalse(viewModel.esDocenteOInstructor)
        assertTrue(viewModel.cursos.isEmpty())
        assertTrue(viewModel.rubricas.isEmpty())
        assertTrue(viewModel.estudiantes.isEmpty())
        assertTrue(viewModel.evaluaciones.isEmpty())
        assertTrue(viewModel.calificaciones.isEmpty())
        assertEquals(0, viewModel.totalPendientes)
    }

    // ==================== CURSOS ====================

    @Test
    fun crearCurso_sinConexion_guardaCursoLocalmente() {

        viewModel.configurarSesion(
            "token_docente",
            docenteDemo
        )

        coEvery {
            anyConstructed<ApiAcademicoRepository>()
                .crearCursoLocal(1, any())
        } coAnswers {

            val curso = secondArg<CursoDTO>().copy(
                id = -1
            )

            cursosLocales.value =
                cursosLocales.value + curso

            cursosPendientes.value = 1

            curso
        }

        viewModel.crearCurso(
            nombre = "Derecho Penal",
            descripcion = "Fundamentos legales"
        )

        assertEquals(1, viewModel.cursos.size)

        assertEquals(
            "Derecho Penal",
            viewModel.cursos.first().nombre
        )

        assertEquals(
            -1,
            viewModel.cursos.first().id
        )

        assertEquals(
            "Curso: registro guardado sin conexión.",
            viewModel.mensaje
        )

        assertEquals(1, viewModel.totalPendientes)

        assertNull(viewModel.error)

        coVerify(exactly = 1) {
            anyConstructed<ApiAcademicoRepository>()
                .crearCursoLocal(1, any())
        }
    }

    @Test
    fun crearCurso_nombreVacio_retornaError() {

        viewModel.configurarSesion(
            "token_docente",
            docenteDemo
        )

        viewModel.crearCurso(
            nombre = "",
            descripcion = "Descripción de prueba"
        )

        assertEquals(
            "Ingresa el nombre del curso",
            viewModel.error
        )

        assertTrue(viewModel.cursos.isEmpty())

        coVerify(exactly = 0) {
            anyConstructed<ApiAcademicoRepository>()
                .crearCursoLocal(any(), any())
        }
    }

    @Test
    fun crearCurso_estudiante_bloqueaAccion() {

        viewModel.configurarSesion(
            "token_estudiante",
            estudianteDemo
        )

        viewModel.crearCurso(
            nombre = "Curso No Autorizado",
            descripcion = ""
        )

        assertEquals(
            "No tienes permiso para realizar esta acción",
            viewModel.error
        )

        assertTrue(viewModel.cursos.isEmpty())

        coVerify(exactly = 0) {
            anyConstructed<ApiAcademicoRepository>()
                .crearCursoLocal(any(), any())
        }
    }

    // ==================== RÚBRICAS ====================

    @Test
    fun crearRubrica_datosValidos_guardaLocalmente() {

        viewModel.configurarSesion(
            "token_docente",
            docenteDemo
        )

        coEvery {
            anyConstructed<ApiAcademicoRepository>()
                .crearRubricaLocal(1, any())
        } coAnswers {

            val rubrica = secondArg<RubricaDTO>().copy(
                id = -1
            )

            rubricasLocales.value =
                rubricasLocales.value + rubrica

            rubrica
        }

        viewModel.crearRubrica(
            rubricaDemo.copy(id = null)
        )

        assertEquals(1, viewModel.rubricas.size)

        assertEquals(
            "Rúbrica Flagrancia",
            viewModel.rubricas.first().nombre
        )

        assertEquals(
            1,
            viewModel.rubricas.first().criterios.size
        )

        assertEquals(
            "Rúbrica: registro guardado sin conexión.",
            viewModel.mensaje
        )

        assertNull(viewModel.error)

        coVerify(exactly = 1) {
            anyConstructed<ApiAcademicoRepository>()
                .crearRubricaLocal(1, any())
        }
    }

    @Test
    fun crearRubrica_sinCriterios_muestraErrorRepositorio() {

        viewModel.configurarSesion(
            "token_docente",
            docenteDemo
        )

        val rubricaVacia = RubricaDTO(
            nombre = "Rúbrica Vacía",
            descripcion = "Sin criterios",
            criterios = emptyList()
        )

        coEvery {
            anyConstructed<ApiAcademicoRepository>()
                .crearRubricaLocal(1, rubricaVacia)
        } throws IllegalArgumentException(
            "Agrega al menos un criterio"
        )

        viewModel.crearRubrica(rubricaVacia)

        assertTrue(viewModel.rubricas.isEmpty())

        assertEquals(
            "Agrega al menos un criterio",
            viewModel.error
        )
    }

    // ==================== EVALUACIONES ====================

    @Test
    fun crearEvaluacion_datosValidos_guardaLocalmente() {

        cursosLocales.value = listOf(cursoDemo)
        rubricasLocales.value = listOf(rubricaDemo)

        viewModel.configurarSesion(
            "token_docente",
            docenteDemo
        )

        viewModel.seleccionarCurso(cursoDemo)

        coEvery {
            anyConstructed<ApiAcademicoRepository>()
                .crearEvaluacionLocal(
                    any(),
                    any(),
                    any(),
                    any(),
                    any(),
                    any(),
                    any()
                )
        } coAnswers {

            val evaluacion = evaluacionDemo.copy(
                id = -1
            )

            evaluacionesLocales.value =
                listOf(evaluacion)

            evaluacion
        }

        viewModel.crearEvaluacion(
            nombre = "Control Práctico",
            descripcion = "Evaluación en terreno",
            rubricaId = 12,
            exigencia = 60,
            fecha = "2026-12-01"
        )

        assertEquals(1, viewModel.evaluaciones.size)

        assertEquals(
            "Control Práctico",
            viewModel.evaluaciones.first().nombre
        )

        assertEquals(
            "Evaluación: registro guardado sin conexión.",
            viewModel.mensaje
        )

        assertNull(viewModel.error)

        coVerify(exactly = 1) {
            anyConstructed<ApiAcademicoRepository>()
                .crearEvaluacionLocal(
                    1,
                    3,
                    12,
                    "Control Práctico",
                    "Evaluación en terreno",
                    60,
                    "2026-12-01"
                )
        }
    }

    @Test
    fun crearEvaluacion_exigenciaInvalida_retornaError() {

        cursosLocales.value = listOf(cursoDemo)

        viewModel.configurarSesion(
            "token_docente",
            docenteDemo
        )

        viewModel.seleccionarCurso(cursoDemo)

        viewModel.crearEvaluacion(
            nombre = "Control",
            descripcion = "Prueba",
            rubricaId = 12,
            exigencia = 100,
            fecha = "2026-12-01"
        )

        assertEquals(
            "La exigencia debe estar entre 1 y 99",
            viewModel.error
        )

        assertTrue(viewModel.evaluaciones.isEmpty())
    }

    @Test
    fun crearEvaluacion_fechaInvalida_retornaError() {

        cursosLocales.value = listOf(cursoDemo)

        viewModel.configurarSesion(
            "token_docente",
            docenteDemo
        )

        viewModel.seleccionarCurso(cursoDemo)

        viewModel.crearEvaluacion(
            nombre = "Control",
            descripcion = "Prueba",
            rubricaId = 12,
            exigencia = 60,
            fecha = "01/12/2026"
        )

        assertEquals(
            "La fecha debe tener formato yyyy-MM-dd",
            viewModel.error
        )
    }

    // ==================== CALIFICACIONES ====================

    private fun prepararCalificacion() {

        cursosLocales.value = listOf(cursoDemo)

        rubricasLocales.value = listOf(rubricaDemo)

        matriculasLocales.value = listOf(matriculaDemo)

        evaluacionesLocales.value = listOf(evaluacionDemo)

        viewModel.configurarSesion(
            "token_docente",
            docenteDemo
        )

        viewModel.seleccionarCurso(cursoDemo)

        viewModel.seleccionarEvaluacion(evaluacionDemo)
    }

    @Test
    fun registrarCalificacion_datosValidos_guardaNotaProvisional() {

        prepararCalificacion()

        val calificacionDemo = CalificacionDTO(
            id = -1,
            puntajeObtenido = 10,
            nota = 7.0,
            observacion = "Excelente desempeño",
            evaluacionId = 20,
            matriculaId = 100,
            detalles = listOf(
                DetalleCalificacionDTO(
                    criterioId = 1,
                    nivelDesempenoId = 1,
                    puntajeObtenido = 10
                )
            )
        )

        coEvery {
            anyConstructed<ApiAcademicoRepository>()
                .crearCalificacionLocal(
                    any(),
                    any(),
                    any(),
                    any(),
                    any()
                )
        } coAnswers {

            calificacionesLocales.value =
                listOf(calificacionDemo)

            calificacionDemo
        }

        viewModel.registrarCalificacion(
            matriculaId = 100,
            nivelesSeleccionados = mapOf(1 to 1),
            observacion = "Excelente desempeño"
        )

        assertEquals(
            1,
            viewModel.calificaciones.size
        )

        assertEquals(
            7.0,
            viewModel.calificaciones.first().nota ?: 0.0,
            0.01
        )

        assertEquals(
            "Calificación guardada. Nota provisional hasta sincronizar.",
            viewModel.mensaje
        )

        assertNull(viewModel.error)

        coVerify(exactly = 1) {
            anyConstructed<ApiAcademicoRepository>()
                .crearCalificacionLocal(
                    1,
                    20,
                    100,
                    mapOf(1 to 1),
                    "Excelente desempeño"
                )
        }
    }

    @Test
    fun registrarCalificacion_sinNivel_retornaError() {

        prepararCalificacion()

        viewModel.registrarCalificacion(
            matriculaId = 100,
            nivelesSeleccionados = emptyMap(),
            observacion = ""
        )

        assertEquals(
            "Selecciona un nivel para Procedimiento",
            viewModel.error
        )

        assertTrue(
            viewModel.calificaciones.isEmpty()
        )

        coVerify(exactly = 0) {
            anyConstructed<ApiAcademicoRepository>()
                .crearCalificacionLocal(
                    any(),
                    any(),
                    any(),
                    any(),
                    any()
                )
        }
    }

    // ==================== FUNCIONAMIENTO OFFLINE ====================

    @Test
    fun configurarSesion_sinInternet_muestraDatosLocales() {

        cursosLocales.value = listOf(cursoDemo)

        rubricasLocales.value = listOf(rubricaDemo)

        viewModel.configurarSesion(
            "token_docente",
            docenteDemo
        )

        assertEquals(1, viewModel.cursos.size)
        assertEquals(1, viewModel.rubricas.size)

        assertEquals(
            "Mostrando datos almacenados sin conexión",
            viewModel.mensaje
        )

        assertNull(viewModel.error)

        coVerify(exactly = 0) {
            anyConstructed<ApiAcademicoRepository>()
                .listarCursosPorUsuario(any(), any())
        }
    }
}
