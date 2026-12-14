package com.example.aulaverde.sync

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.example.aulaverde.api.RetrofitClient
import com.example.aulaverde.data.CriterioDTO
import com.example.aulaverde.data.NivelDesempenoDTO
import com.example.aulaverde.data.RubricaDTO
import com.example.aulaverde.local.database.AulaVerdeDatabase
import com.example.aulaverde.local.relation.RubricaCompleta
import com.example.aulaverde.session.SessionManager
import kotlinx.coroutines.CancellationException
import java.io.IOException

class RubricaSync(context: Context) {

    private val database =
        AulaVerdeDatabase.obtenerInstancia(context)

    private val rubricaDao = database.rubricaDao()

    private val api = RetrofitClient.apiSinReintentos

    private val sessionManager = SessionManager(context)

    companion object {
        private const val TAG = "AulaVerdeRubricaSync"
    }

    enum class EstadoSync {

        COMPLETADO,
        REINTENTAR,
        SESION_INVALIDA,
        OMITIR
    }

    // ========================================
    // SINCRONIZAR RÚBRICAS PENDIENTES
    // ========================================

    suspend fun sincronizar(
        cuentaId: Int,
        token: String
    ): EstadoSync {

        val pendientes =
            rubricaDao.obtenerPendientes(cuentaId)

        var requiereReintento = false

        for (pendiente in pendientes) {

            val sesion = sessionManager.obtenerSesion()
                ?: return EstadoSync.SESION_INVALIDA

            if (
                sesion.usuario.id != cuentaId ||
                sesion.token != token ||
                sesion.usuario.rol.nombre !in
                listOf("DOCENTE", "INSTRUCTOR")
            ) {

                return EstadoSync.SESION_INVALIDA
            }

            val actual = rubricaDao.buscarPorIdLocal(
                pendiente.rubrica.idLocal,
                cuentaId
            ) ?: continue

            if (actual.rubrica.sincronizado) {
                continue
            }

            val resultado = when (
                actual.rubrica.operacionPendiente
            ) {

                "CREAR" -> sincronizarCreacion(
                    "Bearer $token",
                    actual
                )

                "DESACTIVAR" -> sincronizarDesactivacion(
                    "Bearer $token",
                    actual
                )

                else -> EstadoSync.OMITIR
            }

            when (resultado) {

                EstadoSync.REINTENTAR -> {
                    requiereReintento = true
                }

                EstadoSync.SESION_INVALIDA -> {
                    return EstadoSync.SESION_INVALIDA
                }

                else -> Unit
            }
        }

        return if (requiereReintento) {
            EstadoSync.REINTENTAR
        } else {
            EstadoSync.COMPLETADO
        }
    }

    // ========================================
    // CREAR RÚBRICA EN EL BACKEND
    // ========================================

    private suspend fun sincronizarCreacion(
        token: String,
        completa: RubricaCompleta
    ): EstadoSync {

        val rubrica = completa.rubrica

        val reservado = database.withTransaction {

            val actual = rubricaDao.buscarPorIdLocal(
                rubrica.idLocal,
                rubrica.cuentaId
            )

            if (
                actual == null ||
                actual.rubrica != rubrica ||
                actual.rubrica.sincronizado ||
                actual.rubrica.idRemoto != null ||
                actual.rubrica.operacionPendiente != "CREAR"
            ) {

                false

            } else {

                rubricaDao.marcarCreacionParaRevision(
                    rubrica.idLocal,
                    rubrica.cuentaId
                )

                true
            }
        }

        if (!reservado) {
            return EstadoSync.REINTENTAR
        }

        try {

            val respuesta = api.crearRubrica(
                token,
                rubrica.cuentaId,
                convertirDTO(completa)
            )

            if (respuesta.isSuccessful) {

                val remoto = respuesta.body()

                if (remoto?.id == null) {

                    Log.w(
                        TAG,
                        "El backend no devolvió el ID"
                    )

                    return EstadoSync.OMITIR
                }

                val guardado = guardarSincronizado(
                    completa,
                    remoto
                )

                return if (guardado) {

                    Log.d(
                        TAG,
                        "Rúbrica creada: ${remoto.id}"
                    )

                    EstadoSync.COMPLETADO

                } else {

                    Log.w(
                        TAG,
                        "No se pudieron asociar los IDs remotos"
                    )

                    EstadoSync.OMITIR
                }
            }

            if (
                respuesta.code() == 401 ||
                respuesta.code() == 403
            ) {

                restaurarCreacion(completa)

                return EstadoSync.SESION_INVALIDA
            }

            Log.w(
                TAG,
                "Creación pendiente de revisión: ${respuesta.code()}"
            )

            return EstadoSync.OMITIR

        } catch (e: CancellationException) {

            throw e

        } catch (e: IOException) {

            Log.w(
                TAG,
                "No se pudo confirmar la creación",
                e
            )

            // Evitar repetir el POST automáticamente.

            return EstadoSync.OMITIR
        }
    }

