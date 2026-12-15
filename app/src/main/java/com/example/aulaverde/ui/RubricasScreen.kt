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
fun RubricasScreen(rolEtiqueta: String, viewModel: AcademicoViewModel) {
    var pestana by remember { mutableIntStateOf(0) }
    val pestanas = listOf("📚 Cursos", "📝 Rúbricas", "📋 Evaluaciones", "📊 Notas")
    val vm = viewModel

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
                        vm.limpiarMensajes()
                    },
                    text = { Text(nombre) }
                )
            }
        }

        if (vm.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())

        key(pestana) {
            Column(
                Modifier.weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                vm.error?.let { Aviso(it, RojoClaro) }
                vm.mensaje?.let { Aviso("✓ $it", VerdeMenta) }

                when (pestana) {
                    0 -> Cursos(vm)
                    1 -> Rubricas(vm)
                    2 -> Evaluaciones(vm)
                    3 -> Calificaciones(vm)
                }

                Boton("↻ Actualizar datos", !vm.cargando) {
                    when (pestana) {
                        1 -> vm.recargarRubricas()
                        2 -> if (vm.cursoSeleccionado != null)
                            vm.recargarEvaluaciones() else vm.cargarDatos()
                        3 -> if (vm.evaluacionSeleccionada != null)
                            vm.recargarCalificaciones() else vm.cargarDatos()
                        else -> vm.cargarDatos()
                    }
                }
            }
        }
    }
}

// ==================== CURSOS ====================

@Composable
private fun Cursos(vm: AcademicoViewModel) {
    var nombre by remember { mutableStateOf("") }
    var descripcion by remember { mutableStateOf("") }
    var busqueda by remember { mutableStateOf("") }

    Encabezado("📚 Crear curso", "Organiza tus asignaturas y estudiantes.", VerdeMenta)

    Tarjeta {
        Campo(nombre, "Nombre del curso") { nombre = it }
        Campo(descripcion, "Descripción") { descripcion = it }

        Boton("Crear curso", !vm.cargando && nombre.isNotBlank()) {
            vm.crearCurso(nombre, descripcion)
        }
    }

    SelectorCurso(vm)
    val curso = vm.cursoSeleccionado ?: return

    var editando by remember(curso.id) { mutableStateOf(false) }
    var nombreEditar by remember(curso.id) { mutableStateOf(curso.nombre) }
    var descripcionEditar by remember(curso.id) {
        mutableStateOf(curso.descripcion.orEmpty())
    }

    Tarjeta(VerdeMenta) {
        Titulo(curso.nombre)
        Text(curso.descripcion.orEmpty())
        EstadoPendiente(curso.id)
        Text("👥 ${vm.matriculas.size} estudiantes matriculados")

        Boton(if (editando) "Cancelar edición" else "Editar curso", !vm.cargando) {
            editando = !editando
            if (editando) {
                nombreEditar = curso.nombre
                descripcionEditar = curso.descripcion.orEmpty()
            }
        }

        AnimatedVisibility(editando) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Campo(nombreEditar, "Nombre del curso") { nombreEditar = it }
                Campo(descripcionEditar, "Descripción") { descripcionEditar = it }

                Boton("Guardar cambios", !vm.cargando && nombreEditar.isNotBlank()) {
                    vm.actualizarCurso(curso, nombreEditar, descripcionEditar)
                }
            }
        }

        Boton("Actualizar matrículas", !vm.cargando) { vm.recargarMatriculas() }

        Desactivar(curso.nombre, !vm.cargando) { vm.eliminarCurso(curso) }
    }

    Titulo("Estudiantes matriculados")

    if (vm.matriculas.isEmpty() && !vm.cargando)
        Aviso("No hay estudiantes matriculados cargados.")

    vm.matriculas.forEach { matricula ->
        key(matricula.id) {
            Tarjeta {
                Text(
                    "👤 ${vm.obtenerNombreEstudiante(matricula.estudianteId)}",
                    fontWeight = FontWeight.Bold
                )
                EstadoPendiente(matricula.id)
                Desactivar("matrícula", !vm.cargando) {
                    vm.eliminarMatricula(matricula)
                }
            }
        }
    }

    Titulo("Estudiantes disponibles")
    Campo(busqueda, "Buscar estudiante", ejemplo = "Nombre, apellido o correo") {
        busqueda = it
    }

    val matriculados = vm.matriculas.map { it.estudianteId }.toSet()
    val disponibles = vm.estudiantes.filter {
        it.activo && it.id !in matriculados &&
                "${it.nombre} ${it.apellido} ${it.correo}"
                    .contains(busqueda.trim(), ignoreCase = true)
    }

    if (disponibles.isEmpty() && !vm.cargando) {
        Aviso(
            when {
                vm.estudiantes.isEmpty() -> "No hay estudiantes almacenados."
                busqueda.isNotBlank() -> "No se encontraron coincidencias."
                else -> "No hay estudiantes disponibles."
            },
            DoradoClaro
        )
    }

    disponibles.forEach { estudiante ->
        key(estudiante.id) {
            Tarjeta {
                Text("${estudiante.nombre} ${estudiante.apellido}", fontWeight = FontWeight.Bold)
                Text(estudiante.correo, fontSize = 13.sp)
                Boton("Matricular", !vm.cargando) {
                    vm.matricularEstudiante(estudiante.id)
                }
            }
        }
    }
}

