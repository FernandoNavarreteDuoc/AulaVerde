
package com.example.aulaverde.session

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.aulaverde.data.LoginResponseDTO
import com.example.aulaverde.data.UsuarioDTO
import com.example.aulaverde.security.SessionCrypto
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private val Context.sessionDataStore by preferencesDataStore(
    name = "aulaverde_session"
)

class SessionManager(context: Context) {

    private val dataStore =
        context.applicationContext.sessionDataStore

    private val gson = Gson()

    companion object {

        private val TOKEN =
            stringPreferencesKey("token")

        private val TIPO_TOKEN =
            stringPreferencesKey("tipo_token")

        private val USUARIO =
            stringPreferencesKey("usuario")
    }

    // Guardar sesión del usuario

    suspend fun guardarSesion(
        respuesta: LoginResponseDTO
    ) = withContext(Dispatchers.IO) {

        val tokenCifrado = SessionCrypto.cifrar(
            respuesta.token
        )

        val usuarioJson = gson.toJson(
            respuesta.usuario
        )

        val usuarioCifrado = SessionCrypto.cifrar(
            usuarioJson
        )

        dataStore.edit { preferencias ->

            preferencias[TOKEN] = tokenCifrado

            preferencias[TIPO_TOKEN] =
                respuesta.tipoToken

            preferencias[USUARIO] = usuarioCifrado
        }

        Unit
    }

    // Recuperar sesión almacenada

    suspend fun obtenerSesion(): LoginResponseDTO? =
        withContext(Dispatchers.IO) {

            val preferencias = dataStore.data.first()

            val tokenCifrado = preferencias[TOKEN]
                ?: return@withContext null

            val usuarioCifrado = preferencias[USUARIO]
                ?: return@withContext null

            val tipoToken = preferencias[TIPO_TOKEN]
                ?: "Bearer"

            val token = SessionCrypto.descifrar(
                tokenCifrado
            )

            val usuarioJson = SessionCrypto.descifrar(
                usuarioCifrado
            )

            val usuario = gson.fromJson(
                usuarioJson,
                UsuarioDTO::class.java
            ) ?: return@withContext null

            LoginResponseDTO(
                token = token,
                tipoToken = tipoToken,
                usuario = usuario
            )
        }

    // Comprobar si existe una sesión almacenada

    suspend fun existeSesion(): Boolean {

        return obtenerSesion() != null
    }

    // Eliminar sesión almacenada

    suspend fun cerrarSesion() {

        dataStore.edit { preferencias ->

            preferencias.clear()
        }
    }
}