    // ========================================
    // RESTAURAR CREACIÓN PENDIENTE
    // ========================================

    private suspend fun restaurarCreacion(
        completa: RubricaCompleta
    ) {

        val rubrica = completa.rubrica

        database.withTransaction {

            val actual = rubricaDao.buscarPorIdLocal(
                rubrica.idLocal,
                rubrica.cuentaId
            )

            if (
                actual?.rubrica == rubrica.copy(
                    operacionPendiente = "REVISAR_CREACION"
                )
            ) {

                rubricaDao.actualizarRubrica(rubrica)
            }
        }
    }

    // ========================================
    // DESACTIVAR RÚBRICA
    // ========================================

    private suspend fun sincronizarDesactivacion(
        token: String,
        completa: RubricaCompleta
    ): EstadoSync {

        val rubrica = completa.rubrica

        val idRemoto = rubrica.idRemoto
            ?: return EstadoSync.OMITIR

        val respuesta = api.desactivarRubrica(
            token,
            idRemoto
        )

        if (respuesta.isSuccessful) {

            database.withTransaction {

                val actual = rubricaDao.buscarPorIdLocal(
                    rubrica.idLocal,
                    rubrica.cuentaId
                )

                if (actual?.rubrica == rubrica) {

                    rubricaDao.actualizarRubrica(
                        rubrica.copy(
                            activo = false,
                            sincronizado = true,
                            operacionPendiente = null
                        )
                    )
                }
            }

            return EstadoSync.COMPLETADO
        }

        return evaluarRespuesta(respuesta.code())
    }

    // ========================================
    // GUARDAR IDENTIFICADORES REMOTOS
    // ========================================

