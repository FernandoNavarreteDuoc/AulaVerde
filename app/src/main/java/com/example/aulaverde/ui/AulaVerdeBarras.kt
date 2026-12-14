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
    cursosEnRevision: Int = 0,
    rubricasPendientes: Int = 0,
    rubricasEnRevision: Int = 0
) {
    var mostrarEstado by remember { mutableStateOf(false) }

    val totalPendientes = cursosPendientes + rubricasPendientes
    val totalEnRevision = cursosEnRevision + rubricasEnRevision
    val mostrarIndicador = !isConnected || totalPendientes > 0 || totalEnRevision > 0

    val colorEstado = when {
        totalEnRevision > 0 -> Color(0xFFFFB74D)
        !isConnected -> Color(0xFFFFD54F)
        else -> Color(0xFF90CAF9)
    }

    val iconoEstado = when {
        totalEnRevision > 0 -> Icons.Default.Warning
        !isConnected -> Icons.Default.WifiOff
        else -> Icons.Default.Sync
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
                            .background(VerdeEsmeralda, RoundedCornerShape(12.dp)),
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
                            text = rolUsuario.ifBlank { "Formación académica" },
                            fontSize = 11.sp,
                            color = VerdeMenta,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            actions = {
                if (mostrarIndicador) {
                    IconButton(onClick = { mostrarEstado = true }) {
                        BadgedBox(
                            badge = {
                                if (totalPendientes > 0) {
                                    Badge(
                                        containerColor = colorEstado,
                                        contentColor = VerdeInstitucional
                                    ) {
                                        Text(
                                            text = if (totalPendientes > 99) {
                                                "99+"
                                            } else {
                                                totalPendientes.toString()
                                            },
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = iconoEstado,
                                contentDescription = "Estado de conexión y sincronización",
                                tint = colorEstado,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                IconButton(onClick = onPerfilClick) {
                    Icon(
                        imageVector = Icons.Default.AccountCircle,
                        contentDescription = "Mi perfil",
                        tint = Blanco,
                        modifier = Modifier.size(27.dp)
                    )
                }

                IconButton(onClick = onCerrarSesion) {
                    Icon(
                        imageVector = Icons.Default.Logout,
                        contentDescription = "Cerrar sesión",
                        tint = DoradoSuave,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(Modifier.width(4.dp))
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = VerdeInstitucional
            )
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(DoradoSuave)
        )
    }

    // Diálogo de conexión y sincronización

    if (mostrarEstado) {
        AlertDialog(
            onDismissRequest = { mostrarEstado = false },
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
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {

                    ItemEstado(
                        icono = if (isConnected) {
                            Icons.Default.Wifi
                        } else {
                            Icons.Default.WifiOff
                        },
                        color = if (isConnected) {
                            VerdeEsmeralda
                        } else {
                            Color(0xFFD68910)
                        },
                        titulo = if (isConnected) {
                            "Conectado a Internet"
                        } else {
                            "Sin conexión a Internet"
                        },
                        descripcion = if (isConnected) {
                            "El dispositivo tiene acceso a Internet."
                        } else {
                            "Puedes utilizar las funciones disponibles sin conexión."
                        }
                    )

                    HorizontalDivider()

                    ItemEstado(
                        icono = if (totalPendientes == 0) {
                            Icons.Default.CheckCircle
                        } else {
                            Icons.Default.Sync
                        },
                        color = if (totalPendientes == 0) {
                            VerdeEsmeralda
                        } else {
                            Color(0xFF1565C0)
                        },
                        titulo = if (totalPendientes == 0) {
                            "Sin cambios pendientes"
                        } else {
                            "Cambios pendientes: $totalPendientes"
                        },
                        descripcion = when {
                            totalPendientes == 0 ->
                                "No hay cambios locales pendientes de envío."

                            totalEnRevision > 0 ->
                                "Hay operaciones pendientes de confirmación."

                            !isConnected ->
                                "Se sincronizarán al recuperar Internet."

                            else ->
                                "Esperando sincronización con el servidor."
                        }
                    )

                    if (totalPendientes > 0) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    VerdeMenta.copy(alpha = 0.25f),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ContadorEstado("Cursos", cursosPendientes)
                            ContadorEstado("Rúbricas", rubricasPendientes)
                        }
                    }

                    if (totalEnRevision > 0) {
                        HorizontalDivider()

                        ItemEstado(
                            icono = Icons.Default.Warning,
                            color = Color(0xFFD68910),
                            titulo = "Pendientes de confirmación: $totalEnRevision",
                            descripcion = "El envío está en curso o su resultado todavía no ha sido confirmado por el servidor."
                        )

                        Column(
                            modifier = Modifier.padding(start = 36.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ContadorEstado("Cursos", cursosEnRevision)
                            ContadorEstado("Rúbricas", rubricasEnRevision)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { mostrarEstado = false }) {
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

// Componentes reutilizables de estado

@Composable
private fun ItemEstado(
    icono: ImageVector,
    color: Color,
    titulo: String,
    descripcion: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icono,
            contentDescription = null,
            tint = color
        )

        Column {
            Text(
                text = titulo,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = descripcion,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun ContadorEstado(titulo: String, cantidad: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = titulo,
            fontSize = 13.sp
        )

        Text(
            text = cantidad.toString(),
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}

// Barra de navegación inferior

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
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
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
                titulo = if (esDocenteOInstructor) "Académico" else "Mis notas",
                onClick = onAcademicoClick
            )

            ItemNavegacion(
                seleccionado = pantallaActual == "documentos",
                icono = Icons.Default.FolderOpen,
                titulo = "Documentos",
                onClick = onDocumentosClick
            )

            ItemNavegacion(
                seleccionado = pantallaActual in listOf("perfil", "editarPerfil"),
                icono = Icons.Default.Person,
                titulo = "Perfil",
                onClick = onPerfilClick
            )
        }
    }
}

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