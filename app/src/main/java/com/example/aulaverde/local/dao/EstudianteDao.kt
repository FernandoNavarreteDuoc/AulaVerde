package com.example.aulaverde.local.dao

import androidx.room.*
import com.example.aulaverde.local.entity.EstudianteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EstudianteDao {

    @Query("""
        SELECT * FROM estudiantes
        WHERE cuentaId = :cuentaId
        ORDER BY nombre, apellido
    """)
    fun observarEstudiantes(cuentaId: Int): Flow<List<EstudianteEntity>>

    @Query("""
        SELECT * FROM estudiantes
        WHERE cuentaId = :cuentaId AND activo = 1
        ORDER BY nombre, apellido
    """)
    suspend fun listarEstudiantes(cuentaId: Int): List<EstudianteEntity>

    @Query("""
        SELECT * FROM estudiantes
        WHERE cuentaId = :cuentaId AND idRemoto = :idRemoto
        LIMIT 1
    """)
    suspend fun buscarPorIdRemoto(
        idRemoto: Int,
        cuentaId: Int
    ): EstudianteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertarEstudiantes(estudiantes: List<EstudianteEntity>)

    @Query("DELETE FROM estudiantes WHERE cuentaId = :cuentaId")
    suspend fun eliminarEstudiantes(cuentaId: Int)

    @Transaction
    suspend fun actualizarEstudiantes(
        cuentaId: Int,
        estudiantes: List<EstudianteEntity>
    ) {
        require(estudiantes.all { it.cuentaId == cuentaId })
        eliminarEstudiantes(cuentaId)
        insertarEstudiantes(estudiantes)
    }
}