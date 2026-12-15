package com.example.aulaverde.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "evaluaciones",
    indices = [
        Index(value = ["cuentaId", "idRemoto"], unique = true),
        Index(value = ["cuentaId", "cursoIdLocal"]),
        Index(value = ["cuentaId", "rubricaIdLocal"])
    ]
)
data class EvaluacionEntity(
    @PrimaryKey(autoGenerate = true)
    val idLocal: Int = 0,
    val idRemoto: Int? = null,
    val nombre: String,
    val descripcion: String? = null,
    val fechaEvaluacion: String,
    val exigencia: Int = 60,
    val activo: Boolean? = true,
    val cursoIdLocal: Int,
    val rubricaIdLocal: Int,
    val cuentaId: Int,
    val sincronizado: Boolean = false,
    val operacionPendiente: String? = "CREAR"
)