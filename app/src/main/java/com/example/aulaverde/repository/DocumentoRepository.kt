package com.example.aulaverde.repository

import com.example.aulaverde.api.RetrofitClient
import com.example.aulaverde.data.DocumentoDTO
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import java.io.File

class DocumentoRepository {

    private val api = RetrofitClient.documentoApi

    // Listar documentos

    suspend fun listarDocumentos(token: String) =
        api.listarDocumentos("Bearer $token")

    // Buscar documento

    suspend fun buscarDocumento(token: String, id: Int) =
        api.buscarDocumento("Bearer $token", id)

    // Subir documento

    suspend fun subirDocumento(
        token: String,
        usuarioId: Int,
        archivo: File,
        tipoArchivo: String,
        descripcion: String
    ): Response<DocumentoDTO> {

        val cuerpo = archivo.asRequestBody(
            tipoArchivo.toMediaTypeOrNull()
        )

        val parte = MultipartBody.Part.createFormData(
            "archivo", archivo.name, cuerpo
        )

        return api.subirDocumento(
            "Bearer $token",
            usuarioId,
            parte,
            descripcion.toRequestBody(
                "text/plain".toMediaTypeOrNull()
            )
        )
    }

    // Actualizar documento

    suspend fun actualizarDocumento(
        token: String,
        documento: DocumentoDTO
    ) = api.actualizarDocumento(
        "Bearer $token", documento.id, documento
    )

    // Descargar documento

    suspend fun descargarDocumento(token: String, id: Int) =
        api.descargarDocumento("Bearer $token", id)

    // Eliminar documento

    suspend fun eliminarDocumento(token: String, id: Int) =
        api.eliminarDocumento("Bearer $token", id)
}