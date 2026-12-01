package com.example.aulaverde.data

// Datos enviados al iniciar sesión
data class LoginDTO(
    val correo: String,
    val contrasena: String
)

// Datos enviados al registrar un usuario
data class RegistroDTO(
    val nombre: String,
    val apellido: String,
    val correo: String,
    val contrasena: String,
    val rol: String,
    val codigoAutorizacion: String? = null
)

// Rol del usuario
data class RolDTO(
    val id: Int,
    val nombre: String
)

// Datos del usuario
data class UsuarioDTO(
    val id: Int,
    val nombre: String,
    val apellido: String,
    val correo: String,
    val activo: Boolean,
    val rol: RolDTO
)

// Respuesta del inicio de sesión
data class LoginResponseDTO(
    val token: String,
    val tipoToken: String,
    val usuario: UsuarioDTO
)