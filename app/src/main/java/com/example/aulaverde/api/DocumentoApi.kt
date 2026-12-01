package com.example.aulaverde.api

import com.example.aulaverde.data.DocumentoDTO
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.*

interface DocumentoApi {

    // Listar documentos

    @GET("api/documentos")
    suspend fun listarDocumentos(
        @Header("Authorization") token: String
    ): Response<List<DocumentoDTO>>

    // Buscar documento

    @GET("api/documentos/{id}")
    suspend fun buscarDocumento(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<DocumentoDTO>

    // Subir documento

    @Multipart
    @POST("api/documentos/usuario/{usuarioId}")
    suspend fun subirDocumento(
        @Header("Authorization") token: String,
        @Path("usuarioId") usuarioId: Int,
        @Part archivo: MultipartBody.Part,
        @Part("descripcion") descripcion: RequestBody
    ): Response<DocumentoDTO>

    // Actualizar documento

    @PUT("api/documentos/{id}")
    suspend fun actualizarDocumento(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Body documento: DocumentoDTO
    ): Response<DocumentoDTO>

    // Descargar documento

    @Streaming
    @GET("api/documentos/{id}/descargar")
    suspend fun descargarDocumento(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<ResponseBody>

    // Eliminar documento

    @DELETE("api/documentos/{id}")
    suspend fun eliminarDocumento(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Response<Unit>
}