package com.example.aulaverde.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aulaverde.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun EncabezadoAuth(
    titulo: String,
    descripcion: String
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(82.dp)
                .background(
                    VerdeInstitucional,
                    RoundedCornerShape(24.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.School,
                contentDescription = "AulaVerde",
                tint = DoradoSuave,
                modifier = Modifier.size(48.dp)
            )
        }

        Text(
            "AulaVerde",
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = VerdeInstitucional
        )

        Text(
            "Formación, compromiso y excelencia",
            fontSize = 12.sp,
            color = TextoSecundario,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(12.dp))

        Text(
            titulo,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = VerdeInstitucional,
            textAlign = TextAlign.Center
        )

        Text(
            descripcion,
            fontSize = 14.sp,
            color = TextoSecundario,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun CampoAuth(
    valor: String,
    onCambio: (String) -> Unit,
    etiqueta: String,
    icono: ImageVector,
    error: String? = null,
    ayuda: String? = null,
    esContrasena: Boolean = false,
    habilitado: Boolean = true,
    tipoTeclado: KeyboardType = KeyboardType.Text
) {
    var mostrar by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        enabled = habilitado,
        singleLine = true,
        isError = error != null,

        leadingIcon = {
            Icon(
                icono,
                contentDescription = null,
                tint = VerdeInstitucional
            )
        },

        trailingIcon = if (esContrasena) {
            {
                IconButton(
                    onClick = { mostrar = !mostrar },
                    enabled = habilitado
                ) {
                    Icon(
                        if (mostrar)
                            Icons.Default.VisibilityOff
                        else
                            Icons.Default.Visibility,
                        contentDescription = if (mostrar)
                            "Ocultar contraseña"
                        else
                            "Mostrar contraseña"
                    )
                }
            }
        } else null,

        visualTransformation =
            if (esContrasena && !mostrar)
                PasswordVisualTransformation()
            else
                VisualTransformation.None,

        keyboardOptions = KeyboardOptions(
            keyboardType = if (esContrasena)
                KeyboardType.Password
            else
                tipoTeclado
        ),

        supportingText = if (error != null || ayuda != null) {
            { Text(error ?: ayuda.orEmpty()) }
        } else null,

        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),

        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Blanco,
            unfocusedContainerColor = Blanco,
            focusedBorderColor = VerdeInstitucional,
            unfocusedBorderColor = BordeSuave,
            focusedLabelColor = VerdeInstitucional,
            cursorColor = VerdeInstitucional
        )
    )
}

@Composable
fun BotonAuth(
    titulo: String,
    cargando: Boolean,
    tituloCarga: String,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = !cargando,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = VerdeInstitucional,
            contentColor = Blanco,
            disabledContainerColor = VerdeMenta,
            disabledContentColor = VerdeInstitucional
        )
    ) {
        if (cargando) {
            CircularProgressIndicator(
                modifier = Modifier.size(21.dp),
                color = VerdeInstitucional,
                strokeWidth = 2.dp
            )

            Spacer(Modifier.width(10.dp))
        }

        Text(
            if (cargando) tituloCarga else titulo,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp
        )
    }
}

@Composable
fun AvisoConexionAuth(cargando: Boolean) {

    var mostrarAviso by remember(cargando) {
        mutableStateOf(false)
    }

    LaunchedEffect(cargando) {
        if (cargando) {
            delay(5000)
            mostrarAviso = true
        }
    }

    AnimatedVisibility(
        visible = cargando && mostrarAviso
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = DoradoClaro,
                contentColor = TextoPrincipal
            )
        ) {
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.Schedule,
                        contentDescription = null,
                        tint = VerdeInstitucional
                    )

                    Text(
                        "La conexión puede tardar",
                        fontWeight = FontWeight.Bold,
                        color = VerdeInstitucional
                    )
                }

                Text(
                    "Si el servidor estuvo inactivo, " +
                            "puede necesitar uno o dos minutos " +
                            "para volver a funcionar.",
                    fontSize = 13.sp
                )

                Text(
                    "Gracias por tu paciencia. " +
                            "No cierres la aplicación.",
                    fontSize = 12.sp,
                    color = TextoSecundario
                )
            }
        }
    }
}

@Composable
fun MensajeAuth(
    mensaje: String,
    exitoso: Boolean = false
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (exitoso)
                VerdeMenta
            else
                RojoClaro
        )
    ) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                if (exitoso)
                    Icons.Default.CheckCircle
                else
                    Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = if (exitoso)
                    VerdeInstitucional
                else
                    RojoSuave
            )

            Text(
                mensaje,
                color = if (exitoso)
                    VerdeInstitucional
                else
                    RojoSuave,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
fun PieAuth() {
    Text(
        "AulaVerde · Formación académica",
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center,
        color = TextoSecundario,
        fontSize = 12.sp
    )
}