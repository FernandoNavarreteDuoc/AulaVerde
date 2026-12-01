package com.example.aulaverde.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aulaverde.ui.theme.*
import com.example.aulaverde.viewmodel.AcademicoViewModel
import java.util.Locale

@Composable
fun EstudiantesNotasScreen(
    nombreEstudiante: String,
    correoEstudiante: String,
    viewModel: AcademicoViewModel
) {
    val vm = viewModel
    val curso = vm.cursoSeleccionado
    var abiertoId by remember(curso?.id) {
        mutableStateOf<Int?>(null)
    }

    Column(
        Modifier.fillMaxSize()
            .background(FondoPrincipal)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TarjetaEstudiante(VerdeInstitucional, Blanco) {
            Text("🎓 Mi espacio académico", color = VerdeMenta)
            Text(
                "¡Hola, ${nombreEstudiante.substringBefore(" ")}! 👋",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Text("Cada aprendizaje te acerca a tus metas.")
            Text(correoEstudiante, fontSize = 12.sp, color = VerdeMenta)
        }

        if (vm.cargando) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        TituloEstudiante("📚 Mis cursos")

        if (vm.cursos.isEmpty() && !vm.cargando) {
            TarjetaEstudiante {
                Text("📖 Todavía no tienes cursos asignados")
                Text("Tus cursos aparecerán cuando un docente te matricule.")
            }
        }

        vm.cursos.forEach { item ->
            TarjetaEstudiante(
                if (curso?.id == item.id) VerdeMenta else Blanco
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = curso?.id == item.id,
                        onClick = { vm.seleccionarCurso(item) },
                        enabled = !vm.cargando
                    )

                    Column(Modifier.weight(1f)) {
                        Text(item.nombre, fontWeight = FontWeight.Bold)
                        Text(item.descripcion.orEmpty(), fontSize = 12.sp)
                    }
                }
            }
        }

        if (curso != null) {
            TituloEstudiante(curso.nombre)
            Text(curso.descripcion.orEmpty())

            val notas = curso.id?.let {
                vm.obtenerMisCalificaciones(it)
            }.orEmpty()

            val notasValidas = notas.mapNotNull { it.nota }

            if (notasValidas.isNotEmpty()) {
                TituloEstudiante("🏆 Mi rendimiento")

                TarjetaRendimiento(
                    notasValidas.average(),
                    "Promedio del curso"
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IndicadorNota(
                        "Notas", notasValidas.size,
                        AzulClaro, Modifier.weight(1f)
                    )
                    IndicadorNota(
                        "Aprobadas", notasValidas.count { it >= 4.0 },
                        VerdeMenta, Modifier.weight(1f)
                    )
                    IndicadorNota(
                        "Insuficientes", notasValidas.count { it < 4.0 },
                        RojoClaro, Modifier.weight(1f)
                    )
                }
            }

            TituloEstudiante("📋 Mis evaluaciones")

            if (vm.evaluaciones.isEmpty() && !vm.cargando) {
                TarjetaEstudiante(AzulClaro) {
                    Text("No hay evaluaciones disponibles.")
                }
            }

            vm.evaluaciones.forEach { item ->
                key(item.id) {
                    val nota = notas.find { it.evaluacionId == item.id }
                    val abierto = abiertoId != null && abiertoId == item.id

                    TarjetaEstudiante {
                        TituloEstudiante(item.nombre)
                        Text(item.descripcion.orEmpty())
                        Text("📅 Fecha: ${item.fechaEvaluacion}")
                        Text("Exigencia: ${item.exigencia}%")

                        val valor = nota?.nota

                        if (valor != null) {
                            TarjetaRendimiento(valor, "Tu calificación")
                            Text("Puntaje: ${nota.puntajeObtenido ?: 0} pts")

                            if (!nota.observacion.isNullOrBlank()) {
                                TarjetaEstudiante(AzulClaro) {
                                    Text(
                                        "💬 Comentario del docente",
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(nota.observacion.orEmpty())
                                }
                            }
                        } else {
                            TarjetaEstudiante(DoradoClaro) {
                                Text("⏳ Pendiente de calificación",
                                    fontWeight = FontWeight.Bold)
                                Text("Tu resultado aparecerá cuando registren tu nota.")
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                abiertoId = if (abierto) null else item.id
                                if (!abierto) vm.seleccionarEvaluacion(item)
                            },
                            enabled = !vm.cargando && item.id != null,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(if (abierto) "Ocultar rúbrica" else "Ver rúbrica")
                        }

                        AnimatedVisibility(visible = abierto) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val rubrica = vm.rubricaSeleccionada

                                when {
                                    vm.cargando -> Text("Cargando rúbrica...")

                                    rubrica != null &&
                                            vm.evaluacionSeleccionada?.id == item.id &&
                                            vm.error == null -> {

                                        TituloEstudiante("📝 ${rubrica.nombre}")
                                        Text("Puntaje máximo: ${rubrica.puntajeTotal
                                            ?: rubrica.criterios.sumOf { it.puntajeMaximo }}")

                                        rubrica.criterios.sortedBy { it.orden }.forEach { criterio ->
                                            Text(criterio.nombre, fontWeight = FontWeight.Bold)
                                            Text(criterio.descripcion.orEmpty())

                                            criterio.niveles.sortedByDescending {
                                                it.puntaje
                                            }.forEach { nivel ->
                                                val obtenido = nota?.detalles?.any {
                                                    it.criterioId == criterio.id &&
                                                            it.nivelDesempenoId == nivel.id
                                                } == true

                                                TarjetaEstudiante(
                                                    if (obtenido) VerdeMenta else FondoPrincipal
                                                ) {
                                                    Text(
                                                        "${if (obtenido) "✓ " else ""}${nivel.nombre}",
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text("${nivel.puntaje} puntos")
                                                    Text(nivel.descripcion, fontSize = 12.sp)

                                                    if (obtenido) {
                                                        Text("Nivel obtenido",
                                                            color = VerdeInstitucional)
                                                    }
                                                }
                                            }
                                            HorizontalDivider()
                                        }
                                    }

                                    else -> Text(
                                        "No se pudo cargar la rúbrica.",
                                        color = RojoSuave
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Calificaciones de evaluaciones desactivadas

            val historicas = notas.filter { nota ->
                vm.evaluaciones.none { it.id == nota.evaluacionId }
            }

            if (historicas.isNotEmpty() && !vm.cargando && vm.error == null) {
                TituloEstudiante("📁 Calificaciones históricas")

                historicas.forEach { nota ->
                    TarjetaEstudiante {
                        Text("Evaluación #${nota.evaluacionId}")

                        nota.nota?.let {
                            TarjetaRendimiento(it, "Calificación histórica")
                        } ?: Text("Nota no disponible")

                        Text("Fecha: ${nota.fechaCalificacion.orEmpty()}")
                        Text(nota.observacion.orEmpty())
                    }
                }
            }
        }

        vm.error?.let {
            TarjetaEstudiante(RojoClaro) {
                Text(it, color = RojoSuave)
            }
        }

        Button(
            onClick = { vm.cargarDatos() },
            enabled = !vm.cargando,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("↻ Actualizar datos")
        }
    }
}

// ESTADOS DE RENDIMIENTO

private data class Rendimiento(
    val emoji: String,
    val titulo: String,
    val mensaje: String,
    val color: Color,
    val fondo: Color
)

private fun obtenerRendimiento(nota: Double): Rendimiento = when {
    nota >= 6.0 -> Rendimiento(
        "🤩", "¡Excelente trabajo!",
        "Tu esfuerzo está dando frutos. ¡Sigue así!",
        VerdeInstitucional, VerdeMenta
    )

    nota >= 5.0 -> Rendimiento(
        "😊", "¡Muy bien!",
        "Vas por buen camino. Sigue avanzando.",
        Color(0xFF416A9B), AzulClaro
    )

    nota >= 4.0 -> Rendimiento(
        "🙂", "¡Has aprobado!",
        "Cada paso cuenta. Todavía puedes mejorar.",
        Color(0xFF80601F), DoradoClaro
    )

    else -> Rendimiento(
        "😔", "¡No te rindas!",
        "Revisa tu rúbrica y sigue practicando.",
        RojoSuave, RojoClaro
    )
}

// COMPONENTE COMPARTIDO CON RUBRICASSCREEN

@Composable
fun TarjetaRendimiento(
    nota: Double,
    etiqueta: String,
    mostrarMensaje: Boolean = true
) {
    val estado = obtenerRendimiento(nota)
    val progreso by animateFloatAsState(
        targetValue = ((nota - 1) / 6).toFloat().coerceIn(0f, 1f),
        label = "Rendimiento"
    )

    Crossfade(targetState = estado, label = "EstadoNota") { actual ->
        TarjetaEstudiante(actual.fondo, actual.color) {
            Text(etiqueta, fontSize = 13.sp)

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        String.format(Locale("es", "CL"), "%.1f", nota),
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(actual.titulo, fontWeight = FontWeight.Bold)
                }

                Text(actual.emoji, fontSize = 48.sp)
            }

            if (mostrarMensaje) {
                Text(actual.mensaje, fontSize = 14.sp)
            }

            LinearProgressIndicator(
                progress = { progreso },
                modifier = Modifier.fillMaxWidth(),
                color = actual.color,
                trackColor = actual.color.copy(alpha = 0.15f)
            )

            Text(
                if (nota >= 4.0) "✓ Aprobado" else "Resultado insuficiente",
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp
            )
        }
    }
}

// COMPONENTES REUTILIZABLES

@Composable
private fun IndicadorNota(
    titulo: String,
    valor: Int,
    fondo: Color,
    modifier: Modifier
) {
    Surface(
        modifier = modifier,
        color = fondo,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("$valor", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(titulo, fontSize = 10.sp)
        }
    }
}

@Composable
private fun TituloEstudiante(texto: String) {
    Text(
        texto, fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = VerdeInstitucional
    )
}

@Composable
private fun TarjetaEstudiante(
    fondo: Color = Blanco,
    colorTexto: Color = TextoPrincipal,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = fondo,
            contentColor = colorTexto
        )
    ) {
        Column(
            Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = contenido
        )
    }
}