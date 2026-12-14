package com.example.aulaverde.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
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
    val pestanas = listOf("📚 Cursos", "📝 Rúbricas", "📋 Evaluaciones", "📊 Notas")

    Column(Modifier.fillMaxSize().background(FondoPrincipal)) {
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
                    if (pestana == 1) viewModel.recargarRubricas()
                    else viewModel.cargarDatos()
                }
            }
        }
    }
}

// ==================== CURSOS Y MATRÍCULAS ====================

@Composable
private fun Cursos(vm: AcademicoViewModel) {
    var nombre by remember { mutableStateOf("") }
    var descripcion by remember { mutableStateOf("") }
    var busqueda by remember { mutableStateOf("") }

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
    val esLocal = vm.esCursoLocal(curso)

    Tarjeta(VerdeMenta) {
        Titulo(curso.nombre)
        Text(curso.descripcion.orEmpty())

        if (esLocal) EstadoPendiente()

        Text("👥 ${vm.matriculas.size} estudiantes matriculados")

        Boton("Actualizar matrículas", !vm.cargando) {
            vm.recargarMatriculas()
        }

        Desactivar(curso.nombre, !vm.cargando) {
            vm.eliminarCurso(curso)
        }
    }

    Titulo("Estudiantes matriculados")

    if (vm.matriculas.isEmpty() && !vm.cargando) {
        Aviso("No hay estudiantes matriculados cargados.")
    }

    vm.matriculas.forEach { matricula ->
        key(matricula.id) {
            Tarjeta {
                Text(
                    "👤 ${vm.obtenerNombreEstudiante(matricula.estudianteId)}",
                    fontWeight = FontWeight.Bold
                )

                if (vm.esMatriculaLocal(matricula)) EstadoPendiente()

                Desactivar("matrícula", !vm.cargando) {
                    vm.eliminarMatricula(matricula)
                }
            }
        }
    }

    Titulo("Estudiantes disponibles")

    Campo(
        busqueda,
        "Buscar estudiante",
        ejemplo = "Nombre, apellido o correo"
    ) {
        busqueda = it
    }

    val idsMatriculados = vm.matriculas.map { it.estudianteId }.toSet()

    val disponibles = vm.estudiantes.filter { estudiante ->
        estudiante.activo && estudiante.id !in idsMatriculados &&
                "${estudiante.nombre} ${estudiante.apellido} ${estudiante.correo}"
                    .contains(busqueda.trim(), ignoreCase = true)
    }

    if (disponibles.isEmpty() && !vm.cargando) {
        Aviso(
            when {
                vm.estudiantes.isEmpty() ->
                    "No hay estudiantes almacenados."

                busqueda.isNotBlank() ->
                    "No se encontraron coincidencias."

                else ->
                    "No hay estudiantes disponibles."
            },
            DoradoClaro
        )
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

// ==================== RÚBRICAS ====================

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

    val puntajeMaximo = maximo.toIntOrNull() ?: 0
    val puntajeNivel = puntos.toIntOrNull()

    Titulo("📝 Crear rúbrica")

    // 01. Datos generales

    Tarjeta(VerdeMenta) {
        Titulo("01 · Datos generales")
        Text("Identifica tu rúbrica", fontSize = 13.sp)

        Campo(
            nombre, "Nombre de la rúbrica",
            "Nombre que identifica la rúbrica al crear una evaluación.",
            "Ej. Presentación oral"
        ) { nombre = it }

        Campo(
            descripcion, "Descripción",
            "Explica el objetivo general de la rúbrica.",
            "Ej. Evaluar una exposición"
        ) { descripcion = it }
    }

    // 02. Criterio de evaluación

    Tarjeta(MoradoClaro) {
        Titulo("02 · Criterio de evaluación")
        Text("Define qué vas a evaluar", fontSize = 13.sp)

        Campo(
            criterio, "Nombre del criterio",
            "Aspecto específico que se evaluará en el estudiante.",
            "Ej. Dominio del contenido"
        ) { criterio = it }

        Campo(
            descripcionCriterio, "Descripción del criterio",
            "Explica qué se espera observar en el estudiante.",
            "Ej. Comprensión del tema"
        ) { descripcionCriterio = it }

        Campo(
            maximo, "Puntaje máximo",
            "Máxima cantidad de puntos que puede obtener en este criterio.",
            "Ej. 10"
        ) { maximo = it }
    }

    // 03. Niveles de desempeño

    Tarjeta(AzulClaro) {
        Titulo("03 · Niveles de desempeño")
        Text("Define cómo asignar los puntos", fontSize = 13.sp)

        Campo(
            nivel, "Nombre del nivel",
            "Categoría que representa el desempeño alcanzado.",
            "Ej. Excelente"
        ) { nivel = it }

        Campo(
            descripcionNivel, "Descripción del nivel",
            "Condiciones que debe cumplir el estudiante para alcanzar este nivel.",
            "Ej. Domina todo el contenido"
        ) { descripcionNivel = it }

        Campo(
            puntos, "Puntaje",
            "Puntos otorgados al nivel. No puede superar el máximo del criterio.",
            "Ej. 10"
        ) { puntos = it }

        Boton(
            "+ Agregar nivel",
            !vm.cargando && nivel.isNotBlank() &&
                    descripcionNivel.isNotBlank() &&
                    puntajeMaximo > 0 && puntajeNivel != null &&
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

        if (niveles.isNotEmpty()) {
            HorizontalDivider()

            Text(
                "Niveles agregados (${niveles.size})",
                fontWeight = FontWeight.Bold
            )
        }

        niveles.forEachIndexed { indice, item ->
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        item.nombre,
                        modifier = Modifier.weight(1f),
                        fontWeight = FontWeight.Bold
                    )

                    EtiquetaPuntaje(item.puntaje, VerdeMenta)
                }

                Text(item.descripcion, fontSize = 13.sp)

                Quitar("Quitar nivel", !vm.cargando) {
                    niveles.removeAt(indice)
                }
            }
        }
    }

    // Agregar criterio

    OutlinedButton(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        enabled = !vm.cargando && criterio.isNotBlank() &&
                puntajeMaximo > 0 && niveles.isNotEmpty() &&
                niveles.all { it.puntaje in 0..puntajeMaximo },
        onClick = {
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
    ) {
        Text("+ Agregar criterio")
    }

    // Criterios agregados

    if (criterios.isNotEmpty()) {
        Titulo("Criterios agregados (${criterios.size})")
    }

    criterios.forEachIndexed { indice, item ->
        Tarjeta(MoradoClaro) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.nombre,
                    modifier = Modifier.weight(1f),
                    fontWeight = FontWeight.Bold
                )

                EtiquetaPuntaje(item.puntajeMaximo, Blanco)
            }

            if (!item.descripcion.isNullOrBlank()) {
                Text(item.descripcion.orEmpty(), fontSize = 13.sp)
            }

            HorizontalDivider()

            item.niveles.forEach {
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        it.nombre,
                        modifier = Modifier.weight(1f),
                        fontSize = 13.sp
                    )

                    Text(
                        "${it.puntaje} pts",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Quitar("Quitar criterio", !vm.cargando) {
                criterios.removeAt(indice)
            }
        }
    }

    // Resumen de puntaje

    Tarjeta(DoradoClaro) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Puntaje total", fontWeight = FontWeight.Bold)

                Text(
                    "${criterios.size} criterios agregados",
                    fontSize = 12.sp
                )
            }

            Text(
                "${criterios.sumOf { it.puntajeMaximo }} pts",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = VerdeInstitucional
            )
        }
    }

    Boton(
        "Guardar rúbrica",
        !vm.cargando && nombre.isNotBlank() && criterios.isNotEmpty()
    ) {
        vm.crearRubrica(
            nombre, descripcion,
            criterios.mapIndexed { i, item ->
                item.copy(
                    orden = i + 1,
                    niveles = item.niveles.mapIndexed { j, n ->
                        n.copy(orden = j + 1)
                    }
                )
            }
        )
    }

    HorizontalDivider()
    Titulo("📁 Mis rúbricas")

    if (vm.rubricas.isEmpty() && !vm.cargando) {
        Aviso("Todavía no hay rúbricas almacenadas.", MoradoClaro)
    }

    vm.rubricas.forEach { rubrica ->
        key(rubrica.id) {
            TarjetaRubrica(vm, rubrica)
        }
    }
}

