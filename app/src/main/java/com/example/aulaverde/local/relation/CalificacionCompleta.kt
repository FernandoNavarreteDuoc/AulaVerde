package com.example.aulaverde.local.relation

import androidx.room.Embedded
import androidx.room.Relation
import com.example.aulaverde.local.entity.CalificacionEntity
import com.example.aulaverde.local.entity.DetalleCalificacionEntity

data class CalificacionCompleta(
    @Embedded
    val calificacion: CalificacionEntity,

    @Relation(
        parentColumn = "idLocal",
        entityColumn = "calificacionIdLocal"
    )
    val detalles: List<DetalleCalificacionEntity>
)