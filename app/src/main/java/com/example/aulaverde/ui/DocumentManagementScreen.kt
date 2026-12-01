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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aulaverde.data.DocumentoDTO
import com.example.aulaverde.ui.theme.*
import com.example.aulaverde.viewmodel.DocumentoViewModel
import kotlinx.coroutines.*
import java.io.File

@Composable
fun DocumentManagementScreen(
    viewModel: DocumentoViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var archivo by remember { mutableStateOf<Uri?>(null) }
    var nombre by remember { mutableStateOf("") }
    var descripcion by remember { mutableStateOf("") }
    var busqueda by remember { mutableStateOf("") }
    var errorLocal by remember { mutableStateOf<String?>(null) }
    var preparando by remember { mutableStateOf(false) }
    var mostrarSubida by remember { mutableStateOf(false) }
    var eliminar by remember { mutableStateOf<DocumentoDTO?>(null) }

    val ocupado = viewModel.cargando || preparando

    val documentos = viewModel.documentos.filter {
        it.nombre.contains(busqueda, true) ||
                it.descripcion.orEmpty().contains(busqueda, true)
    }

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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(FondoPrincipal)
            .imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {

        item {
            EncabezadoDocumentos(viewModel.documentos.size)
        }

        if (ocupado) {
            item {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = VerdeInstitucional,
                    trackColor = VerdeMenta
                )
                Text(
                    if (preparando) "Preparando archivo..."
                    else "Procesando solicitud...",
                    color = TextoSecundario,
                    fontSize = 13.sp
                )
            }
        }

        item {
            AvisoConexionAuth(viewModel.cargando)
        }

        // Subida de documentos
        if (viewModel.puedeSubir) {
            item {
                BotonAuth(
                    titulo = if (mostrarSubida)
                        "Cerrar formulario"
                    else "Subir nuevo documento",
                    cargando = ocupado,
                    tituloCarga = "Procesando...",
                    onClick = { mostrarSubida = !mostrarSubida }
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
                            onClick = { selector.launch(arrayOf("*/*")) },
                            enabled = !ocupado,
                            modifier = Modifier.fillMaxWidth(),
                            color = VerdeMenta,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    if (archivo == null) Icons.Default.CloudUpload
                                    else Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = VerdeInstitucional,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    nombre.ifBlank { "Seleccionar archivo" },
                                    color = VerdeInstitucional
                                )
                                Text(
                                    "Cualquier formato · Máximo 20 MB",
                                    fontSize = 12.sp,
                                    color = TextoSecundario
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
                                Text("Quitar archivo", color = RojoSuave)
                            }
                        }

                        OutlinedTextField(
                            value = descripcion,
                            onValueChange = { descripcion = it },
                            label = { Text("Descripción") },
                            enabled = !ocupado,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )

                        Button(
                            enabled = archivo != null && !ocupado,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val uri = archivo ?: return@Button
                                preparando = true
                                errorLocal = null

                                scope.launch {
                                    try {
                                        val temporal = withContext(Dispatchers.IO) {
                                            copiarArchivo(context, uri, nombre)
                                        }

                                        viewModel.subirDocumento(
                                            temporal,
                                            context.contentResolver.getType(uri)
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

        // Mensajes
        errorLocal?.let { mensaje ->
            item { MensajeAuth(mensaje) }
        }

        viewModel.error?.let { mensaje ->
            item { MensajeAuth(mensaje) }
        }

        viewModel.mensaje?.let { mensaje ->
            item { MensajeAuth(mensaje, exitoso = true) }
        }

        // Buscador
        item {
            CampoAuth(
                valor = busqueda,
                onCambio = { busqueda = it },
                etiqueta = "Buscar documentos",
                icono = Icons.Default.Search
            )
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Documentos disponibles",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = VerdeInstitucional
                    )
                    Text(
                        "${documentos.size} resultados",
                        color = TextoSecundario,
                        fontSize = 12.sp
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

        if (documentos.isEmpty() && !ocupado) {
            item {
                TarjetaDocumento {
                    Column(
                        Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = VerdeEsmeralda,
                            modifier = Modifier.size(60.dp)
                        )
                        Text(
                            if (busqueda.isBlank())
                                "Aún no hay documentos"
                            else "No encontramos resultados",
                            color = VerdeInstitucional,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Listado
        items(documentos, key = { it.id }) { documento ->
            FichaDocumento(
                documento = documento,
                ocupado = ocupado,
                puedeEliminar = viewModel.puedeEliminar(documento),
                onVer = {
                    val destino = File(
                        context.cacheDir,
                        "${documento.id}_${nombreSeguro(documento.nombre)}"
                    )

                    viewModel.descargarDocumento(documento, destino) {
                        abrirDocumento(context, it, documento.tipoArchivo)
                    }
                },
                onEliminar = { eliminar = documento }
            )
        }

        item { PieAuth() }
    }

    // Confirmación de eliminación
    eliminar?.let { documento ->
        AlertDialog(
            onDismissRequest = { eliminar = null },
            icon = {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = null,
                    tint = RojoSuave
                )
            },
            title = { Text("Eliminar documento") },
            text = {
                Text("¿Deseas eliminar ${documento.nombre}? Esta acción no se puede deshacer.")
            },
            confirmButton = {
                TextButton(
                    enabled = !ocupado && viewModel.puedeEliminar(documento),
                    onClick = {
                        viewModel.eliminarDocumento(documento)
                        eliminar = null
                    }
                ) {
                    Text("Eliminar", color = RojoSuave)
                }
            },
            dismissButton = {
                TextButton(onClick = { eliminar = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

// Encabezado
@Composable
private fun EncabezadoDocumentos(cantidad: Int) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = VerdeInstitucional
        )
    ) {
        Column(
            Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                Icons.Default.FolderOpen,
                contentDescription = null,
                tint = DoradoSuave,
                modifier = Modifier.size(44.dp)
            )

            Text(
                "Biblioteca académica",
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold,
                color = Blanco
            )

            Text(
                "Material de estudio y recursos institucionales.",
                color = VerdeMenta,
                fontSize = 14.sp
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    cantidad.toString(),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = DoradoSuave
                )
                Text("Documentos disponibles", color = Blanco)
            }
        }
    }
}

// Tarjeta de documento
@Composable
private fun FichaDocumento(
    documento: DocumentoDTO,
    ocupado: Boolean,
    puedeEliminar: Boolean,
    onVer: () -> Unit,
    onEliminar: () -> Unit
) {
    val extension = documento.nombre
        .substringAfterLast('.', "").lowercase()

    val (tipo, fondo, color) = when {
        extension == "pdf" ->
            Triple("PDF", RojoClaro, RojoSuave)

        extension in listOf("doc", "docx") ->
            Triple("WORD", AzulClaro, AzulSuave)

        extension in listOf("xls", "xlsx", "csv") ->
            Triple("EXCEL", VerdeMenta, VerdeInstitucional)

        extension in listOf("ppt", "pptx") ->
            Triple("POWERPOINT", DoradoClaro, Color(0xFF956322))

        documento.tipoArchivo.startsWith("image/", true) ->
            Triple("IMAGEN", MoradoClaro, MoradoSuave)

        extension in listOf("zip", "rar", "7z") ->
            Triple("ZIP", DoradoClaro, Color(0xFF956322))

        else ->
            Triple(
                extension.uppercase().take(10).ifBlank { "ARCHIVO" },
                FondoPrincipal,
                TextoSecundario
            )
    }

    val icono = when (tipo) {
        "PDF" -> Icons.Default.PictureAsPdf
        "EXCEL" -> Icons.Default.TableChart
        "IMAGEN" -> Icons.Default.Image
        "POWERPOINT" -> Icons.Default.Slideshow
        "ZIP" -> Icons.Default.FolderZip
        else -> Icons.Default.Description
    }

    TarjetaDocumento {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(fondo, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icono,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(30.dp)
                )
            }

            Column(Modifier.weight(1f)) {
                Text(
                    documento.nombre,
                    fontWeight = FontWeight.Bold,
                    color = TextoPrincipal
                )
                Text(
                    "$tipo · ${formatearTamano(documento.tamano)}",
                    fontSize = 12.sp,
                    color = color
                )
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

        HorizontalDivider(color = FondoPrincipal)

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onVer,
                enabled = !ocupado,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Visibility, null)
                Spacer(Modifier.width(8.dp))
                Text("Abrir documento")
            }

            if (puedeEliminar) {
                FilledTonalIconButton(
                    onClick = onEliminar,
                    enabled = !ocupado,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = RojoClaro,
                        contentColor = RojoSuave
                    )
                ) {
                    Icon(Icons.Default.DeleteOutline, "Eliminar")
                }
            }
        }
    }
}

// Contenedor reutilizable
@Composable
private fun TarjetaDocumento(
    contenido: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Blanco),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = contenido
        )
    }
}

// Funciones auxiliares
private fun formatearTamano(bytes: Long): String = when {
    bytes >= 1024L * 1024 ->
        "%.1f MB".format(bytes / (1024.0 * 1024))

    bytes >= 1024 -> "${bytes / 1024} KB"
    else -> "$bytes B"
}

private fun obtenerNombre(context: Context, uri: Uri): String {
    return context.contentResolver.query(
        uri, arrayOf(OpenableColumns.DISPLAY_NAME),
        null, null, null
    )?.use {
        if (it.moveToFirst()) it.getString(0) else null
    } ?: "documento"
}

private fun nombreSeguro(nombre: String): String =
    nombre.substringAfterLast('/')
        .substringAfterLast('\\')
        .take(180)
        .takeUnless { it.isBlank() || it == "." || it == ".." }
        ?: "documento"

private fun copiarArchivo(
    context: Context,
    uri: Uri,
    nombre: String
): File {
    val carpeta = File(context.cacheDir, "subidas")
    carpeta.mkdirs()

    val archivo = File(carpeta, nombreSeguro(nombre))

    try {
        val entrada = context.contentResolver.openInputStream(uri)
            ?: error("No se pudo leer el archivo")

        entrada.use { input ->
            archivo.outputStream().use { output ->
                val buffer = ByteArray(8192)
                var total = 0L

                while (true) {
                    val cantidad = input.read(buffer)
                    if (cantidad == -1) break

                    total += cantidad
                    if (total > 20L * 1024 * 1024)
                        error("El archivo supera los 20 MB")

                    output.write(buffer, 0, cantidad)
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

        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, tipo)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(
            Intent.createChooser(intent, "Abrir documento")
        )
    } catch (e: Exception) {
        Toast.makeText(
            context,
            "No se pudo abrir el documento",
            Toast.LENGTH_LONG
        ).show()
    }
}