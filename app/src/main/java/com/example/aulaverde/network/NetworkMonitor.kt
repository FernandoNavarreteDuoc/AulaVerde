package com.example.aulaverde.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class NetworkMonitor(context: Context) {

    private val connectivityManager =
        context.applicationContext.getSystemService(
            Context.CONNECTIVITY_SERVICE
        ) as ConnectivityManager

    private val _isConnected =
        MutableStateFlow(comprobarConexion())

    val isConnected: StateFlow<Boolean> =
        _isConnected.asStateFlow()

    private var monitoreando = false

    private var redActual: Network? = null

    // Validar las capacidades de la red

    private fun tieneInternet(
        capacidades: NetworkCapabilities
    ): Boolean {

        return capacidades.hasCapability(
            NetworkCapabilities.NET_CAPABILITY_INTERNET
        ) && capacidades.hasCapability(
            NetworkCapabilities.NET_CAPABILITY_VALIDATED
        )
    }

    // Comprobar la conexión actual

    fun comprobarConexion(): Boolean {

        val red = connectivityManager.activeNetwork
            ?: return false

        val capacidades =
            connectivityManager.getNetworkCapabilities(red)
                ?: return false

        return tieneInternet(capacidades)
    }

    // Escuchar cambios de conexión

    private val networkCallback =
        object : ConnectivityManager.NetworkCallback() {

            override fun onAvailable(network: Network) {

                redActual = network

                // Esperar la validación de la red
                _isConnected.value = false
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {

                if (network == redActual) {

                    _isConnected.value =
                        tieneInternet(networkCapabilities)
                }
            }

            override fun onLost(network: Network) {

                if (network == redActual) {

                    redActual = null

                    _isConnected.value = false
                }
            }
        }

    // Iniciar monitoreo

    fun iniciarMonitoreo() {

        if (monitoreando) return

        _isConnected.value = comprobarConexion()

        connectivityManager.registerDefaultNetworkCallback(
            networkCallback
        )

        monitoreando = true
    }

    // Detener monitoreo

    fun detenerMonitoreo() {

        if (!monitoreando) return

        connectivityManager.unregisterNetworkCallback(
            networkCallback
        )

        monitoreando = false

        redActual = null
    }
}
