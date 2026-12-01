package com.example.aulaverde.viewmodel

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aulaverde.data.DocumentoDTO
import com.example.aulaverde.data.UsuarioDTO
import com.example.aulaverde.repository.DocumentoRepository
import kotlinx.coroutines.*
import java.io.File

class DocumentoViewModel : ViewModel() {

    private val repository = DocumentoRepository()

    private var token: String? = null
    private var usuario: UsuarioDTO? = null
    private var trabajo: Job? = null

    var documentos by mutableStateOf<List<DocumentoDTO>>(emptyList())
        private set

    var cargando by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    var mensaje by mutableStateOf<String?>(null)
        private set

    // Permisos según el rol

    val puedeSubir: Boolean
        get() = usuario?.rol?.nombre in listOf(
            "DOCENTE", "INSTRUCTOR"
        )

    fun puedeEliminar(documento: DocumentoDTO): Boolean =
        puedeSubir && documento.usuarioId == usuario?.id

    // Configurar sesión

    fun configurarSesion(token: String, usuario: UsuarioDTO) {
        cerrarSesion()
        this.token = token
        this.usuario = usuario
        listarDocumentos()
    }

    // Listar documentos

    fun listarDocumentos() = ejecutar { token ->

        val respuesta = repository.listarDocumentos(token)

        if (respuesta.isSuccessful) {
            documentos = respuesta.body().orEmpty()
        } else {
            error = "Error al obtener documentos: ${respuesta.code()}"
        }
    }

    // Subir documento

    fun subirDocumento(
        archivo: File,
        tipoArchivo: String,
        descripcion: String
    ) {
        val usuarioId = usuario?.id ?: return

        if (!puedeSubir) {
            error = "No tienes permisos para subir documentos"
            return
        }

        if (!archivo.exists() || archivo.length() == 0L) {
            error = "El archivo no es válido"
            return
        }

        if (archivo.length() > 20L * 1024 * 1024) {
            error = "El archivo supera los 20 MB"
            return
        }

        ejecutar { token ->

            val respuesta = repository.subirDocumento(
                token,
                usuarioId,
                archivo,
                tipoArchivo,
                descripcion
            )

            if (respuesta.isSuccessful) {
                respuesta.body()?.let {
                    documentos = listOf(it) + documentos
                }

                mensaje = "Documento subido correctamente"
            } else {
                error = "Error al subir documento: ${respuesta.code()}"
            }
        }
    }

    // Descargar documento

    fun descargarDocumento(
        documento: DocumentoDTO,
        destino: File,
        onExito: (File) -> Unit
    ) = ejecutar { token ->

        val respuesta = repository.descargarDocumento(
            token, documento.id
        )

        val cuerpo = respuesta.body()

        if (respuesta.isSuccessful && cuerpo != null) {

            withContext(Dispatchers.IO) {
                cuerpo.use { body ->
                    destino.outputStream().use { salida ->
                        body.byteStream().use { entrada ->
                            entrada.copyTo(salida)
                        }
                    }
                }
            }

            mensaje = "Documento descargado correctamente"
            onExito(destino)

        } else {
            error = "Error al descargar documento: ${respuesta.code()}"
        }
    }

    // Eliminar documento

    fun eliminarDocumento(documento: DocumentoDTO) {

        if (!puedeEliminar(documento)) {
            error = "No tienes permisos para eliminar este documento"
            return
        }

        ejecutar { token ->

            val respuesta = repository.eliminarDocumento(
                token, documento.id
            )

            if (respuesta.isSuccessful) {
                documentos = documentos.filter {
                    it.id != documento.id
                }

                mensaje = "Documento eliminado correctamente"
            } else {
                error = "Error al eliminar documento: ${respuesta.code()}"
            }
        }
    }

    // Limpiar mensajes

    fun limpiarMensajes() {
        error = null
        mensaje = null
    }

    // Cerrar sesión

    fun cerrarSesion() {
        trabajo?.cancel()
        trabajo = null
        token = null
        usuario = null
        documentos = emptyList()
        cargando = false
        limpiarMensajes()
    }

    // Ejecutar peticiones al backend

    private fun ejecutar(accion: suspend (String) -> Unit) {

        if (cargando) return

        val tokenActual = token

        if (tokenActual == null) {
            error = "Debes iniciar sesión"
            return
        }

        cargando = true
        limpiarMensajes()

        trabajo = viewModelScope.launch {
            try {
                accion(tokenActual)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Error de conexión"
            } finally {
                if (isActive) cargando = false
            }
        }
    }
}