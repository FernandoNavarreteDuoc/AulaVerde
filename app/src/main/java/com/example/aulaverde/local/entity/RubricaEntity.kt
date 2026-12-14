package com.example.aulaverde.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "rubricas",
    indices = [
        Index(
            value = ["cuentaId", "idRemoto"],
            unique = true
        )
    ]
)
data class RubricaEntity(

    @PrimaryKey(autoGenerate = true)
    val idLocal: Int = 0,

    val idRemoto: Int? = null,

    val nombre: String,

    val descripcion: String? = null,

    val puntajeTotal: Int? = null,

    val fechaCreacion: String? = null,

    val activo: Boolean? = null,

    val usuarioId: Int? = null,

    val cuentaId: Int,

    val sincronizado: Boolean = false,

    val operacionPendiente: String? = "CREAR"
)