package com.example.aulaverde.local.relation

import androidx.room.Embedded
import androidx.room.Relation
import com.example.aulaverde.local.entity.CriterioEntity
import com.example.aulaverde.local.entity.RubricaEntity

data class RubricaCompleta(

    @Embedded
    val rubrica: RubricaEntity,

    @Relation(
        entity = CriterioEntity::class,
        parentColumn = "idLocal",
        entityColumn = "rubricaIdLocal"
    )
    val criterios: List<CriterioConNiveles>
)