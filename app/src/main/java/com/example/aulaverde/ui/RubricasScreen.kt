package com.example.aulaverde.ui

import androidx.compose.animation.AnimatedVisibility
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
import com.example.aulaverde.data.*
import com.example.aulaverde.ui.theme.*
import com.example.aulaverde.viewmodel.AcademicoViewModel

@Composable
fun RubricasScreen(
    rolEtiqueta: String,
    viewModel: AcademicoViewModel
) {
    var pestana by remember { mutableIntStateOf(0) }

    val pestanas = listOf(
        "📚 Cursos", "📝 Rúbricas",
        "📋 Evaluaciones", "📊 Notas"
    )

    Column(
        Modifier.fillMaxSize().background(FondoPrincipal)
    ) {
        Column(Modifier.padding(16.dp)) {
            Encabezado(
                "🎓 Gestión académica",
                "$rolEtiqueta · Organiza y acompaña el aprendizaje",
                VerdeMenta
            )
        }

        ScrollableTabRow(
            selectedTabIndex = pestana,
            containerColor = FondoPrincipal,
            contentColor = VerdeInstitucional,
            edgePadding = 8.dp
        ) {
            pestanas.forEachIndexed { i, nombre ->
                Tab(
                    selected = pestana == i,
                    onClick = {
                        pestana = i
                        viewModel.limpiarMensajes()
                    },
                    text = { Text(nombre) }
                )
            }
        }

        if (viewModel.cargando) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        key(pestana) {
            Column(
                Modifier.weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (pestana) {
                    0 -> Cursos(viewModel)
                    1 -> Rubricas(viewModel)
                    2 -> Evaluaciones(viewModel)
                    3 -> Calificaciones(viewModel)
                }

                viewModel.error?.let { Aviso(it, RojoClaro) }
                viewModel.mensaje?.let { Aviso("✓ $it", VerdeMenta) }

                Boton("↻ Actualizar datos", !viewModel.cargando) {
                    viewModel.cargarDatos()
                }
            }
        }
    }
}

// CURSOS Y MATRÍCULAS

@Composable
private fun Cursos(vm: AcademicoViewModel) {
    var nombre by remember { mutableStateOf("") }
    var descripcion by remember { mutableStateOf("") }

    Encabezado(
        "📚 Crear curso",
        "Organiza tus asignaturas y estudiantes.",
        VerdeMenta
    )

    Tarjeta {
        Campo(nombre, "Nombre del curso") { nombre = it }
        Campo(descripcion, "Descripción") { descripcion = it }

        Boton("Crear curso", !vm.cargando && nombre.isNotBlank()) {
            vm.crearCurso(nombre, descripcion)
        }
    }

    SelectorCurso(vm)

    val curso = vm.cursoSeleccionado ?: return

    Tarjeta(VerdeMenta) {
        Titulo(curso.nombre)
        Text(curso.descripcion.orEmpty())
        Text("👥 ${vm.matriculas.size} estudiantes matriculados")

        Desactivar(curso.nombre, !vm.cargando) {
            vm.eliminarCurso(curso)
        }
    }

    Titulo("Estudiantes matriculados")

    if (vm.matriculas.isEmpty() && !vm.cargando) {
        Aviso("Todavía no hay estudiantes matriculados.")
    }

    vm.matriculas.forEach { matricula ->
        key(matricula.id) {
            Tarjeta {
                Text(
                    "👤 ${vm.obtenerNombreEstudiante(matricula.estudianteId)}",
                    fontWeight = FontWeight.Bold
                )
                Desactivar("matrícula", !vm.cargando) {
                    vm.eliminarMatricula(matricula)
                }
            }
        }
    }

    Titulo("Estudiantes disponibles")

    val disponibles = vm.estudiantes.filter { estudiante ->
        vm.matriculas.none {
            it.estudianteId == estudiante.id && it.cursoId == curso.id
        }
    }

    if (disponibles.isEmpty() && !vm.cargando) {
        Aviso("No hay estudiantes disponibles.", DoradoClaro)
    }

    disponibles.forEach { estudiante ->
        Tarjeta {
            Text(
                "${estudiante.nombre} ${estudiante.apellido}",
                fontWeight = FontWeight.Bold
            )
            Text(estudiante.correo, fontSize = 13.sp)

            Boton("Matricular", !vm.cargando) {
                vm.matricularEstudiante(estudiante.id)
            }
        }
    }
}

// RÚBRICAS

