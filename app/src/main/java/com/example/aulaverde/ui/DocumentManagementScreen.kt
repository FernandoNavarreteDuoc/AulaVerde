
package com.example.aulaverde.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aulaverde.data.DocumentoDTO
import com.example.aulaverde.importador.ImportadorRubrica
import com.example.aulaverde.ui.theme.*
import com.example.aulaverde.viewmodel.AcademicoViewModel
import com.example.aulaverde.viewmodel.DocumentoViewModel
import kotlinx.coroutines.*
import java.io.File

@Composable
fun DocumentManagementScreen(
    viewModel: DocumentoViewModel = viewModel(),
    academicoViewModel: AcademicoViewModel? = null,
    puedeImportarRubricas: Boolean = false
) {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var archivo by remember { mutableStateOf<Uri?>(null) }
    var nombre by remember { mutableStateOf("") }
    var descripcion by remember { mutableStateOf("") }
    var busqueda by remember { mutableStateOf("") }

    var errorLocal by remember {
        mutableStateOf<String?>(null)
    }

    var preparando by remember { mutableStateOf(false) }
    var mostrarSubida by remember { mutableStateOf(false) }
    var soloDescargados by remember { mutableStateOf(false) }

    var eliminar by remember {
        mutableStateOf<DocumentoDTO?>(null)
    }

    var quitarDescarga by remember {
        mutableStateOf<DocumentoDTO?>(null)
    }

    var pdfAbierto by remember {
        mutableStateOf<File?>(null)
    }

    var wordAbierto by remember {
        mutableStateOf<File?>(null)
    }

    var archivoRubrica by remember {
        mutableStateOf<File?>(null)
    }

    var nombrePdf by remember { mutableStateOf("") }
    var nombreWord by remember { mutableStateOf("") }
    var nombreRubrica by remember { mutableStateOf("") }

    val ocupado = viewModel.cargando || preparando

    val documentos = viewModel.documentos.filter {

        val coincide =
            it.nombre.contains(busqueda, true) ||
                    it.descripcion.orEmpty().contains(busqueda, true)

        coincide &&
                (!soloDescargados || viewModel.estaDescargado(it))
    }

    // ==================== SELECTOR ====================

    val selector = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->

        if (uri != null) {

            try {

                nombre = obtenerNombre(context, uri)
                archivo = uri
                errorLocal = null

            } catch (e: Exception) {

                archivo = null
                nombre = ""
                errorLocal = "No se pudo seleccionar el archivo"
            }
        }
    }

    LaunchedEffect(viewModel.mensaje) {

        if (viewModel.mensaje == "Documento subido correctamente") {

            archivo = null
            nombre = ""
            descripcion = ""
            mostrarSubida = false
        }
    }

    // ==================== INTERFAZ ====================

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(FondoPrincipal)
            .imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        item {

            EncabezadoDocumentos(
                cantidad = viewModel.documentos.size,
                descargados = viewModel.descargados.size
            )
        }

        if (ocupado) {

            item {

                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = VerdeInstitucional,
                    trackColor = VerdeMenta
                )

                Text(
                    if (preparando) {
                        "Preparando archivo..."
                    } else {
                        "Procesando solicitud..."
                    },
                    color = TextoSecundario,
                    fontSize = 12.sp
                )
            }
        }

        item {
            AvisoConexionAuth(viewModel.cargando)
        }

        // ==================== SUBIDA ====================

        if (viewModel.puedeSubir) {

            item {

                BotonAuth(
                    titulo = if (mostrarSubida) {
                        "Cerrar formulario"
                    } else {
                        "Subir nuevo documento"
                    },
                    cargando = ocupado,
                    tituloCarga = "Procesando...",
                    onClick = {
                        mostrarSubida = !mostrarSubida
                    }
                )
            }

            if (mostrarSubida) {

                item {

                    TarjetaDocumento {

                        Text(
                            "Nuevo recurso académico",
                            fontWeight = FontWeight.Bold,
                            color = VerdeInstitucional
                        )

                        Surface(
                            onClick = {
                                selector.launch(arrayOf("*/*"))
                            },
                            enabled = !ocupado,
                            modifier = Modifier.fillMaxWidth(),
                            color = VerdeMenta,
                            shape = RoundedCornerShape(12.dp)
                        ) {

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                horizontalAlignment =
                                    Alignment.CenterHorizontally,
                                verticalArrangement =
                                    Arrangement.spacedBy(6.dp)
                            ) {

                                Icon(
                                    if (archivo == null) {
                                        Icons.Default.CloudUpload
                                    } else {
                                        Icons.Default.CheckCircle
                                    },
                                    contentDescription = null,
                                    tint = VerdeInstitucional,
                                    modifier = Modifier.size(36.dp)
                                )

                                Text(
                                    nombre.ifBlank {
                                        "Seleccionar archivo"
                                    },
                                    color = VerdeInstitucional
                                )

                                Text(
                                    "Cualquier formato · Máximo 20 MB",
                                    color = TextoSecundario,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        if (archivo != null) {

                            TextButton(
                                enabled = !ocupado,
                                onClick = {
                                    archivo = null
                                    nombre = ""
                                }
                            ) {

                                Text(
                                    "Quitar archivo",
                                    color = RojoSuave
                                )
                            }
                        }

                        OutlinedTextField(
                            value = descripcion,
                            onValueChange = {
                                descripcion = it
                            },
                            label = {
                                Text("Descripción")
                            },
                            enabled = !ocupado,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Button(
                            enabled = archivo != null && !ocupado,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VerdeInstitucional
                            ),
                            onClick = {

                                val uri = archivo ?: return@Button

                                preparando = true
                                errorLocal = null

                                scope.launch {

                                    try {

                                        val temporal =
                                            withContext(Dispatchers.IO) {

                                                copiarArchivo(
                                                    context,
                                                    uri,
                                                    nombre
                                                )
                                            }

                                        viewModel.subirDocumento(
                                            temporal,
                                            context.contentResolver
                                                .getType(uri)
                                                ?: "application/octet-stream",
                                            descripcion
                                        )

                                    } catch (e: CancellationException) {

                                        throw e

                                    } catch (e: Exception) {

                                        errorLocal = e.message
                                            ?: "Error al preparar archivo"

                                    } finally {

                                        preparando = false
                                    }
                                }
                            }
                        ) {

                            Text("Subir documento")
                        }
                    }
                }
            }
        }

        // ==================== MENSAJES ====================

        errorLocal?.let {

            item {
                MensajeAuth(it)
            }
        }

        viewModel.error?.let {

            item {
                MensajeAuth(it)
            }
        }

        viewModel.mensaje?.let {

            item {
                MensajeAuth(it, exitoso = true)
            }
        }

        // ==================== BUSCADOR ====================

        item {

            CampoAuth(
                valor = busqueda,
                onCambio = {
                    busqueda = it
                },
                etiqueta = "Buscar documentos",
                icono = Icons.Default.Search
            )
        }

        // ==================== FILTROS ====================

        item {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.spacedBy(8.dp)
            ) {

                FilterChip(
                    selected = !soloDescargados,
                    onClick = {
                        soloDescargados = false
                    },
                    label = {
                        Text("Todos")
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Default.FolderOpen,
                            null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VerdeMenta,
                        selectedLabelColor = VerdeInstitucional
                    )
                )

                FilterChip(
                    selected = soloDescargados,
                    onClick = {
                        soloDescargados = true
                    },
                    label = {
                        Text("Descargados")
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Download,
                            null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VerdeMenta,
                        selectedLabelColor = VerdeInstitucional
                    )
                )
            }
        }

        item {

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {

                Column(
                    modifier = Modifier.weight(1f)
                ) {

                    Text(
                        if (soloDescargados) {
                            "Documentos sin conexión"
                        } else {
                            "Documentos disponibles"
                        },
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = VerdeInstitucional
                    )

                    Text(
                        "${documentos.size} resultados",
                        fontSize = 12.sp,
                        color = TextoSecundario
                    )
                }

                IconButton(
                    enabled = !ocupado,
                    onClick = {
                        errorLocal = null
                        viewModel.listarDocumentos()
                    }
                ) {

                    Icon(
                        Icons.Default.Refresh,
                        "Actualizar documentos",
                        tint = VerdeInstitucional
                    )
                }
            }
        }

        // ==================== LISTADO VACÍO ====================

        if (documentos.isEmpty() && !ocupado) {

            item {

                TarjetaDocumento {

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment =
                            Alignment.CenterHorizontally,
                        verticalArrangement =
                            Arrangement.spacedBy(8.dp)
                    ) {

                        Icon(
                            Icons.Default.FolderOpen,
                            null,
                            tint = VerdeEsmeralda,
                            modifier = Modifier.size(48.dp)
                        )

                        Text(
                            when {

                                soloDescargados ->
                                    "No hay documentos descargados"

                                busqueda.isNotBlank() ->
                                    "No encontramos resultados"

                                else ->
                                    "Aún no hay documentos"
                            },
                            color = VerdeInstitucional,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // ==================== DOCUMENTOS ====================

        items(
            documentos,
            key = { it.id }
        ) { documento ->

            FichaDocumento(
                documento = documento,
                ocupado = ocupado,
                descargado = viewModel.estaDescargado(documento),
                puedeEliminar = viewModel.puedeEliminar(documento),

                puedeImportar =
                    puedeImportarRubricas &&
                            academicoViewModel != null &&
                            ImportadorRubrica.esCompatible(documento.nombre),

                onVer = {

                    errorLocal = null

                    val destino = File(
                        context.cacheDir,
                        "${documento.id}_${nombreSeguro(documento.nombre)}"
                    )

                    viewModel.descargarDocumento(
                        documento,
                        destino
                    ) { descargado ->

                        when {

                            esPdf(documento) -> {

                                nombrePdf = documento.nombre
                                pdfAbierto = descargado
                            }

                            esWord(documento) -> {

                                nombreWord = documento.nombre
                                wordAbierto = descargado
                            }

                            else -> {

                                abrirDocumento(
                                    context,
                                    descargado,
                                    documento.tipoArchivo
                                )
                            }
                        }
                    }
                },

                onImportar = {

                    errorLocal = null

                    val destino = File(
                        context.cacheDir,
                        "rubrica_${documento.id}_${nombreSeguro(documento.nombre)}"
                    )

                    viewModel.descargarDocumento(
                        documento,
                        destino
                    ) { descargado ->

                        nombreRubrica = documento.nombre
                        archivoRubrica = descargado
                    }
                },

                onDescargar = {

                    errorLocal = null

                    viewModel.guardarSinConexion(documento)
                },

                onQuitarDescarga = {

                    quitarDescarga = documento
                },

                onEliminar = {

                    eliminar = documento
                }
            )
        }

        item {
            PieAuth()
        }
    }

    // ==================== VISOR PDF ====================

    pdfAbierto?.let { pdf ->

        PdfViewerScreen(
            archivo = pdf,
            nombre = nombrePdf,
            onCerrar = {

                pdfAbierto = null
                nombrePdf = ""
                pdf.delete()
            }
        )
    }

    // ==================== VISOR WORD ====================

    wordAbierto?.let { word ->

        WordViewerScreen(
            archivo = word,
            nombre = nombreWord,
            onCerrar = {

                wordAbierto = null
                nombreWord = ""
                word.delete()
            }
        )
    }

    // ==================== IMPORTADOR ====================

    archivoRubrica?.let { documento ->

        if (
            puedeImportarRubricas &&
            academicoViewModel != null
        ) {

            ImportarRubricaScreen(
                viewModel = academicoViewModel,
                archivoInicial = documento,
                nombreInicial = nombreRubrica,
                onCerrar = {

                    archivoRubrica = null
                    nombreRubrica = ""
                    documento.delete()
                }
            )
        }
    }

    // ==================== QUITAR DESCARGA ====================

    quitarDescarga?.let { documento ->

        AlertDialog(
            onDismissRequest = {
                quitarDescarga = null
            },
            title = {
                Text("Quitar descarga")
            },
            text = {

                Text(
                    "Se eliminará la copia local de " +
                            "${documento.nombre}. " +
                            "El documento seguirá disponible en el servidor."
                )
            },
            confirmButton = {

                TextButton(
                    enabled = !ocupado,
                    onClick = {

                        viewModel.quitarDescarga(documento)
                        quitarDescarga = null
                    }
                ) {

                    Text(
                        "Quitar",
                        color = RojoSuave
                    )
                }
            },
            dismissButton = {

                TextButton(
                    onClick = {
                        quitarDescarga = null
                    }
                ) {

                    Text("Cancelar")
                }
            }
        )
    }

    // ==================== ELIMINAR DOCUMENTO ====================

    eliminar?.let { documento ->

        AlertDialog(
            onDismissRequest = {
                eliminar = null
            },
            title = {
                Text("Eliminar documento")
            },
            text = {

                Text(
                    "¿Deseas eliminar ${documento.nombre} " +
                            "del servidor? Esta acción no se puede deshacer."
                )
            },
            confirmButton = {

                TextButton(
                    enabled = !ocupado &&
                            viewModel.puedeEliminar(documento),
                    onClick = {

                        viewModel.eliminarDocumento(documento)
                        eliminar = null
                    }
                ) {

                    Text(
                        "Eliminar",
                        color = RojoSuave
                    )
                }
            },
            dismissButton = {

                TextButton(
                    onClick = {
                        eliminar = null
                    }
                ) {

                    Text("Cancelar")
                }
            }
        )
    }
}

// ==================== ENCABEZADO ====================

@Composable
private fun EncabezadoDocumentos(
    cantidad: Int,
    descargados: Int
) {

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = VerdeInstitucional
        )
    ) {

        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                Icon(
                    Icons.Default.FolderOpen,
                    contentDescription = null,
                    tint = Blanco,
                    modifier = Modifier.size(36.dp)
                )

                Column {

                    Text(
                        "Biblioteca académica",
                        color = Blanco,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )

                    Text(
                        "Documentos y recursos educativos",
                        color = Blanco.copy(alpha = 0.8f),
                        fontSize = 12.sp
                    )
                }
            }

            HorizontalDivider(
                color = Blanco.copy(alpha = 0.2f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.SpaceBetween
            ) {

                Text(
                    "$cantidad documentos",
                    color = Blanco,
                    fontSize = 13.sp
                )

                Text(
                    "$descargados descargados",
                    color = Blanco,
                    fontSize = 13.sp
                )
            }
        }
    }
}

