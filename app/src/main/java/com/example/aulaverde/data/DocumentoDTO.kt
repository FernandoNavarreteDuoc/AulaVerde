package com.example.aulaverde.data

data class DocumentoDTO(
    val id: Int,
    val nombre: String,
    val descripcion: String?,
    val tipoArchivo: String,
    val tamano: Long,
    val fechaSubida: String,
    val usuarioId: Int
)