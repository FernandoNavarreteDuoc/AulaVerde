package com.example.aulaverde.data

// Curso
data class CursoDTO(
    val id: Int? = null,
    val nombre: String,
    val descripcion: String? = null,
    val fechaCreacion: String? = null,
    val activo: Boolean? = null,
    val usuarioId: Int? = null
)

// Matrícula
data class MatriculaDTO(
    val id: Int? = null,
    val fechaMatricula: String? = null,
    val activo: Boolean? = null,
    val estudianteId: Int,
    val cursoId: Int
)

// Nivel de desempeño
data class NivelDesempenoDTO(
    val id: Int? = null,
    val nombre: String,
    val descripcion: String,
    val puntaje: Int,
    val orden: Int
)

// Criterio
data class CriterioDTO(
    val id: Int? = null,
    val nombre: String,
    val descripcion: String? = null,
    val puntajeMaximo: Int,
    val orden: Int,
    val niveles: List<NivelDesempenoDTO>
)

// Rúbrica
data class RubricaDTO(
    val id: Int? = null,
    val nombre: String,
    val descripcion: String? = null,
    val puntajeTotal: Int? = null,
    val fechaCreacion: String? = null,
    val activo: Boolean? = null,
    val usuarioId: Int? = null,
    val criterios: List<CriterioDTO>
)

// Evaluación
data class EvaluacionDTO(
    val id: Int? = null,
    val nombre: String,
    val descripcion: String? = null,
    val fechaEvaluacion: String,
    val exigencia: Int = 60,
    val activo: Boolean? = null,
    val cursoId: Int,
    val rubricaId: Int
)

// Detalle de calificación
data class DetalleCalificacionDTO(
    val id: Int? = null,
    val puntajeObtenido: Int? = null,
    val observacion: String? = null,
    val criterioId: Int,
    val nivelDesempenoId: Int
)

// Calificación
data class CalificacionDTO(
    val id: Int? = null,
    val puntajeObtenido: Int? = null,
    val nota: Double? = null,
    val observacion: String? = null,
    val fechaCalificacion: String? = null,
    val evaluacionId: Int,
    val matriculaId: Int,
    val detalles: List<DetalleCalificacionDTO>
)