// ==================== RÚBRICAS ====================

@Composable
private fun Rubricas(vm: AcademicoViewModel) {
    var mostrarImportador by remember {
        mutableStateOf(false)
    }

    OutlinedButton(
        onClick = { mostrarImportador = true },
        enabled = !vm.cargando,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("📄 Importar rúbrica desde PDF o Word")
    }

    if (mostrarImportador) {
        ImportarRubricaScreen(
            viewModel = vm,
            onCerrar = {
                mostrarImportador = false
            }
        )
    }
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
    val total = criterios.sumOf { it.puntajeMaximo }

    Titulo("📝 Crear rúbrica")

    Tarjeta(VerdeMenta) {
        Titulo("01 · Datos generales")
        Text("Identifica tu rúbrica", fontSize = 13.sp)

        Campo(nombre, "Nombre de la rúbrica",
            "Nombre que identifica la rúbrica al crear una evaluación.",
            "Ej. Presentación oral") { nombre = it }

        Campo(descripcion, "Descripción",
            "Explica el objetivo general de la rúbrica.",
            "Ej. Evaluar una exposición") { descripcion = it }
    }

    Tarjeta(MoradoClaro) {
        Titulo("02 · Criterio de evaluación")
        Text("Define qué vas a evaluar", fontSize = 13.sp)

        Campo(criterio, "Nombre del criterio",
            "Aspecto específico que se evaluará.",
            "Ej. Dominio del contenido") { criterio = it }

        Campo(descripcionCriterio, "Descripción del criterio",
            "Explica qué se espera observar en el estudiante.",
            "Ej. Comprensión del tema") { descripcionCriterio = it }

        Campo(maximo, "Puntaje máximo",
            "Máxima cantidad de puntos del criterio.", "Ej. 10") {
            maximo = it.filter(Char::isDigit)
        }

        if (puntajeMaximo > 0) EtiquetaPuntaje(puntajeMaximo, Blanco)
    }

    Tarjeta(AzulClaro) {
        Titulo("03 · Niveles de desempeño")
        Text("Define los niveles que puede alcanzar el estudiante.", fontSize = 13.sp)

        Campo(nivel, "Nombre del nivel",
            "Nombre del nivel de desempeño.", "Ej. Excelente") { nivel = it }

        Campo(descripcionNivel, "Descripción del nivel",
            "Describe las características de este desempeño.",
            "Ej. Domina completamente el contenido") { descripcionNivel = it }

        Campo(puntos, "Puntaje del nivel",
            "Puntos obtenidos al alcanzar este nivel.", "Ej. 10") {
            puntos = it.filter(Char::isDigit)
        }

        Boton(
            "Agregar nivel",
            !vm.cargando && nivel.isNotBlank() && descripcionNivel.isNotBlank() &&
                    puntajeMaximo > 0 && puntajeNivel != null &&
                    puntajeNivel in 0..puntajeMaximo
        ) {
            niveles.add(
                NivelDesempenoDTO(
                    id = null,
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

        if (niveles.isEmpty())
            Text("Todavía no has agregado niveles.", fontSize = 13.sp)

        niveles.forEachIndexed { index, item ->
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(item.nombre, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    EtiquetaPuntaje(item.puntaje, VerdeMenta)
                }
                Text(item.descripcion, fontSize = 13.sp)
                Quitar("Quitar nivel", !vm.cargando) { niveles.removeAt(index) }
            }
        }
    }

    Boton(
        "Agregar criterio a la rúbrica",
        !vm.cargando && criterio.isNotBlank() && puntajeMaximo > 0 &&
                niveles.isNotEmpty() && niveles.all { it.puntaje in 0..puntajeMaximo }
    ) {
        criterios.add(
            CriterioDTO(
                id = null,
                nombre = criterio.trim(),
                descripcion = descripcionCriterio.trim(),
                puntajeMaximo = puntajeMaximo,
                orden = criterios.size + 1,
                niveles = niveles.mapIndexed { i, n -> n.copy(orden = i + 1) }
            )
        )

        criterio = ""
        descripcionCriterio = ""
        maximo = ""
        nivel = ""
        descripcionNivel = ""
        puntos = ""
        niveles.clear()
    }

    Tarjeta(DoradoClaro) {
        Titulo("04 · Resumen de la rúbrica")
        Text("${criterios.size} criterios agregados", fontWeight = FontWeight.Bold)
        Text("Puntaje total: $total pts")

        if (criterios.isEmpty())
            Text("Agrega al menos un criterio para guardar.", fontSize = 13.sp)

        criterios.forEachIndexed { index, item ->
            Tarjeta {
                Text("${index + 1}. ${item.nombre}", fontWeight = FontWeight.Bold)
                Text(item.descripcion.orEmpty())
                EtiquetaPuntaje(item.puntajeMaximo, MoradoClaro)

                item.niveles.forEach {
                    Text("• ${it.nombre}: ${it.puntaje} pts", fontSize = 13.sp)
                }

                Quitar("Quitar criterio", !vm.cargando) { criterios.removeAt(index) }
            }
        }

        Boton("Guardar rúbrica", !vm.cargando && nombre.isNotBlank() && criterios.isNotEmpty()) {
            vm.crearRubrica(
                RubricaDTO(
                    id = null,
                    nombre = nombre.trim(),
                    descripcion = descripcion.trim(),
                    puntajeTotal = total,
                    criterios = criterios.mapIndexed { i, c ->
                        c.copy(
                            orden = i + 1,
                            niveles = c.niveles.mapIndexed { j, n ->
                                n.copy(orden = j + 1)
                            }
                        )
                    }
                )
            )
        }
    }

    HorizontalDivider()
    Titulo("📁 Mis rúbricas")

    if (vm.rubricas.isEmpty() && !vm.cargando)
        Aviso("Todavía no hay rúbricas almacenadas.", MoradoClaro)

    vm.rubricas.forEach { rubrica ->
        key(rubrica.id) { TarjetaRubrica(vm, rubrica) }
    }
}

@Composable
private fun TarjetaRubrica(vm: AcademicoViewModel, rubrica: RubricaDTO) {
    var detalles by remember { mutableStateOf(false) }

    Tarjeta {
        Titulo(rubrica.nombre)
        Text(rubrica.descripcion.orEmpty())
        EstadoPendiente(rubrica.id)
        Aviso("Puntaje total: ${PuntajeTotal(rubrica)} pts", MoradoClaro)

        rubrica.criterios.sortedBy { it.orden }.forEach {
            Text("• ${it.nombre}: ${it.puntajeMaximo} pts")
        }

        Boton(if (detalles) "Ocultar detalles" else "Ver detalles", !vm.cargando) {
            detalles = !detalles
        }

        AnimatedVisibility(detalles) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetallesRubrica(rubrica)
            }
        }

        Desactivar(rubrica.nombre, !vm.cargando) { vm.eliminarRubrica(rubrica) }
    }
}

