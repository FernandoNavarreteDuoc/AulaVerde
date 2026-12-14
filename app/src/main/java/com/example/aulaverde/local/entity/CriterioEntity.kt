package com.example.aulaverde.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "criterios",
    foreignKeys = [
        ForeignKey(
            entity = RubricaEntity::class,
            parentColumns = ["idLocal"],
            childColumns = ["rubricaIdLocal"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["rubricaIdLocal"])
    ]
)
data class CriterioEntity(

    @PrimaryKey(autoGenerate = true)
    val idLocal: Int = 0,

    val idRemoto: Int? = null,

    val nombre: String,

    val descripcion: String? = null,

    val puntajeMaximo: Int,

    val orden: Int,

    val rubricaIdLocal: Int
)