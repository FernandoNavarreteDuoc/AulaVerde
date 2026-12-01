package com.example.aulaverde

import com.example.aulaverde.data.*
import com.example.aulaverde.repository.ApiAcademicoRepository
import com.example.aulaverde.viewmodel.AcademicoViewModel
import io.mockk.coEvery
import io.mockk.mockkConstructor
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class AcademicoTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var viewModel: AcademicoViewModel

    private val docenteDemo = UsuarioDTO(
        id = 1,
        nombre = "Carlos",
        apellido = "Mendoza",
        correo = "carlos.docente@aulaverde.cl",
        activo = true,
        rol = RolDTO(id = 2, nombre = "DOCENTE")
    )

    private val estudianteDemo = UsuarioDTO(
        id = 10,
        nombre = "Camila",
        apellido = "Torres",
        correo = "camila.estudiante@aulaverde.cl",
        activo = true,
        rol = RolDTO(id = 1, nombre = "ESTUDIANTE")
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        mockkConstructor(ApiAcademicoRepository::class)

        // Respuestas base por defecto al iniciar sesión
        coEvery { anyConstructed<ApiAcademicoRepository>().listarCursosPorUsuario(any(), any()) } returns Response.success(emptyList())
        coEvery { anyConstructed<ApiAcademicoRepository>().listarEstudiantes(any()) } returns Response.success(listOf(estudianteDemo))
        coEvery { anyConstructed<ApiAcademicoRepository>().listarRubricasPorUsuario(any(), any()) } returns Response.success(emptyList())
        coEvery { anyConstructed<ApiAcademicoRepository>().listarCursosPorEstudiante(any(), any()) } returns Response.success(emptyList())
        coEvery { anyConstructed<ApiAcademicoRepository>().listarMatriculasPorEstudiante(any(), any()) } returns Response.success(emptyList())

        viewModel = AcademicoViewModel()
    }

    @After
    fun tearDown() {
        unmockkAll()
        Dispatchers.resetMain()
    }

    // 1. Prueba roles y permisos de sesión
    @Test
    fun configurarSesion_docenteYEstudiante_validaPermisosCorrectamente() {
        viewModel.configurarSesion("token_docente", docenteDemo)
        assertTrue(viewModel.esDocenteOInstructor)

        viewModel.configurarSesion("token_estudiante", estudianteDemo)
        assertFalse(viewModel.esDocenteOInstructor)
    }

    // 2. Prueba creación de curso con validación y llamada al repositorio
    @Test
    fun crearCurso_datosValidos_agregaCursoALaLista() = runTest {
        viewModel.configurarSesion("token_docente", docenteDemo)

        val cursoRespuesta = CursoDTO(
            id = 5,
            nombre = "Derecho Penal",
            descripcion = "Fundamentos legales",
            activo = true,
            usuarioId = 1
        )
        coEvery {
            anyConstructed<ApiAcademicoRepository>().crearCurso("token_docente", 1, any())
        } returns Response.success(cursoRespuesta)

        viewModel.crearCurso("Derecho Penal", "Fundamentos legales")

        assertEquals(1, viewModel.cursos.size)
        assertEquals("Derecho Penal", viewModel.cursos.first().nombre)
        assertEquals("Curso creado correctamente", viewModel.mensaje)
        assertNull(viewModel.error)
    }

    @Test
    fun crearCurso_sinPermisoEstudiante_bloqueaYRetornaError() {
        viewModel.configurarSesion("token_estudiante", estudianteDemo)

        viewModel.crearCurso("Curso No Autorizado")

        assertTrue(viewModel.cursos.isEmpty())
        assertEquals("No tienes permiso para realizar esta acción", viewModel.error)
    }

    // 3. Prueba validación y creación de rúbrica con criterios y niveles
    @Test
    fun crearRubrica_criteriosYNivelesValidos_guardaRubricaCorrectamente() = runTest {
        viewModel.configurarSesion("token_docente", docenteDemo)

        val niveles = listOf(
            NivelDesempenoDTO(id = 1, nombre = "Logrado", descripcion = "Cumple protocolo completo", puntaje = 10, orden = 1),
            NivelDesempenoDTO(id = 2, nombre = "En desarrollo", descripcion = "Cumple parcialmente", puntaje = 5, orden = 2)
        )
        val criterios = listOf(
            CriterioDTO(id = 1, nombre = "Procedimiento", descripcion = "Aplicación normativa", puntajeMaximo = 10, orden = 1, niveles = niveles)
        )
        val rubricaCreada = RubricaDTO(
            id = 12,
            nombre = "Rúbrica Flagrancia",
            descripcion = "Evaluación práctica",
            puntajeTotal = 10,
            activo = true,
            usuarioId = 1,
            criterios = criterios
        )

        coEvery {
            anyConstructed<ApiAcademicoRepository>().crearRubrica("token_docente", 1, any())
        } returns Response.success(rubricaCreada)

        viewModel.crearRubrica("Rúbrica Flagrancia", "Evaluación práctica", criterios)

        assertEquals(1, viewModel.rubricas.size)
        assertEquals("Rúbrica Flagrancia", viewModel.rubricas.first().nombre)
        assertEquals("Rúbrica creada correctamente", viewModel.mensaje)
    }

    @Test
    fun crearRubrica_sinCriterios_retornaErrorDeValidacion() {
        viewModel.configurarSesion("token_docente", docenteDemo)

        viewModel.crearRubrica("Rúbrica Vacía", "Sin criterios", emptyList())

        assertTrue(viewModel.rubricas.isEmpty())
        assertEquals("Agrega al menos un criterio", viewModel.error)
    }

    // 4. Prueba creación de evaluación con exigencia y fecha válida
    @Test
    fun crearEvaluacion_datosValidos_agregaEvaluacionAlCurso() = runTest {
        viewModel.configurarSesion("token_docente", docenteDemo)

        val curso = CursoDTO(id = 3, nombre = "Instrucción Policial", activo = true)
        coEvery { anyConstructed<ApiAcademicoRepository>().listarMatriculasPorCurso(any(), 3) } returns Response.success(emptyList())
        coEvery { anyConstructed<ApiAcademicoRepository>().listarEvaluacionesPorCurso(any(), 3) } returns Response.success(emptyList())
        viewModel.seleccionarCurso(curso)

        val evalCreada = EvaluacionDTO(
            id = 20,
            nombre = "Control Práctico 1",
            descripcion = "Evaluación en terreno",
            fechaEvaluacion = "2026-12-01",
            exigencia = 60,
            activo = true,
            cursoId = 3,
            rubricaId = 12
        )
        coEvery {
            anyConstructed<ApiAcademicoRepository>().crearEvaluacion("token_docente", any())
        } returns Response.success(evalCreada)

        viewModel.crearEvaluacion(
            nombre = "Control Práctico 1",
            descripcion = "Evaluación en terreno",
            rubricaId = 12,
            exigencia = 60,
            fecha = "2026-12-01"
        )

        assertEquals(1, viewModel.evaluaciones.size)
        assertEquals("Control Práctico 1", viewModel.evaluaciones.first().nombre)
        assertEquals("Evaluación creada correctamente", viewModel.mensaje)
    }

    // 5. Prueba registro de calificación con rúbrica y cálculo de nota
    @Test
    fun registrarCalificacion_nivelSeleccionadoValido_registraNotaCorrectamente() = runTest {
        viewModel.configurarSesion("token_docente", docenteDemo)

        val curso = CursoDTO(id = 3, nombre = "Instrucción Policial", activo = true)
        val matricula = MatriculaDTO(id = 100, activo = true, estudianteId = 10, cursoId = 3)
        val nivelLogrado = NivelDesempenoDTO(id = 1, nombre = "Logrado", descripcion = "Excelente", puntaje = 10, orden = 1)
        val criterio = CriterioDTO(id = 1, nombre = "Postura", puntajeMaximo = 10, orden = 1, niveles = listOf(nivelLogrado))
        val rubrica = RubricaDTO(id = 12, nombre = "Rúbrica Base", criterios = listOf(criterio))
        val evaluacion = EvaluacionDTO(id = 20, nombre = "Control 1", fechaEvaluacion = "2026-12-01", cursoId = 3, rubricaId = 12)

        coEvery { anyConstructed<ApiAcademicoRepository>().listarMatriculasPorCurso(any(), 3) } returns Response.success(listOf(matricula))
        coEvery { anyConstructed<ApiAcademicoRepository>().listarEvaluacionesPorCurso(any(), 3) } returns Response.success(listOf(evaluacion))
        coEvery { anyConstructed<ApiAcademicoRepository>().buscarRubricaPorEvaluacion(any(), 20) } returns Response.success(rubrica)
        coEvery { anyConstructed<ApiAcademicoRepository>().listarCalificacionesPorEvaluacion(any(), 20) } returns Response.success(emptyList())

        val calificacionRespuesta = CalificacionDTO(
            id = 50,
            puntajeObtenido = 10,
            nota = 7.0,
            observacion = "Excelente desempeño",
            evaluacionId = 20,
            matriculaId = 100,
            detalles = listOf(DetalleCalificacionDTO(criterioId = 1, nivelDesempenoId = 1, puntajeObtenido = 10))
        )
        coEvery { anyConstructed<ApiAcademicoRepository>().crearCalificacion("token_docente", any()) } returns Response.success(calificacionRespuesta)

        viewModel.seleccionarCurso(curso)
        viewModel.seleccionarEvaluacion(evaluacion)

        viewModel.registrarCalificacion(
            matriculaId = 100,
            nivelesSeleccionados = mapOf(1 to 1),
            observacion = "Excelente desempeño"
        )

        assertEquals(1, viewModel.calificaciones.size)
        assertEquals(7.0, viewModel.calificaciones.first().nota ?: 0.0, 0.01)
        assertEquals("Calificación registrada: 7.0", viewModel.mensaje)
    }
}