@Composable
private fun TarjetaRubrica(
    vm: AcademicoViewModel,
    rubrica: RubricaDTO
) {
    var mostrarDetalles by remember { mutableStateOf(false) }

    Tarjeta {
        Titulo(rubrica.nombre)
        Text(rubrica.descripcion.orEmpty())

        if (vm.esRubricaLocal(rubrica)) {
            EstadoPendiente()
        }

        Aviso("Puntaje total: ${PuntajeTotal(rubrica)} pts", MoradoClaro)

        rubrica.criterios.sortedBy { it.orden }.forEach {
            Text("• ${it.nombre}: ${it.puntajeMaximo} pts")
        }

        Boton(
            if (mostrarDetalles) "Ocultar detalles" else "Ver detalles",
            !vm.cargando
        ) {
            mostrarDetalles = !mostrarDetalles
        }

        AnimatedVisibility(visible = mostrarDetalles) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetallesRubrica(rubrica)
            }
        }

        Desactivar(rubrica.nombre, !vm.cargando) {
            vm.eliminarRubrica(rubrica)
        }
    }
}

@Composable
private fun DetallesRubrica(rubrica: RubricaDTO) {
    rubrica.criterios.sortedBy { it.orden }.forEach { criterio ->
        Tarjeta(VerdeMenta) {
            Text(
                "${criterio.nombre} · ${criterio.puntajeMaximo} pts",
                fontWeight = FontWeight.Bold
            )

            Text(criterio.descripcion.orEmpty())

            criterio.niveles.sortedByDescending { it.puntaje }.forEach { nivel ->
                HorizontalDivider()

                Text(
                    "${nivel.nombre}: ${nivel.puntaje} pts",
                    fontWeight = FontWeight.Bold
                )

                Text(nivel.descripcion, fontSize = 12.sp)
            }
        }
    }
}

