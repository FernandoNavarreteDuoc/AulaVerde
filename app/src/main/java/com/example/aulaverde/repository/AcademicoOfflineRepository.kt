package com.example.aulaverde.repository

import android.content.Context
import com.example.aulaverde.api.RetrofitClient
import com.example.aulaverde.data.*
import retrofit2.Response
import java.time.LocalDate

class AcademicoOfflineRepository(context: Context) {

    private val api = RetrofitClient.apiService
    private val evaluaciones = EvaluacionRepository(context)
    private val calificaciones = CalificacionRepository(context)

    // ==================== EVALUACIONES ====================

    fun observarEvaluacionesLocales(cuentaId: Int) =
        evaluaciones.observarLocales(cuentaId)

    fun observarEvaluacionesPendientes(cuentaId: Int) =
        evaluaciones.observarPendientes(cuentaId)

    fun observarEvaluacionesEnRevision(cuentaId: Int) =
        evaluaciones.observarEnRevision(cuentaId)

    suspend fun obtenerEvaluacionesPendientes(cuentaId: Int) =
        evaluaciones.obtenerPendientes(cuentaId)

    suspend fun obtenerEvaluacionesLocales(
        cuentaId: Int,
        cursoId: Int
    ) = evaluaciones.obtenerLocales(cuentaId, cursoId)

    suspend fun evaluacionTieneCambiosPendientes(
        cuentaId: Int,
        id: Int
    ) = evaluaciones.tieneCambiosPendientes(cuentaId, id)

    suspend fun crearEvaluacionLocal(
        cuentaId: Int,
        cursoId: Int,
        rubricaId: Int,
        nombre: String,
        descripcion: String,
        exigencia: Int = 60,
        fecha: String = LocalDate.now().toString()
    ) = evaluaciones.crearLocal(
        cuentaId, cursoId, rubricaId,
        nombre, descripcion, exigencia, fecha
    )

    suspend fun desactivarEvaluacionLocal(
        cuentaId: Int,
        id: Int
    ) = evaluaciones.desactivarLocal(cuentaId, id)

    suspend fun listarEvaluacionesPorCurso(
        token: String,
        cuentaId: Int,
        cursoId: Int
    ): Response<List<EvaluacionDTO>> {

        if (cursoId < 0) {
            return Response.success(
                evaluaciones.obtenerLocales(cuentaId, cursoId)
            )
        }

        val respuesta = api.listarEvaluacionesPorCurso(
            "Bearer $token", cursoId
        )

        if (!respuesta.isSuccessful) return respuesta

        val remotas = respuesta.body() ?: return respuesta

        evaluaciones.guardarRemotas(
            cuentaId, cursoId, remotas
        )

        return Response.success(
            evaluaciones.obtenerLocales(cuentaId, cursoId)
        )
    }

    // ==================== CALIFICACIONES ====================

    fun observarCalificacionesLocales(cuentaId: Int) =
        calificaciones.observarLocales(cuentaId)

    fun observarCalificacionesPendientes(cuentaId: Int) =
        calificaciones.observarPendientes(cuentaId)

    fun observarCalificacionesEnRevision(cuentaId: Int) =
        calificaciones.observarEnRevision(cuentaId)

    suspend fun obtenerCalificacionesPendientes(cuentaId: Int) =
        calificaciones.obtenerPendientes(cuentaId)

    suspend fun obtenerCalificacionesLocales(
        cuentaId: Int,
        evaluacionId: Int
    ) = calificaciones.obtenerLocales(cuentaId, evaluacionId)

    suspend fun crearCalificacionLocal(
        cuentaId: Int,
        evaluacionId: Int,
        matriculaId: Int,
        nivelesSeleccionados: Map<Int, Int>,
        observacion: String = ""
    ) = calificaciones.crearLocal(
        cuentaId, evaluacionId, matriculaId,
        nivelesSeleccionados, observacion
    )

    suspend fun eliminarCalificacionLocal(
        cuentaId: Int,
        id: Int
    ) = calificaciones.eliminarLocal(cuentaId, id)

    suspend fun listarCalificacionesPorEvaluacion(
        token: String,
        cuentaId: Int,
        evaluacionId: Int
    ): Response<List<CalificacionDTO>> {

        if (evaluacionId < 0) {
            return Response.success(
                calificaciones.obtenerLocales(cuentaId, evaluacionId)
            )
        }

        val respuesta = api.listarCalificacionesPorEvaluacion(
            "Bearer $token", evaluacionId
        )

        if (!respuesta.isSuccessful) return respuesta

        val remotas = respuesta.body() ?: return respuesta

        calificaciones.guardarRemotas(
            cuentaId, evaluacionId, remotas
        )

        return Response.success(
            calificaciones.obtenerLocales(cuentaId, evaluacionId)
        )
    }
}