@Composable
private fun DetallesRubrica(rubrica: RubricaDTO) {
    rubrica.criterios.sortedBy { it.orden }.forEach { criterio ->
        Tarjeta(VerdeMenta) {
            Text("${criterio.nombre} · ${criterio.puntajeMaximo} pts", fontWeight = FontWeight.Bold)
            Text(criterio.descripcion.orEmpty())

            criterio.niveles.sortedByDescending { it.puntaje }.forEach { nivel ->
                HorizontalDivider()
                Text("${nivel.nombre}: ${nivel.puntaje} pts", fontWeight = FontWeight.Bold)
                Text(nivel.descripcion, fontSize = 12.sp)
            }
        }
    }
}

private fun PuntajeTotal(rubrica: RubricaDTO) =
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

    var mostrarDetalles by remember(vm.cursoSeleccionado?.id) {
        mutableStateOf(false)
    }

    Encabezado("📋 Crear evaluación", "Planifica evaluaciones y revisa su progreso.", AzulClaro)
    SelectorCurso(vm)

    val curso = vm.cursoSeleccionado ?: return
    EstadoPendiente(curso.id)

    Tarjeta {
        Campo(nombre, "Nombre de la evaluación") { nombre = it }
        Campo(descripcion, "Descripción") { descripcion = it }
        Campo(exigencia, "Exigencia (%)") {
            exigencia = it.filter(Char::isDigit)
        }
    }

    Titulo("Seleccionar rúbrica")

    val disponibles = vm.rubricas.filter {
        it.id != null && it.id != 0 && it.activo != false
    }

    if (disponibles.isEmpty())
        Aviso("Necesitas crear o descargar una rúbrica.", DoradoClaro)

    disponibles.forEach { rubrica ->
        Opcion(
            EtiquetaLocal(rubrica.nombre, rubrica.id),
            rubricaId == rubrica.id,
            !vm.cargando
        ) { rubricaId = rubrica.id }
    }

    val porcentaje = exigencia.toIntOrNull()

    Boton(
        "Crear evaluación",
        !vm.cargando && nombre.isNotBlank() && rubricaId != null &&
                disponibles.any { it.id == rubricaId } &&
                porcentaje != null && porcentaje in 1..99
    ) {
        rubricaId?.let {
            vm.crearEvaluacion(nombre, descripcion, it, porcentaje ?: 60)
        }
    }

    HorizontalDivider()
    Titulo("Evaluaciones del curso")

    if (vm.evaluaciones.isEmpty() && !vm.cargando)
        Aviso("No hay evaluaciones cargadas.")

    vm.evaluaciones.forEach { evaluacion ->
        key(evaluacion.id) {
            val abierto = mostrarDetalles &&
                    vm.evaluacionSeleccionada?.id == evaluacion.id

            Tarjeta {
                Aviso("📋 Evaluación académica", AzulClaro)
                Titulo(evaluacion.nombre)
                Text(evaluacion.descripcion.orEmpty())
                Text("📅 Fecha: ${evaluacion.fechaEvaluacion}")
                Text("Exigencia: ${evaluacion.exigencia}%")
                EstadoPendiente(evaluacion.id)

                Boton(
                    if (abierto) "Ocultar detalles" else "Ver detalles",
                    !vm.cargando && evaluacion.id != null
                ) {
                    mostrarDetalles = !abierto
                    if (!abierto) vm.seleccionarEvaluacion(evaluacion)
                }

                AnimatedVisibility(abierto) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (vm.cargando) {
                            Text("Cargando detalles...")
                        } else {
                            val rubrica = vm.rubricaSeleccionada

                            if (rubrica != null) {
                                Titulo("📝 ${rubrica.nombre}")
                                Text(rubrica.descripcion.orEmpty())
                                Text("Puntaje máximo: ${PuntajeTotal(rubrica)}")
                                EstadoPendiente(rubrica.id)
                                DetallesRubrica(rubrica)
                            } else {
                                Aviso("La rúbrica no está disponible localmente.", DoradoClaro)
                            }

                            ProgresoEvaluacion(vm, evaluacion)
                        }
                    }
                }

                Desactivar(evaluacion.nombre, !vm.cargando) {
                    mostrarDetalles = false
                    vm.eliminarEvaluacion(evaluacion)
                }
            }
        }
    }
}

