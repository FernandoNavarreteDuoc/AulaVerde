package com.example.aulaverde.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aulaverde.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AulaVerdeTopBar(
    rolUsuario: String = "",
    onPerfilClick: () -> Unit,
    onCerrarSesion: () -> Unit
) {
    Column {
        TopAppBar(
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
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
                            modifier = Modifier.size(29.dp)
                        )
                    }

                    Column {
                        Text(
                            text = "AulaVerde",
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            color = Blanco
                        )

                        Text(
                            text = rolUsuario.ifBlank {
                                "Formación académica"
                            },
                            fontSize = 12.sp,
                            color = VerdeMenta
                        )
                    }
                }
            },

            actions = {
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

        // Detalle institucional dorado

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(DoradoSuave)
        )
    }
}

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
                titulo = if (esDocenteOInstructor)
                    "Académico"
                else
                    "Mis notas",
                onClick = onAcademicoClick
            )

            ItemNavegacion(
                seleccionado = pantallaActual == "documentos",
                icono = Icons.Default.FolderOpen,
                titulo = "Documentos",
                onClick = onDocumentosClick
            )

            ItemNavegacion(
                seleccionado = pantallaActual == "perfil" ||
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
                fontWeight = if (seleccionado)
                    FontWeight.Bold
                else
                    FontWeight.Medium,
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