// ==================== FICHA DOCUMENTO ====================

@Composable
private fun FichaDocumento(
    documento: DocumentoDTO,
    ocupado: Boolean,
    descargado: Boolean,
    puedeEliminar: Boolean,
    puedeImportar: Boolean,
    onVer: () -> Unit,
    onImportar: () -> Unit,
    onDescargar: () -> Unit,
    onQuitarDescarga: () -> Unit,
    onEliminar: () -> Unit
) {

    val pdf = esPdf(documento)
    val word = esWord(documento)

    val extension = documento.nombre
        .substringAfterLast(".", "")
        .uppercase()

    val tipo = when {

        pdf -> "PDF"
        word -> "WORD"

        else -> extension.ifBlank {
            "ARCHIVO"
        }
    }

    TarjetaDocumento {

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            Surface(
                color = if (pdf) RojoClaro else VerdeMenta,
                shape = RoundedCornerShape(12.dp)
            ) {

                Box(
                    modifier = Modifier.size(50.dp),
                    contentAlignment = Alignment.Center
                ) {

                    Icon(
                        if (pdf) {
                            Icons.Default.PictureAsPdf
                        } else {
                            Icons.Default.Description
                        },
                        null,
                        tint = if (pdf) {
                            RojoSuave
                        } else {
                            VerdeInstitucional
                        },
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {

                Text(
                    documento.nombre,
                    color = VerdeInstitucional,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    "$tipo · ${formatearTamano(documento.tamano)}",
                    color = TextoSecundario,
                    fontSize = 12.sp
                )
            }

            if (puedeEliminar) {

                IconButton(
                    enabled = !ocupado,
                    onClick = onEliminar
                ) {

                    Icon(
                        Icons.Default.DeleteOutline,
                        "Eliminar del servidor",
                        tint = RojoSuave
                    )
                }
            }
        }

        if (!documento.descripcion.isNullOrBlank()) {

            Text(
                documento.descripcion.orEmpty(),
                color = TextoSecundario,
                fontSize = 13.sp
            )
        }

        Text(
            "Subido: ${documento.fechaSubida}",
            color = TextoSecundario,
            fontSize = 11.sp
        )

        // ==================== ESTADO OFFLINE ====================

        Surface(
            color = if (descargado) {
                VerdeMenta
            } else {
                FondoPrincipal
            },
            shape = RoundedCornerShape(8.dp)
        ) {

            Row(
                modifier = Modifier.padding(
                    horizontal = 10.dp,
                    vertical = 6.dp
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {

                Icon(
                    if (descargado) {
                        Icons.Default.CheckCircle
                    } else {
                        Icons.Default.Cloud
                    },
                    contentDescription = null,
                    tint = if (descargado) {
                        VerdeInstitucional
                    } else {
                        TextoSecundario
                    },
                    modifier = Modifier.size(16.dp)
                )

                Text(
                    if (descargado) {
                        "Disponible sin conexión"
                    } else {
                        "Requiere Internet"
                    },
                    color = if (descargado) {
                        VerdeInstitucional
                    } else {
                        TextoSecundario
                    },
                    fontSize = 11.sp
                )
            }
        }

        HorizontalDivider(
            color = FondoPrincipal
        )

        // ==================== ACCIONES ====================

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            OutlinedButton(
                onClick = onVer,
                enabled = !ocupado,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    horizontal = 8.dp,
                    vertical = 8.dp
                )
            ) {

                Icon(
                    Icons.Default.Visibility,
                    null,
                    modifier = Modifier.size(18.dp)
                )

                Spacer(Modifier.width(6.dp))

                Text(
                    when {

                        pdf -> "Ver PDF"
                        word -> "Ver Word"
                        else -> "Abrir"
                    },
                    fontSize = 12.sp
                )
            }

            OutlinedButton(
                onClick = if (descargado) {
                    onQuitarDescarga
                } else {
                    onDescargar
                },
                enabled = !ocupado,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    horizontal = 6.dp,
                    vertical = 8.dp
                )
            ) {

                Icon(
                    if (descargado) {
                        Icons.Default.DeleteOutline
                    } else {
                        Icons.Default.Download
                    },
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (descargado) {
                        RojoSuave
                    } else {
                        VerdeInstitucional
                    }
                )

                Spacer(Modifier.width(4.dp))

                Text(
                    if (descargado) {
                        "Quitar descarga"
                    } else {
                        "Guardar offline"
                    },
                    fontSize = 11.sp,
                    color = if (descargado) {
                        RojoSuave
                    } else {
                        VerdeInstitucional
                    }
                )
            }
        }

        if (puedeImportar) {

            Button(
                onClick = onImportar,
                enabled = !ocupado,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VerdeInstitucional,
                    contentColor = Blanco
                )
            ) {

                Icon(
                    Icons.Default.Assignment,
                    null,
                    modifier = Modifier.size(18.dp)
                )

                Spacer(Modifier.width(8.dp))

                Text("Usar como rúbrica")
            }
        }
    }
}

