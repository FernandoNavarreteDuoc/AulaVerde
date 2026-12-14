package com.example.aulaverde.ui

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
    rubricasEnRevision: Int = 0,
    matriculasPendientes: Int = 0,
    matriculasEnRevision: Int = 0
) {
    var mostrarEstado by remember { mutableStateOf(false) }

    val pendientes = listOf(
        "Cursos" to cursosPendientes,
        "Rúbricas" to rubricasPendientes,
        "Matrículas" to matriculasPendientes
    )

    val revision = listOf(
        "Cursos" to cursosEnRevision,
        "Rúbricas" to rubricasEnRevision,
        "Matrículas" to matriculasEnRevision
    )

    val totalPendientes = pendientes.sumOf { it.second }
    val totalEnRevision = revision.sumOf { it.second }

    val mostrarIndicador = !isConnected ||
            totalPendientes > 0 || totalEnRevision > 0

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
                            .background(
                                VerdeEsmeralda,
                                RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.School,
                            contentDescription = "AulaVerde",
                            tint = DoradoSuave,
                            modifier = Modifier.size(25.dp)
                        )
                    }

                    Column {
                        Text(
                            "AulaVerde",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = Blanco,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            rolUsuario.ifBlank { "Formación académica" },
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
                                            if (totalPendientes > 99)
                                                "99+"
                                            else totalPendientes.toString(),
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                iconoEstado,
                                contentDescription = "Estado de sincronización",
                                tint = colorEstado,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                IconButton(onClick = onPerfilClick) {
                    Icon(
                        Icons.Default.AccountCircle,
                        contentDescription = "Mi perfil",
                        tint = Blanco,
                        modifier = Modifier.size(27.dp)
                    )
                }

                IconButton(onClick = onCerrarSesion) {
                    Icon(
                        Icons.Default.Logout,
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
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(DoradoSuave)
        )
    }

    if (mostrarEstado) {
        AlertDialog(
            onDismissRequest = { mostrarEstado = false },
            icon = {
                Icon(
                    iconoEstado,
                    contentDescription = null,
                    tint = VerdeInstitucional,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    "Estado de AulaVerde",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ItemEstado(
                        icono = if (isConnected)
                            Icons.Default.Wifi
                        else Icons.Default.WifiOff,

                        color = if (isConnected)
                            VerdeEsmeralda
                        else Color(0xFFD68910),

                        titulo = if (isConnected)
                            "Conectado a Internet"
                        else "Sin conexión a Internet",

                        descripcion = if (isConnected)
                            "El dispositivo tiene acceso a Internet."
                        else "Puedes utilizar las funciones disponibles sin conexión."
                    )

                    HorizontalDivider()

                    ItemEstado(
                        icono = if (totalPendientes == 0)
                            Icons.Default.CheckCircle
                        else Icons.Default.Sync,

                        color = if (totalPendientes == 0)
                            VerdeEsmeralda
                        else Color(0xFF1565C0),

                        titulo = if (totalPendientes == 0)
                            "Sin cambios pendientes"
                        else "Cambios pendientes: $totalPendientes",

                        descripcion = when {
                            totalPendientes == 0 ->
                                "No hay cambios locales pendientes de envío."

                            totalEnRevision > 0 ->
                                "Hay operaciones pendientes de confirmación."

                            !isConnected ->
                                "Los cambios aptos para envío se sincronizarán al recuperar Internet."

                            else ->
                                "Esperando sincronización con el servidor."
                        }
                    )

                    if (totalPendientes > 0) {
                        DesgloseEstado(
                            datos = pendientes,
                            color = VerdeMenta.copy(alpha = 0.25f)
                        )
                    }

                    if (totalEnRevision > 0) {
                        HorizontalDivider()

                        ItemEstado(
                            icono = Icons.Default.Warning,
                            color = Color(0xFFD68910),
                            titulo = "Pendientes de confirmación: $totalEnRevision",
                            descripcion = "Estas operaciones forman parte de los cambios pendientes y su resultado aún no está confirmado."
                        )

                        DesgloseEstado(
                            datos = revision,
                            color = Color(0xFFFFF3E0)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { mostrarEstado = false }) {
                    Text(
                        "Entendido",
                        color = VerdeInstitucional,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }
}

// Componentes reutilizables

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
            icono,
            contentDescription = null,
            tint = color
        )

        Column {
            Text(titulo, fontWeight = FontWeight.Bold)
            Text(descripcion, fontSize = 13.sp)
        }
    }
}

@Composable
private fun DesgloseEstado(
    datos: List<Pair<String, Int>>,
    color: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(color, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        datos.forEach { (titulo, cantidad) ->
            ContadorEstado(titulo, cantidad)
        }
    }
}

@Composable
private fun ContadorEstado(
    titulo: String,
    cantidad: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(titulo, fontSize = 13.sp)

        Text(
            cantidad.toString(),
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}

// Barra inferior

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
                pantallaActual == "home",
                Icons.Default.Home,
                "Inicio",
                onInicioClick
            )

            ItemNavegacion(
                pantallaActual == "academico",
                Icons.Default.School,
                if (esDocenteOInstructor) "Académico" else "Mis notas",
                onAcademicoClick
            )

            ItemNavegacion(
                pantallaActual == "documentos",
                Icons.Default.FolderOpen,
                "Documentos",
                onDocumentosClick
            )

            ItemNavegacion(
                pantallaActual in listOf("perfil", "editarPerfil"),
                Icons.Default.Person,
                "Perfil",
                onPerfilClick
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
                icono,
                contentDescription = titulo,
                modifier = Modifier.size(25.dp)
            )
        },
        label = {
            Text(
                titulo,
                fontSize = 11.sp,
                fontWeight = if (seleccionado)
                    FontWeight.Bold
                else FontWeight.Medium,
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