package com.example.aulaverde.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.aulaverde.network.NetworkMonitor
import kotlinx.coroutines.flow.StateFlow

class NetworkViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val networkMonitor =
        NetworkMonitor(application)

    val isConnected: StateFlow<Boolean> =
        networkMonitor.isConnected

    init {

        networkMonitor.iniciarMonitoreo()
    }

    fun comprobarConexion(): Boolean {

        return networkMonitor.comprobarConexion()
    }

    override fun onCleared() {

        networkMonitor.detenerMonitoreo()

        super.onCleared()
    }
}
