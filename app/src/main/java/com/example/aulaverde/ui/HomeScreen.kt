package com.example.aulaverde.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aulaverde.ui.theme.*
import com.example.aulaverde.viewmodel.AcademicoViewModel
import com.example.aulaverde.viewmodel.DocumentoViewModel

@Composable
fun HomeScreen(
    nombreProfesor: String,
    rolEtiqueta: String,
    esDocente: Boolean,
    academicoViewModel: AcademicoViewModel,
    documentoViewModel: DocumentoViewModel,
    onPerfilClick: () -> Unit,
    onDocumentosClick: () -> Unit,
    onAcademicoClick: () -> Unit
) {
    val vm = academicoViewModel
    val nombre = nombreProfesor.substringBefore(" ")

    var mostrarContenido by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        mostrarContenido = true
    }

    val calificaciones = if (!esDocente) {
        vm.cursos.flatMap { curso ->
            curso.id?.let {
                vm.obtenerMisCalificaciones(it)
            }.orEmpty()
        }.distinctBy { it.id }
    } else {
        emptyList()
    }

    val notas = calificaciones.mapNotNull { it.nota }

    Box(Modifier.fillMaxSize().background(FondoPrincipal)) {
        AnimatedVisibility(
            visible = mostrarContenido,
            enter = fadeIn(tween(500)) +
                    slideInVertically(tween(500)) { it / 5 }
        ) {
            Column(
                Modifier.fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {

                // BIENVENIDA

                Column(
                    Modifier.fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(VerdeInstitucional, VerdeEsmeralda)
                            ),
                            RoundedCornerShape(22.dp)
                        )
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("🎓 $rolEtiqueta", color = VerdeMenta)

                    Text(
                        "¡Hola, $nombre! 👋",
                        fontSize = 29.sp,
                        fontWeight = FontWeight.Bold,
                        color = Blanco
                    )

                    Text(
                        if (esDocente)
                            "Hoy es una nueva oportunidad para enseñar e inspirar."
                        else
                            "Hoy es un gran día para aprender algo nuevo.",
                        color = Blanco,
                        fontSize = 14.sp
                    )
                }

                TituloHome("Mi resumen académico")

                if (vm.cargando || documentoViewModel.cargando) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }

                vm.error?.let {
                    TarjetaHome(RojoClaro) {
                        Text(it, color = RojoSuave)
                    }
                }

                // ESTADÍSTICAS

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    EstadisticaHome(
                        emoji = "📚",
                        titulo = if (esDocente) "Mis cursos" else "Cursos inscritos",
                        valor = vm.cursos.size,
                        fondo = VerdeMenta,
                        modifier = Modifier.weight(1f)
                    )

                    EstadisticaHome(
                        emoji = if (esDocente) "📝" else "🏆",
                        titulo = if (esDocente) "Mis rúbricas" else "Calificaciones",
                        valor = if (esDocente) vm.rubricas.size else notas.size,
                        fondo = MoradoClaro,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    EstadisticaHome(
                        emoji = "📁",
                        titulo = "Documentos",
                        valor = documentoViewModel.documentos.size,
                        fondo = AzulClaro,
                        modifier = Modifier.weight(1f)
                    )

                    EstadisticaHome(
                        emoji = if (esDocente) "👥" else "✅",
                        titulo = if (esDocente) "Estudiantes disponibles" else "Notas aprobadas",
                        valor = if (esDocente)
                            vm.estudiantes.size
                        else
                            notas.count { it >= 4.0 },
                        fondo = DoradoClaro,
                        modifier = Modifier.weight(1f)
                    )
                }

                // RENDIMIENTO DEL ESTUDIANTE

                if (!esDocente) {
                    TituloHome("Mi rendimiento")

                    if (notas.isNotEmpty()) {
                        TarjetaRendimiento(
                            nota = notas.average(),
                            etiqueta = "Promedio general"
                        )

                        val ultimaNota = calificaciones
                            .filter { it.nota != null }
                            .maxWithOrNull(
                                compareBy(
                                    { it.fechaCalificacion.orEmpty() },
                                    { it.id ?: 0 }
                                )
                            )

                        ultimaNota?.nota?.let {
                            TarjetaRendimiento(
                                nota = it,
                                etiqueta = "Última calificación",
                                mostrarMensaje = false
                            )
                        }
                    } else if (!vm.cargando && vm.error == null) {
                        TarjetaHome(AzulClaro) {
                            Text("🌱", fontSize = 35.sp)
                            Text(
                                "Tu aprendizaje comienza aquí",
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Tus calificaciones aparecerán cuando un docente registre tus resultados."
                            )
                        }
                    }
                }

                // ACCESOS RÁPIDOS

                TituloHome("Accesos rápidos")

                AccesoHome(
                    emoji = "🎓",
                    titulo = if (esDocente)
                        "Gestión académica"
                    else
                        "Mis cursos y notas",
                    descripcion = if (esDocente)
                        "Administra cursos, rúbricas y evaluaciones."
                    else
                        "Consulta tus evaluaciones y rendimiento.",
                    fondo = VerdeMenta,
                    onClick = onAcademicoClick
                )

                AccesoHome(
                    emoji = "📂",
                    titulo = "Documentos",
                    descripcion = if (esDocente)
                        "Comparte y administra material académico."
                    else
                        "Consulta tu material de aprendizaje.",
                    fondo = DoradoClaro,
                    onClick = onDocumentosClick
                )

                AccesoHome(
                    emoji = "👤",
                    titulo = "Mi perfil",
                    descripcion = "Consulta y administra tus datos personales.",
                    fondo = MoradoClaro,
                    onClick = onPerfilClick
                )

                // MENSAJE MOTIVACIONAL

                TarjetaHome(DoradoClaro) {
                    Text(
                        "💡 Recuerda",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        if (esDocente)
                            "Cada enseñanza puede marcar una diferencia en el futuro de tus estudiantes."
                        else
                            "No tienes que ser perfecto, solo seguir mejorando cada día.",
                        fontSize = 14.sp
                    )
                }

                OutlinedButton(
                    onClick = { vm.cargarDatos() },
                    enabled = !vm.cargando,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("↻ Actualizar resumen académico")
                }

                Text(
                    "AulaVerde · Crecemos aprendiendo",
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    textAlign = TextAlign.Center,
                    fontSize = 12.sp,
                    color = TextoSecundario
                )
            }
        }
    }
}