// ==================== PROGRESO ====================

@Composable
private fun ProgresoEvaluacion(vm: AcademicoViewModel, evaluacion: EvaluacionDTO) {
    val ids = vm.matriculas.filter {
        it.cursoId == evaluacion.cursoId && it.activo != false
    }.mapNotNull { it.id }.toSet()

    val total = ids.size
    val calificados = vm.calificaciones.filter {
        it.evaluacionId == evaluacion.id && it.matriculaId in ids && it.nota != null
    }.map { it.matriculaId }.distinct().size

    val pendientes = (total - calificados).coerceAtLeast(0)
    val progreso = if (total > 0) calificados.toFloat() / total else 0f
    val animado by animateFloatAsState(progreso, label = "Progreso")

    Tarjeta(DoradoClaro) {
        Titulo("📊 Progreso de evaluación")
        Text("${(progreso * 100).toInt()}% completado", fontSize = 25.sp, fontWeight = FontWeight.Bold)

        LinearProgressIndicator(
            progress = { animado },
            modifier = Modifier.fillMaxWidth()
        )

        Text("👥 Matriculados: $total")
        Text("✅ Calificados: $calificados")
        Text("⏳ Pendientes: $pendientes")

        Text(
            when {
                total == 0 -> "No hay estudiantes matriculados cargados."
                pendientes == 0 -> "🎉 ¡Todos han sido calificados!"
                else -> "Registra las notas pendientes desde la pestaña Notas."
            }
        )
    }
}

