package com.example.aulaverde.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.aulaverde.api.RetrofitClient
import com.example.aulaverde.ui.theme.*
import com.example.aulaverde.viewmodel.AuthViewModel

@Composable
fun LoginScreen(
    onVolverClick: () -> Unit,
    onRegistroClick: () -> Unit,
    viewModel: AuthViewModel
) {
    val cargando = viewModel.iniciandoSesion

    LaunchedEffect(Unit) {
        RetrofitClient.activarServidor()
    }

    BackHandler(enabled = cargando) {}

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FondoPrincipal)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {

        Spacer(Modifier.height(12.dp))

        EncabezadoAuth(
            titulo = "¡Bienvenido de nuevo!",
            descripcion = "Ingresa a tu espacio académico."
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = Blanco
            ),
            elevation = CardDefaults.cardElevation(3.dp)
        ) {
            Column(
                Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                CampoAuth(
                    valor = viewModel.correoLogin,
                    onCambio = viewModel::cambiarCorreoLogin,
                    etiqueta = "Correo electrónico",
                    icono = Icons.Default.Email,
                    tipoTeclado = KeyboardType.Email,
                    habilitado = !cargando
                )

                CampoAuth(
                    valor = viewModel.contrasenaLogin,
                    onCambio = viewModel::cambiarContrasenaLogin,
                    etiqueta = "Contraseña",
                    icono = Icons.Default.Lock,
                    esContrasena = true,
                    habilitado = !cargando
                )

                BotonAuth(
                    titulo = "Iniciar sesión",
                    cargando = cargando,
                    tituloCarga = "Iniciando sesión...",
                    onClick = viewModel::iniciarSesion
                )

                AvisoConexionAuth(cargando)

                viewModel.errorLogin?.let { error ->

                    val mensaje = when (error) {
                        "No se pudo conectar con el servidor" ->
                            "No pudimos conectar con el servidor. " +
                                    "Comprueba tu conexión e inténtalo nuevamente."

                        "Error: 503", "Error: 502", "Error: 504" ->
                            "El servidor no está disponible temporalmente. " +
                                    "Espera un momento e inténtalo nuevamente."

                        else -> error
                    }

                    MensajeAuth(mensaje)
                }

                HorizontalDivider(color = BordeSuave)

                TextButton(
                    onClick = onRegistroClick,
                    enabled = !cargando,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "¿No tienes cuenta? Regístrate",
                        color = if (cargando)
                            TextoSecundario
                        else
                            VerdeInstitucional
                    )
                }
            }
        }

        TextButton(
            onClick = onVolverClick,
            enabled = !cargando
        ) {
            Icon(
                Icons.Default.ArrowBack,
                contentDescription = null
            )

            Spacer(Modifier.width(8.dp))

            Text("Volver a bienvenida")
        }

        PieAuth()
    }
}