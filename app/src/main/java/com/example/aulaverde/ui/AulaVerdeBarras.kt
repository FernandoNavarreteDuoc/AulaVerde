package com.example.aulaverde.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aulaverde.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AulaVerdeTopBar(
    rolUsuario: String = "",
    onPerfilClick: () -> Unit,
    onCerrarSesion: () -> Unit,
    isConnected: Boolean = true,
    cursosPendientes: Int = 0,
    cursosEnRevision: Int = 0
) {

    var mostrarEstado by remember {
        mutableStateOf(false)
    }

    val mostrarIndicador =
        !isConnected || cursosPendientes > 0

    val colorEstado = when {

        cursosEnRevision > 0 ->
            Color(0xFFFFB74D)

        !isConnected ->
            Color(0xFFFFD54F)

        else ->
            Color(0xFF90CAF9)
    }

    val iconoEstado = when {

        cursosEnRevision > 0 ->
            Icons.Default.Warning

        !isConnected ->
            Icons.Default.WifiOff

        else ->
            Icons.Default.Sync
    }

    Column {

        TopAppBar(

            title = {

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(
                                VerdeEsmeralda,
                                RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {

                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = "AulaVerde",
                            tint = DoradoSuave,
                            modifier = Modifier.size(25.dp)
                        )
                    }

                    Column {

                        Text(
                            text = "AulaVerde",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = Blanco,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = rolUsuario.ifBlank {
                                "Formación académica"
                            },
                            fontSize = 11.sp,
                            color = VerdeMenta,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },

            actions = {

                // INDICADOR DE CONEXIÓN Y SINCRONIZACIÓN

                if (mostrarIndicador) {

                    IconButton(
                        onClick = {
                            mostrarEstado = true
                        }
                    ) {

                        BadgedBox(

                            badge = {

                                if (cursosPendientes > 0) {

                                    Badge(
                                        containerColor = colorEstado,
                                        contentColor = VerdeInstitucional
                                    ) {

                                        Text(
                                            text = if (
                                                cursosPendientes > 99
                                            ) {
                                                "99+"
                                            } else {
                                                cursosPendientes.toString()
                                            },
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        ) {

                            Icon(
                                imageVector = iconoEstado,
                                contentDescription =
                                    "Estado de conexión y sincronización",
                                tint = colorEstado,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                // PERFIL

                IconButton(
                    onClick = onPerfilClick
                ) {

                    Icon(
                        imageVector = Icons.Default.AccountCircle,
                        contentDescription = "Mi perfil",
                        tint = Blanco,
                        modifier = Modifier.size(27.dp)
                    )
                }

                // CERRAR SESIÓN

                IconButton(
                    onClick = onCerrarSesion
                ) {

                    Icon(
                        imageVector = Icons.Default.Logout,
                        contentDescription = "Cerrar sesión",
                        tint = DoradoSuave,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(
                    Modifier.width(4.dp)
                )
            },

            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = VerdeInstitucional
            )
        )

        // DETALLE INSTITUCIONAL DORADO

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(DoradoSuave)
        )
    }

    // DIÁLOGO DE ESTADO

    if (mostrarEstado) {

        AlertDialog(

            onDismissRequest = {
                mostrarEstado = false
            },

            icon = {

                Icon(
                    imageVector = iconoEstado,
                    contentDescription = null,
                    tint = VerdeInstitucional,
                    modifier = Modifier.size(32.dp)
                )
            },

            title = {

                Text(
                    text = "Estado de AulaVerde",
                    fontWeight = FontWeight.Bold
                )
            },

            text = {

                Column(
                    verticalArrangement =
                        Arrangement.spacedBy(16.dp)
                ) {

                    // ESTADO DE INTERNET

                    Row(
                        verticalAlignment =
                            Alignment.CenterVertically,
                        horizontalArrangement =
                            Arrangement.spacedBy(12.dp)
                    ) {

                        Icon(
                            imageVector = if (isConnected) {
                                Icons.Default.Wifi
                            } else {
                                Icons.Default.WifiOff
                            },
                            contentDescription = null,
                            tint = if (isConnected) {
                                VerdeEsmeralda
                            } else {
                                Color(0xFFD68910)
                            }
                        )

                        Column {

                            Text(
                                text = if (isConnected) {
                                    "Conectado a Internet"
                                } else {
                                    "Sin conexión a Internet"
                                },
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                text = if (isConnected) {
                                    "El dispositivo tiene acceso a Internet."
                                } else {
                                    "Puedes utilizar las funciones disponibles sin conexión."
                                },
                                fontSize = 13.sp
                            )
                        }
                    }

                    HorizontalDivider()

                    // ESTADO DE SINCRONIZACIÓN

                    Row(
                        verticalAlignment =
                            Alignment.CenterVertically,
                        horizontalArrangement =
                            Arrangement.spacedBy(12.dp)
                    ) {

                        Icon(
                            imageVector = if (
                                cursosPendientes == 0
                            ) {
                                Icons.Default.CheckCircle
                            } else {
                                Icons.Default.Sync
                            },
                            contentDescription = null,
                            tint = if (
                                cursosPendientes == 0
                            ) {
                                VerdeEsmeralda
                            } else {
                                Color(0xFF1565C0)
                            }
                        )

                        Column {

                            Text(
                                text = if (
                                    cursosPendientes == 0
                                ) {
                                    "Sin cursos pendientes"
                                } else {
                                    "Cursos pendientes: $cursosPendientes"
                                },
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                text = when {

                                    cursosPendientes == 0 ->
                                        "No hay cambios locales de cursos pendientes de envío."

                                    cursosEnRevision > 0 ->
                                        "Hay operaciones pendientes de confirmación."

                                    !isConnected ->
                                        "Se sincronizarán al recuperar Internet."

                                    else ->
                                        "Esperando sincronización con el servidor."
                                },
                                fontSize = 13.sp
                            )
                        }
                    }

                    // OPERACIONES PENDIENTES DE CONFIRMACIÓN

                    if (cursosEnRevision > 0) {

                        HorizontalDivider()

                        Row(
                            verticalAlignment =
                                Alignment.CenterVertically,
                            horizontalArrangement =
                                Arrangement.spacedBy(12.dp)
                        ) {

                            Icon(
                                imageVector =
                                    Icons.Default.Warning,
                                contentDescription = null,
                                tint = Color(0xFFD68910)
                            )

                            Column {

                                Text(
                                    text = "Pendientes de confirmación: $cursosEnRevision",
                                    fontWeight = FontWeight.Bold
                                )

                                Text(
                                    text = "El envío está en curso o su resultado todavía no ha sido confirmado por el servidor.",
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            },

            confirmButton = {

                TextButton(
                    onClick = {
                        mostrarEstado = false
                    }
                ) {

                    Text(
                        text = "Entendido",
                        color = VerdeInstitucional,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }
}

// BARRA DE NAVEGACIÓN INFERIOR

@Composable
fun AulaVerdeBottomBar(
    pantallaActual: String,
    esDocenteOInstructor: Boolean,
    onInicioClick: () -> Unit,
    onAcademicoClick: () -> Unit,
    onDocumentosClick: () -> Unit,
    onPerfilClick: () -> Unit
) {

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Blanco,
        shape = RoundedCornerShape(
            topStart = 22.dp,
            topEnd = 22.dp
        ),
        shadowElevation = 8.dp
    ) {

        NavigationBar(
            containerColor = Color.Transparent,
            tonalElevation = 0.dp
        ) {

            ItemNavegacion(
                seleccionado = pantallaActual == "home",
                icono = Icons.Default.Home,
                titulo = "Inicio",
                onClick = onInicioClick
            )

            ItemNavegacion(
                seleccionado = pantallaActual == "academico",
                icono = Icons.Default.School,
                titulo = if (esDocenteOInstructor) {
                    "Académico"
                } else {
                    "Mis notas"
                },
                onClick = onAcademicoClick
            )

            ItemNavegacion(
                seleccionado = pantallaActual == "documentos",
                icono = Icons.Default.FolderOpen,
                titulo = "Documentos",
                onClick = onDocumentosClick
            )

            ItemNavegacion(
                seleccionado =
                    pantallaActual == "perfil" ||
                            pantallaActual == "editarPerfil",
                icono = Icons.Default.Person,
                titulo = "Perfil",
                onClick = onPerfilClick
            )
        }
    }
}

// COMPONENTE REUTILIZABLE DE NAVEGACIÓN

@Composable
private fun RowScope.ItemNavegacion(
    seleccionado: Boolean,
    icono: ImageVector,
    titulo: String,
    onClick: () -> Unit
) {

    NavigationBarItem(
        selected = seleccionado,
        onClick = onClick,

        icon = {

            Icon(
                imageVector = icono,
                contentDescription = titulo,
                modifier = Modifier.size(25.dp)
            )
        },

        label = {

            Text(
                text = titulo,
                fontSize = 11.sp,
                fontWeight = if (seleccionado) {
                    FontWeight.Bold
                } else {
                    FontWeight.Medium
                },
                maxLines = 1
            )
        },

        alwaysShowLabel = true,

        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = VerdeInstitucional,
            selectedTextColor = VerdeInstitucional,
            unselectedIconColor = TextoSecundario,
            unselectedTextColor = TextoSecundario,
            indicatorColor = VerdeMenta
        )
    )
}