// ==================== CALIFICACIONES ====================

@Composable
private fun Calificaciones(vm: AcademicoViewModel) {
    Encabezado("📊 Calificar estudiantes", "Evalúa y acompaña el progreso académico.", DoradoClaro)
    SelectorCurso(vm)

    val curso = vm.cursoSeleccionado ?: return
    EstadoPendiente(curso.id)

    Titulo("Seleccionar evaluación")

    vm.evaluaciones.forEach { evaluacion ->
        Opcion(
            EtiquetaLocal(evaluacion.nombre, evaluacion.id),
            vm.evaluacionSeleccionada?.id == evaluacion.id,
            !vm.cargando
        ) { vm.seleccionarEvaluacion(evaluacion) }
    }

    if (vm.evaluaciones.isEmpty() && !vm.cargando)
        Aviso("No hay evaluaciones cargadas para este curso.")

    val evaluacion = vm.evaluacionSeleccionada ?: return
    val rubrica = vm.rubricaSeleccionada

    if (rubrica == null) {
        if (!vm.cargando)
            Aviso("La rúbrica no está disponible localmente.", DoradoClaro)
        return
    }

    var matriculaId by remember(evaluacion.id) { mutableStateOf<Int?>(null) }
    var observacion by remember(evaluacion.id, matriculaId) { mutableStateOf("") }

    val seleccionados = remember(evaluacion.id, matriculaId, rubrica) {
        mutableStateMapOf<Int, Int>()
    }

    val notas = vm.calificaciones.filter { it.evaluacionId == evaluacion.id }
    val calificados = notas.map { it.matriculaId }.toSet()

    val disponibles = vm.matriculas.filter {
        it.id != null && it.id != 0 && it.activo != false &&
                it.cursoId == evaluacion.cursoId && it.id !in calificados
    }

    ProgresoEvaluacion(vm, evaluacion)
    Titulo("Seleccionar estudiante")

    if (disponibles.isEmpty() && !vm.cargando) {
        Aviso(
            if (vm.matriculas.isEmpty()) "No hay estudiantes matriculados."
            else "🎉 Todos los estudiantes disponibles ya fueron calificados.",
            DoradoClaro
        )
    }

    disponibles.forEach { matricula ->
        Opcion(
            EtiquetaLocal(vm.obtenerNombreEstudiante(matricula.estudianteId), matricula.id),
            matriculaId == matricula.id,
            !vm.cargando
        ) { matriculaId = matricula.id }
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
                        if (cId != null && nId != null)
                            seleccionados[cId] = nId
                    }

                    Text(nivel.descripcion, fontSize = 12.sp)
                }
            }
        }

        val puntaje = rubrica.criterios.sumOf { criterio ->
            val id = criterio.id?.let { seleccionados[it] }
            criterio.niveles.find { id != null && it.id == id }?.puntaje ?: 0
        }

        val completa = rubrica.criterios.isNotEmpty() && rubrica.criterios.all { criterio ->
            val id = criterio.id?.let { seleccionados[it] }
            id != null && criterio.niveles.any { it.id == id }
        }

        Encabezado("$puntaje / ${PuntajeTotal(rubrica)} pts", "Puntaje seleccionado", VerdeMenta)

        Campo(observacion, "Observación general") { observacion = it }

        Boton("Registrar calificación", !vm.cargando && completa) {
            matriculaId?.let {
                vm.registrarCalificacion(it, seleccionados.toMap(), observacion)
            }
        }
    }

    HorizontalDivider()
    Titulo("🏆 Calificaciones registradas")

    if (notas.isEmpty() && !vm.cargando)
        Aviso("Todavía no hay calificaciones.")

    notas.forEach { nota ->
        key(nota.id) { TarjetaCalificacion(vm, nota) }
    }
}

