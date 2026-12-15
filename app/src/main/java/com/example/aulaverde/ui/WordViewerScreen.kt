
package com.example.aulaverde.ui

import android.graphics.BitmapFactory
import android.util.Xml
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.aulaverde.ui.theme.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipFile

// ==================== MODELOS ====================

private sealed interface BloqueWord {

    data class Parrafo(
        val fragmentos: List<FragmentoWord>,
        val titulo: Boolean = false
    ) : BloqueWord

    data class Tabla(
        val filas: List<List<List<BloqueWord>>>
    ) : BloqueWord

    data class Imagen(
        val bitmap: ImageBitmap
    ) : BloqueWord
}

private data class FragmentoWord(
    val texto: String,
    val negrita: Boolean = false,
    val cursiva: Boolean = false,
    val tamano: Float? = null
)

// ==================== VISOR ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordViewerScreen(
    archivo: File,
    nombre: String,
    onCerrar: () -> Unit
) {
    var bloques by remember(archivo) {
        mutableStateOf<List<BloqueWord>>(emptyList())
    }

    var cargando by remember(archivo) {
        mutableStateOf(true)
    }

    var error by remember(archivo) {
        mutableStateOf<String?>(null)
    }

    LaunchedEffect(archivo) {
        cargando = true
        error = null

        try {
            bloques = withContext(Dispatchers.IO) {
                LectorWord.leer(archivo)
            }

            if (bloques.isEmpty()) {
                error = "El documento no contiene elementos compatibles."
            }

        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message
                ?: "No se pudo visualizar el documento."
        } finally {
            cargando = false
        }
    }

    Dialog(
        onDismissRequest = onCerrar,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false
        )
    ) {
        Scaffold(
            containerColor = FondoPrincipal,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                nombre,
                                fontSize = 15.sp,
                                maxLines = 1
                            )

                            Text(
                                "Word · Solo lectura",
                                fontSize = 11.sp,
                                color = VerdeMenta
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onCerrar) {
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
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VerdeMenta)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = VerdeInstitucional,
                        modifier = Modifier.size(18.dp)
                    )

                    Text(
                        "Vista de lectura. El formato puede variar respecto al original.",
                        color = VerdeInstitucional,
                        fontSize = 11.sp
                    )
                }

                when {
                    cargando -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = VerdeInstitucional
                                )

                                Text(
                                    "Abriendo documento Word...",
                                    color = VerdeInstitucional
                                )
                            }
                        }
                    }

                    error != null -> {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = RojoClaro
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                error.orEmpty(),
                                modifier = Modifier.padding(16.dp),
                                color = RojoSuave
                            )
                        }
                    }

                    else -> {
                        SelectionContainer {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp)
                                    .background(Blanco),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(bloques) { bloque ->
                                    MostrarBloqueWord(bloque)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== CONTENIDO ====================

@Composable
private fun MostrarBloqueWord(bloque: BloqueWord) {

    when (bloque) {

        is BloqueWord.Parrafo -> {

            val contenido = buildAnnotatedString {
                bloque.fragmentos.forEach { fragmento ->

                    withStyle(
                        SpanStyle(
                            fontWeight = if (
                                fragmento.negrita || bloque.titulo
                            ) FontWeight.Bold
                            else FontWeight.Normal,

                            fontStyle = if (fragmento.cursiva)
                                FontStyle.Italic
                            else FontStyle.Normal,

                            fontSize = (
                                    fragmento.tamano
                                        ?: if (bloque.titulo) 20f else 14f
                                    ).sp
                        )
                    ) {
                        append(fragmento.texto)
                    }
                }
            }

            if (contenido.isNotBlank()) {
                Text(
                    text = contenido,
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFF222222),
                    lineHeight = if (bloque.titulo) 26.sp else 21.sp
                )
            } else {
                Spacer(Modifier.height(6.dp))
            }
        }

        is BloqueWord.Imagen -> {
            Image(
                bitmap = bloque.bitmap,
                contentDescription = "Imagen del documento",
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                contentScale = ContentScale.Fit
            )
        }

        is BloqueWord.Tabla -> {
            TablaWord(bloque)
        }
    }
}

// ==================== TABLAS ====================

@Composable
private fun TablaWord(tabla: BloqueWord.Tabla) {

    val columnas = tabla.filas.maxOfOrNull { it.size } ?: 0

    if (columnas == 0) return

    val anchoCelda = if (columnas <= 2) 160.dp else 145.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 6.dp)
    ) {
        tabla.filas.forEachIndexed { indice, fila ->

            Row(
                modifier = Modifier.height(IntrinsicSize.Min)
            ) {
                repeat(columnas) { columna ->

                    val contenido = fila.getOrNull(columna).orEmpty()

                    Column(
                        modifier = Modifier
                            .width(anchoCelda)
                            .fillMaxHeight()
                            .background(
                                if (indice == 0) VerdeMenta
                                else Blanco
                            )
                            .border(
                                0.5.dp,
                                Color(0xFFB8C5BD)
                            )
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        contenido.forEach { bloque ->
                            MostrarBloqueWord(bloque)
                        }
                    }
                }
            }
        }
    }
}

