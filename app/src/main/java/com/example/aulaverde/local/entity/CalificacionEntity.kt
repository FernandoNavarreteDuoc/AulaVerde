package com.example.aulaverde.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "calificaciones",
    indices = [
        Index(value = ["cuentaId", "idRemoto"], unique = true),
        Index(
            value = ["cuentaId", "evaluacionIdLocal", "matriculaIdLocal"],
            unique = true
        )
    ]
)
data class CalificacionEntity(
    @PrimaryKey(autoGenerate = true)
    val idLocal: Int = 0,
    val idRemoto: Int? = null,
    val puntajeObtenido: Int? = null,
    val nota: Double? = null,
    val observacion: String? = null,
    val fechaCalificacion: String? = null,
    val evaluacionIdLocal: Int,
    val matriculaIdLocal: Int,
    val cuentaId: Int,
    val sincronizado: Boolean = false,
    val operacionPendiente: String? = "CREAR"
)