// COMPONENTES REUTILIZABLES

@Composable
private fun TituloHome(titulo: String) {
    Text(
        titulo,
        fontSize = 21.sp,
        fontWeight = FontWeight.Bold,
        color = VerdeInstitucional
    )
}

@Composable
private fun TarjetaHome(
    fondo: Color = Blanco,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = fondo,
            contentColor = TextoPrincipal
        )
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = contenido
        )
    }
}

@Composable
private fun EstadisticaHome(
    emoji: String,
    titulo: String,
    valor: Int,
    fondo: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = fondo,
            contentColor = TextoPrincipal
        )
    ) {
        Column(
            Modifier.fillMaxWidth()
                .heightIn(min = 125.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(emoji, fontSize = 27.sp)

            Text(
                valor.toString(),
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = VerdeInstitucional
            )

            Text(titulo, fontSize = 13.sp)
        }
    }
}

@Composable
private fun AccesoHome(
    emoji: String,
    titulo: String,
    descripcion: String,
    fondo: Color,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Blanco,
            contentColor = TextoPrincipal
        ),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier.size(54.dp)
                    .background(fondo, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(emoji, fontSize = 27.sp)
            }

            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    titulo,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = VerdeInstitucional
                )

                Text(
                    descripcion,
                    fontSize = 12.sp,
                    color = TextoSecundario
                )
            }

            Text("›", fontSize = 30.sp, color = VerdeInstitucional)
        }
    }
}