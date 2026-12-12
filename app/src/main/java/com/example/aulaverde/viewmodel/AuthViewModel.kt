
package com.example.aulaverde.viewmodel

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aulaverde.data.*
import com.example.aulaverde.repository.ProfesorRepository
import com.example.aulaverde.validation.AuthValidator
import kotlinx.coroutines.*
import com.example.aulaverde.session.SessionManager
import android.util.Base64
import org.json.JSONObject

class AuthViewModel : ViewModel() {

    private var repository = ProfesorRepository()
    private var trabajoLogin: Job? = null
    private var trabajoPerfil: Job? = null

    private var sessionManager: SessionManager? = null
    private var tipoToken = "Bearer"
    private var sesionConfigurada = false

    var recuperandoSesion by mutableStateOf(true)
        private set

    var cerrandoSesion by mutableStateOf(false)
        private set

    var errorSesion by mutableStateOf<String?>(null)
        private set

    // Configurar persistencia de sesión

    fun configurarSesionLocal(manager: SessionManager) {

        if (sesionConfigurada) return

        sesionConfigurada = true
        sessionManager = manager

        viewModelScope.launch {
            try {

                val sesion = manager.obtenerSesion()

                if (sesion != null) {

                    if (tokenVigente(sesion.token) && sesion.usuario.activo) {

                        tipoToken = sesion.tipoToken
                        guardarUsuario(sesion.usuario)
                        token = sesion.token

                    } else {

                        manager.cerrarSesion()
                    }
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {

                errorSesion =
                    "No se pudo recuperar la sesión guardada."

            } finally {

                recuperandoSesion = false
            }
        }
    }

    // Comprobar expiración del token JWT

    private fun tokenVigente(jwt: String): Boolean {

        return try {

            val partes = jwt.split(".")

            if (partes.size != 3) return false

            val contenido = String(
                Base64.decode(
                    partes[1],
                    Base64.URL_SAFE or Base64.NO_WRAP
                ),
                Charsets.UTF_8
            )

            val datos = JSONObject(contenido)

            datos.getLong("exp") >
                    System.currentTimeMillis() / 1000

        } catch (e: Exception) {

            false
        }
    }

    fun limpiarErrorSesion() {
        errorSesion = null
    }

    // Registro

    var nombre by mutableStateOf("")
        private set

    var apellido by mutableStateOf("")
        private set

    var correo by mutableStateOf("")
        private set

    var contrasena by mutableStateOf("")
        private set

    var confirmarContrasena by mutableStateOf("")
        private set

    var rolSeleccionado by mutableStateOf(RolUsuario.ESTUDIANTE)
        private set

    var codigoAutorizacion by mutableStateOf("")
        private set

    // Errores de registro

    var errorNombre by mutableStateOf<String?>(null)
        private set

    var errorApellido by mutableStateOf<String?>(null)
        private set

    var errorCorreo by mutableStateOf<String?>(null)
        private set

    var errorContrasena by mutableStateOf<String?>(null)
        private set

    var errorConfirmacion by mutableStateOf<String?>(null)
        private set

    var errorCodigoAutorizacion by mutableStateOf<String?>(null)
        private set

    var mensajeRegistro by mutableStateOf<String?>(null)
        private set

    var registrando by mutableStateOf(false)
        private set

    // Login

    var correoLogin by mutableStateOf("")
        private set

    var contrasenaLogin by mutableStateOf("")
        private set

    var errorLogin by mutableStateOf<String?>(null)
        private set

    var iniciandoSesion by mutableStateOf(false)
        private set

    // Sesión

    var usuarioAutenticado by mutableStateOf<UsuarioDTO?>(null)
        private set

    var profesorAutenticado by mutableStateOf<Profesor?>(null)
        private set

    var token by mutableStateOf<String?>(null)
        private set

    // Perfil

    var errorEditarPerfil by mutableStateOf<String?>(null)
        private set

    var guardandoPerfil by mutableStateOf(false)
        private set

    fun configurarRepository(repository: ProfesorRepository) {
        this.repository = repository
    }

    fun cambiarNombre(valor: String) {
        nombre = valor
        errorNombre = null
    }

    fun cambiarApellido(valor: String) {
        apellido = valor
        errorApellido = null
    }

    fun cambiarCorreo(valor: String) {
        correo = valor
        errorCorreo = null
    }

    fun cambiarContrasena(valor: String) {
        contrasena = valor
        errorContrasena = null
        errorConfirmacion = null
    }

    fun cambiarConfirmacion(valor: String) {
        confirmarContrasena = valor
        errorConfirmacion = null
    }

    fun cambiarRol(nuevoRol: RolUsuario) {
        rolSeleccionado = nuevoRol
        codigoAutorizacion = ""
        errorCodigoAutorizacion = null
        mensajeRegistro = null
    }

    fun cambiarCodigoAutorizacion(valor: String) {
        codigoAutorizacion = valor
        errorCodigoAutorizacion = null
    }

    fun cambiarCorreoLogin(valor: String) {
        correoLogin = valor
        errorLogin = null
    }

    fun cambiarContrasenaLogin(valor: String) {
        contrasenaLogin = valor
        errorLogin = null
    }

    // Validar registro

    fun validarRegistro(): Boolean {

        errorNombre = AuthValidator.validarNombre(nombre)

        errorApellido = if (apellido.isBlank()) {
            "Ingresa tu apellido"
        } else null

        errorCorreo =
            AuthValidator.validarCorreo(correo.trim())

        errorContrasena =
            AuthValidator.validarContrasena(contrasena)

        errorConfirmacion = AuthValidator.validarConfirmacion(
            contrasena,
            confirmarContrasena
        )

        errorCodigoAutorizacion = if (
            rolSeleccionado != RolUsuario.ESTUDIANTE &&
            codigoAutorizacion.isBlank()
        ) {
            "Ingresa el código de autorización"
        } else null

        return listOf(
            errorNombre,
            errorApellido,
            errorCorreo,
            errorContrasena,
            errorConfirmacion,
            errorCodigoAutorizacion
        ).all { it == null }
    }

    // Registrar usuario

    fun registrarProfesor() {

        if (registrando || !validarRegistro()) return

        registrando = true
        mensajeRegistro = null

        val nuevoNombre = nombre.trim()
        val nuevoApellido = apellido.trim()
        val nuevoCorreo = correo.trim()
        val clave = contrasena
        val rol = rolSeleccionado.name

        val codigo = codigoAutorizacion.trim()
            .takeIf { rol != "ESTUDIANTE" }

        viewModelScope.launch {

            try {

                val respuesta = repository.registrar(
                    nuevoNombre,
                    nuevoApellido,
                    nuevoCorreo,
                    clave,
                    rol,
                    codigo
                )

                when {

                    respuesta.isSuccessful -> {

                        limpiarFormulario()

                        mensajeRegistro =
                            "Usuario registrado correctamente"
                    }

                    respuesta.code() == 403 ->
                        errorCodigoAutorizacion =
                            "Código de autorización incorrecto"

                    respuesta.code() == 409 ->
                        errorCorreo =
                            "El correo ya está registrado"

                    respuesta.code() == 400 ->
                        mensajeRegistro = "Datos inválidos"

                    respuesta.code() == 503 ->
                        mensajeRegistro = "Servicio no disponible"

                    else ->
                        mensajeRegistro =
                            "Error: ${respuesta.code()}"
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {

                mensajeRegistro = "Error de conexión"

            } finally {

                registrando = false
            }
        }
    }

    // Iniciar sesión

    fun iniciarSesion() {

        if (
            iniciandoSesion ||
            cerrandoSesion ||
            (sesionConfigurada && recuperandoSesion)
        ) return

        if (
            correoLogin.isBlank() ||
            contrasenaLogin.isBlank()
        ) {

            errorLogin = "Completa todos los campos"
            return
        }

        iniciandoSesion = true
        errorLogin = null

        val email = correoLogin.trim()
        val clave = contrasenaLogin

        trabajoLogin = viewModelScope.launch {

            try {

                val respuesta = repository.login(
                    email,
                    clave
                )

                val datos = respuesta.body()

                if (respuesta.isSuccessful && datos != null) {

                    try {

                        // Guardar sesión en DataStore

                        sessionManager?.guardarSesion(datos)

                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {

                        errorLogin =
                            "No se pudo guardar la sesión en el dispositivo"

                        return@launch
                    }

                    tipoToken = datos.tipoToken

                    guardarUsuario(datos.usuario)

                    token = datos.token

                    contrasenaLogin = ""

                } else {

                    errorLogin = when (respuesta.code()) {

                        401 -> "Correo o contraseña incorrectos"

                        403 -> "Usuario sin autorización"

                        else -> "Error: ${respuesta.code()}"
                    }
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {

                errorLogin =
                    "No se pudo conectar con el servidor"

            } finally {

                if (isActive) iniciandoSesion = false
            }
        }
    }

    // Guardar usuario de la sesión

    private fun guardarUsuario(usuario: UsuarioDTO) {

        usuarioAutenticado = usuario

        profesorAutenticado = Profesor(
            id = usuario.id,
            nombre = "${usuario.nombre} ${usuario.apellido}",
            correo = usuario.correo,
            rol = usuario.rol.nombre
        )
    }

    // Actualizar perfil

    fun actualizarDatosPerfil(
        nuevoNombre: String,
        nuevoApellido: String,
        onExito: () -> Unit
    ) {

        val usuario = usuarioAutenticado ?: return

        if (
            nuevoNombre.isBlank() ||
            nuevoApellido.isBlank()
        ) {

            errorEditarPerfil = "Completa todos los campos"
            return
        }

        ejecutarPerfil(onExito) { jwt ->

            repository.actualizarPerfil(
                jwt,
                usuario.copy(
                    nombre = nuevoNombre.trim(),
                    apellido = nuevoApellido.trim()
                )
            )
        }
    }

    // Compatibilidad con llamadas anteriores

    fun actualizarPerfil(
        nuevoNombre: String,
        nuevoCorreo: String,
        onExito: () -> Unit
    ) {

        val usuario = usuarioAutenticado ?: return

        if (nuevoCorreo.trim() != usuario.correo) {

            errorEditarPerfil =
                "No puedes modificar el correo"

            return
        }

        actualizarDatosPerfil(
            nuevoNombre,
            usuario.apellido,
            onExito
        )
    }

    // Cambiar rol

    fun cambiarRolPerfil(
        nuevoRol: RolUsuario,
        onExito: () -> Unit
    ) {

        val usuario = usuarioAutenticado ?: return

        if (
            usuario.rol.nombre !in listOf(
                "DOCENTE",
                "INSTRUCTOR"
            ) ||
            nuevoRol == RolUsuario.ESTUDIANTE
        ) {

            errorEditarPerfil =
                "Cambio de rol no permitido"

            return
        }

        ejecutarPerfil(onExito) { jwt ->

            repository.cambiarRol(
                jwt,
                usuario.id,
                nuevoRol.name
            )
        }
    }

    // Ejecutar operaciones de perfil

    private fun ejecutarPerfil(
        onExito: () -> Unit,
        accion: suspend (String) -> retrofit2.Response<UsuarioDTO>
    ) {

        if (guardandoPerfil) return

        val jwt = token ?: return

        guardandoPerfil = true
        errorEditarPerfil = null

        trabajoPerfil = viewModelScope.launch {

            try {

                val respuesta = accion(jwt)

                val usuario = respuesta.body()

                if (token != jwt) return@launch

                if (respuesta.isSuccessful && usuario != null) {

                    guardarUsuario(usuario)

                    try {

                        // Actualizar sesión almacenada

                        sessionManager?.guardarSesion(
                            LoginResponseDTO(
                                jwt,
                                tipoToken,
                                usuario
                            )
                        )

                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {

                        errorEditarPerfil =
                            "Perfil actualizado, pero no se pudo guardar la sesión local"

                        return@launch
                    }

                    onExito()

                } else {

                    errorEditarPerfil = when (respuesta.code()) {

                        401 -> "Sesión expirada"

                        403 -> "Operación no permitida"

                        else -> "Error: ${respuesta.code()}"
                    }
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {

                errorEditarPerfil = "Error de conexión"

            } finally {

                if (isActive) guardandoPerfil = false
            }
        }
    }

    fun limpiarErrorEditarPerfil() {
        errorEditarPerfil = null
    }

    // Limpiar formulario de registro

    fun limpiarFormulario() {

        nombre = ""
        apellido = ""
        correo = ""
        contrasena = ""
        confirmarContrasena = ""
        codigoAutorizacion = ""

        rolSeleccionado = RolUsuario.ESTUDIANTE

        errorNombre = null
        errorApellido = null
        errorCorreo = null
        errorContrasena = null
        errorConfirmacion = null
        errorCodigoAutorizacion = null
        mensajeRegistro = null
    }

    // Cerrar sesión

    fun cerrarSesion() {

        if (cerrandoSesion || guardandoPerfil) return

        val manager = sessionManager

        if (manager == null) {

            limpiarSesionEnMemoria()
            return
        }

        cerrandoSesion = true

        viewModelScope.launch {

            try {

                trabajoLogin?.cancelAndJoin()
                trabajoPerfil?.cancelAndJoin()

                // Eliminar sesión de DataStore

                manager.cerrarSesion()

                limpiarSesionEnMemoria()

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {

                errorSesion =
                    "No se pudo eliminar la sesión. Intenta nuevamente."

            } finally {

                cerrandoSesion = false
            }
        }
    }

    // Limpiar datos de sesión en memoria

    private fun limpiarSesionEnMemoria() {

        trabajoLogin?.cancel()
        trabajoPerfil?.cancel()

        tipoToken = "Bearer"

        token = null
        usuarioAutenticado = null
        profesorAutenticado = null

        correoLogin = ""
        contrasenaLogin = ""

        errorLogin = null
        errorEditarPerfil = null

        iniciandoSesion = false
        guardandoPerfil = false
    }
}
