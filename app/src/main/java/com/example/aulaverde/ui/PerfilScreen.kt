package com.example.aulaverde.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aulaverde.data.Profesor
import com.example.aulaverde.data.RolUsuario
import com.example.aulaverde.ui.theme.*
import java.io.File

@Composable
fun PerfilScreen(
    profesor: Profesor,
    onEditarPerfil: () -> Unit
) {
    val context = LocalContext.current
    val rol = profesor.obtenerRolEnum()

    val fotoFile = remember(profesor.correo) {
        val identificador = profesor.correo.hashCode().toUInt()
        File(context.filesDir, "perfil_$identificador.jpg")
    }

    var fotoVersion by remember(profesor.correo) {
        mutableIntStateOf(0)
    }

    var errorFoto by remember(profesor.correo) {
        mutableStateOf<String?>(null)
    }

    val fotoBitmap = remember(fotoFile.absolutePath, fotoVersion) {
        try {
            if (fotoFile.exists()) {

                val opciones = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }

                BitmapFactory.decodeFile(
                    fotoFile.absolutePath,
                    opciones
                )

                var escala = 1

                while (
                    maxOf(opciones.outWidth, opciones.outHeight) /
                    escala > 512
                ) {
                    escala *= 2
                }

                BitmapFactory.decodeFile(
                    fotoFile.absolutePath,
                    BitmapFactory.Options().apply {
                        inSampleSize = escala
                    }
                )?.asImageBitmap()

            } else null

        } catch (e: Exception) {
            null
        }
    }

    val selectorFoto = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->

        uri?.let {
            try {
                context.contentResolver.openInputStream(it)
                    ?.use { entrada ->
                        fotoFile.outputStream().use { salida ->
                            entrada.copyTo(salida)
                        }
                    } ?: throw IllegalStateException()

                fotoVersion++
                errorFoto = null

            } catch (e: Exception) {
                errorFoto = "No se pudo guardar la fotografía"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FondoPrincipal)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {

        Text(
            "Mi perfil",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = VerdeInstitucional
        )

        Text(
            "Conoce y administra tu información personal.",
            color = TextoSecundario,
            fontSize = 14.sp
        )

        // ENCABEZADO DEL PERFIL

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = VerdeInstitucional
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                Box(
                    modifier = Modifier.size(132.dp),
                    contentAlignment = Alignment.Center
                ) {

                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .clip(CircleShape)
                            .background(VerdeMenta)
                            .border(3.dp, DoradoSuave, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {

                        if (fotoBitmap != null) {
                            Image(
                                bitmap = fotoBitmap,
                                contentDescription = "Foto de perfil",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text(
                                text = profesor.nombre
                                    .trim()
                                    .take(1)
                                    .uppercase(),
                                fontSize = 48.sp,
                                fontWeight = FontWeight.Bold,
                                color = VerdeInstitucional
                            )
                        }
                    }

                    SmallFloatingActionButton(
                        onClick = {
                            selectorFoto.launch("image/*")
                        },
                        modifier = Modifier.align(
                            Alignment.BottomEnd
                        ),
                        shape = CircleShape,
                        containerColor = DoradoSuave,
                        contentColor = VerdeInstitucional
                    ) {
                        Icon(
                            Icons.Default.PhotoCamera,
                            contentDescription = "Cambiar fotografía"
                        )
                    }
                }

                Text(
                    profesor.nombre,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    color = Blanco,
                    textAlign = TextAlign.Center
                )

                InsigniaRolPerfil(rol)

                Text(
                    "Comunidad académica AulaVerde",
                    color = VerdeMenta,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        errorFoto?.let {
            MensajeAuth(it)
        }

        // INFORMACIÓN PERSONAL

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
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {

                Text(
                    "Información personal",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = VerdeInstitucional
                )

                DatoPerfil(
                    icono = Icons.Default.Person,
                    titulo = "Nombre completo",
                    valor = profesor.nombre,
                    fondo = VerdeMenta,
                    colorIcono = VerdeInstitucional
                )

                HorizontalDivider(color = FondoPrincipal)

                DatoPerfil(
                    icono = Icons.Default.Email,
                    titulo = "Correo electrónico",
                    valor = profesor.correo,
                    fondo = AzulClaro,
                    colorIcono = AzulSuave
                )

                HorizontalDivider(color = FondoPrincipal)

                DatoPerfil(
                    icono = Icons.Default.Security,
                    titulo = "Rol institucional",
                    valor = rol.etiqueta,
                    fondo = DoradoClaro,
                    colorIcono = VerdeInstitucional
                )
            }
        }

        Button(
            onClick = onEditarPerfil,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = VerdeInstitucional,
                contentColor = Blanco
            )
        ) {
            Icon(
                Icons.Default.Edit,
                contentDescription = null
            )

            Spacer(Modifier.width(10.dp))

            Text(
                "Editar mi perfil",
                fontWeight = FontWeight.SemiBold
            )
        }

        // CONSEJO DE SEGURIDAD

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = DoradoClaro
            )
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                Icon(
                    Icons.Default.Lock,
                    contentDescription = null,
                    tint = VerdeInstitucional,
                    modifier = Modifier.size(30.dp)
                )

                Column {
                    Text(
                        "Seguridad de tu cuenta",
                        fontWeight = FontWeight.Bold,
                        color = VerdeInstitucional
                    )

                    Text(
                        "Mantén tus datos actualizados y no compartas tu contraseña.",
                        fontSize = 12.sp,
                        color = TextoSecundario
                    )
                }
            }
        }

        PieAuth()
    }
}

@Composable
fun InsigniaRolPerfil(rol: RolUsuario) {

    val fondo = when (rol) {
        RolUsuario.ESTUDIANTE -> AzulClaro
        RolUsuario.DOCENTE -> VerdeMenta
        RolUsuario.INSTRUCTOR -> DoradoClaro
        else -> VerdeMenta
    }

    val icono = when (rol) {
        RolUsuario.ESTUDIANTE -> Icons.Default.School
        RolUsuario.DOCENTE -> Icons.Default.MenuBook
        RolUsuario.INSTRUCTOR -> Icons.Default.Security
        else -> Icons.Default.Person
    }

    Surface(
        color = fondo,
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = 16.dp,
                vertical = 8.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            Icon(
                icono,
                contentDescription = null,
                tint = VerdeInstitucional,
                modifier = Modifier.size(20.dp)
            )

            Text(
                rol.etiqueta,
                color = VerdeInstitucional,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun DatoPerfil(
    icono: ImageVector,
    titulo: String,
    valor: String,
    fondo: Color,
    colorIcono: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {

        Box(
            modifier = Modifier
                .size(46.dp)
                .background(fondo, RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icono,
                contentDescription = null,
                tint = colorIcono
            )
        }

        Column(Modifier.weight(1f)) {

            Text(
                titulo,
                fontSize = 12.sp,
                color = TextoSecundario
            )

            Text(
                valor,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextoPrincipal
            )
        }
    }
}