package com.example.aulaverde.repository

import android.content.Context
import com.example.aulaverde.local.database.AulaVerdeDatabase

class ProteccionDependencias(context: Context) {

    private val database =
        AulaVerdeDatabase.obtenerInstancia(context)

    private val evaluacionDao = database.evaluacionDao()
    private val calificacionDao = database.calificacionDao()
    private val matriculaDao = database.matriculaDao()

    suspend fun comprobarCurso(
        cuentaId: Int,
        cursoIdLocal: Int
    ) {
        val evaluaciones = evaluacionDao.listarPorCurso(
            cuentaId,
            cursoIdLocal
        )

        val matriculas = matriculaDao.listarMatriculasPorCurso(
            cuentaId,
            cursoIdLocal
        )

        check(
            evaluaciones.none {
                it.activo != false || !it.sincronizado
            }
        ) {
            "El curso tiene evaluaciones activas o pendientes."
        }

        check(
            matriculas.none {
                it.activo != false || !it.sincronizado
            }
        ) {
            "El curso tiene matrículas activas o pendientes."
        }
    }

    suspend fun comprobarRubrica(
        cuentaId: Int,
        rubricaIdLocal: Int
    ) {
        val evaluaciones = evaluacionDao.listarPorRubrica(
            cuentaId,
            rubricaIdLocal
        )

        check(
            evaluaciones.none {
                it.activo != false || !it.sincronizado
            }
        ) {
            "La rúbrica está siendo utilizada en una evaluación."
        }
    }

    suspend fun comprobarMatricula(
        cuentaId: Int,
        matriculaIdLocal: Int
    ) {
        val calificaciones = calificacionDao.listarPorMatricula(
            cuentaId,
            matriculaIdLocal
        )

        check(calificaciones.isEmpty()) {
            "La matrícula tiene calificaciones asociadas."
        }
    }

    suspend fun comprobarEvaluacion(
        cuentaId: Int,
        evaluacionIdLocal: Int
    ) {
        val calificaciones = calificacionDao.listarPorEvaluacion(
            cuentaId,
            evaluacionIdLocal
        )

        check(calificaciones.isEmpty()) {
            "La evaluación tiene calificaciones asociadas."
        }
    }

    suspend fun cursoTieneDependencias(
        cuentaId: Int,
        cursoIdLocal: Int
    ): Boolean =
        evaluacionDao.listarPorCurso(
            cuentaId,
            cursoIdLocal
        ).isNotEmpty() ||
                matriculaDao.listarMatriculasPorCurso(
                    cuentaId,
                    cursoIdLocal
                ).isNotEmpty()

    suspend fun rubricaTieneDependencias(
        cuentaId: Int,
        rubricaIdLocal: Int
    ): Boolean =
        evaluacionDao.listarPorRubrica(
            cuentaId,
            rubricaIdLocal
        ).isNotEmpty()

    suspend fun matriculaTieneDependencias(
        cuentaId: Int,
        matriculaIdLocal: Int
    ): Boolean =
        calificacionDao.listarPorMatricula(
            cuentaId,
            matriculaIdLocal
        ).isNotEmpty()
}