// ==================== TARJETA ====================

@Composable
private fun TarjetaDocumento(
    contenido: @Composable ColumnScope.() -> Unit
) {

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Blanco
        ),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {

        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = contenido
        )
    }
}

// ==================== FUNCIONES AUXILIARES ====================

private fun esPdf(documento: DocumentoDTO): Boolean =

    documento.nombre.endsWith(
        ".pdf",
        ignoreCase = true
    ) || documento.tipoArchivo
        .substringBefore(';')
        .trim()
        .equals(
            "application/pdf",
            ignoreCase = true
        )

private fun esWord(documento: DocumentoDTO): Boolean =

    documento.nombre.endsWith(
        ".docx",
        ignoreCase = true
    ) || documento.tipoArchivo
        .substringBefore(';')
        .trim()
        .equals(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            ignoreCase = true
        )

private fun formatearTamano(tamano: Long): String =

    when {

        tamano >= 1024 * 1024 ->
            "%.1f MB".format(
                tamano / (1024.0 * 1024)
            )

        tamano >= 1024 ->
            "%.1f KB".format(
                tamano / 1024.0
            )

        else -> "$tamano B"
    }

private fun obtenerNombre(
    context: Context,
    uri: Uri
): String =

    context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null
    )?.use {

        if (it.moveToFirst()) {
            it.getString(0)
        } else {
            null
        }

    } ?: "documento"

