package com.example.aulaverde.api

import com.example.aulaverde.data.*
import retrofit2.Response
import retrofit2.http.*

interface ApiService {

    // ==============================
    // AUTENTICACIÓN
    // ==============================

    @POST("api/auth/registro")
    suspend fun registrar(
        @Body dto: RegistroDTO
    ): Response<UsuarioDTO>

    @POST("api/auth/login")
    suspend fun login(
        @Body dto: LoginDTO
    ): Response<LoginResponseDTO>


    // ==============================
    // USUARIOS
    // ==============================

    @GET("api/usuarios/{id}")
    suspend fun buscarUsuario(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<UsuarioDTO>

    @PUT("api/usuarios/{id}")
    suspend fun actualizarPerfil(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Body usuario: UsuarioDTO
    ): Response<UsuarioDTO>

    @PATCH("api/usuarios/{id}/rol")
    suspend fun cambiarRol(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Query("nombreRol") nombreRol: String
    ): Response<UsuarioDTO>

    @GET("api/usuarios/rol/ESTUDIANTE")
    suspend fun listarEstudiantes(
        @Header("Authorization") token: String
    ): Response<List<UsuarioDTO>>


    // ==============================
    // ROLES
    // ==============================

    @GET("api/roles")
    suspend fun listarRoles(
        @Header("Authorization") token: String
    ): Response<List<RolDTO>>


    // ==============================
    // CURSOS
    // ==============================

    @GET("api/cursos/usuario/{usuarioId}")
    suspend fun listarCursosPorUsuario(
        @Header("Authorization") token: String,
        @Path("usuarioId") usuarioId: Int
    ): Response<List<CursoDTO>>

    @GET("api/cursos/estudiante/{estudianteId}")
    suspend fun listarCursosPorEstudiante(
        @Header("Authorization") token: String,
        @Path("estudianteId") estudianteId: Int
    ): Response<List<CursoDTO>>

    @GET("api/cursos/{id}")
    suspend fun buscarCurso(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<CursoDTO>

    @POST("api/cursos/usuario/{usuarioId}")
    suspend fun crearCurso(
        @Header("Authorization") token: String,
        @Path("usuarioId") usuarioId: Int,
        @Body curso: CursoDTO
    ): Response<CursoDTO>

    @PUT("api/cursos/{id}")
    suspend fun actualizarCurso(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Body curso: CursoDTO
    ): Response<CursoDTO>

    @PATCH("api/cursos/{id}/activar")
    suspend fun activarCurso(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<Unit>

    @PATCH("api/cursos/{id}/desactivar")
    suspend fun desactivarCurso(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<Unit>


    // ==============================
    // MATRÍCULAS
    // ==============================

    @GET("api/matriculas/curso/{cursoId}")
    suspend fun listarMatriculasPorCurso(
        @Header("Authorization") token: String,
        @Path("cursoId") cursoId: Int
    ): Response<List<MatriculaDTO>>

    @GET("api/matriculas/estudiante/{estudianteId}")
    suspend fun listarMatriculasPorEstudiante(
        @Header("Authorization") token: String,
        @Path("estudianteId") estudianteId: Int
    ): Response<List<MatriculaDTO>>

    @GET("api/matriculas/{id}")
    suspend fun buscarMatricula(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<MatriculaDTO>

    @POST("api/matriculas")
    suspend fun crearMatricula(
        @Header("Authorization") token: String,
        @Body matricula: MatriculaDTO
    ): Response<MatriculaDTO>

    @PATCH("api/matriculas/{id}/activar")
    suspend fun activarMatricula(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<Unit>

    @PATCH("api/matriculas/{id}/desactivar")
    suspend fun desactivarMatricula(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<Unit>


    // ==============================
    // RÚBRICAS
    // ==============================

    @GET("api/rubricas/usuario/{usuarioId}")
    suspend fun listarRubricasPorUsuario(
        @Header("Authorization") token: String,
        @Path("usuarioId") usuarioId: Int
    ): Response<List<RubricaDTO>>

    @GET("api/rubricas/{id}")
    suspend fun buscarRubrica(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<RubricaDTO>

    @GET("api/rubricas/evaluacion/{evaluacionId}")
    suspend fun buscarRubricaPorEvaluacion(
        @Header("Authorization") token: String,
        @Path("evaluacionId") evaluacionId: Int
    ): Response<RubricaDTO>

    @POST("api/rubricas/usuario/{usuarioId}")
    suspend fun crearRubrica(
        @Header("Authorization") token: String,
        @Path("usuarioId") usuarioId: Int,
        @Body rubrica: RubricaDTO
    ): Response<RubricaDTO>

    @PATCH("api/rubricas/{id}/activar")
    suspend fun activarRubrica(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<Unit>

    @PATCH("api/rubricas/{id}/desactivar")
    suspend fun desactivarRubrica(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<Unit>


    // ==============================
    // EVALUACIONES
    // ==============================

    @GET("api/evaluaciones/curso/{cursoId}")
    suspend fun listarEvaluacionesPorCurso(
        @Header("Authorization") token: String,
        @Path("cursoId") cursoId: Int
    ): Response<List<EvaluacionDTO>>

    @GET("api/evaluaciones/{id}")
    suspend fun buscarEvaluacion(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<EvaluacionDTO>

    @POST("api/evaluaciones")
    suspend fun crearEvaluacion(
        @Header("Authorization") token: String,
        @Body evaluacion: EvaluacionDTO
    ): Response<EvaluacionDTO>

    @PUT("api/evaluaciones/{id}")
    suspend fun actualizarEvaluacion(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Body evaluacion: EvaluacionDTO
    ): Response<EvaluacionDTO>

    @PATCH("api/evaluaciones/{id}/activar")
    suspend fun activarEvaluacion(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<Unit>

    @PATCH("api/evaluaciones/{id}/desactivar")
    suspend fun desactivarEvaluacion(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<Unit>


    // ==============================
    // CALIFICACIONES
    // ==============================

    @GET("api/calificaciones/{id}")
    suspend fun buscarCalificacion(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<CalificacionDTO>

    @GET("api/calificaciones/evaluacion/{evaluacionId}")
    suspend fun listarCalificacionesPorEvaluacion(
        @Header("Authorization") token: String,
        @Path("evaluacionId") evaluacionId: Int
    ): Response<List<CalificacionDTO>>

    @GET("api/calificaciones/matricula/{matriculaId}")
    suspend fun listarCalificacionesPorMatricula(
        @Header("Authorization") token: String,
        @Path("matriculaId") matriculaId: Int
    ): Response<List<CalificacionDTO>>

    @POST("api/calificaciones")
    suspend fun crearCalificacion(
        @Header("Authorization") token: String,
        @Body calificacion: CalificacionDTO
    ): Response<CalificacionDTO>
}