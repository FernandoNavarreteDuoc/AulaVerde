package com.example.aulaverde.repository

import com.example.aulaverde.api.RetrofitClient
import com.example.aulaverde.data.*

class ProfesorRepository {

    private val api = RetrofitClient.apiService

    // Iniciar sesión

    suspend fun login(
        correo: String,
        contrasena: String
    ) = api.login(
        LoginDTO(correo, contrasena)
    )

    // Registrar usuario

    suspend fun registrar(
        nombre: String,
        apellido: String,
        correo: String,
        contrasena: String,
        rol: String,
        codigoAutorizacion: String? = null
    ) = api.registrar(
        RegistroDTO(
            nombre,
            apellido,
            correo,
            contrasena,
            rol,
            codigoAutorizacion
        )
    )

    // Buscar usuario

    suspend fun buscarUsuario(
        token: String,
        id: Int
    ) = api.buscarUsuario("Bearer $token", id)

    // Actualizar perfil

    suspend fun actualizarPerfil(
        token: String,
        usuario: UsuarioDTO
    ) = api.actualizarPerfil(
        "Bearer $token",
        usuario.id,
        usuario
    )

    // Cambiar rol

    suspend fun cambiarRol(
        token: String,
        id: Int,
        nombreRol: String
    ) = api.cambiarRol(
        "Bearer $token",
        id,
        nombreRol
    )

    // Listar estudiantes

    suspend fun listarEstudiantes(
        token: String
    ) = api.listarEstudiantes("Bearer $token")
}