// ==================== LECTOR WORD ====================

private object LectorWord {

    private const val LIMITE_ARCHIVO = 20L * 1024 * 1024
    private const val LIMITE_XML = 8 * 1024 * 1024
    private const val LIMITE_IMAGEN = 8 * 1024 * 1024
    private const val MAX_IMAGENES = 20

    private const val W =
        "http://schemas.openxmlformats.org/wordprocessingml/2006/main"

    private const val R =
        "http://schemas.openxmlformats.org/officeDocument/2006/relationships"

    private const val A =
        "http://schemas.openxmlformats.org/drawingml/2006/main"

    private const val REL =
        "http://schemas.openxmlformats.org/package/2006/relationships"

    fun leer(archivo: File): List<BloqueWord> {

        require(archivo.isFile) {
            "No se encontró el documento."
        }

        require(archivo.length() <= LIMITE_ARCHIVO) {
            "El documento supera los 20 MB."
        }

        return ZipFile(archivo).use { zip ->

            val contenido = leerEntrada(
                zip,
                "word/document.xml",
                LIMITE_XML
            ) ?: error("El archivo Word no es válido.")

            val relaciones = leerRelaciones(zip)
            val imagenes = mutableMapOf<String, ImageBitmap>()

            fun obtenerImagen(id: String): ImageBitmap? {

                imagenes[id]?.let { return it }

                if (imagenes.size >= MAX_IMAGENES) {
                    return null
                }

                val ruta = relaciones[id] ?: return null

                val datos = leerEntrada(
                    zip,
                    ruta,
                    LIMITE_IMAGEN
                ) ?: return null

                val dimensiones = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }

                BitmapFactory.decodeByteArray(
                    datos, 0, datos.size, dimensiones
                )

                if (
                    dimensiones.outWidth <= 0 ||
                    dimensiones.outHeight <= 0
                ) {
                    return null
                }

                var escala = 1

                while (
                    dimensiones.outWidth / escala > 1000 ||
                    dimensiones.outHeight / escala > 1000
                ) {
                    escala *= 2
                }

                val opciones = BitmapFactory.Options().apply {
                    inSampleSize = escala
                }

                val bitmap = BitmapFactory.decodeByteArray(
                    datos, 0, datos.size, opciones
                )?.asImageBitmap() ?: return null

                imagenes[id] = bitmap

                return bitmap
            }

            val parser = crearParser(contenido)

            var evento = parser.eventType

            while (evento != XmlPullParser.END_DOCUMENT) {

                if (
                    evento == XmlPullParser.START_TAG &&
                    parser.namespace == W &&
                    parser.name == "body"
                ) {
                    return@use leerBloques(
                        parser,
                        ::obtenerImagen,
                        0
                    )
                }

                evento = avanzar(parser)
            }

            error("No se encontró el contenido del documento.")
        }
    }

    // ==================== XML SEGURO ====================

    private fun crearParser(datos: ByteArray): XmlPullParser {

        return Xml.newPullParser().apply {

            setFeature(
                XmlPullParser.FEATURE_PROCESS_NAMESPACES,
                true
            )

            setFeature(
                XmlPullParser.FEATURE_PROCESS_DOCDECL,
                false
            )

            setInput(datos.inputStream(), null)
        }
    }

    private fun avanzar(parser: XmlPullParser): Int {

        val evento = parser.nextToken()

        require(evento != XmlPullParser.DOCDECL) {
            "El documento contiene una declaración XML no permitida."
        }

        if (evento == XmlPullParser.ENTITY_REF) {

            require(
                parser.name in listOf(
                    "amp", "lt", "gt", "apos", "quot"
                ) || parser.name.orEmpty().startsWith("#")
            ) {
                "El documento contiene una entidad XML no permitida."
            }
        }

        return evento
    }

    private fun saltarElemento(parser: XmlPullParser) {

        val profundidad = parser.depth

        while (true) {

            val evento = avanzar(parser)

            if (
                evento == XmlPullParser.END_TAG &&
                parser.depth == profundidad
            ) {
                return
            }

            if (evento == XmlPullParser.END_DOCUMENT) {
                return
            }
        }
    }

    private fun leerTexto(parser: XmlPullParser): String {

        val profundidad = parser.depth
        val resultado = StringBuilder()

        while (true) {

            when (avanzar(parser)) {

                XmlPullParser.TEXT,
                XmlPullParser.CDSECT,
                XmlPullParser.ENTITY_REF,
                XmlPullParser.IGNORABLE_WHITESPACE -> {
                    resultado.append(parser.text.orEmpty())
                }

                XmlPullParser.END_TAG -> {
                    if (parser.depth == profundidad) {
                        return resultado.toString()
                    }
                }

                XmlPullParser.END_DOCUMENT -> {
                    return resultado.toString()
                }
            }
        }
    }

    // ==================== BLOQUES ====================

    private fun leerBloques(
        parser: XmlPullParser,
        obtenerImagen: (String) -> ImageBitmap?,
        nivel: Int
    ): List<BloqueWord> {

        require(nivel <= 8) {
            "El documento contiene demasiados elementos anidados."
        }

        val profundidad = parser.depth
        val resultado = mutableListOf<BloqueWord>()

        while (true) {

            when (avanzar(parser)) {

                XmlPullParser.START_TAG -> {

                    if (parser.namespace != W) {
                        saltarElemento(parser)
                        continue
                    }

                    when (parser.name) {

                        "p" -> resultado.addAll(
                            leerParrafo(parser, obtenerImagen)
                        )

                        "tbl" -> resultado.add(
                            leerTabla(
                                parser,
                                obtenerImagen,
                                nivel + 1
                            )
                        )

                        "sdt", "sdtContent" -> resultado.addAll(
                            leerBloques(
                                parser,
                                obtenerImagen,
                                nivel + 1
                            )
                        )

                        else -> saltarElemento(parser)
                    }
                }

                XmlPullParser.END_TAG -> {
                    if (parser.depth == profundidad) {
                        return resultado
                    }
                }

                XmlPullParser.END_DOCUMENT -> {
                    return resultado
                }
            }
        }
    }

    // ==================== PÁRRAFOS ====================

    private fun leerParrafo(
        parser: XmlPullParser,
        obtenerImagen: (String) -> ImageBitmap?
    ): List<BloqueWord> {

        val profundidad = parser.depth

        val resultado = mutableListOf<BloqueWord>()
        val fragmentos = mutableListOf<FragmentoWord>()

        var titulo = false
        var negrita = false
        var cursiva = false
        var tamano: Float? = null

        fun guardarTexto() {

            if (fragmentos.isNotEmpty()) {

                resultado.add(
                    BloqueWord.Parrafo(
                        fragmentos.toList(),
                        titulo
                    )
                )

                fragmentos.clear()
            }
        }

        while (true) {

            when (avanzar(parser)) {

                XmlPullParser.START_TAG -> {

                    if (parser.namespace == W) {

                        when (parser.name) {

                            "r" -> {
                                negrita = false
                                cursiva = false
                                tamano = null
                            }

                            "pStyle" -> {

                                val estilo = parser
                                    .getAttributeValue(W, "val")
                                    .orEmpty()

                                titulo =
                                    estilo.startsWith("Heading", true) ||
                                            estilo.startsWith("Titulo", true) ||
                                            estilo.startsWith("Título", true) ||
                                            estilo.equals("Title", true)
                            }

                            "b" -> {
                                negrita = propiedadActiva(parser)
                            }

                            "i" -> {
                                cursiva = propiedadActiva(parser)
                            }

                            "sz" -> {

                                tamano = parser
                                    .getAttributeValue(W, "val")
                                    ?.toFloatOrNull()
                                    ?.div(2f)
                                    ?.coerceIn(8f, 40f)
                            }

                            "t" -> {

                                fragmentos.add(
                                    FragmentoWord(
                                        texto = leerTexto(parser),
                                        negrita = negrita,
                                        cursiva = cursiva,
                                        tamano = tamano
                                    )
                                )
                            }

                            "tab" -> {
                                fragmentos.add(
                                    FragmentoWord("    ")
                                )
                            }

                            "br", "cr" -> {
                                fragmentos.add(
                                    FragmentoWord("\n")
                                )
                            }

                            "drawing" -> {

                                guardarTexto()

                                resultado.addAll(
                                    leerImagenes(
                                        parser,
                                        obtenerImagen
                                    )
                                )
                            }
                        }
                    }
                }

                XmlPullParser.END_TAG -> {

                    if (parser.depth == profundidad) {

                        guardarTexto()

                        if (resultado.isEmpty()) {
                            resultado.add(
                                BloqueWord.Parrafo(emptyList())
                            )
                        }

                        return resultado
                    }
                }

                XmlPullParser.END_DOCUMENT -> {

                    guardarTexto()
                    return resultado
                }
            }
        }
    }

    private fun propiedadActiva(
        parser: XmlPullParser
    ): Boolean {

        return parser.getAttributeValue(W, "val")
            .orEmpty()
            .lowercase() !in listOf(
            "0", "false", "off"
        )
    }

    // ==================== IMÁGENES ====================

    private fun leerImagenes(
        parser: XmlPullParser,
        obtenerImagen: (String) -> ImageBitmap?
    ): List<BloqueWord> {

        val profundidad = parser.depth
        val resultado = mutableListOf<BloqueWord>()

        while (true) {

            when (avanzar(parser)) {

                XmlPullParser.START_TAG -> {

                    if (
                        parser.namespace == A &&
                        parser.name == "blip"
                    ) {

                        val id = parser
                            .getAttributeValue(R, "embed")
                            .orEmpty()

                        val imagen = obtenerImagen(id)

                        if (imagen != null) {

                            resultado.add(
                                BloqueWord.Imagen(imagen)
                            )

                        } else {

                            resultado.add(
                                BloqueWord.Parrafo(
                                    listOf(
                                        FragmentoWord(
                                            "[Imagen no compatible]"
                                        )
                                    )
                                )
                            )
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    if (parser.depth == profundidad) {
                        return resultado
                    }
                }

                XmlPullParser.END_DOCUMENT -> {
                    return resultado
                }
            }
        }
    }

    // ==================== TABLAS ====================

    private fun leerTabla(
        parser: XmlPullParser,
        obtenerImagen: (String) -> ImageBitmap?,
        nivel: Int
    ): BloqueWord.Tabla {

        require(nivel <= 8) {
            "El documento contiene demasiadas tablas anidadas."
        }

        val profundidad = parser.depth

        val filas = mutableListOf<List<List<BloqueWord>>>()

        while (true) {

            when (avanzar(parser)) {

                XmlPullParser.START_TAG -> {

                    if (
                        parser.namespace == W &&
                        parser.name == "tr"
                    ) {

                        filas.add(
                            leerFila(
                                parser,
                                obtenerImagen,
                                nivel
                            )
                        )

                    } else {
                        saltarElemento(parser)
                    }
                }

                XmlPullParser.END_TAG -> {

                    if (parser.depth == profundidad) {
                        return BloqueWord.Tabla(filas)
                    }
                }

                XmlPullParser.END_DOCUMENT -> {
                    return BloqueWord.Tabla(filas)
                }
            }
        }
    }

    private fun leerFila(
        parser: XmlPullParser,
        obtenerImagen: (String) -> ImageBitmap?,
        nivel: Int
    ): List<List<BloqueWord>> {

        val profundidad = parser.depth
        val celdas = mutableListOf<List<BloqueWord>>()

        while (true) {

            when (avanzar(parser)) {

                XmlPullParser.START_TAG -> {

                    if (
                        parser.namespace == W &&
                        parser.name == "tc"
                    ) {

                        celdas.add(
                            leerBloques(
                                parser,
                                obtenerImagen,
                                nivel
                            )
                        )

                    } else {
                        saltarElemento(parser)
                    }
                }

                XmlPullParser.END_TAG -> {

                    if (parser.depth == profundidad) {
                        return celdas
                    }
                }

                XmlPullParser.END_DOCUMENT -> {
                    return celdas
                }
            }
        }
    }

    // ==================== RELACIONES ====================

    private fun leerRelaciones(
        zip: ZipFile
    ): Map<String, String> {

        val contenido = leerEntrada(
            zip,
            "word/_rels/document.xml.rels",
            LIMITE_XML
        ) ?: return emptyMap()

        val parser = crearParser(contenido)
        val relaciones = mutableMapOf<String, String>()

        var evento = parser.eventType

        while (evento != XmlPullParser.END_DOCUMENT) {

            if (
                evento == XmlPullParser.START_TAG &&
                parser.namespace == REL &&
                parser.name == "Relationship"
            ) {

                val id = parser
                    .getAttributeValue(null, "Id")
                    .orEmpty()

                val destino = parser
                    .getAttributeValue(null, "Target")
                    .orEmpty()

                val tipo = parser
                    .getAttributeValue(null, "Type")
                    .orEmpty()

                val modo = parser
                    .getAttributeValue(null, "TargetMode")
                    .orEmpty()

                if (
                    id.isNotBlank() &&
                    tipo.endsWith("/image") &&
                    !modo.equals("External", true)
                ) {

                    val ruta = if (destino.startsWith("/")) {
                        destino.removePrefix("/")
                    } else {
                        "word/$destino"
                    }

                    if (
                        ruta.startsWith("word/media/") &&
                        !ruta.contains("..") &&
                        !ruta.contains('\\')
                    ) {
                        relaciones[id] = ruta
                    }
                }
            }

            evento = avanzar(parser)
        }

        return relaciones
    }

    // ==================== ARCHIVOS ZIP ====================

    private fun leerEntrada(
        zip: ZipFile,
        ruta: String,
        limite: Int
    ): ByteArray? {

        val entrada = zip.getEntry(ruta)
            ?: return null

        require(entrada.size <= limite) {
            "Un elemento del documento es demasiado grande."
        }

        return zip.getInputStream(entrada).use { input ->

            val salida = ByteArrayOutputStream()
            val buffer = ByteArray(8192)

            var total = 0L

            while (true) {

                val cantidad = input.read(buffer)

                if (cantidad == -1) break

                total += cantidad

                require(total <= limite) {
                    "Un elemento del documento supera el límite permitido."
                }

                salida.write(buffer, 0, cantidad)
            }

            salida.toByteArray()
        }
    }
}
