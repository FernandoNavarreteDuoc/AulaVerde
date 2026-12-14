package com.example.aulaverde.local.dao

import androidx.room.*
import com.example.aulaverde.local.entity.MatriculaEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MatriculaDao {

    // Consultas

    @Query("""
        SELECT * FROM matriculas
        WHERE cuentaId = :cuentaId
    """)
    fun observarMatriculas(cuentaId: Int): Flow<List<MatriculaEntity>>

    @Query("""
        SELECT * FROM matriculas
        WHERE cuentaId = :cuentaId
        AND cursoIdLocal = :cursoIdLocal
        AND (activo = 1 OR activo IS NULL)
    """)
    fun observarMatriculasPorCurso(
        cuentaId: Int,
        cursoIdLocal: Int
    ): Flow<List<MatriculaEntity>>

    @Query("""
        SELECT * FROM matriculas
        WHERE cuentaId = :cuentaId
        AND cursoIdLocal = :cursoIdLocal
    """)
    suspend fun listarMatriculasPorCurso(
        cuentaId: Int,
        cursoIdLocal: Int
    ): List<MatriculaEntity>

    @Query("""
        SELECT * FROM matriculas
        WHERE cuentaId = :cuentaId
        AND estudianteId = :estudianteId
        AND (activo = 1 OR activo IS NULL)
    """)
    suspend fun listarMatriculasPorEstudiante(
        cuentaId: Int,
        estudianteId: Int
    ): List<MatriculaEntity>

    @Query("""
        SELECT * FROM matriculas
        WHERE idLocal = :idLocal AND cuentaId = :cuentaId
        LIMIT 1
    """)
    suspend fun buscarPorIdLocal(
        idLocal: Int,
        cuentaId: Int
    ): MatriculaEntity?

    @Query("""
        SELECT * FROM matriculas
        WHERE idRemoto = :idRemoto AND cuentaId = :cuentaId
        LIMIT 1
    """)
    suspend fun buscarPorIdRemoto(
        idRemoto: Int,
        cuentaId: Int
    ): MatriculaEntity?

    @Query("""
        SELECT * FROM matriculas
        WHERE cuentaId = :cuentaId
        AND cursoIdLocal = :cursoIdLocal
        AND estudianteId = :estudianteId
        LIMIT 1
    """)
    suspend fun buscarMatricula(
        cuentaId: Int,
        cursoIdLocal: Int,
        estudianteId: Int
    ): MatriculaEntity?

    // Inserción y actualización

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertarMatricula(matricula: MatriculaEntity): Long

    @Update
    suspend fun actualizarMatricula(matricula: MatriculaEntity)

    // Sincronización

    @Query("""
        SELECT * FROM matriculas
        WHERE cuentaId = :cuentaId AND sincronizado = 0
        ORDER BY idLocal
    """)
    suspend fun obtenerPendientes(cuentaId: Int): List<MatriculaEntity>

    @Query("""
        SELECT COUNT(*) FROM matriculas
        WHERE cuentaId = :cuentaId AND sincronizado = 0
    """)
    fun contarPendientes(cuentaId: Int): Flow<Int>

    @Query("""
        SELECT COUNT(*) FROM matriculas
        WHERE cuentaId = :cuentaId
        AND operacionPendiente = 'REVISAR_CREACION'
        AND sincronizado = 0
    """)
    fun contarEnRevision(cuentaId: Int): Flow<Int>

    @Query("""
        UPDATE matriculas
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

    // Activación y desactivación

    @Query("""
        UPDATE matriculas
        SET activo = 0,
            sincronizado = 0,
            operacionPendiente = 'DESACTIVAR'
        WHERE idLocal = :idLocal
        AND cuentaId = :cuentaId
        AND idRemoto IS NOT NULL
    """)
    suspend fun desactivarMatriculaPendiente(
        idLocal: Int,
        cuentaId: Int
    )

    @Query("""
        UPDATE matriculas
        SET activo = 1,
            sincronizado = 0,
            operacionPendiente = 'ACTIVAR'
        WHERE idLocal = :idLocal
        AND cuentaId = :cuentaId
        AND idRemoto IS NOT NULL
    """)
    suspend fun activarMatriculaPendiente(
        idLocal: Int,
        cuentaId: Int
    )

    // Eliminación local

    @Query("""
        DELETE FROM matriculas
        WHERE idLocal = :idLocal
        AND cuentaId = :cuentaId
        AND idRemoto IS NULL
        AND operacionPendiente = 'CREAR'
        AND sincronizado = 0
    """)
    suspend fun eliminarMatriculaNoSincronizada(
        idLocal: Int,
        cuentaId: Int
    )

    @Query("""
        DELETE FROM matriculas
        WHERE idLocal = :idLocal
        AND cuentaId = :cuentaId
        AND sincronizado = 1
    """)
    suspend fun eliminarMatriculaSincronizada(
        idLocal: Int,
        cuentaId: Int
    )
}