private fun nombreSeguro(nombre: String): String =

    nombre.substringAfterLast('/')
        .substringAfterLast('\\')
        .take(150)
        .takeUnless {

            it.isBlank() ||
                    it == "." ||
                    it == ".."

        } ?: "documento"

private fun copiarArchivo(
    context: Context,
    uri: Uri,
    nombre: String
): File {

    val carpeta = File(
        context.cacheDir,
        "subidas"
    ).apply {
        mkdirs()
    }

    val archivo = File(
        carpeta,
        nombreSeguro(nombre)
    )

    try {

        val entrada = context.contentResolver
            .openInputStream(uri)
            ?: error("No se pudo leer el archivo")

        entrada.use { input ->

            archivo.outputStream().use { output ->

                val buffer = ByteArray(8192)
                var total = 0L

                while (true) {

                    val cantidad = input.read(buffer)

                    if (cantidad == -1) break

                    total += cantidad

                    require(
                        total <= 20L * 1024 * 1024
                    ) {
                        "El archivo supera los 20 MB"
                    }

                    output.write(
                        buffer,
                        0,
                        cantidad
                    )
                }
            }
        }

        return archivo

    } catch (e: Exception) {

        archivo.delete()
        throw e
    }
}

private fun abrirDocumento(
    context: Context,
    archivo: File,
    tipo: String
) {

    try {

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            archivo
        )

        val intent = Intent(
            Intent.ACTION_VIEW
        ).apply {

            setDataAndType(uri, tipo)

            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }

        context.startActivity(
            Intent.createChooser(
                intent,
                "Abrir documento"
            )
        )

    } catch (e: Exception) {

        Toast.makeText(
            context,
            "No se pudo abrir el documento",
            Toast.LENGTH_LONG
        ).show()
    }
}