    private suspend fun guardarSincronizado(
        local: RubricaCompleta,
        remoto: RubricaDTO
    ): Boolean {

        val idRemoto = remoto.id ?: return false

        val rubrica = local.rubrica

        return database.withTransaction {

            val actual = rubricaDao.buscarPorIdLocal(
                rubrica.idLocal,
                rubrica.cuentaId
            ) ?: return@withTransaction false

            if (
                actual.rubrica != rubrica.copy(
                    operacionPendiente = "REVISAR_CREACION"
                )
            ) {

                return@withTransaction false
            }

            val existente = rubricaDao.buscarPorIdRemoto(
                idRemoto,
                rubrica.cuentaId
            )

            if (
                existente != null &&
                existente.rubrica.idLocal != rubrica.idLocal
            ) {

                return@withTransaction false
            }

            if (
                actual.criterios.size !=
                remoto.criterios.size
            ) {

                return@withTransaction false
            }

            val criteriosRemotos =
                remoto.criterios.associateBy { it.orden }

            if (
                criteriosRemotos.size != remoto.criterios.size ||
                actual.criterios.map {
                    it.criterio.orden
                }.distinct().size != actual.criterios.size
            ) {

                return@withTransaction false
            }

            // Validar criterios y niveles antes de actualizar.

            for (item in actual.criterios) {

                val criterioRemoto =
                    criteriosRemotos[item.criterio.orden]
                        ?: return@withTransaction false

                if (
                    criterioRemoto.id == null ||
                    criterioRemoto.nombre != item.criterio.nombre ||
                    criterioRemoto.puntajeMaximo !=
                    item.criterio.puntajeMaximo
                ) {

                    return@withTransaction false
                }

                if (
                    item.niveles.size !=
                    criterioRemoto.niveles.size
                ) {

                    return@withTransaction false
                }

                val nivelesRemotos =
                    criterioRemoto.niveles.associateBy {
                        it.orden
                    }

                if (
                    nivelesRemotos.size !=
                    criterioRemoto.niveles.size ||
                    item.niveles.map {
                        it.orden
                    }.distinct().size != item.niveles.size
                ) {

                    return@withTransaction false
                }

                for (nivel in item.niveles) {

                    val nivelRemoto =
                        nivelesRemotos[nivel.orden]
                            ?: return@withTransaction false

                    if (
                        nivelRemoto.id == null ||
                        nivelRemoto.nombre != nivel.nombre ||
                        nivelRemoto.puntaje != nivel.puntaje
                    ) {

                        return@withTransaction false
                    }
                }
            }

            // Actualizar criterios y niveles conservando
            // los identificadores locales.

            for (item in actual.criterios) {

                val criterioRemoto =
                    criteriosRemotos.getValue(
                        item.criterio.orden
                    )

                rubricaDao.actualizarCriterio(
                    item.criterio.copy(
                        idRemoto = criterioRemoto.id,
                        nombre = criterioRemoto.nombre,
                        descripcion = criterioRemoto.descripcion,
                        puntajeMaximo = criterioRemoto.puntajeMaximo,
                        orden = criterioRemoto.orden
                    )
                )

                val nivelesRemotos =
                    criterioRemoto.niveles.associateBy {
                        it.orden
                    }

                for (nivel in item.niveles) {

                    val nivelRemoto =
                        nivelesRemotos.getValue(nivel.orden)

                    rubricaDao.actualizarNivel(
                        nivel.copy(
                            idRemoto = nivelRemoto.id,
                            nombre = nivelRemoto.nombre,
                            descripcion = nivelRemoto.descripcion,
                            puntaje = nivelRemoto.puntaje,
                            orden = nivelRemoto.orden
                        )
                    )
                }
            }

            // Marcar la rúbrica como sincronizada.

            rubricaDao.actualizarRubrica(
                actual.rubrica.copy(
                    idRemoto = idRemoto,
                    nombre = remoto.nombre,
                    descripcion = remoto.descripcion,
                    puntajeTotal = remoto.puntajeTotal,
                    fechaCreacion = remoto.fechaCreacion,
                    activo = remoto.activo,
                    usuarioId = remoto.usuarioId
                        ?: rubrica.cuentaId,
                    sincronizado = true,
                    operacionPendiente = null
                )
            )

            true
        }
    }

    // ========================================
    // CONVERTIR RÚBRICA LOCAL A DTO
    // ========================================

    private fun convertirDTO(
        completa: RubricaCompleta
    ): RubricaDTO {

        val rubrica = completa.rubrica

        return RubricaDTO(
            id = null,
            nombre = rubrica.nombre,
            descripcion = rubrica.descripcion,
            puntajeTotal = rubrica.puntajeTotal,
            fechaCreacion = rubrica.fechaCreacion,
            activo = rubrica.activo,
            usuarioId = rubrica.usuarioId,

            criterios = completa.criterios
                .sortedBy { it.criterio.orden }
                .map { item ->

                    val criterio = item.criterio

                    CriterioDTO(
                        id = null,
                        nombre = criterio.nombre,
                        descripcion = criterio.descripcion,
                        puntajeMaximo = criterio.puntajeMaximo,
                        orden = criterio.orden,

                        niveles = item.niveles
                            .sortedBy { it.orden }
                            .map { nivel ->

                                NivelDesempenoDTO(
                                    id = null,
                                    nombre = nivel.nombre,
                                    descripcion = nivel.descripcion,
                                    puntaje = nivel.puntaje,
                                    orden = nivel.orden
                                )
                            }
                    )
                }
        )
    }

    // ========================================
    // EVALUAR RESPUESTA DEL SERVIDOR
    // ========================================

    private fun evaluarRespuesta(
        codigo: Int
    ): EstadoSync {

        return when (codigo) {

            401, 403 ->
                EstadoSync.SESION_INVALIDA

            408, 429 ->
                EstadoSync.REINTENTAR

            in 500..599 ->
                EstadoSync.REINTENTAR

            else ->
                EstadoSync.OMITIR
        }
    }
}