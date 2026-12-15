
package com.example.aulaverde.repository

import android.content.Context
import android.util.AtomicFile
import com.example.aulaverde.data.DocumentoDTO
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File

class DocumentoLocalRepository(context: Context) {

    private val raiz = File(
        context.noBackupFilesDir,
        "documentos_offline"
    )

    private val gson = Gson()

    private fun carpeta(usuarioId: Int): File =
        File(raiz, usuarioId.toString()).apply {
            mkdirs()
        }

    private fun indice(usuarioId: Int): AtomicFile =
        AtomicFile(File(carpeta(usuarioId), "documentos.json"))

    fun listar(usuarioId: Int): List<DocumentoDTO> {
        val archivo = indice(usuarioId)

        if (!archivo.baseFile.exists()) return emptyList()

        val tipo = object :
            TypeToken<List<DocumentoDTO>>() {}.type

        return gson.fromJson<List<DocumentoDTO>>(
            archivo.readFully().toString(Charsets.UTF_8),
            tipo
        ).orEmpty()
    }

    fun guardarListado(
        usuarioId: Int,
        documentos: List<DocumentoDTO>
    ) {
        val archivo = indice(usuarioId)
        val salida = archivo.startWrite()

        try {
            salida.write(
                gson.toJson(documentos)
                    .toByteArray(Charsets.UTF_8)
            )

            archivo.finishWrite(salida)

        } catch (e: Exception) {
            archivo.failWrite(salida)
            throw e
        }
    }

    fun obtenerArchivo(
        usuarioId: Int,
        documento: DocumentoDTO
    ): File {

        val nombreSeguro = documento.nombre
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .take(150)
            .takeUnless {
                it.isBlank() || it == "." || it == ".."
            } ?: "documento"

        return File(
            carpeta(usuarioId),
            "${documento.id}_$nombreSeguro"
        )
    }

    fun estaDescargado(
        usuarioId: Int,
        documento: DocumentoDTO
    ): Boolean {

        val archivo = obtenerArchivo(
            usuarioId,
            documento
        )

        return archivo.isFile &&
                archivo.length() > 0 &&
                (
                        documento.tamano <= 0 ||
                                archivo.length() == documento.tamano
                        )
    }

    fun obtenerDescargados(
        usuarioId: Int,
        documentos: List<DocumentoDTO>
    ): Set<Int> =
        documentos.filter {
            estaDescargado(usuarioId, it)
        }.map {
            it.id
        }.toSet()

    fun eliminarDescarga(
        usuarioId: Int,
        documento: DocumentoDTO
    ) {
        val archivo = obtenerArchivo(
            usuarioId,
            documento
        )

        if (archivo.exists() && !archivo.delete()) {
            error("No se pudo eliminar la descarga")
        }
    }

    fun eliminarDocumento(
        usuarioId: Int,
        documento: DocumentoDTO
    ) {
        eliminarDescarga(usuarioId, documento)

        guardarListado(
            usuarioId,
            listar(usuarioId).filter {
                it.id != documento.id
            }
        )
    }
}
