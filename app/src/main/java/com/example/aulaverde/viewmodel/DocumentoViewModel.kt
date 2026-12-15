
package com.example.aulaverde.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aulaverde.data.DocumentoDTO
import com.example.aulaverde.data.UsuarioDTO
import com.example.aulaverde.repository.DocumentoRepository
import com.example.aulaverde.repository.DocumentoLocalRepository
import kotlinx.coroutines.*
import java.io.File

class DocumentoViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository = DocumentoRepository()

    private val local = DocumentoLocalRepository(
        application
    )

    private var token: String? = null
    private var usuario: UsuarioDTO? = null
    private var trabajo: Job? = null

    var documentos by mutableStateOf<List<DocumentoDTO>>(emptyList())
        private set

    var descargados by mutableStateOf<Set<Int>>(emptySet())
        private set

    var cargando by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    var mensaje by mutableStateOf<String?>(null)
        private set

    // ==================== PERMISOS ====================

    val puedeSubir: Boolean
        get() = usuario?.rol?.nombre in listOf(
            "DOCENTE", "INSTRUCTOR"
        )

    fun puedeEliminar(documento: DocumentoDTO): Boolean =
        puedeSubir && documento.usuarioId == usuario?.id

    fun estaDescargado(documento: DocumentoDTO): Boolean =
        documento.id in descargados

    private fun tieneInternet(): Boolean {

        val context = getApplication<Application>()

        val manager = context.getSystemService(
            Context.CONNECTIVITY_SERVICE
        ) as ConnectivityManager

        val red = manager.activeNetwork ?: return false

        val capacidades =
            manager.getNetworkCapabilities(red) ?: return false

        return capacidades.hasCapability(
            NetworkCapabilities.NET_CAPABILITY_INTERNET
        ) && capacidades.hasCapability(
            NetworkCapabilities.NET_CAPABILITY_VALIDATED
        )
    }

    // ==================== SESIÓN ====================

    fun configurarSesion(
        token: String,
        usuario: UsuarioDTO
    ) {
        cerrarSesion()

        this.token = token
        this.usuario = usuario

        listarDocumentos()
    }

    fun cerrarSesion() {
        trabajo?.cancel()
        trabajo = null
        token = null
        usuario = null
        documentos = emptyList()
        descargados = emptySet()
        cargando = false
        limpiarMensajes()
    }

    // ==================== LISTADO LOCAL ====================

    private suspend fun cargarLocal(usuarioId: Int) {

        val resultado = withContext(Dispatchers.IO) {

            val listado = local.listar(usuarioId)

            listado to local.obtenerDescargados(
                usuarioId,
                listado
            )
        }

        documentos = resultado.first
        descargados = resultado.second
    }

    private suspend fun guardarLocal(
        usuarioId: Int,
        listado: List<DocumentoDTO>
    ) {

        val ids = withContext(Dispatchers.IO) {

            local.guardarListado(usuarioId, listado)

            local.obtenerDescargados(
                usuarioId,
                listado
            )
        }

        documentos = listado
        descargados = ids
    }

    // ==================== LISTAR DOCUMENTOS ====================

    fun listarDocumentos() = ejecutar { token, usuarioId ->

        cargarLocal(usuarioId)

        if (!tieneInternet()) {
            mensaje = "Mostrando biblioteca sin conexión"
            return@ejecutar
        }

        val respuesta = repository.listarDocumentos(token)

        if (respuesta.isSuccessful) {

            val nuevos = respuesta.body().orEmpty()

            withContext(Dispatchers.IO) {

                val anteriores = local.listar(usuarioId)

                anteriores.forEach { anterior ->

                    val actual = nuevos.find {
                        it.id == anterior.id
                    }

                    if (
                        actual == null ||
                        actual.nombre != anterior.nombre ||
                        actual.tamano != anterior.tamano ||
                        actual.fechaSubida != anterior.fechaSubida
                    ) {
                        local.eliminarDescarga(
                            usuarioId,
                            anterior
                        )
                    }
                }
            }

            guardarLocal(usuarioId, nuevos)

        } else {

            error = "No se pudo actualizar la biblioteca: " +
                    respuesta.code()
        }
    }

    // ==================== SUBIR DOCUMENTO ====================

    fun subirDocumento(
        archivo: File,
        tipoArchivo: String,
        descripcion: String
    ) {

        if (!puedeSubir) {
            error = "No tienes permisos para subir documentos"
            return
        }

        if (!tieneInternet()) {
            error = "Necesitas Internet para subir documentos"
            return
        }

        if (!archivo.isFile || archivo.length() == 0L) {
            error = "El archivo no es válido"
            return
        }

        if (archivo.length() > 20L * 1024 * 1024) {
            error = "El archivo supera los 20 MB"
            return
        }

        ejecutar { token, usuarioId ->

            val respuesta = repository.subirDocumento(
                token,
                usuarioId,
                archivo,
                tipoArchivo,
                descripcion
            )

            if (respuesta.isSuccessful) {

                respuesta.body()?.let { nuevo ->

                    guardarLocal(
                        usuarioId,
                        listOf(nuevo) + documentos.filter {
                            it.id != nuevo.id
                        }
                    )
                }

                mensaje = "Documento subido correctamente"

            } else {
                error = "Error al subir documento: " +
                        respuesta.code()
            }
        }
    }

    // ==================== DESCARGA ====================

    private suspend fun descargarArchivo(
        token: String,
        documento: DocumentoDTO,
        destino: File
    ) {

        val respuesta = repository.descargarDocumento(
            token,
            documento.id
        )

        val cuerpo = respuesta.body()

        if (!respuesta.isSuccessful || cuerpo == null) {
            cuerpo?.close()

            error(
                "Error al descargar documento: " +
                        respuesta.code()
            )
        }

        withContext(Dispatchers.IO) {

            val temporal = File(
                destino.parentFile,
                "${destino.name}.part"
            )

            try {

                destino.parentFile?.mkdirs()

                cuerpo.use { body ->

                    body.byteStream().use { entrada ->

                        temporal.outputStream().use { salida ->

                            val buffer = ByteArray(8192)
                            var total = 0L

                            while (true) {

                                ensureActive()

                                val cantidad = entrada.read(buffer)

                                if (cantidad == -1) break

                                total += cantidad

                                require(
                                    total <= 20L * 1024 * 1024
                                ) {
                                    "El archivo supera los 20 MB"
                                }

                                salida.write(
                                    buffer,
                                    0,
                                    cantidad
                                )
                            }
                        }
                    }
                }

                require(temporal.length() > 0) {
                    "El archivo descargado está vacío"
                }

                require(
                    documento.tamano <= 0 ||
                            temporal.length() == documento.tamano
                ) {
                    "La descarga está incompleta"
                }

                ensureActive()

                check(temporal.renameTo(destino)) {
                    "No se pudo guardar el documento"
                }

            } finally {
                temporal.delete()
                cuerpo.close()
            }
        }
    }

    // ==================== GUARDAR OFFLINE ====================

    fun guardarSinConexion(
        documento: DocumentoDTO
    ) = ejecutar { token, usuarioId ->

        val existe = withContext(Dispatchers.IO) {
            local.estaDescargado(usuarioId, documento)
        }

        if (existe) {

            descargados = descargados + documento.id
            mensaje = "El documento ya está disponible sin conexión"

            return@ejecutar
        }

        if (!tieneInternet()) {
            error = "Necesitas Internet para descargar el documento"
            return@ejecutar
        }

        val destino = withContext(Dispatchers.IO) {
            local.obtenerArchivo(usuarioId, documento)
        }

        descargarArchivo(
            token,
            documento,
            destino
        )

        guardarLocal(
            usuarioId,
            documentos
        )

        mensaje = "Documento disponible sin conexión"
    }

    // ==================== QUITAR DESCARGA ====================

    fun quitarDescarga(
        documento: DocumentoDTO
    ) = ejecutar { _, usuarioId ->

        withContext(Dispatchers.IO) {
            local.eliminarDescarga(
                usuarioId,
                documento
            )
        }

        descargados = descargados - documento.id

        mensaje = "Descarga eliminada del dispositivo"
    }

    // ==================== ABRIR DOCUMENTO ====================

    fun descargarDocumento(
        documento: DocumentoDTO,
        destino: File,
        onExito: (File) -> Unit
    ) = ejecutar { token, usuarioId ->

        val disponible = withContext(Dispatchers.IO) {

            local.estaDescargado(
                usuarioId,
                documento
            )
        }

        if (disponible) {

            // Copia temporal para los visores y FileProvider.
            // La descarga persistente permanece intacta.

            withContext(Dispatchers.IO) {

                val origen = local.obtenerArchivo(
                    usuarioId,
                    documento
                )

                destino.parentFile?.mkdirs()

                origen.copyTo(
                    destino,
                    overwrite = true
                )
            }

            mensaje = "Documento abierto desde almacenamiento local"

            onExito(destino)

            return@ejecutar
        }

        if (!tieneInternet()) {
            error = "Este documento no está descargado. " +
                    "Conéctate a Internet para abrirlo."
            return@ejecutar
        }

        descargarArchivo(
            token,
            documento,
            destino
        )

        onExito(destino)
    }

    // ==================== ELIMINAR DEL SERVIDOR ====================

    fun eliminarDocumento(
        documento: DocumentoDTO
    ) {

        if (!puedeEliminar(documento)) {
            error = "No tienes permisos para eliminar este documento"
            return
        }

        if (!tieneInternet()) {
            error = "Necesitas Internet para eliminar el documento"
            return
        }

        ejecutar { token, usuarioId ->

            val respuesta = repository.eliminarDocumento(
                token,
                documento.id
            )

            if (respuesta.isSuccessful) {

                withContext(Dispatchers.IO) {

                    local.eliminarDocumento(
                        usuarioId,
                        documento
                    )
                }

                guardarLocal(
                    usuarioId,
                    documentos.filter {
                        it.id != documento.id
                    }
                )

                mensaje = "Documento eliminado correctamente"

            } else {

                error = "Error al eliminar documento: " +
                        respuesta.code()
            }
        }
    }

    // ==================== MENSAJES ====================

    fun limpiarMensajes() {
        error = null
        mensaje = null
    }

    // ==================== EJECUCIÓN ====================

    private fun ejecutar(
        accion: suspend (String, Int) -> Unit
    ) {

        if (cargando) return

        val tokenActual = token
        val usuarioId = usuario?.id

        if (tokenActual == null || usuarioId == null) {
            error = "Debes iniciar sesión"
            return
        }

        cargando = true
        limpiarMensajes()

        trabajo = viewModelScope.launch {

            try {

                accion(tokenActual, usuarioId)

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                error = e.message ?: "Error de conexión"

            } finally {

                if (isActive) {
                    cargando = false
                }
            }
        }
    }
}
