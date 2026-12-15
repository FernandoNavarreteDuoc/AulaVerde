
package com.example.aulaverde.ui

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.UploadFile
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    var mostrarEditor by remember { mutableStateOf(false) }
    var revisionConfirmada by remember { mutableStateOf(false) }

    var rubrica by remember {
        mutableStateOf<RubricaDTO?>(null)
    }

    val esPdf = nombreArchivo.endsWith(
        ".pdf",
        ignoreCase = true
    )

    val ocupado =
        procesando || guardando || viewModel.cargando

    // ==================== CONVERSIÓN ====================

    fun convertirTexto() {

        error = null
        rubrica = null
        revisionConfirmada = false

        try {
            rubrica = ImportadorRubrica.convertir(texto)
            mostrarEditor = false

        } catch (e: Exception) {

            error = e.message
                ?: "No se pudo interpretar la rúbrica."

            mostrarEditor = true
        }
    }

    fun procesarDocumento(
        nombre: String,
        extraer: suspend () -> String
    ) {
        if (procesando || guardando) return

        procesando = true
        nombreArchivo = nombre
        texto = ""
        error = null
        rubrica = null
        mostrarEditor = false
        revisionConfirmada = false

        scope.launch {

            try {

                texto = withContext(Dispatchers.IO) {
                    extraer()
                }

                convertirTexto()

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {

                error = e.message
                    ?: "No se pudo leer el documento."

            } finally {
                procesando = false
            }
        }
    }

    // ==================== SELECTOR ====================

    val selectorArchivo = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->

        if (uri != null) {

            val nombre = context.contentResolver
                .query(uri, null, null, null, null)
                ?.use { cursor ->

                    val indice = cursor.getColumnIndex(
                        OpenableColumns.DISPLAY_NAME
                    )

                    if (
                        cursor.moveToFirst() &&
                        indice >= 0
                    ) {
                        cursor.getString(indice)
                    } else {
                        null
                    }

                } ?: "Documento"

            if (!ImportadorRubrica.esCompatible(nombre)) {

                error =
                    "Selecciona un archivo PDF o Word (.docx)."

            } else {

                procesarDocumento(nombre) {

                    ImportadorRubrica.extraerTexto(
                        context,
                        uri,
                        nombre
                    )
                }
            }
        }
    }

    // Importación desde la biblioteca académica.

    LaunchedEffect(archivoInicial, nombreInicial) {

        if (archivoInicial != null) {

            val nombre = nombreInicial.ifBlank {
                archivoInicial.name
            }

            procesarDocumento(nombre) {

                ImportadorRubrica.extraerTexto(
                    context,
                    archivoInicial,
                    nombre
                )
            }
        }
    }

    // Resultado del guardado.

    LaunchedEffect(
        guardando,
        viewModel.cargando,
        viewModel.error,
        viewModel.mensaje
    ) {

        if (guardando && !viewModel.cargando) {

            if (!viewModel.error.isNullOrBlank()) {

                error = viewModel.error
                guardando = false

            } else if (
                !viewModel.mensaje.isNullOrBlank()
            ) {

                guardando = false
                onCerrar()
            }
        }
    }

    // ==================== INTERFAZ ====================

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
            containerColor = FondoPrincipal,
            topBar = {

                TopAppBar(
                    title = {
                        Text(
                            "Importar rúbrica",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {

                        IconButton(
                            onClick = onCerrar,
                            enabled = !ocupado
                        ) {
                            Icon(
                                Icons.Default.ArrowBack,
                                contentDescription = "Volver"
                            )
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
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                // ==================== DOCUMENTO ====================

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Blanco
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {

                            Icon(
                                Icons.Default.Description,
                                contentDescription = null,
                                tint = VerdeInstitucional,
                                modifier = Modifier.size(30.dp)
                            )

                            Text(
                                "Importar documento",
                                fontWeight = FontWeight.Bold,
                                color = VerdeInstitucional,
                                fontSize = 17.sp
                            )
                        }

                        Text(
                            "Selecciona una rúbrica en Word o PDF. " +
                                    "AulaVerde intentará reconocer los criterios, " +
                                    "niveles de desempeño y puntajes.",
                            color = TextoSecundario,
                            fontSize = 13.sp
                        )

                        Text(
                            "Compatible con texto estructurado, tablas " +
                                    "convencionales y PDF escaneados mediante OCR local.",
                            color = TextoSecundario,
                            fontSize = 12.sp
                        )

                        if (nombreArchivo.isNotBlank()) {

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        VerdeMenta,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {

                                Icon(
                                    Icons.Default.Description,
                                    contentDescription = null,
                                    tint = VerdeInstitucional
                                )

                                Column(
                                    modifier = Modifier.weight(1f)
                                ) {

                                    Text(
                                        nombreArchivo,
                                        color = VerdeInstitucional,
                                        fontSize = 13.sp
                                    )

                                    Text(
                                        if (esPdf) {
                                            "Documento PDF"
                                        } else {
                                            "Documento Word"
                                        },
                                        color = TextoSecundario,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {

                                selectorArchivo.launch(
                                    arrayOf(
                                        "application/pdf",
                                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                    )
                                )
                            },
                            enabled = !ocupado,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VerdeInstitucional
                            )
                        ) {

                            Icon(
                                Icons.Default.UploadFile,
                                contentDescription = null
                            )

                            Spacer(Modifier.width(8.dp))

                            Text(
                                if (nombreArchivo.isBlank()) {
                                    "Seleccionar documento"
                                } else {
                                    "Cambiar documento"
                                }
                            )
                        }
                    }
                }

                // ==================== PROCESAMIENTO ====================

                if (procesando) {

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = Blanco
                        )
                    ) {

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {

                            CircularProgressIndicator(
                                modifier = Modifier.size(26.dp),
                                color = VerdeInstitucional,
                                strokeWidth = 3.dp
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {

                                Text(
                                    if (esPdf) {
                                        "Analizando documento PDF..."
                                    } else {
                                        "Analizando documento Word..."
                                    },
                                    color = VerdeInstitucional,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp
                                )

                                if (esPdf) {
                                    Text(
                                        "Si está escaneado, se utilizará OCR local. " +
                                                "Esto puede tardar unos segundos.",
                                        color = TextoSecundario,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // ==================== ERRORES ====================

                error?.let { mensaje ->

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = RojoSuave
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {

                            Text(
                                mensaje,
                                color = RojoClaro,
                                fontSize = 13.sp
                            )

                            if (esPdf && rubrica == null) {

                                Text(
                                    "El reconocimiento de tablas y documentos " +
                                            "escaneados puede presentar errores. " +
                                            "Corrige el contenido detectado o utiliza " +
                                            "la versión Word del documento.",
                                    color = RojoClaro,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                // ==================== EDITOR ====================

                if (texto.isNotBlank() && !procesando) {

                    OutlinedButton(
                        onClick = {
                            mostrarEditor = !mostrarEditor
                        },
                        enabled = !ocupado,
                        modifier = Modifier.fillMaxWidth()
                    ) {

                        Icon(
                            Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )

                        Spacer(Modifier.width(8.dp))

                        Text(
                            if (mostrarEditor) {
                                "Ocultar contenido detectado"
                            } else {
                                "Editar contenido detectado"
                            }
                        )
                    }
                }

                if (mostrarEditor && !procesando) {

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = Blanco
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {

                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {

                            Text(
                                "Contenido detectado",
                                fontWeight = FontWeight.Bold,
                                color = VerdeInstitucional
                            )

                            Text(
                                "Puedes corregir los nombres, descripciones " +
                                        "y puntajes antes de guardar.",
                                color = TextoSecundario,
                                fontSize = 12.sp
                            )

                            if (rubrica == null) {

                                Text(
                                    "Formato requerido:",
                                    color = VerdeInstitucional,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp
                                )

                                Text(
                                    "RÚBRICA: Nombre\n" +
                                            "CRITERIO: Funcionalidad\n" +
                                            "NIVEL: Excelente | 10 | Descripción\n" +
                                            "NIVEL: Insuficiente | 0 | Descripción",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            FondoPrincipal,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .padding(10.dp),
                                    color = TextoSecundario,
                                    fontSize = 11.sp
                                )
                            }

                            OutlinedTextField(
                                value = texto,
                                onValueChange = {

                                    texto = it
                                    rubrica = null
                                    error = null
                                    revisionConfirmada = false
                                },
                                enabled = !ocupado,
                                modifier = Modifier.fillMaxWidth(),
                                label = {
                                    Text("Texto de la rúbrica")
                                },
                                minLines = 6,
                                maxLines = 12,
                                textStyle = LocalTextStyle.current.copy(
                                    fontSize = 13.sp
                                )
                            )

                            Button(
                                onClick = {
                                    convertirTexto()
                                },
                                enabled = !ocupado && texto.isNotBlank(),
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VerdeInstitucional
                                )
                            ) {

                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = null
                                )

                                Spacer(Modifier.width(8.dp))

                                Text("Procesar contenido")
                            }
                        }
                    }
                }

                // ==================== VISTA PREVIA ====================

                rubrica?.let { resultado ->

                    if (esPdf) {
                        AvisoRevisionPdf()
                    }

                    VistaPreviaRubricaImportada(resultado)

                    if (esPdf) {

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = Blanco
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {

                                Checkbox(
                                    checked = revisionConfirmada,
                                    onCheckedChange = {
                                        revisionConfirmada = it
                                    },
                                    enabled = !ocupado,
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = VerdeInstitucional
                                    )
                                )

                                Text(
                                    "Confirmo que los criterios, niveles, " +
                                            "descripciones y puntajes coinciden " +
                                            "con el PDF original.",
                                    modifier = Modifier.weight(1f),
                                    fontSize = 13.sp,
                                    color = VerdeInstitucional
                                )
                            }
                        }
                    }

                    // ==================== GUARDADO ====================

                    Button(
                        onClick = {

                            viewModel.limpiarMensajes()

                            error = null
                            guardando = true

                            viewModel.crearRubrica(resultado)
                        },
                        enabled = !ocupado &&
                                (!esPdf || revisionConfirmada),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VerdeInstitucional
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {

                        if (guardando) {

                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = Blanco,
                                strokeWidth = 2.dp
                            )

                            Spacer(Modifier.width(10.dp))

                            Text("Guardando rúbrica...")

                        } else {

                            Icon(
                                Icons.Default.Save,
                                contentDescription = null
                            )

                            Spacer(Modifier.width(8.dp))

                            Text("Guardar rúbrica")
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

// ==================== AVISO PDF Y OCR ====================

@Composable
private fun AvisoRevisionPdf() {

    Card(
        colors = CardDefaults.cardColors(
            containerColor = VerdeMenta
        ),
        shape = RoundedCornerShape(10.dp)
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            Icon(
                Icons.Default.Info,
                contentDescription = null,
                tint = VerdeInstitucional,
                modifier = Modifier.size(22.dp)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {

                Text(
                    "Revisión del documento PDF",
                    fontWeight = FontWeight.Bold,
                    color = VerdeInstitucional,
                    fontSize = 13.sp
                )

                Text(
                    "Las tablas PDF y el texto escaneado se reconocen " +
                            "automáticamente. Comprueba que no falten criterios " +
                            "y que las descripciones y puntajes sean correctos.",
                    color = VerdeInstitucional,
                    fontSize = 12.sp
                )
            }
        }
    }
}

// ==================== VISTA PREVIA ====================

@Composable
private fun VistaPreviaRubricaImportada(
    rubrica: RubricaDTO
) {

    val criterios = rubrica.criterios.orEmpty()

    val cantidadNiveles = criterios.sumOf {
        it.niveles.orEmpty().size
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = Blanco
        ),
        shape = RoundedCornerShape(14.dp)
    ) {

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {

                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = VerdeInstitucional
                )

                Text(
                    "Rúbrica reconocida",
                    fontWeight = FontWeight.Bold,
                    color = VerdeInstitucional,
                    fontSize = 16.sp
                )
            }

            Text(
                rubrica.nombre.orEmpty(),
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                color = VerdeInstitucional
            )

            if (!rubrica.descripcion.isNullOrBlank()) {

                Text(
                    rubrica.descripcion.orEmpty(),
                    color = TextoSecundario,
                    fontSize = 13.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {

                ResumenImportacion(
                    titulo = "Criterios",
                    valor = criterios.size.toString(),
                    modifier = Modifier.weight(1f)
                )

                ResumenImportacion(
                    titulo = "Niveles",
                    valor = cantidadNiveles.toString(),
                    modifier = Modifier.weight(1f)
                )

                ResumenImportacion(
                    titulo = "Puntaje",
                    valor = (rubrica.puntajeTotal ?: 0).toString(),
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider()

            Text(
                "Criterios de evaluación",
                fontWeight = FontWeight.Bold,
                color = VerdeInstitucional
            )

            criterios.forEachIndexed { indice, criterio ->

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = FondoPrincipal
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {

                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {

                            Icon(
                                Icons.Default.Assignment,
                                contentDescription = null,
                                tint = VerdeInstitucional,
                                modifier = Modifier.size(20.dp)
                            )

                            Spacer(Modifier.width(8.dp))

                            Text(
                                "${indice + 1}. ${criterio.nombre.orEmpty()}",
                                modifier = Modifier.weight(1f),
                                fontWeight = FontWeight.Bold,
                                color = VerdeInstitucional,
                                fontSize = 14.sp
                            )

                            Text(
                                "${criterio.puntajeMaximo ?: 0} pts",
                                fontWeight = FontWeight.Bold,
                                color = VerdeInstitucional,
                                fontSize = 13.sp
                            )
                        }

                        if (!criterio.descripcion.isNullOrBlank()) {

                            Text(
                                criterio.descripcion.orEmpty(),
                                color = TextoSecundario,
                                fontSize = 12.sp
                            )
                        }

                        criterio.niveles.orEmpty().forEach { nivel ->

                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = Blanco
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {

                                        Text(
                                            nivel.nombre.orEmpty(),
                                            modifier = Modifier.weight(1f),
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )

                                        Text(
                                            "${nivel.puntaje ?: 0} pts",
                                            color = VerdeInstitucional,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    }

                                    Text(
                                        nivel.descripcion.orEmpty(),
                                        color = TextoSecundario,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Text(
                "Revisa que los criterios y puntajes coincidan " +
                        "con el documento original antes de guardar.",
                color = TextoSecundario,
                fontSize = 12.sp
            )
        }
    }
}

// ==================== RESUMEN ====================

@Composable
private fun ResumenImportacion(
    titulo: String,
    valor: String,
    modifier: Modifier = Modifier
) {

    Column(
        modifier = modifier
            .background(
                VerdeMenta,
                RoundedCornerShape(10.dp)
            )
            .padding(
                vertical = 12.dp,
                horizontal = 4.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Text(
            valor,
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold,
            color = VerdeInstitucional
        )

        Text(
            titulo,
            fontSize = 11.sp,
            color = VerdeInstitucional
        )
    }
}