@Composable
private fun Rubricas(vm: AcademicoViewModel) {
    var nombre by remember { mutableStateOf("") }
    var descripcion by remember { mutableStateOf("") }
    var criterio by remember { mutableStateOf("") }
    var descripcionCriterio by remember { mutableStateOf("") }
    var maximo by remember { mutableStateOf("") }
    var nivel by remember { mutableStateOf("") }
    var descripcionNivel by remember { mutableStateOf("") }
    var puntos by remember { mutableStateOf("") }

    val criterios = remember { mutableStateListOf<CriterioDTO>() }
    val niveles = remember { mutableStateListOf<NivelDesempenoDTO>() }

    Encabezado(
        "📝 Crear rúbrica",
        "Define criterios y niveles de desempeño.",
        MoradoClaro
    )

    Tarjeta {
        Campo(nombre, "Nombre") { nombre = it }
        Campo(descripcion, "Descripción") { descripcion = it }
    }

    Titulo("Agregar criterio")

    Tarjeta {
        Campo(criterio, "Nombre del criterio") { criterio = it }
        Campo(descripcionCriterio, "Descripción del criterio") {
            descripcionCriterio = it
        }
        Campo(maximo, "Puntaje máximo") { maximo = it }
    }

    Titulo("⭐ Niveles de desempeño")

    Campo(nivel, "Nombre del nivel") { nivel = it }
    Campo(descripcionNivel, "Descripción del nivel") {
        descripcionNivel = it
    }
    Campo(puntos, "Puntaje") { puntos = it }

    val puntajeMaximo = maximo.toIntOrNull() ?: 0
    val puntajeNivel = puntos.toIntOrNull()

    Boton(
        "Agregar nivel",
        !vm.cargando && nivel.isNotBlank() &&
                descripcionNivel.isNotBlank() &&
                puntajeMaximo > 0 &&
                puntajeNivel != null &&
                puntajeNivel in 0..puntajeMaximo
    ) {
        niveles.add(
            NivelDesempenoDTO(
                nombre = nivel.trim(),
                descripcion = descripcionNivel.trim(),
                puntaje = puntajeNivel ?: 0,
                orden = niveles.size + 1
            )
        )
        nivel = ""
        descripcionNivel = ""
        puntos = ""
    }

    niveles.forEach { item ->
        Tarjeta(AzulClaro) {
            Text("${item.nombre}: ${item.puntaje} pts",
                fontWeight = FontWeight.Bold)
            Text(item.descripcion)

            TextButton(
                onClick = { niveles.remove(item) },
                enabled = !vm.cargando
            ) {
                Text("Quitar", color = RojoSuave)
            }
        }
    }

    Boton(
        "Agregar criterio",
        !vm.cargando && criterio.isNotBlank() &&
                puntajeMaximo > 0 && niveles.isNotEmpty() &&
                niveles.all { it.puntaje in 0..puntajeMaximo }
    ) {
        criterios.add(
            CriterioDTO(
                nombre = criterio.trim(),
                descripcion = descripcionCriterio.trim(),
                puntajeMaximo = puntajeMaximo,
                orden = criterios.size + 1,
                niveles = niveles.mapIndexed { i, item ->
                    item.copy(orden = i + 1)
                }
            )
        )
        criterio = ""
        descripcionCriterio = ""
        maximo = ""
        niveles.clear()
    }

    criterios.forEach { item ->
        Tarjeta(MoradoClaro) {
            Text("${item.nombre}: ${item.puntajeMaximo} pts",
                fontWeight = FontWeight.Bold)

            item.niveles.forEach {
                Text("• ${it.nombre}: ${it.puntaje} pts")
            }

            TextButton(
                onClick = { criterios.remove(item) },
                enabled = !vm.cargando
            ) {
                Text("Quitar criterio", color = RojoSuave)
            }
        }
    }

    Encabezado(
        "${criterios.sumOf { it.puntajeMaximo }} puntos",
        "Puntaje total de la rúbrica",
        DoradoClaro
    )

    Boton(
        "Guardar rúbrica",
        !vm.cargando && nombre.isNotBlank() && criterios.isNotEmpty()
    ) {
        vm.crearRubrica(
            nombre, descripcion,
            criterios.mapIndexed { i, item -> item.copy(orden = i + 1) }
        )
    }

    HorizontalDivider()
    Titulo("📁 Mis rúbricas")

    if (vm.rubricas.isEmpty() && !vm.cargando) {
        Aviso("Todavía no has creado rúbricas.", MoradoClaro)
    }

    vm.rubricas.forEach { rubrica ->
        key(rubrica.id) {
            Tarjeta {
                Titulo(rubrica.nombre)
                Text(rubrica.descripcion.orEmpty())

                Aviso(
                    "Puntaje total: ${rubrica.puntajeTotal
                        ?: rubrica.criterios.sumOf { it.puntajeMaximo }} pts",
                    MoradoClaro
                )

                rubrica.criterios.forEach {
                    Text("• ${it.nombre}: ${it.puntajeMaximo} pts")
                }

                Desactivar(rubrica.nombre, !vm.cargando) {
                    vm.eliminarRubrica(rubrica)
                }
            }
        }
    }
}

