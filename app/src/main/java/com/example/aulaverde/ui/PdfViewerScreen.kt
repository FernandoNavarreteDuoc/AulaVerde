package com.example.aulaverde.ui

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.aulaverde.ui.theme.*
import kotlinx.coroutines.*
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
    archivo: File,
    nombre: String,
    onCerrar: () -> Unit
) {
    var pagina by remember(archivo) { mutableIntStateOf(0) }
    var totalPaginas by remember(archivo) { mutableIntStateOf(0) }
    var imagen by remember(archivo) { mutableStateOf<Bitmap?>(null) }
    var cargando by remember(archivo) { mutableStateOf(true) }
    var error by remember(archivo) { mutableStateOf<String?>(null) }

    var escala by remember { mutableFloatStateOf(1f) }
    var desplazamiento by remember { mutableStateOf(Offset.Zero) }

    val gestos = rememberTransformableState { zoom, movimiento, _ ->
        escala = (escala * zoom).coerceIn(1f, 5f)
        desplazamiento = if (escala > 1f)
            desplazamiento + movimiento else Offset.Zero
    }

    LaunchedEffect(archivo, pagina) {
        cargando = true
        error = null
        imagen = null
        escala = 1f
        desplazamiento = Offset.Zero

        try {
            val resultado = withContext(Dispatchers.IO) {
                renderizarPagina(archivo, pagina)
            }

            imagen = resultado.first
            totalPaginas = resultado.second

        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            error = "El PDF está protegido con contraseña."
        } catch (e: Exception) {
            error = "No se pudo visualizar el PDF."
        } finally {
            cargando = false
        }
    }

    Dialog(
        onDismissRequest = onCerrar,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = FondoPrincipal,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                nombre,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Visor PDF · Solo lectura",
                                fontSize = 12.sp
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onCerrar) {
                            Icon(Icons.Default.ArrowBack, "Volver")
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            escala = 1f
                            desplazamiento = Offset.Zero
                        }) {
                            Icon(Icons.Default.Refresh, "Restablecer zoom")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = VerdeInstitucional,
                        titleContentColor = Blanco,
                        navigationIconContentColor = Blanco,
                        actionIconContentColor = Blanco
                    )
                )
            },
            bottomBar = {
                Surface(
                    color = Blanco,
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            enabled = pagina > 0 && !cargando,
                            onClick = { pagina-- }
                        ) {
                            Icon(
                                Icons.Default.ChevronLeft,
                                "Página anterior"
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                if (totalPaginas > 0)
                                    "${pagina + 1} / $totalPaginas"
                                else "—",
                                fontWeight = FontWeight.Bold,
                                color = VerdeInstitucional
                            )
                            Text(
                                "Página actual",
                                fontSize = 11.sp,
                                color = TextoSecundario
                            )
                        }

                        IconButton(
                            enabled = pagina < totalPaginas - 1 && !cargando,
                            onClick = { pagina++ }
                        ) {
                            Icon(
                                Icons.Default.ChevronRight,
                                "Página siguiente"
                            )
                        }
                    }
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier.fillMaxSize()
                    .padding(padding)
                    .clipToBounds(),
                contentAlignment = Alignment.Center
            ) {
                when {
                    cargando -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                color = VerdeInstitucional
                            )
                            Text("Cargando página...")
                        }
                    }

                    error != null -> {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = RojoSuave,
                                modifier = Modifier.size(48.dp)
                            )

                            Text(error.orEmpty())

                            Button(onClick = onCerrar) {
                                Text("Volver a documentos")
                            }
                        }
                    }

                    imagen != null -> {
                        Image(
                            bitmap = imagen!!.asImageBitmap(),
                            contentDescription = "Página ${pagina + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                                .transformable(gestos)
                                .graphicsLayer {
                                    scaleX = escala
                                    scaleY = escala
                                    translationX = desplazamiento.x
                                    translationY = desplazamiento.y
                                }
                        )
                    }
                }
            }
        }
    }
}

private fun renderizarPagina(
    archivo: File,
    indice: Int
): Pair<Bitmap, Int> {

    require(archivo.exists() && archivo.length() > 0) {
        "El archivo no está disponible"
    }

    val descriptor = ParcelFileDescriptor.open(
        archivo,
        ParcelFileDescriptor.MODE_READ_ONLY
    )

    val renderer = try {
        PdfRenderer(descriptor)
    } catch (e: Exception) {
        descriptor.close()
        throw e
    }

    renderer.use { pdf ->
        require(pdf.pageCount > 0) {
            "El PDF no contiene páginas"
        }

        pdf.openPage(indice.coerceIn(0, pdf.pageCount - 1)).use { pagina ->

            val factor = 1800f / maxOf(pagina.width, pagina.height)

            val ancho = (pagina.width * factor).toInt().coerceAtLeast(1)
            val alto = (pagina.height * factor).toInt().coerceAtLeast(1)

            val bitmap = Bitmap.createBitmap(
                ancho,
                alto,
                Bitmap.Config.ARGB_8888
            )

            bitmap.eraseColor(android.graphics.Color.WHITE)

            pagina.render(
                bitmap,
                null,
                null,
                PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
            )

            return bitmap to pdf.pageCount
        }
    }
}