private fun PuntajeTotal(rubrica: RubricaDTO): Int =
    rubrica.puntajeTotal ?: rubrica.criterios.sumOf { it.puntajeMaximo }

// ==================== EVALUACIONES ====================

@Composable
private fun Evaluaciones(vm: AcademicoViewModel) {
    var nombre by remember { mutableStateOf("") }
    var descripcion by remember { mutableStateOf("") }
    var exigencia by remember { mutableStateOf("60") }

    var rubricaId by remember(vm.cursoSeleccionado?.id) {
        mutableStateOf<Int?>(null)
    }

    var abiertoId by remember(vm.cursoSeleccionado?.id) {
        mutableStateOf<Int?>(null)
    }

    Encabezado(
        "📋 Crear evaluación",
        "Planifica evaluaciones y revisa su progreso.",
        AzulClaro
    )

    SelectorCurso(vm)

    val curso = vm.cursoSeleccionado ?: return

    if (vm.esCursoLocal(curso)) {
        Aviso("Debes sincronizar el curso primero.", DoradoClaro)
        return
    }

    Tarjeta {
        Campo(nombre, "Nombre de la evaluación") { nombre = it }
        Campo(descripcion, "Descripción") { descripcion = it }
        Campo(exigencia, "Exigencia (%)") { exigencia = it }
    }

    Titulo("Seleccionar rúbrica")

    val rubricasDisponibles = vm.rubricas.filter {
        (it.id ?: 0) > 0 && it.activo != false
    }

    if (rubricasDisponibles.isEmpty()) {
        Aviso("Necesitas una rúbrica sincronizada.", DoradoClaro)
    }

    rubricasDisponibles.forEach { rubrica ->
        Opcion(
            rubrica.nombre,
            rubricaId == rubrica.id,
            !vm.cargando
        ) {
            rubricaId = rubrica.id
        }
    }

    if (vm.rubricas.any { vm.esRubricaLocal(it) }) {
        Text(
            "Las rúbricas pendientes aparecerán aquí cuando se sincronicen.",
            fontSize = 12.sp,
            color = TextoSecundario
        )
    }

    val porcentaje = exigencia.toIntOrNull()

    Boton(
        "Crear evaluación",
        !vm.cargando && nombre.isNotBlank() &&
                rubricaId != null &&
                rubricasDisponibles.any { it.id == rubricaId } &&
                porcentaje != null && porcentaje in 1..99
    ) {
        rubricaId?.let {
            vm.crearEvaluacion(nombre, descripcion, it, porcentaje ?: 60)
        }
    }

    HorizontalDivider()
    Titulo("Evaluaciones del curso")

    if (vm.evaluaciones.isEmpty() && !vm.cargando) {
        Aviso("No hay evaluaciones cargadas.")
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

                    if (!abierto) {
                        vm.seleccionarEvaluacion(evaluacion)
                    }
                }

                AnimatedVisibility(visible = abierto) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when {
                            vm.cargando ->
                                Text("Cargando detalles...")

                            vm.error != null ||
                                    vm.evaluacionSeleccionada?.id != evaluacion.id ->
                                Aviso("No se pudieron cargar los detalles.", RojoClaro)

                            else -> {
                                vm.rubricaSeleccionada?.let { rubrica ->
                                    Titulo("📝 ${rubrica.nombre}")
                                    Text(rubrica.descripcion.orEmpty())
                                    Text("Puntaje máximo: ${PuntajeTotal(rubrica)}")

                                    DetallesRubrica(rubrica)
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

// ==================== PROGRESO ====================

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
                total == 0 ->
                    "No hay estudiantes matriculados cargados."

                pendientes == 0 ->
                    "🎉 ¡Todos han sido calificados!"

                else ->
                    "Registra las notas pendientes desde la pestaña Notas."
            }
        )
    }
}

