package com.example.aulaverde.repository

import com.example.aulaverde.api.RetrofitClient
import com.example.aulaverde.data.*

class ApiAcademicoRepository {

    private val api = RetrofitClient.apiService

    // Estudiantes

    suspend fun listarEstudiantes(token: String) =
        api.listarEstudiantes("Bearer $token")

    // Cursos

    suspend fun listarCursosPorUsuario(token: String, usuarioId: Int) =
        api.listarCursosPorUsuario("Bearer $token", usuarioId)

    suspend fun listarCursosPorEstudiante(token: String, estudianteId: Int) =
        api.listarCursosPorEstudiante("Bearer $token", estudianteId)

    suspend fun buscarCurso(token: String, id: Int) =
        api.buscarCurso("Bearer $token", id)

    suspend fun crearCurso(token: String, usuarioId: Int, curso: CursoDTO) =
        api.crearCurso("Bearer $token", usuarioId, curso)

    suspend fun actualizarCurso(token: String, id: Int, curso: CursoDTO) =
        api.actualizarCurso("Bearer $token", id, curso)

    suspend fun activarCurso(token: String, id: Int) =
        api.activarCurso("Bearer $token", id)

    suspend fun desactivarCurso(token: String, id: Int) =
        api.desactivarCurso("Bearer $token", id)

    // Matrículas

    suspend fun listarMatriculasPorCurso(token: String, cursoId: Int) =
        api.listarMatriculasPorCurso("Bearer $token", cursoId)

    suspend fun listarMatriculasPorEstudiante(token: String, estudianteId: Int) =
        api.listarMatriculasPorEstudiante("Bearer $token", estudianteId)

    suspend fun buscarMatricula(token: String, id: Int) =
        api.buscarMatricula("Bearer $token", id)

    suspend fun crearMatricula(token: String, matricula: MatriculaDTO) =
        api.crearMatricula("Bearer $token", matricula)

    suspend fun activarMatricula(token: String, id: Int) =
        api.activarMatricula("Bearer $token", id)

    suspend fun desactivarMatricula(token: String, id: Int) =
        api.desactivarMatricula("Bearer $token", id)

    // Rúbricas

    suspend fun listarRubricasPorUsuario(token: String, usuarioId: Int) =
        api.listarRubricasPorUsuario("Bearer $token", usuarioId)

    suspend fun buscarRubrica(token: String, id: Int) =
        api.buscarRubrica("Bearer $token", id)

    suspend fun buscarRubricaPorEvaluacion(token: String, evaluacionId: Int) =
        api.buscarRubricaPorEvaluacion("Bearer $token", evaluacionId)

    suspend fun crearRubrica(token: String, usuarioId: Int, rubrica: RubricaDTO) =
        api.crearRubrica("Bearer $token", usuarioId, rubrica)

    suspend fun activarRubrica(token: String, id: Int) =
        api.activarRubrica("Bearer $token", id)

    suspend fun desactivarRubrica(token: String, id: Int) =
        api.desactivarRubrica("Bearer $token", id)

    // Evaluaciones

    suspend fun listarEvaluacionesPorCurso(token: String, cursoId: Int) =
        api.listarEvaluacionesPorCurso("Bearer $token", cursoId)

    suspend fun buscarEvaluacion(token: String, id: Int) =
        api.buscarEvaluacion("Bearer $token", id)

    suspend fun crearEvaluacion(token: String, evaluacion: EvaluacionDTO) =
        api.crearEvaluacion("Bearer $token", evaluacion)

    suspend fun actualizarEvaluacion(token: String, id: Int, evaluacion: EvaluacionDTO) =
        api.actualizarEvaluacion("Bearer $token", id, evaluacion)

    suspend fun activarEvaluacion(token: String, id: Int) =
        api.activarEvaluacion("Bearer $token", id)

    suspend fun desactivarEvaluacion(token: String, id: Int) =
        api.desactivarEvaluacion("Bearer $token", id)

    // Calificaciones

    suspend fun buscarCalificacion(token: String, id: Int) =
        api.buscarCalificacion("Bearer $token", id)

    suspend fun listarCalificacionesPorEvaluacion(token: String, evaluacionId: Int) =
        api.listarCalificacionesPorEvaluacion("Bearer $token", evaluacionId)

    suspend fun listarCalificacionesPorMatricula(token: String, matriculaId: Int) =
        api.listarCalificacionesPorMatricula("Bearer $token", matriculaId)

    suspend fun crearCalificacion(token: String, calificacion: CalificacionDTO) =
        api.crearCalificacion("Bearer $token", calificacion)
}