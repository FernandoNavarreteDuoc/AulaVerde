package com.example.aulaverde.repository

import android.content.Context
import com.example.aulaverde.api.RetrofitClient
import com.example.aulaverde.data.*
import com.example.aulaverde.local.database.AulaVerdeDatabase
import com.example.aulaverde.local.entity.EstudianteEntity
import kotlinx.coroutines.flow.map
import retrofit2.Response

class EstudianteRepository(context: Context) {

    private val api = RetrofitClient.apiService
    private val dao = AulaVerdeDatabase
        .obtenerInstancia(context).estudianteDao()

    private fun convertirADTO(e: EstudianteEntity) = UsuarioDTO(
        id = e.idRemoto,
        nombre = e.nombre,
        apellido = e.apellido,
        correo = e.correo,
        activo = e.activo,
        rol = RolDTO(e.rolId, e.rolNombre)
    )

    private fun convertirAEntity(
        e: UsuarioDTO,
        cuentaId: Int
    ) = EstudianteEntity(
        idRemoto = e.id,
        nombre = e.nombre,
        apellido = e.apellido,
        correo = e.correo,
        activo = e.activo,
        rolId = e.rol.id,
        rolNombre = e.rol.nombre,
        cuentaId = cuentaId
    )

    suspend fun obtenerLocales(cuentaId: Int) =
        dao.listarEstudiantes(cuentaId).map { convertirADTO(it) }

    fun observarLocales(cuentaId: Int) =
        dao.observarEstudiantes(cuentaId).map { estudiantes ->
            estudiantes.filter { it.activo }.map { convertirADTO(it) }
        }

    suspend fun buscarLocal(cuentaId: Int, id: Int) =
        dao.buscarPorIdRemoto(id, cuentaId)?.let { convertirADTO(it) }

    suspend fun listarRemotos(
        token: String,
        cuentaId: Int
    ): Response<List<UsuarioDTO>> {

        val respuesta = api.listarEstudiantes("Bearer $token")

        if (respuesta.isSuccessful) {
            respuesta.body()?.let { estudiantes ->
                dao.actualizarEstudiantes(
                    cuentaId,
                    estudiantes.distinctBy { it.id }
                        .map { convertirAEntity(it, cuentaId) }
                )
            }
        }

        return respuesta
    }
}