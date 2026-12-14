package com.example.aulaverde.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "estudiantes",
    indices = [
        Index(value = ["cuentaId", "idRemoto"], unique = true)
    ]
)
data class EstudianteEntity(
    @PrimaryKey(autoGenerate = true)
    val idLocal: Int = 0,
    val idRemoto: Int,
    val nombre: String,
    val apellido: String,
    val correo: String,
    val activo: Boolean,
    val rolId: Int,
    val rolNombre: String,
    val cuentaId: Int
)