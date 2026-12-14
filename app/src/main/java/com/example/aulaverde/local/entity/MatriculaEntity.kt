package com.example.aulaverde.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "matriculas",
    indices = [
        Index(value = ["cuentaId", "idRemoto"], unique = true),
        Index(value = ["cuentaId", "cursoIdLocal", "estudianteId"],
            unique = true)
    ]
)
data class MatriculaEntity(
    @PrimaryKey(autoGenerate = true)
    val idLocal: Int = 0,
    val idRemoto: Int? = null,
    val fechaMatricula: String? = null,
    val activo: Boolean? = true,
    val estudianteId: Int,
    val cursoIdLocal: Int,
    val cuentaId: Int,
    val sincronizado: Boolean = false,
    val operacionPendiente: String? = "CREAR"
)