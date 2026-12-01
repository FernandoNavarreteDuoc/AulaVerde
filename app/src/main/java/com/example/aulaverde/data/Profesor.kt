package com.example.aulaverde.data

enum class RolUsuario(val etiqueta: String) {
    ESTUDIANTE("Estudiante"),
    DOCENTE("Docente"),
    INSTRUCTOR("Instructor")
}

data class Profesor(
    val id: Int = 0,
    val nombre: String,
    val correo: String,
    val passwordHash: String = "",
    val rol: String = RolUsuario.ESTUDIANTE.name
) {
    fun obtenerRolEnum(): RolUsuario =
        RolUsuario.entries.find { it.name == rol }
            ?: RolUsuario.ESTUDIANTE

    fun esDocenteOInstructor(): Boolean =
        rol == RolUsuario.DOCENTE.name ||
                rol == RolUsuario.INSTRUCTOR.name
}