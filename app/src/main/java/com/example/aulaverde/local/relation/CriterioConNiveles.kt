package com.example.aulaverde.local.relation

import androidx.room.Embedded
import androidx.room.Relation
import com.example.aulaverde.local.entity.CriterioEntity
import com.example.aulaverde.local.entity.NivelDesempenoEntity

data class CriterioConNiveles(

    @Embedded
    val criterio: CriterioEntity,

    @Relation(
        parentColumn = "idLocal",
        entityColumn = "criterioIdLocal"
    )
    val niveles: List<NivelDesempenoEntity>
)