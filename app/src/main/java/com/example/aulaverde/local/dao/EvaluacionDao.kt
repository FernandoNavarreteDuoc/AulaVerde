package com.example.aulaverde.local.dao

import androidx.room.*
import com.example.aulaverde.local.entity.EvaluacionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EvaluacionDao {

    @Query("""
        SELECT * FROM evaluaciones
        WHERE cuentaId = :cuentaId
        ORDER BY fechaEvaluacion DESC
    """)
    fun observarEvaluaciones(
        cuentaId: Int
    ): Flow<List<EvaluacionEntity>>

    @Query("""
        SELECT * FROM evaluaciones
        WHERE cuentaId = :cuentaId
        AND cursoIdLocal = :cursoIdLocal
        AND (activo = 1 OR activo IS NULL)
        ORDER BY fechaEvaluacion DESC
    """)
    fun observarPorCurso(
        cuentaId: Int,
        cursoIdLocal: Int
    ): Flow<List<EvaluacionEntity>>

    @Query("""
        SELECT * FROM evaluaciones
        WHERE cuentaId = :cuentaId
        AND cursoIdLocal = :cursoIdLocal
    """)
    suspend fun listarPorCurso(
        cuentaId: Int,
        cursoIdLocal: Int
    ): List<EvaluacionEntity>

    @Query("""
        SELECT * FROM evaluaciones
        WHERE cuentaId = :cuentaId
        AND rubricaIdLocal = :rubricaIdLocal
    """)
    suspend fun listarPorRubrica(
        cuentaId: Int,
        rubricaIdLocal: Int
    ): List<EvaluacionEntity>

    @Query("""
        SELECT * FROM evaluaciones
        WHERE cuentaId = :cuentaId
        AND idLocal = :idLocal
        LIMIT 1
    """)
    suspend fun buscarPorIdLocal(
        idLocal: Int,
        cuentaId: Int
    ): EvaluacionEntity?

    @Query("""
        SELECT * FROM evaluaciones
        WHERE cuentaId = :cuentaId
        AND idRemoto = :idRemoto
        LIMIT 1
    """)
    suspend fun buscarPorIdRemoto(
        idRemoto: Int,
        cuentaId: Int
    ): EvaluacionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertarEvaluacion(
        evaluacion: EvaluacionEntity
    ): Long

    @Update
    suspend fun actualizarEvaluacion(
        evaluacion: EvaluacionEntity
    )

    @Query("""
        SELECT * FROM evaluaciones
        WHERE cuentaId = :cuentaId
        AND sincronizado = 0
        ORDER BY idLocal
    """)
    suspend fun obtenerPendientes(
        cuentaId: Int
    ): List<EvaluacionEntity>

    @Query("""
        SELECT COUNT(*) FROM evaluaciones
        WHERE cuentaId = :cuentaId
        AND sincronizado = 0
    """)
    fun contarPendientes(cuentaId: Int): Flow<Int>

    @Query("""
        SELECT COUNT(*) FROM evaluaciones
        WHERE cuentaId = :cuentaId
        AND sincronizado = 0
        AND operacionPendiente = 'REVISAR_CREACION'
    """)
    fun contarEnRevision(cuentaId: Int): Flow<Int>

    @Query("""
        UPDATE evaluaciones
        SET operacionPendiente = 'REVISAR_CREACION'
        WHERE idLocal = :idLocal
        AND cuentaId = :cuentaId
        AND sincronizado = 0
        AND idRemoto IS NULL
        AND operacionPendiente = 'CREAR'
    """)
    suspend fun marcarCreacionParaRevision(
        idLocal: Int,
        cuentaId: Int
    ): Int

    @Query("""
        UPDATE evaluaciones
        SET activo = 0,
            sincronizado = 0,
            operacionPendiente = 'DESACTIVAR'
        WHERE idLocal = :idLocal
        AND cuentaId = :cuentaId
        AND idRemoto IS NOT NULL
    """)
    suspend fun desactivarEvaluacionPendiente(
        idLocal: Int,
        cuentaId: Int
    )

    @Query("""
        DELETE FROM evaluaciones
        WHERE idLocal = :idLocal
        AND cuentaId = :cuentaId
        AND idRemoto IS NULL
        AND sincronizado = 0
        AND operacionPendiente = 'CREAR'
    """)
    suspend fun eliminarEvaluacionNoSincronizada(
        idLocal: Int,
        cuentaId: Int
    )
}