package com.example.aulaverde.local.dao

import androidx.room.*
import com.example.aulaverde.local.entity.*
import com.example.aulaverde.local.relation.RubricaCompleta
import kotlinx.coroutines.flow.Flow

@Dao
interface RubricaDao {

    @Transaction
    @Query("""
        SELECT * FROM rubricas
        WHERE cuentaId = :cuentaId
        ORDER BY nombre ASC
    """)
    fun observarRubricas(
        cuentaId: Int
    ): Flow<List<RubricaCompleta>>

    @Transaction
    @Query("""
        SELECT * FROM rubricas
        WHERE cuentaId = :cuentaId
        AND (activo = 1 OR activo IS NULL)
        ORDER BY nombre ASC
    """)
    fun observarRubricasActivas(
        cuentaId: Int
    ): Flow<List<RubricaCompleta>>

    @Transaction
    @Query("""
        SELECT * FROM rubricas
        WHERE cuentaId = :cuentaId
        ORDER BY nombre ASC
    """)
    suspend fun listarRubricas(
        cuentaId: Int
    ): List<RubricaCompleta>

    @Transaction
    @Query("""
        SELECT * FROM rubricas
        WHERE cuentaId = :cuentaId
        AND sincronizado = 0
        ORDER BY idLocal ASC
    """)
    suspend fun obtenerPendientes(
        cuentaId: Int
    ): List<RubricaCompleta>

    @Transaction
    @Query("""
        SELECT * FROM rubricas
        WHERE cuentaId = :cuentaId
        AND sincronizado = 0
        AND operacionPendiente = 'CREAR'
        AND idRemoto IS NULL
        ORDER BY idLocal ASC
    """)
    suspend fun obtenerCreacionesPendientes(
        cuentaId: Int
    ): List<RubricaCompleta>

    @Transaction
    @Query("""
        SELECT * FROM rubricas
        WHERE cuentaId = :cuentaId
        AND sincronizado = 0
        AND operacionPendiente = 'ACTUALIZAR'
        AND idRemoto IS NOT NULL
        ORDER BY idLocal ASC
    """)
    suspend fun obtenerActualizacionesPendientes(
        cuentaId: Int
    ): List<RubricaCompleta>

    @Transaction
    @Query("""
        SELECT * FROM rubricas
        WHERE cuentaId = :cuentaId
        AND sincronizado = 0
        AND operacionPendiente = 'DESACTIVAR'
        AND idRemoto IS NOT NULL
        ORDER BY idLocal ASC
    """)
    suspend fun obtenerDesactivacionesPendientes(
        cuentaId: Int
    ): List<RubricaCompleta>

    @Transaction
    @Query("""
        SELECT * FROM rubricas
        WHERE idLocal = :idLocal
        AND cuentaId = :cuentaId
        LIMIT 1
    """)
    suspend fun buscarPorIdLocal(
        idLocal: Int,
        cuentaId: Int
    ): RubricaCompleta?

    @Transaction
    @Query("""
        SELECT * FROM rubricas
        WHERE idRemoto = :idRemoto
        AND cuentaId = :cuentaId
        LIMIT 1
    """)
    suspend fun buscarPorIdRemoto(
        idRemoto: Int,
        cuentaId: Int
    ): RubricaCompleta?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertarRubrica(
        rubrica: RubricaEntity
    ): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertarCriterio(
        criterio: CriterioEntity
    ): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertarNiveles(
        niveles: List<NivelDesempenoEntity>
    )

    @Update
    suspend fun actualizarRubrica(
        rubrica: RubricaEntity
    )

    @Update
    suspend fun actualizarCriterio(
        criterio: CriterioEntity
    )

    @Update
    suspend fun actualizarNivel(
        nivel: NivelDesempenoEntity
    )

    @Transaction
    suspend fun insertarRubricaCompleta(
        rubricaCompleta: RubricaCompleta
    ): Long {

        val rubricaId = insertarRubrica(
            rubricaCompleta.rubrica
        )

        rubricaCompleta.criterios.forEach { item ->

            val criterioId = insertarCriterio(
                item.criterio.copy(
                    rubricaIdLocal = rubricaId.toInt()
                )
            )

            insertarNiveles(
                item.niveles.map {
                    it.copy(
                        criterioIdLocal = criterioId.toInt()
                    )
                }
            )
        }

        return rubricaId
    }

    @Query("""
        SELECT COUNT(*) FROM rubricas
        WHERE cuentaId = :cuentaId
        AND sincronizado = 0
    """)
    fun contarPendientes(
        cuentaId: Int
    ): Flow<Int>

    @Query("""
        UPDATE rubricas
        SET operacionPendiente = 'REVISAR_CREACION'
        WHERE idLocal = :idLocal
        AND cuentaId = :cuentaId
        AND sincronizado = 0
        AND operacionPendiente = 'CREAR'
        AND idRemoto IS NULL
    """)
    suspend fun marcarCreacionParaRevision(
        idLocal: Int,
        cuentaId: Int
    )

    @Query("""
        UPDATE rubricas
        SET activo = 0,
            sincronizado = 0,
            operacionPendiente = 'DESACTIVAR'
        WHERE idLocal = :idLocal
        AND cuentaId = :cuentaId
        AND idRemoto IS NOT NULL
    """)
    suspend fun desactivarRubricaPendiente(
        idLocal: Int,
        cuentaId: Int
    )

    @Query("""
        DELETE FROM rubricas
        WHERE idLocal = :idLocal
        AND cuentaId = :cuentaId
        AND idRemoto IS NULL
        AND operacionPendiente = 'CREAR'
    """)
    suspend fun eliminarRubricaNoSincronizada(
        idLocal: Int,
        cuentaId: Int
    )

    @Query("""
        DELETE FROM criterios
        WHERE rubricaIdLocal = :rubricaIdLocal
        AND rubricaIdLocal IN (
            SELECT idLocal FROM rubricas
            WHERE cuentaId = :cuentaId
        )
    """)
    suspend fun eliminarCriteriosDeRubrica(
        rubricaIdLocal: Int,
        cuentaId: Int
    )
}