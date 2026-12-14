package com.example.aulaverde.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "niveles_desempeno",
    foreignKeys = [
        ForeignKey(
            entity = CriterioEntity::class,
            parentColumns = ["idLocal"],
            childColumns = ["criterioIdLocal"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["criterioIdLocal"])
    ]
)
data class NivelDesempenoEntity(

    @PrimaryKey(autoGenerate = true)
    val idLocal: Int = 0,

    val idRemoto: Int? = null,

    val nombre: String,

    val descripcion: String,

    val puntaje: Int,

    val orden: Int,

    val criterioIdLocal: Int
)