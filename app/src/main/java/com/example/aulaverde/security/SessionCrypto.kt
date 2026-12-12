
package com.example.aulaverde.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object SessionCrypto {

    private const val KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "AulaVerdeSessionKey"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    // Obtener o generar la clave de cifrado

    @Synchronized
    private fun obtenerClave(): SecretKey {

        val keyStore = KeyStore.getInstance(KEYSTORE).apply {
            load(null)
        }

        val claveExistente = keyStore.getKey(
            KEY_ALIAS,
            null
        ) as? SecretKey

        if (claveExistente != null) {
            return claveExistente
        }

        val generador = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            KEYSTORE
        )

        val parametros = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or
                    KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(
                KeyProperties.ENCRYPTION_PADDING_NONE
            )
            .setKeySize(256)
            .build()

        generador.init(parametros)

        return generador.generateKey()
    }

    // Cifrar información

    fun cifrar(texto: String): String {

        val cipher = Cipher.getInstance(TRANSFORMATION)

        cipher.init(
            Cipher.ENCRYPT_MODE,
            obtenerClave()
        )

        val datosCifrados = cipher.doFinal(
            texto.toByteArray(Charsets.UTF_8)
        )

        val iv = Base64.encodeToString(
            cipher.iv,
            Base64.NO_WRAP
        )

        val contenido = Base64.encodeToString(
            datosCifrados,
            Base64.NO_WRAP
        )

        return "$iv:$contenido"
    }

    // Descifrar información

    fun descifrar(textoCifrado: String): String {

        val partes = textoCifrado.split(":", limit = 2)

        require(partes.size == 2) {
            "Formato de cifrado inválido"
        }

        val iv = Base64.decode(
            partes[0],
            Base64.NO_WRAP
        )

        val contenido = Base64.decode(
            partes[1],
            Base64.NO_WRAP
        )

        val cipher = Cipher.getInstance(TRANSFORMATION)

        cipher.init(
            Cipher.DECRYPT_MODE,
            obtenerClave(),
            GCMParameterSpec(128, iv)
        )

        val datosDescifrados = cipher.doFinal(contenido)

        return String(
            datosDescifrados,
            Charsets.UTF_8
        )
    }
}
