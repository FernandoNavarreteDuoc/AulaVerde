package com.example.aulaverde.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.aulaverde.local.entity.CursoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CursoDao {

    // Observar todos los cursos de una cuenta

    @Query("""
        SELECT * FROM cursos
        WHERE cuentaId = :cuentaId
        ORDER BY nombre ASC
    """)
    fun observarCursos(
        cuentaId: Int
    ): Flow<List<CursoEntity>>

    // Observar los cursos activos

    @Query("""
        SELECT * FROM cursos
        WHERE cuentaId = :cuentaId
        AND (activo = 1 OR activo IS NULL)
        ORDER BY nombre ASC
    """)
    fun observarCursosActivos(
        cuentaId: Int
    ): Flow<List<CursoEntity>>

    // Listar todos los cursos

    @Query("""
        SELECT * FROM cursos
        WHERE cuentaId = :cuentaId
        ORDER BY nombre ASC
    """)
    suspend fun listarCursos(
        cuentaId: Int
    ): List<CursoEntity>

    // Listar los cursos activos

    @Query("""
        SELECT * FROM cursos
        WHERE cuentaId = :cuentaId
        AND (activo = 1 OR activo IS NULL)
        ORDER BY nombre ASC
    """)
    suspend fun listarCursosActivos(
        cuentaId: Int
    ): List<CursoEntity>

    // Buscar por ID local

    @Query("""
        SELECT * FROM cursos
        WHERE idLocal = :idLocal
        AND cuentaId = :cuentaId
        LIMIT 1
    """)
    suspend fun buscarPorIdLocal(
        idLocal: Int,
        cuentaId: Int
    ): CursoEntity?

    // Buscar por ID remoto

    @Query("""
        SELECT * FROM cursos
        WHERE idRemoto = :idRemoto
        AND cuentaId = :cuentaId
        LIMIT 1
    """)
    suspend fun buscarPorIdRemoto(
        idRemoto: Int,
        cuentaId: Int
    ): CursoEntity?

    // Insertar un curso

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertarCurso(
        curso: CursoEntity
    ): Long

    // Insertar varios cursos

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertarCursos(
        cursos: List<CursoEntity>
    )

    // Actualizar un curso

    @Update
    suspend fun actualizarCurso(
        curso: CursoEntity
    )

    // Obtener todos los cursos pendientes

    @Query("""
        SELECT * FROM cursos
        WHERE cuentaId = :cuentaId
        AND sincronizado = 0
        ORDER BY idLocal ASC
    """)
    suspend fun obtenerPendientes(
        cuentaId: Int
    ): List<CursoEntity>

    // Obtener cursos pendientes de creación

    @Query("""
        SELECT * FROM cursos
        WHERE cuentaId = :cuentaId
        AND sincronizado = 0
        AND operacionPendiente = 'CREAR'
        AND idRemoto IS NULL
        ORDER BY idLocal ASC
    """)
    suspend fun obtenerCreacionesPendientes(
        cuentaId: Int
    ): List<CursoEntity>

    // Obtener cursos pendientes de actualización

    @Query("""
        SELECT * FROM cursos
        WHERE cuentaId = :cuentaId
        AND sincronizado = 0
        AND operacionPendiente = 'ACTUALIZAR'
        AND idRemoto IS NOT NULL
        ORDER BY idLocal ASC
    """)
    suspend fun obtenerActualizacionesPendientes(
        cuentaId: Int
    ): List<CursoEntity>

    // Obtener cursos pendientes de desactivación

    @Query("""
        SELECT * FROM cursos
        WHERE cuentaId = :cuentaId
        AND sincronizado = 0
        AND operacionPendiente = 'DESACTIVAR'
        AND idRemoto IS NOT NULL
        ORDER BY idLocal ASC
    """)
    suspend fun obtenerDesactivacionesPendientes(
        cuentaId: Int
    ): List<CursoEntity>

    // Contar cursos pendientes

    @Query("""
        SELECT COUNT(*) FROM cursos
        WHERE cuentaId = :cuentaId
        AND sincronizado = 0
    """)
    fun contarPendientes(
        cuentaId: Int
    ): Flow<Int>

    // Marcar un curso como sincronizado

    @Query("""
        UPDATE cursos
        SET idRemoto = :idRemoto,
            sincronizado = 1,
            operacionPendiente = NULL
        WHERE idLocal = :idLocal
        AND cuentaId = :cuentaId
    """)
    suspend fun marcarSincronizado(
        idLocal: Int,
        idRemoto: Int,
        cuentaId: Int
    )

    // Marcar un curso para actualización

    @Query("""
        UPDATE cursos
        SET nombre = :nombre,
            descripcion = :descripcion,
            sincronizado = 0,
            operacionPendiente =
                CASE
                    WHEN idRemoto IS NULL THEN 'CREAR'
                    ELSE 'ACTUALIZAR'
                END
        WHERE idLocal = :idLocal
        AND cuentaId = :cuentaId
        AND (activo = 1 OR activo IS NULL)
    """)
    suspend fun actualizarCursoPendiente(
        idLocal: Int,
        cuentaId: Int,
        nombre: String,
        descripcion: String?
    )

    // Marcar un curso para desactivación

    @Query("""
        UPDATE cursos
        SET activo = 0,
            sincronizado = 0,
            operacionPendiente = 'DESACTIVAR'
        WHERE idLocal = :idLocal
        AND cuentaId = :cuentaId
        AND idRemoto IS NOT NULL
    """)
    suspend fun desactivarCursoPendiente(
        idLocal: Int,
        cuentaId: Int
    )

    // Eliminar un curso local

    @Query("""
        DELETE FROM cursos
        WHERE idLocal = :idLocal
        AND cuentaId = :cuentaId
    """)
    suspend fun eliminarCurso(
        idLocal: Int,
        cuentaId: Int
    )

    // Eliminar un curso que nunca fue enviado

    @Query("""
        DELETE FROM cursos
        WHERE idLocal = :idLocal
        AND cuentaId = :cuentaId
        AND idRemoto IS NULL
        AND operacionPendiente = 'CREAR'
    """)
    suspend fun eliminarCursoNoSincronizado(
        idLocal: Int,
        cuentaId: Int
    )

    // Eliminar cursos sincronizados de una cuenta

    @Query("""
        DELETE FROM cursos
        WHERE cuentaId = :cuentaId
        AND sincronizado = 1
    """)
    suspend fun eliminarCursosSincronizados(
        cuentaId: Int
    )
}