// ==================== CALIFICACIONES ====================

@Composable
private fun Calificaciones(vm: AcademicoViewModel) {
    Encabezado(
        "📊 Calificar estudiantes",
        "Evalúa y acompaña el progreso académico.",
        DoradoClaro
    )

    SelectorCurso(vm)

    val curso = vm.cursoSeleccionado ?: return

    if (vm.esCursoLocal(curso)) {
        Aviso("Debes sincronizar el curso primero.", DoradoClaro)
        return
    }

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
        Aviso("No hay evaluaciones cargadas para este curso.")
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
        (matricula.id ?: 0) > 0 &&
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
            when {
                vm.matriculas.isEmpty() ->
                    "No hay estudiantes matriculados."

                vm.matriculas.any { vm.esMatriculaLocal(it) } ->
                    "Hay matrículas pendientes de sincronización."

                else ->
                    "🎉 Todos los estudiantes ya fueron calificados."
            },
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
                    val cId = criterio.id
                    val nId = nivel.id

                    Opcion(
                        "${nivel.nombre} (${nivel.puntaje} pts)",
                        cId != null && nId != null && seleccionados[cId] == nId,
                        !vm.cargando
                    ) {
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

        Encabezado(
            "$puntaje / ${PuntajeTotal(rubrica)} pts",
            "Puntaje seleccionado",
            VerdeMenta
        )

        Campo(observacion, "Observación general") {
            observacion = it
        }

        Boton(
            "Registrar calificación",
            !vm.cargando && rubrica.criterios.isNotEmpty() &&
                    rubrica.criterios.all {
                        it.id != null && seleccionados.containsKey(it.id)
                    }
        ) {
            matriculaId?.let {
                vm.registrarCalificacion(
                    it,
                    seleccionados.toMap(),
                    observacion
                )
            }
        }
    }

    HorizontalDivider()
    Titulo("🏆 Calificaciones registradas")

    val notas = vm.calificaciones.filter {
        it.evaluacionId == evaluacion.id
    }

    if (notas.isEmpty() && vm.error == null) {
        Aviso("Todavía no hay calificaciones.")
    }

    notas.forEach { nota ->
        val matricula = vm.matriculas.find { it.id == nota.matriculaId }

        Tarjeta {
            Text(
                matricula?.let {
                    vm.obtenerNombreEstudiante(it.estudianteId)
                } ?: "Matrícula #${nota.matriculaId}",
                fontWeight = FontWeight.Bold
            )

            nota.nota?.let {
                TarjetaRendimiento(
                    it,
                    "Calificación",
                    mostrarMensaje = false
                )
            } ?: Text("Nota no disponible")

            Text("Puntaje: ${nota.puntajeObtenido ?: 0} pts")

            if (!nota.observacion.isNullOrBlank()) {
                Aviso("💬 ${nota.observacion.orEmpty()}")
            }
        }
    }
}