@Composable
private fun TarjetaCalificacion(vm: AcademicoViewModel, nota: CalificacionDTO) {
    val matricula = vm.matriculas.find { it.id == nota.matriculaId }
    val esLocal = vm.esCalificacionLocal(nota)

    Tarjeta {
        Text(
            matricula?.let { vm.obtenerNombreEstudiante(it.estudianteId) }
                ?: "Matrícula #${nota.matriculaId}",
            fontWeight = FontWeight.Bold
        )

        EstadoPendiente(nota.id)

        nota.nota?.let {
            TarjetaRendimiento(
                it,
                if (esLocal) "Nota provisional" else "Calificación",
                mostrarMensaje = false
            )
        } ?: Text("Nota no disponible")

        Text("Puntaje: ${nota.puntajeObtenido ?: 0} pts")

        if (esLocal) {
            Text(
                "La nota definitiva se confirmará al sincronizar.",
                fontSize = 12.sp,
                color = TextoSecundario
            )
        }

        if (!nota.observacion.isNullOrBlank())
            Aviso("💬 ${nota.observacion.orEmpty()}")

        if (esLocal) {
            Confirmacion(
                boton = "Eliminar calificación local",
                titulo = "Eliminar calificación",
                mensaje = "¿Deseas eliminar esta calificación pendiente de sincronización?",
                habilitado = !vm.cargando,
                confirmar = "Eliminar"
            ) { vm.eliminarCalificacion(nota) }
        }
    }
}

