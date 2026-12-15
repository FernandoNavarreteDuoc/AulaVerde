package com.example.aulaverde.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "detalles_calificacion",
    foreignKeys = [
        ForeignKey(
            entity = CalificacionEntity::class,
            parentColumns = ["idLocal"],
            childColumns = ["calificacionIdLocal"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(
            value = ["calificacionIdLocal", "criterioOrden"],
            unique = true
        )
    ]
)
data class DetalleCalificacionEntity(
    @PrimaryKey(autoGenerate = true)
    val idLocal: Int = 0,
    val idRemoto: Int? = null,
    val puntajeObtenido: Int? = null,
    val observacion: String? = null,
    val criterioIdRemoto: Int? = null,
    val nivelIdRemoto: Int? = null,
    val criterioOrden: Int,
    val nivelOrden: Int,
    val calificacionIdLocal: Int
)