// EVALUACIONES

@Composable
private fun Evaluaciones(vm: AcademicoViewModel) {
    var nombre by remember { mutableStateOf("") }
    var descripcion by remember { mutableStateOf("") }
    var exigencia by remember { mutableStateOf("60") }
    var rubricaId by remember { mutableStateOf<Int?>(null) }
    var abiertoId by remember(vm.cursoSeleccionado?.id) {
        mutableStateOf<Int?>(null)
    }

    Encabezado(
        "📋 Crear evaluación",
        "Planifica evaluaciones y revisa su progreso.",
        AzulClaro
    )

    SelectorCurso(vm)
    if (vm.cursoSeleccionado == null) return

    Tarjeta {
        Campo(nombre, "Nombre de la evaluación") { nombre = it }
        Campo(descripcion, "Descripción") { descripcion = it }
        Campo(exigencia, "Exigencia (%)") { exigencia = it }
    }

    Titulo("Seleccionar rúbrica")

    if (vm.rubricas.isEmpty()) {
        Aviso("Primero debes crear una rúbrica.", DoradoClaro)
    }

    vm.rubricas.forEach { rubrica ->
        Opcion(rubrica.nombre, rubricaId == rubrica.id, !vm.cargando) {
            rubricaId = rubrica.id
        }
    }

    val porcentaje = exigencia.toIntOrNull()

    Boton(
        "Crear evaluación",
        !vm.cargando && nombre.isNotBlank() &&
                rubricaId != null &&
                vm.rubricas.any { it.id == rubricaId } &&
                porcentaje != null && porcentaje in 1..99
    ) {
        rubricaId?.let {
            vm.crearEvaluacion(nombre, descripcion, it, porcentaje ?: 60)
        }
    }

    HorizontalDivider()
    Titulo("Evaluaciones del curso")

    if (vm.evaluaciones.isEmpty() && !vm.cargando) {
        Aviso("Todavía no hay evaluaciones.")
    }

    vm.evaluaciones.forEach { evaluacion ->
        key(evaluacion.id) {
            val abierto = abiertoId != null && abiertoId == evaluacion.id

            Tarjeta {
                Aviso("📋 Evaluación académica", AzulClaro)
                Titulo(evaluacion.nombre)
                Text(evaluacion.descripcion.orEmpty())
                Text("📅 Fecha: ${evaluacion.fechaEvaluacion}")
                Text("Exigencia: ${evaluacion.exigencia}%")

                Boton(
                    if (abierto) "Ocultar detalles" else "Ver detalles",
                    !vm.cargando && evaluacion.id != null
                ) {
                    abiertoId = if (abierto) null else evaluacion.id
                    if (!abierto) vm.seleccionarEvaluacion(evaluacion)
                }

                AnimatedVisibility(visible = abierto) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        when {
                            vm.cargando -> Text("Cargando detalles...")

                            vm.error != null ||
                                    vm.evaluacionSeleccionada?.id != evaluacion.id ->
                                Aviso("No se pudieron cargar los detalles.", RojoClaro)

                            else -> {
                                vm.rubricaSeleccionada?.let { rubrica ->
                                    Titulo("📝 ${rubrica.nombre}")
                                    Text(rubrica.descripcion.orEmpty())
                                    Text("Puntaje máximo: ${rubrica.puntajeTotal
                                        ?: rubrica.criterios.sumOf { it.puntajeMaximo }}")

                                    rubrica.criterios.sortedBy { it.orden }.forEach { criterio ->
                                        Tarjeta(VerdeMenta) {
                                            Text(
                                                "${criterio.nombre} · ${criterio.puntajeMaximo} pts",
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(criterio.descripcion.orEmpty())

                                            criterio.niveles.sortedByDescending {
                                                it.puntaje
                                            }.forEach { nivel ->
                                                HorizontalDivider()
                                                Text("${nivel.nombre}: ${nivel.puntaje} pts",
                                                    fontWeight = FontWeight.Bold)
                                                Text(nivel.descripcion, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }

                                ProgresoEvaluacion(vm, evaluacion)
                            }
                        }
                    }
                }

                Desactivar(evaluacion.nombre, !vm.cargando) {
                    abiertoId = null
                    vm.eliminarEvaluacion(evaluacion)
                }
            }
        }
    }
}

// PROGRESO

@Composable
private fun ProgresoEvaluacion(
    vm: AcademicoViewModel,
    evaluacion: EvaluacionDTO
) {
    val ids = vm.matriculas.filter {
        it.cursoId == evaluacion.cursoId && it.activo != false
    }.mapNotNull { it.id }.distinct()

    val total = ids.size
    val calificados = vm.calificaciones.filter {
        it.evaluacionId == evaluacion.id &&
                it.matriculaId in ids && it.nota != null
    }.map { it.matriculaId }.distinct().size

    val pendientes = total - calificados
    val progreso = if (total > 0) calificados.toFloat() / total else 0f
    val animado by animateFloatAsState(progreso, label = "Progreso")

    Tarjeta(DoradoClaro) {
        Titulo("📊 Progreso de evaluación")

        Text(
            "${(progreso * 100).toInt()}% completado",
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold
        )

        LinearProgressIndicator(
            progress = { animado },
            modifier = Modifier.fillMaxWidth()
        )

        Text("👥 Matriculados: $total")
        Text("✅ Calificados: $calificados")
        Text("⏳ Pendientes: $pendientes")

        Text(
            when {
                total == 0 -> "Todavía no hay estudiantes matriculados."
                pendientes == 0 -> "🎉 ¡Todos han sido calificados!"
                else -> "Registra las notas pendientes desde la pestaña Notas."
            }
        )
    }
}

// CALIFICACIONES

@Composable
private fun Calificaciones(vm: AcademicoViewModel) {
    Encabezado(
        "📊 Calificar estudiantes",
        "Evalúa y acompaña el progreso académico.",
        DoradoClaro
    )

    SelectorCurso(vm)
    if (vm.cursoSeleccionado == null) return

    Titulo("Seleccionar evaluación")

    vm.evaluaciones.forEach { evaluacion ->
        Opcion(
            evaluacion.nombre,
            vm.evaluacionSeleccionada?.id == evaluacion.id,
            !vm.cargando
        ) {
            vm.seleccionarEvaluacion(evaluacion)
        }
    }

    if (vm.evaluaciones.isEmpty() && !vm.cargando) {
        Aviso("Este curso todavía no tiene evaluaciones.")
    }

    val evaluacion = vm.evaluacionSeleccionada ?: return
    val rubrica = vm.rubricaSeleccionada ?: return

    var matriculaId by remember(evaluacion.id) {
        mutableStateOf<Int?>(null)
    }
    var observacion by remember(evaluacion.id, matriculaId) {
        mutableStateOf("")
    }
    val seleccionados = remember(evaluacion.id, matriculaId) {
        mutableStateMapOf<Int, Int>()
    }

    if (vm.cargando) return

    val disponibles = vm.matriculas.filter { matricula ->
        matricula.cursoId == evaluacion.cursoId &&
                matricula.activo != false &&
                vm.calificaciones.none {
                    it.matriculaId == matricula.id &&
                            it.evaluacionId == evaluacion.id
                }
    }

    ProgresoEvaluacion(vm, evaluacion)
    Titulo("Seleccionar estudiante")

    if (disponibles.isEmpty() && vm.error == null) {
        Aviso(
            if (vm.matriculas.isEmpty()) "No hay estudiantes matriculados."
            else "🎉 Todos los estudiantes ya fueron calificados.",
            DoradoClaro
        )
    }

    disponibles.forEach { matricula ->
        Opcion(
            vm.obtenerNombreEstudiante(matricula.estudianteId),
            matriculaId == matricula.id,
            !vm.cargando
        ) {
            matriculaId = matricula.id
        }
    }

    if (matriculaId != null && disponibles.any { it.id == matriculaId }) {
        rubrica.criterios.sortedBy { it.orden }.forEach { criterio ->
            Tarjeta {
                Titulo(criterio.nombre)
                Text(criterio.descripcion.orEmpty())
                Text("Máximo: ${criterio.puntajeMaximo} pts")

                criterio.niveles.sortedByDescending { it.puntaje }.forEach { nivel ->
                    Opcion(
                        "${nivel.nombre} (${nivel.puntaje} pts)",
                        criterio.id != null && nivel.id != null &&
                                seleccionados[criterio.id] == nivel.id,
                        !vm.cargando
                    ) {
                        val cId = criterio.id
                        val nId = nivel.id

                        if (cId != null && nId != null) {
                            seleccionados[cId] = nId
                        }
                    }
                    Text(nivel.descripcion, fontSize = 12.sp)
                }
            }
        }

        val puntaje = rubrica.criterios.sumOf { criterio ->
            val nivelId = criterio.id?.let { seleccionados[it] }
            criterio.niveles.find {
                nivelId != null && it.id == nivelId
            }?.puntaje ?: 0
        }

        val total = rubrica.puntajeTotal
            ?: rubrica.criterios.sumOf { it.puntajeMaximo }

        Encabezado("$puntaje / $total pts", "Puntaje seleccionado", VerdeMenta)

        Campo(observacion, "Observación general") { observacion = it }

        Boton(
            "Registrar calificación",
            !vm.cargando && rubrica.criterios.isNotEmpty() &&
                    rubrica.criterios.all {
                        it.id != null && seleccionados.containsKey(it.id)
                    }
        ) {
            matriculaId?.let {
                vm.registrarCalificacion(it, seleccionados.toMap(), observacion)
            }
        }
    }

    HorizontalDivider()
    Titulo("🏆 Calificaciones registradas")

    val notas = vm.calificaciones.filter { it.evaluacionId == evaluacion.id }

    if (notas.isEmpty() && vm.error == null) {
        Aviso("Todavía no hay calificaciones.")
    }

    notas.forEach { nota ->
        val matricula = vm.matriculas.find { it.id == nota.matriculaId }

        Tarjeta {
            Text(
                matricula?.let { vm.obtenerNombreEstudiante(it.estudianteId) }
                    ?: "Matrícula #${nota.matriculaId}",
                fontWeight = FontWeight.Bold
            )

            nota.nota?.let {
                TarjetaRendimiento(it, "Calificación", mostrarMensaje = false)
            } ?: Text("Nota no disponible")

            Text("Puntaje: ${nota.puntajeObtenido ?: 0} pts")

            if (!nota.observacion.isNullOrBlank()) {
                Aviso("💬 ${nota.observacion.orEmpty()}")
            }
        }
    }
}

// COMPONENTES REUTILIZABLES

@Composable
private fun SelectorCurso(vm: AcademicoViewModel) {
    Titulo("Seleccionar curso")

    if (vm.cursos.isEmpty() && !vm.cargando) {
        Aviso("No hay cursos registrados.")
    }

    vm.cursos.forEach { curso ->
        Opcion(curso.nombre, vm.cursoSeleccionado?.id == curso.id, !vm.cargando) {
            vm.seleccionarCurso(curso)
        }
    }
}

@Composable
private fun Encabezado(titulo: String, descripcion: String, color: Color) {
    Tarjeta(color) {
        Titulo(titulo)
        Text(descripcion, fontSize = 13.sp, color = TextoSecundario)
    }
}

@Composable
private fun Titulo(texto: String) {
    Text(
        texto, fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = VerdeInstitucional
    )
}

@Composable
private fun Aviso(texto: String, color: Color = AzulClaro) {
    Tarjeta(color) { Text(texto, fontSize = 14.sp) }
}

@Composable
private fun Tarjeta(
    color: Color = Blanco,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = color,
            contentColor = TextoPrincipal
        )
    ) {
        Column(
            Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = contenido
        )
    }
}

@Composable
private fun Campo(valor: String, etiqueta: String, onCambio: (String) -> Unit) {
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(12.dp)
    )
}

@Composable
private fun Boton(texto: String, habilitado: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = habilitado,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
    ) {
        Text(texto)
    }
}

@Composable
private fun Opcion(
    texto: String,
    seleccionado: Boolean,
    habilitado: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = if (seleccionado) VerdeMenta else Blanco,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(seleccionado, onClick, enabled = habilitado)
            Text(texto, Modifier.weight(1f).padding(end = 12.dp))
        }
    }
}

@Composable
private fun Desactivar(nombre: String, habilitado: Boolean, onConfirmar: () -> Unit) {
    var mostrar by remember { mutableStateOf(false) }

    TextButton(onClick = { mostrar = true }, enabled = habilitado) {
        Text("Desactivar", color = RojoSuave)
    }

    if (mostrar) {
        AlertDialog(
            onDismissRequest = { mostrar = false },
            title = { Text("Confirmar") },
            text = { Text("¿Deseas desactivar $nombre?") },
            confirmButton = {
                TextButton(
                    enabled = habilitado,
                    onClick = {
                        mostrar = false
                        onConfirmar()
                    }
                ) {
                    Text("Confirmar", color = RojoSuave)
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrar = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}