package com.example.aulaverde.ui

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.aulaverde.data.RubricaDTO
import com.example.aulaverde.importador.ImportadorRubrica
import com.example.aulaverde.ui.theme.*
import com.example.aulaverde.viewmodel.AcademicoViewModel
import kotlinx.coroutines.*
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportarRubricaScreen(
    viewModel: AcademicoViewModel,
    archivoInicial: File? = null,
    nombreInicial: String = "",
    onCerrar: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var nombreArchivo by remember { mutableStateOf("") }
    var texto by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var procesando by remember { mutableStateOf(false) }
    var guardando by remember { mutableStateOf(false) }
    var rubrica by remember { mutableStateOf<RubricaDTO?>(null) }

    val ocupado = procesando || guardando || viewModel.cargando

    fun convertirTexto() {
        error = null
        rubrica = null

        try {
            rubrica = ImportadorRubrica.convertir(texto)
        } catch (e: Exception) {
            error = e.message ?: "No se pudo interpretar la rúbrica"
        }
    }

    // Documento procedente de la biblioteca
    LaunchedEffect(archivoInicial, nombreInicial) {

        if (archivoInicial != null) {
            procesando = true
            error = null
            rubrica = null

            try {
                nombreArchivo = nombreInicial.ifBlank {
                    archivoInicial.name
                }

                texto = withContext(Dispatchers.IO) {
                    ImportadorRubrica.extraerTexto(
                        context,
                        archivoInicial,
                        nombreArchivo
                    )
                }

                convertirTexto()

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Error al importar documento"
            } finally {
                procesando = false
            }
        }
    }

    // Documento seleccionado desde el dispositivo
    val selector = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->

        if (uri != null) {
            procesando = true
            error = null
            rubrica = null
            texto = ""
            nombreArchivo = ""

            scope.launch {
                try {
                    val resultado = withContext(Dispatchers.IO) {

                        val nombre = context.contentResolver.query(
                            uri,
                            arrayOf(OpenableColumns.DISPLAY_NAME),
                            null, null, null
                        )?.use {
                            if (it.moveToFirst()) it.getString(0)
                            else null
                        } ?: error("No se encontró el nombre del archivo")

                        nombre to ImportadorRubrica.extraerTexto(
                            context, uri, nombre
                        )
                    }

                    nombreArchivo = resultado.first
                    texto = resultado.second
                    convertirTexto()

                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = e.message ?: "Error al importar documento"
                } finally {
                    procesando = false
                }
            }
        }
    }

    // Comprobar resultado del guardado
    LaunchedEffect(
        guardando,
        viewModel.cargando,
        viewModel.error,
        viewModel.mensaje
    ) {
        if (guardando && !viewModel.cargando) {

            if (viewModel.error != null) {
                error = viewModel.error
                guardando = false

            } else if (viewModel.mensaje != null) {
                guardando = false
                onCerrar()
            }
        }
    }

    Dialog(
        onDismissRequest = {
            if (!ocupado) onCerrar()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !ocupado,
            dismissOnClickOutside = false
        )
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = FondoPrincipal,
            topBar = {
                TopAppBar(
                    title = { Text("Importar rúbrica") },
                    navigationIcon = {
                        IconButton(
                            enabled = !ocupado,
                            onClick = onCerrar
                        ) {
                            Icon(Icons.Default.ArrowBack, "Volver")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = VerdeInstitucional,
                        titleContentColor = Blanco,
                        navigationIconContentColor = Blanco
                    )
                )
            }
        ) { padding ->

            Column(
                modifier = Modifier.fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {

                TarjetaImportacion(VerdeMenta) {
                    Text(
                        "Importar desde un documento",
                        fontWeight = FontWeight.Bold,
                        color = VerdeInstitucional
                    )

                    Text(
                        if (archivoInicial != null)
                            "Documento procedente de la biblioteca académica."
                        else
                            "Selecciona un PDF o Word para crear una rúbrica.",
                        fontSize = 13.sp
                    )
                }

                Button(
                    enabled = !ocupado,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        selector.launch(
                            arrayOf(
                                "application/pdf",
                                "application/vnd.openxmlformats-" +
                                        "officedocument.wordprocessingml.document"
                            )
                        )
                    }
                ) {
                    Icon(Icons.Default.UploadFile, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Seleccionar PDF o Word")
                }

                if (nombreArchivo.isNotBlank()) {
                    Text(
                        nombreArchivo,
                        fontWeight = FontWeight.Medium,
                        color = VerdeInstitucional
                    )
                }

                if (ocupado) {
                    LinearProgressIndicator(
                        Modifier.fillMaxWidth()
                    )

                    Text(
                        if (guardando) "Guardando rúbrica..."
                        else "Procesando documento...",
                        fontSize = 13.sp
                    )
                }

                if (texto.isNotBlank()) {

                    Text(
                        "Contenido extraído",
                        fontWeight = FontWeight.Bold,
                        color = VerdeInstitucional
                    )

                    Text(
                        "Revisa los criterios y puntajes antes de guardar.",
                        fontSize = 12.sp,
                        color = TextoSecundario
                    )

                    OutlinedTextField(
                        value = texto,
                        onValueChange = {
                            texto = it
                            rubrica = null
                            error = null
                        },
                        enabled = !ocupado,
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 6,
                        maxLines = 14,
                        label = { Text("Texto de la rúbrica") },
                        shape = RoundedCornerShape(14.dp)
                    )

                    OutlinedButton(
                        enabled = !ocupado,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { convertirTexto() }
                    ) {
                        Icon(Icons.Default.Refresh, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Procesar rúbrica")
                    }
                }

                error?.let {
                    TarjetaImportacion(RojoClaro) {
                        Text(it, color = RojoSuave)
                    }
                }

                rubrica?.let { resultado ->

                    Text(
                        "Vista previa",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = VerdeInstitucional
                    )

                    TarjetaImportacion(VerdeMenta) {
                        Text(
                            resultado.nombre,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = VerdeInstitucional
                        )

                        Text(resultado.descripcion.orEmpty())
                        Text("${resultado.criterios.size} criterios")

                        Text(
                            "Puntaje total: ${resultado.puntajeTotal}",
                            fontWeight = FontWeight.Bold,
                            color = VerdeInstitucional
                        )
                    }

                    resultado.criterios.forEach { criterio ->

                        TarjetaImportacion(Blanco) {

                            Text(
                                criterio.nombre,
                                fontWeight = FontWeight.Bold,
                                color = VerdeInstitucional
                            )

                            if (!criterio.descripcion.isNullOrBlank()) {
                                Text(
                                    criterio.descripcion.orEmpty(),
                                    fontSize = 13.sp
                                )
                            }

                            Text(
                                "Máximo: ${criterio.puntajeMaximo} puntos",
                                fontSize = 12.sp
                            )

                            HorizontalDivider()

                            criterio.niveles.forEach { nivel ->

                                Row(
                                    verticalAlignment =
                                        Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            nivel.nombre,
                                            fontWeight = FontWeight.Medium
                                        )

                                        Text(
                                            nivel.descripcion,
                                            fontSize = 12.sp,
                                            color = TextoSecundario
                                        )
                                    }

                                    Text(
                                        "${nivel.puntaje} pts",
                                        fontWeight = FontWeight.Bold,
                                        color = VerdeInstitucional
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        enabled = !ocupado,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            viewModel.limpiarMensajes()
                            error = null
                            guardando = true
                            viewModel.crearRubrica(resultado)
                        }
                    ) {
                        Icon(Icons.Default.Save, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Guardar rúbrica")
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaImportacion(
    color: androidx.compose.ui.graphics.Color,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = color
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = contenido
        )
    }
}