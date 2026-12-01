package com.example.aulaverde.ui

import android.view.HapticFeedbackConstants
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aulaverde.data.Profesor
import com.example.aulaverde.data.RolUsuario
import com.example.aulaverde.ui.theme.*
import com.example.aulaverde.viewmodel.AuthViewModel

@Composable
fun EditarPerfilScreen(
    profesor: Profesor,
    viewModel: AuthViewModel,
    onGuardarClick: (String, String, () -> Unit) -> Unit,
    onVolverClick: () -> Unit
) {

    val usuario = viewModel.usuarioAutenticado ?: return
    val view = LocalView.current
    val cargando = viewModel.guardandoPerfil

    var nombre by remember(usuario.id) {
        mutableStateOf(usuario.nombre)
    }

    var apellido by remember(usuario.id) {
        mutableStateOf(usuario.apellido)
    }

    var mostrarConfirmacion by remember {
        mutableStateOf(false)
    }

    var mensajeRol by remember {
        mutableStateOf<String?>(null)
    }

    var operacion by remember {
        mutableStateOf("Guardando cambios...")
    }

    val rolActual = profesor.obtenerRolEnum()

    val nuevoRol =
        if (rolActual == RolUsuario.DOCENTE)
            RolUsuario.INSTRUCTOR
        else
            RolUsuario.DOCENTE

    BackHandler(enabled = cargando) {}

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FondoPrincipal)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {

        // ENCABEZADO

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = VerdeInstitucional
            )
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {

                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .background(
                            VerdeOscuro,
                            RoundedCornerShape(16.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.ManageAccounts,
                        contentDescription = null,
                        tint = DoradoSuave,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Column(Modifier.weight(1f)) {

                    Text(
                        "Editar perfil",
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        color = Blanco
                    )

                    Text(
                        "Actualiza tu información personal.",
                        fontSize = 12.sp,
                        color = VerdeMenta
                    )
                }
            }
        }

        // DATOS PERSONALES

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = Blanco
            ),
            elevation = CardDefaults.cardElevation(2.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                Text(
                    "Datos personales",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = VerdeInstitucional
                )

                CampoAuth(
                    valor = nombre,
                    onCambio = {
                        nombre = it
                        mensajeRol = null
                        viewModel.limpiarErrorEditarPerfil()
                    },
                    etiqueta = "Nombre",
                    icono = Icons.Default.Person,
                    habilitado = !cargando
                )

                CampoAuth(
                    valor = apellido,
                    onCambio = {
                        apellido = it
                        mensajeRol = null
                        viewModel.limpiarErrorEditarPerfil()
                    },
                    etiqueta = "Apellido",
                    icono = Icons.Default.Person,
                    habilitado = !cargando
                )

                OutlinedTextField(
                    value = usuario.correo,
                    onValueChange = {},
                    label = {
                        Text("Correo electrónico")
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Email,
                            contentDescription = null
                        )
                    },
                    trailingIcon = {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = "Solo lectura"
                        )
                    },
                    supportingText = {
                        Text("El correo no se puede modificar")
                    },
                    readOnly = true,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = FondoPrincipal,
                        unfocusedContainerColor = FondoPrincipal,
                        focusedBorderColor = BordeSuave,
                        unfocusedBorderColor = BordeSuave
                    )
                )

                BotonAuth(
                    titulo = "Guardar cambios",
                    cargando = cargando,
                    tituloCarga = operacion,
                    onClick = {

                        mensajeRol = null
                        operacion = "Guardando cambios..."

                        onGuardarClick(nombre, apellido) {
                            view.performHapticFeedback(
                                HapticFeedbackConstants.VIRTUAL_KEY
                            )
                        }
                    }
                )
            }
        }

        // ROL INSTITUCIONAL

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = Blanco
            ),
            elevation = CardDefaults.cardElevation(2.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {

                Text(
                    "Rol institucional",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = VerdeInstitucional
                )

                Text(
                    "Tu rol actual",
                    fontSize = 13.sp,
                    color = TextoSecundario
                )

                InsigniaRolPerfil(rolActual)

                if (profesor.esDocenteOInstructor()) {

                    Text(
                        "Puedes cambiar entre los roles de docente e instructor.",
                        fontSize = 13.sp,
                        color = TextoSecundario
                    )

                    OutlinedButton(
                        onClick = {
                            mostrarConfirmacion = true
                        },
                        enabled = !cargando,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = VerdeInstitucional
                        )
                    ) {

                        Icon(
                            Icons.Default.SwapHoriz,
                            contentDescription = null
                        )

                        Spacer(Modifier.width(8.dp))

                        Text("Cambiar a ${nuevoRol.etiqueta}")
                    }

                } else {

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            tint = TextoSecundario,
                            modifier = Modifier.size(18.dp)
                        )

                        Text(
                            "El rol de estudiante no se puede modificar.",
                            fontSize = 12.sp,
                            color = TextoSecundario
                        )
                    }
                }
            }
        }

        AvisoConexionAuth(cargando)

        viewModel.errorEditarPerfil?.let {
            MensajeAuth(it)
        }

        mensajeRol?.let {
            MensajeAuth(
                mensaje = it,
                exitoso = true
            )
        }

        TextButton(
            onClick = onVolverClick,
            enabled = !cargando,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                Icons.Default.ArrowBack,
                contentDescription = null
            )

            Spacer(Modifier.width(8.dp))

            Text("Volver al perfil")
        }

        PieAuth()
    }

    // CONFIRMACIÓN DEL CAMBIO DE ROL

    if (mostrarConfirmacion) {

        AlertDialog(
            onDismissRequest = {
                mostrarConfirmacion = false
            },
            containerColor = Blanco,
            shape = RoundedCornerShape(24.dp),

            icon = {
                Icon(
                    Icons.Default.SwapHoriz,
                    contentDescription = null,
                    tint = VerdeInstitucional,
                    modifier = Modifier.size(38.dp)
                )
            },

            title = {
                Text(
                    "Cambiar rol",
                    color = VerdeInstitucional,
                    fontWeight = FontWeight.Bold
                )
            },

            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    Text(
                        "¿Estás seguro de cambiar tu rol institucional?"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {

                        Text(
                            rolActual.etiqueta,
                            color = TextoSecundario
                        )

                        Icon(
                            Icons.Default.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.padding(horizontal = 10.dp),
                            tint = VerdeInstitucional
                        )

                        Text(
                            nuevoRol.etiqueta,
                            color = VerdeInstitucional,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },

            confirmButton = {
                Button(
                    onClick = {

                        mostrarConfirmacion = false
                        mensajeRol = null
                        operacion = "Actualizando rol..."

                        viewModel.cambiarRolPerfil(nuevoRol) {

                            mensajeRol =
                                "Rol actualizado correctamente"

                            view.performHapticFeedback(
                                HapticFeedbackConstants.VIRTUAL_KEY
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VerdeInstitucional
                    )
                ) {
                    Text("Confirmar")
                }
            },

            dismissButton = {
                TextButton(
                    onClick = {
                        mostrarConfirmacion = false
                    }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
}