// ==================== COMPONENTES REUTILIZABLES ====================

@Composable
private fun SelectorCurso(vm: AcademicoViewModel) {
    Titulo("Seleccionar curso")

    if (vm.cursos.isEmpty() && !vm.cargando) {
        Aviso("No hay cursos registrados.")
    }

    vm.cursos.forEach { curso ->
        val nombre = if (vm.esCursoLocal(curso)) {
            "${curso.nombre} · Pendiente"
        } else {
            curso.nombre
        }

        Opcion(
            nombre,
            vm.cursoSeleccionado?.id == curso.id,
            !vm.cargando
        ) {
            vm.seleccionarCurso(curso)
        }
    }
}

@Composable
private fun EstadoPendiente() {
    Surface(
        color = DoradoClaro,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            "⏳ Pendiente de sincronización",
            modifier = Modifier.padding(
                horizontal = 10.dp,
                vertical = 6.dp
            ),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = TextoPrincipal
        )
    }
}

@Composable
private fun EtiquetaPuntaje(puntaje: Int, color: Color) {
    Surface(
        color = color,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            "$puntaje pts",
            modifier = Modifier.padding(8.dp),
            fontWeight = FontWeight.Bold,
            color = VerdeInstitucional
        )
    }
}

@Composable
private fun Encabezado(
    titulo: String,
    descripcion: String,
    color: Color
) {
    Tarjeta(color) {
        Titulo(titulo)

        Text(
            descripcion,
            fontSize = 13.sp,
            color = TextoSecundario
        )
    }
}

@Composable
private fun Titulo(texto: String) {
    Text(
        texto,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = VerdeInstitucional
    )
}

@Composable
private fun Aviso(
    texto: String,
    color: Color = AzulClaro
) {
    Tarjeta(color) {
        Text(texto, fontSize = 14.sp)
    }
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

// Campo de texto con ayuda opcional

@Composable
private fun Campo(
    valor: String,
    etiqueta: String,
    descripcion: String = "",
    ejemplo: String = "",
    onCambio: (String) -> Unit
) {
    var mostrarAyuda by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        placeholder = if (ejemplo.isNotBlank()) {
            { Text(ejemplo, fontSize = 13.sp) }
        } else null,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Blanco,
            unfocusedContainerColor = Blanco,
            focusedBorderColor = VerdeInstitucional,
            unfocusedBorderColor = VerdeInstitucional.copy(alpha = 0.25f)
        ),
        trailingIcon = if (descripcion.isNotBlank()) {
            {
                IconButton(onClick = { mostrarAyuda = true }) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = "Ayuda: $etiqueta",
                        tint = VerdeInstitucional.copy(alpha = 0.65f)
                    )
                }
            }
        } else null
    )

    if (mostrarAyuda) {
        AlertDialog(
            onDismissRequest = { mostrarAyuda = false },
            icon = {
                Icon(
                    Icons.Default.Info,
                    contentDescription = null,
                    tint = VerdeInstitucional
                )
            },
            title = { Text(etiqueta) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(descripcion)

                    if (ejemplo.isNotBlank()) {
                        Aviso(ejemplo, VerdeMenta)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { mostrarAyuda = false }) {
                    Text("Entendido", color = VerdeInstitucional)
                }
            }
        )
    }
}

@Composable
private fun Boton(
    texto: String,
    habilitado: Boolean,
    onClick: () -> Unit
) {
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
private fun Quitar(
    texto: String,
    habilitado: Boolean,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        enabled = habilitado
    ) {
        Text(texto, color = RojoSuave)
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
            RadioButton(
                seleccionado,
                onClick,
                enabled = habilitado
            )

            Text(
                texto,
                Modifier.weight(1f).padding(end = 12.dp)
            )
        }
    }
}

@Composable
private fun Desactivar(
    nombre: String,
    habilitado: Boolean,
    onConfirmar: () -> Unit
) {
    var mostrar by remember { mutableStateOf(false) }

    Quitar("Desactivar", habilitado) {
        mostrar = true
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