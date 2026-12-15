package com.example.aulaverde.local.dao

import androidx.room.*
import com.example.aulaverde.local.entity.CalificacionEntity
import com.example.aulaverde.local.entity.DetalleCalificacionEntity
import com.example.aulaverde.local.relation.CalificacionCompleta
import kotlinx.coroutines.flow.Flow

@Dao
interface CalificacionDao {

    @Transaction
    @Query("""
        SELECT * FROM calificaciones
        WHERE cuentaId = :cuentaId
        ORDER BY fechaCalificacion DESC
    """)
    fun observarCalificaciones(
        cuentaId: Int
    ): Flow<List<CalificacionCompleta>>

    @Transaction
    @Query("""
        SELECT * FROM calificaciones
        WHERE cuentaId = :cuentaId
        AND evaluacionIdLocal = :evaluacionIdLocal
    """)
    fun observarPorEvaluacion(
        cuentaId: Int,
        evaluacionIdLocal: Int
    ): Flow<List<CalificacionCompleta>>

    @Transaction
    @Query("""
        SELECT * FROM calificaciones
        WHERE cuentaId = :cuentaId
        AND evaluacionIdLocal = :evaluacionIdLocal
    """)
    suspend fun listarPorEvaluacion(
        cuentaId: Int,
        evaluacionIdLocal: Int
    ): List<CalificacionCompleta>

    @Transaction
    @Query("""
        SELECT * FROM calificaciones
        WHERE cuentaId = :cuentaId
        AND matriculaIdLocal = :matriculaIdLocal
    """)
    suspend fun listarPorMatricula(
        cuentaId: Int,
        matriculaIdLocal: Int
    ): List<CalificacionCompleta>

    @Transaction
    @Query("""
        SELECT * FROM calificaciones
        WHERE cuentaId = :cuentaId
        AND idLocal = :idLocal
        LIMIT 1
    """)
    suspend fun buscarPorIdLocal(
        idLocal: Int,
        cuentaId: Int
    ): CalificacionCompleta?

    @Transaction
    @Query("""
        SELECT * FROM calificaciones
        WHERE cuentaId = :cuentaId
        AND idRemoto = :idRemoto
        LIMIT 1
    """)
    suspend fun buscarPorIdRemoto(
        idRemoto: Int,
        cuentaId: Int
    ): CalificacionCompleta?

    @Transaction
    @Query("""
        SELECT * FROM calificaciones
        WHERE cuentaId = :cuentaId
        AND evaluacionIdLocal = :evaluacionIdLocal
        AND matriculaIdLocal = :matriculaIdLocal
        LIMIT 1
    """)
    suspend fun buscarCalificacion(
        cuentaId: Int,
        evaluacionIdLocal: Int,
        matriculaIdLocal: Int
    ): CalificacionCompleta?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertarCalificacion(
        calificacion: CalificacionEntity
    ): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertarDetalles(
        detalles: List<DetalleCalificacionEntity>
    )

    @Update
    suspend fun actualizarCalificacion(
        calificacion: CalificacionEntity
    )

    @Update
    suspend fun actualizarDetalle(
        detalle: DetalleCalificacionEntity
    )

    @Transaction
    suspend fun insertarCalificacionCompleta(
        completa: CalificacionCompleta
    ): Long {
        val idLocal = insertarCalificacion(
            completa.calificacion
        ).toInt()

        insertarDetalles(
            completa.detalles.map {
                it.copy(calificacionIdLocal = idLocal)
            }
        )

        return idLocal.toLong()
    }

    @Query("""
        DELETE FROM detalles_calificacion
        WHERE calificacionIdLocal = :idLocal
        AND EXISTS (
            SELECT 1 FROM calificaciones
            WHERE idLocal = :idLocal
            AND cuentaId = :cuentaId
        )
    """)
    suspend fun eliminarDetalles(
        idLocal: Int,
        cuentaId: Int
    )

    @Transaction
    @Query("""
        SELECT * FROM calificaciones
        WHERE cuentaId = :cuentaId
        AND sincronizado = 0
        ORDER BY idLocal
    """)
    suspend fun obtenerPendientes(
        cuentaId: Int
    ): List<CalificacionCompleta>

    @Query("""
        SELECT COUNT(*) FROM calificaciones
        WHERE cuentaId = :cuentaId
        AND sincronizado = 0
    """)
    fun contarPendientes(cuentaId: Int): Flow<Int>

    @Query("""
        SELECT COUNT(*) FROM calificaciones
        WHERE cuentaId = :cuentaId
        AND sincronizado = 0
        AND operacionPendiente = 'REVISAR_CREACION'
    """)
    fun contarEnRevision(cuentaId: Int): Flow<Int>

    @Query("""
        UPDATE calificaciones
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
        DELETE FROM calificaciones
        WHERE idLocal = :idLocal
        AND cuentaId = :cuentaId
        AND idRemoto IS NULL
        AND sincronizado = 0
        AND operacionPendiente = 'CREAR'
    """)
    suspend fun eliminarCalificacionNoSincronizada(
        idLocal: Int,
        cuentaId: Int
    )
}