package com.example.aulaverde.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aulaverde.api.RetrofitClient
import com.example.aulaverde.data.RolUsuario
import com.example.aulaverde.notifications.NotificacionHelper
import com.example.aulaverde.ui.theme.*
import com.example.aulaverde.viewmodel.AuthViewModel

@Composable
fun RegistroScreen(
    onVolverClick: () -> Unit,
    viewModel: AuthViewModel
) {
    val context = LocalContext.current
    val cargando = viewModel.registrando

    LaunchedEffect(Unit) {
        RetrofitClient.activarServidor()
    }

    BackHandler(enabled = cargando) {}

    // NOTIFICACIONES

    val permisoNotificaciones =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { permitido ->
            if (permitido) {
                NotificacionHelper.mostrarBienvenida(context)
            }
        }

    LaunchedEffect(viewModel.mensajeRegistro) {
        if (
            viewModel.mensajeRegistro ==
            "Usuario registrado correctamente"
        ) {
            if (Build.VERSION.SDK_INT >=
                Build.VERSION_CODES.TIRAMISU
            ) {
                permisoNotificaciones.launch(
                    Manifest.permission.POST_NOTIFICATIONS
                )
            } else {
                NotificacionHelper.mostrarBienvenida(context)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FondoPrincipal)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {

        EncabezadoAuth(
            titulo = "Crea tu cuenta",
            descripcion = "Comienza tu experiencia en AulaVerde."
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
                Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {

                Text(
                    "Datos personales",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = VerdeInstitucional
                )

                CampoAuth(
                    valor = viewModel.nombre,
                    onCambio = viewModel::cambiarNombre,
                    etiqueta = "Nombre",
                    icono = Icons.Default.Person,
                    error = viewModel.errorNombre,
                    habilitado = !cargando
                )

                CampoAuth(
                    valor = viewModel.apellido,
                    onCambio = viewModel::cambiarApellido,
                    etiqueta = "Apellido",
                    icono = Icons.Default.Person,
                    error = viewModel.errorApellido,
                    habilitado = !cargando
                )

                CampoAuth(
                    valor = viewModel.correo,
                    onCambio = viewModel::cambiarCorreo,
                    etiqueta = "Correo electrónico",
                    icono = Icons.Default.Email,
                    error = viewModel.errorCorreo,
                    tipoTeclado = KeyboardType.Email,
                    habilitado = !cargando
                )

                HorizontalDivider(color = BordeSuave)

                Text(
                    "Seguridad de tu cuenta",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = VerdeInstitucional
                )

                CampoAuth(
                    valor = viewModel.contrasena,
                    onCambio = viewModel::cambiarContrasena,
                    etiqueta = "Contraseña",
                    icono = Icons.Default.Lock,
                    error = viewModel.errorContrasena,
                    esContrasena = true,
                    habilitado = !cargando
                )

                CampoAuth(
                    valor = viewModel.confirmarContrasena,
                    onCambio = viewModel::cambiarConfirmacion,
                    etiqueta = "Confirmar contraseña",
                    icono = Icons.Default.Lock,
                    error = viewModel.errorConfirmacion,
                    esContrasena = true,
                    habilitado = !cargando
                )

                HorizontalDivider(color = BordeSuave)

                Text(
                    "Selecciona tu rol",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = VerdeInstitucional
                )

                SelectorRolAuth(viewModel)

                if (
                    viewModel.rolSeleccionado !=
                    RolUsuario.ESTUDIANTE
                ) {
                    CampoAuth(
                        valor = viewModel.codigoAutorizacion,
                        onCambio = viewModel::cambiarCodigoAutorizacion,
                        etiqueta = "Código de autorización",
                        icono = Icons.Default.VpnKey,
                        error = viewModel.errorCodigoAutorizacion,
                        ayuda = "Código proporcionado por la institución",
                        esContrasena = true,
                        habilitado = !cargando
                    )
                }

                BotonAuth(
                    titulo = "Crear cuenta",
                    cargando = cargando,
                    tituloCarga = "Creando tu cuenta...",
                    onClick = viewModel::registrarProfesor
                )

                AvisoConexionAuth(cargando)

                viewModel.mensajeRegistro?.let { mensaje ->

                    val exitoso =
                        mensaje == "Usuario registrado correctamente"

                    val mensajeVisible = when (mensaje) {

                        "Error de conexión" ->
                            "No pudimos confirmar el registro. " +
                                    "Comprueba tu conexión e intenta iniciar " +
                                    "sesión antes de registrarte nuevamente."

                        "Servicio no disponible",
                        "Error: 502",
                        "Error: 504" ->
                            "El servidor no está disponible temporalmente. " +
                                    "Inténtalo nuevamente en unos momentos."

                        else -> mensaje
                    }

                    MensajeAuth(
                        mensaje = mensajeVisible,
                        exitoso = exitoso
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

@Composable
private fun SelectorRolAuth(viewModel: AuthViewModel) {

    val roles = listOf(
        RolUsuario.ESTUDIANTE,
        RolUsuario.DOCENTE,
        RolUsuario.INSTRUCTOR
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        roles.forEach { rol ->

            val seleccionado =
                viewModel.rolSeleccionado == rol

            val titulo = when (rol) {
                RolUsuario.ESTUDIANTE -> "Estudiante"
                RolUsuario.DOCENTE -> "Docente"
                RolUsuario.INSTRUCTOR -> "Instructor"
                else -> rol.name
            }

            val descripcion = when (rol) {
                RolUsuario.ESTUDIANTE ->
                    "Consulta tus cursos y calificaciones"

                RolUsuario.DOCENTE ->
                    "Gestiona cursos y evaluaciones"

                RolUsuario.INSTRUCTOR ->
                    "Administra la formación académica"

                else -> ""
            }

            val icono = when (rol) {
                RolUsuario.ESTUDIANTE -> Icons.Default.School
                RolUsuario.DOCENTE -> Icons.Default.MenuBook
                RolUsuario.INSTRUCTOR -> Icons.Default.Security
                else -> Icons.Default.Person
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (seleccionado)
                        VerdeMenta
                    else
                        FondoPrincipal
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = seleccionado,
                            enabled = !viewModel.registrando,
                            role = Role.RadioButton,
                            onClick = {
                                viewModel.cambiarRol(rol)
                            }
                        )
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        icono,
                        contentDescription = null,
                        tint = VerdeInstitucional,
                        modifier = Modifier.size(28.dp)
                    )

                    Column(Modifier.weight(1f)) {
                        Text(
                            titulo,
                            fontWeight = FontWeight.Bold,
                            color = VerdeInstitucional
                        )

                        Text(
                            descripcion,
                            fontSize = 11.sp,
                            color = TextoSecundario
                        )
                    }

                    RadioButton(
                        selected = seleccionado,
                        onClick = null,
                        enabled = !viewModel.registrando,
                        colors = RadioButtonDefaults.colors(
                            selectedColor = VerdeInstitucional
                        )
                    )
                }
            }
        }
    }
}