// ==================== COMPONENTES ====================

@Composable
private fun SelectorCurso(vm: AcademicoViewModel) {
    Titulo("Seleccionar curso")

    if (vm.cursos.isEmpty() && !vm.cargando)
        Aviso("No hay cursos registrados.")

    vm.cursos.forEach { curso ->
        Opcion(
            EtiquetaLocal(curso.nombre, curso.id),
            vm.cursoSeleccionado?.id == curso.id,
            !vm.cargando
        ) { vm.seleccionarCurso(curso) }
    }
}

private fun EtiquetaLocal(nombre: String, id: Int?) =
    if ((id ?: 0) < 0) "$nombre · Pendiente" else nombre

@Composable
private fun EstadoPendiente(id: Int?) {
    if ((id ?: 0) >= 0) return

    Surface(color = DoradoClaro, shape = RoundedCornerShape(8.dp)) {
        Text(
            "⏳ Pendiente de sincronización",
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = TextoPrincipal
        )
    }
}

@Composable
private fun EtiquetaPuntaje(puntaje: Int, color: Color) {
    Surface(color = color, shape = RoundedCornerShape(8.dp)) {
        Text(
            "$puntaje pts",
            Modifier.padding(8.dp),
            fontWeight = FontWeight.Bold,
            color = VerdeInstitucional
        )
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
    Text(texto, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = VerdeInstitucional)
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
private fun Campo(
    valor: String,
    etiqueta: String,
    descripcion: String = "",
    ejemplo: String = "",
    onCambio: (String) -> Unit
) {
    var ayuda by remember { mutableStateOf(false) }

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
                IconButton(onClick = { ayuda = true }) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = "Ayuda: $etiqueta",
                        tint = VerdeInstitucional.copy(alpha = 0.65f)
                    )
                }
            }
        } else null
    )

    if (ayuda) {
        AlertDialog(
            onDismissRequest = { ayuda = false },
            icon = {
                Icon(Icons.Default.Info, null, tint = VerdeInstitucional)
            },
            title = { Text(etiqueta) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(descripcion)
                    if (ejemplo.isNotBlank()) Aviso(ejemplo, VerdeMenta)
                }
            },
            confirmButton = {
                TextButton(onClick = { ayuda = false }) {
                    Text("Entendido", color = VerdeInstitucional)
                }
            }
        )
    }
}

@Composable
private fun Boton(texto: String, habilitado: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = habilitado,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
    ) { Text(texto) }
}

@Composable
private fun Quitar(texto: String, habilitado: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = habilitado) {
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
                selected = seleccionado,
                onClick = onClick,
                enabled = habilitado
            )
            Text(texto, Modifier.weight(1f).padding(end = 12.dp))
        }
    }
}

// ==================== CONFIRMACIONES ====================

@Composable
private fun Desactivar(nombre: String, habilitado: Boolean, onConfirmar: () -> Unit) {
    Confirmacion(
        boton = "Desactivar",
        titulo = "Confirmar",
        mensaje = "¿Deseas desactivar $nombre?",
        habilitado = habilitado,
        onConfirmar = onConfirmar
    )
}

@Composable
private fun Confirmacion(
    boton: String,
    titulo: String,
    mensaje: String,
    habilitado: Boolean,
    confirmar: String = "Confirmar",
    onConfirmar: () -> Unit
) {
    var mostrar by remember { mutableStateOf(false) }

    Quitar(boton, habilitado) { mostrar = true }

    if (mostrar) {
        AlertDialog(
            onDismissRequest = { mostrar = false },
            title = { Text(titulo) },
            text = { Text(mensaje) },
            confirmButton = {
                TextButton(
                    enabled = habilitado,
                    onClick = {
                        mostrar = false
                        onConfirmar()
                    }
                ) { Text(confirmar, color = RojoSuave) }
            },
            dismissButton = {
                TextButton(onClick = { mostrar = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}