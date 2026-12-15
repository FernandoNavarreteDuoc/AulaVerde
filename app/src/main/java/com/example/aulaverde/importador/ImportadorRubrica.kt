
package com.example.aulaverde.importador

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.example.aulaverde.data.CriterioDTO
import com.example.aulaverde.data.NivelDesempenoDTO
import com.example.aulaverde.data.RubricaDTO
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.text.Normalizer
import java.util.Locale
import java.util.zip.ZipFile
import kotlin.math.abs

object ImportadorRubrica {

    private const val LIMITE = 20L * 1024 * 1024

    private data class DocumentoWord(
        val parrafos: List<String>,
        val tablas: List<List<List<String>>>
    )

    private data class NivelTabla(
        val nombre: String,
        val puntaje: Int
    )

    private data class FragmentoPdf(
        val texto: String,
        val x: Float,
        val y: Float,
        val ancho: Float,
        val alto: Float,
        val pagina: Int
    )

    private data class LineaPdf(
        val pagina: Int,
        val y: Float,
        val fragmentos: List<FragmentoPdf>
    )

    private data class BloquePdf(
        val texto: String,
        val inicio: Float,
        val fin: Float
    )

    private data class EncabezadoPdf(
        val indice: Int,
        val bloques: List<BloquePdf>
    )

    fun esCompatible(nombre: String): Boolean =
        nombre.substringAfterLast(".", "")
            .lowercase(Locale.ROOT) in listOf("pdf", "docx")

    // ==================== EXTRACCIÓN ====================

    suspend fun extraerTexto(
        context: Context,
        uri: Uri,
        nombre: String
    ): String {

        require(esCompatible(nombre)) {
            "Solo se permiten archivos PDF y Word (.docx)."
        }

        val temporal = File.createTempFile(
            "rubrica_",
            ".${nombre.substringAfterLast(".")}",
            context.cacheDir
        )

        try {
            val entrada = context.contentResolver.openInputStream(uri)
                ?: error("No se pudo abrir el documento.")

            entrada.use { origen ->
                temporal.outputStream().use { destino ->

                    val buffer = ByteArray(8192)
                    var total = 0L

                    while (true) {
                        val cantidad = origen.read(buffer)

                        if (cantidad == -1) break

                        total += cantidad

                        require(total <= LIMITE) {
                            "El documento supera los 20 MB."
                        }

                        destino.write(buffer, 0, cantidad)
                    }
                }
            }

            return extraerTexto(context, temporal, nombre)

        } finally {
            temporal.delete()
        }
    }

    suspend fun extraerTexto(
        context: Context,
        archivo: File,
        nombre: String
    ): String {

        require(archivo.isFile) {
            "No se encontró el documento."
        }

        require(archivo.length() <= LIMITE) {
            "El documento supera los 20 MB."
        }

        val texto = when (
            nombre.substringAfterLast(".").lowercase(Locale.ROOT)
        ) {
            "pdf" -> extraerPdf(context, archivo, nombre)
            "docx" -> extraerWord(archivo, nombre)
            else -> error("Formato de archivo no compatible.")
        }

        require(texto.isNotBlank()) {
            "No se pudo reconocer texto en el documento."
        }

        return texto.trim()
    }

    // ==================== PDF Y OCR ====================

    private suspend fun extraerPdf(
        context: Context,
        archivo: File,
        nombre: String
    ): String {

        PDFBoxResourceLoader.init(context.applicationContext)

        val textoOriginal = PDDocument.load(archivo).use { documento ->

            require(!documento.isEncrypted) {
                "El PDF está protegido."
            }

            require(documento.numberOfPages <= 100) {
                "El PDF supera las 100 páginas."
            }

            val texto = PDFTextStripper().apply {
                sortByPosition = true
            }.getText(documento)

            // PDF con formato estructurado.
            if (esFormatoEstructurado(texto)) {
                return texto
            }

            // PDF convencional con texto seleccionable.
            if (texto.count { it.isLetterOrDigit() } >= 40) {

                val extractor = ExtractorPosicionesPdf()
                extractor.getText(documento)

                val lineas = agruparLineas(extractor.fragmentos)

                val resultado = try {
                    reconocerTablaPdf(lineas, texto, nombre)
                } catch (e: IllegalArgumentException) {
                    null
                }

                return resultado ?: texto
            }

            texto
        }

        // PDF escaneado: reconocimiento local mediante ML Kit.
        val resultadoOcr = OcrRubrica.reconocer(archivo)

        if (esFormatoEstructurado(resultadoOcr.texto)) {
            return resultadoOcr.texto
        }

        val fragmentos = resultadoOcr.fragmentos.map {
            FragmentoPdf(
                texto = it.texto,
                x = it.x,
                y = it.y,
                ancho = it.ancho,
                alto = it.alto,
                pagina = it.pagina
            )
        }

        val lineas = agruparLineas(fragmentos)

        val textoReconocido = lineas.joinToString("\n") {
            unirFragmentos(it.fragmentos)
        }

        if (esFormatoEstructurado(textoReconocido)) {
            return textoReconocido
        }

        val resultado = try {
            reconocerTablaPdf(
                lineas,
                textoReconocido,
                nombre
            )
        } catch (e: IllegalArgumentException) {
            null
        }

        return resultado ?: textoReconocido.ifBlank {
            resultadoOcr.texto.ifBlank { textoOriginal }
        }
    }

    private class ExtractorPosicionesPdf : PDFTextStripper() {

        val fragmentos = mutableListOf<FragmentoPdf>()

        init {
            sortByPosition = true
        }

        override fun writeString(
            text: String,
            textPositions: MutableList<TextPosition>
        ) {
            textPositions.forEach { posicion ->

                val contenido = posicion.unicode.orEmpty()

                if (contenido.isNotEmpty()) {

                    require(fragmentos.size < 500_000) {
                        "El PDF contiene demasiado texto."
                    }

                    fragmentos.add(
                        FragmentoPdf(
                            texto = contenido,
                            x = posicion.xDirAdj,
                            y = posicion.yDirAdj,
                            ancho = posicion.widthDirAdj,
                            alto = posicion.heightDir,
                            pagina = currentPageNo
                        )
                    )
                }
            }
        }
    }

    // ==================== POSICIONES PDF ====================

    private fun agruparLineas(
        fragmentos: List<FragmentoPdf>
    ): List<LineaPdf> {

        val resultado = mutableListOf<LineaPdf>()

        fragmentos.groupBy { it.pagina }
            .toSortedMap()
            .forEach { (pagina, elementos) ->

                val ordenados = elementos.sortedBy { it.y }

                var grupo = mutableListOf<FragmentoPdf>()
                var posicionY = 0f

                fun guardarLinea() {
                    if (grupo.isNotEmpty()) {
                        resultado.add(
                            LineaPdf(
                                pagina = pagina,
                                y = posicionY,
                                fragmentos = grupo.sortedBy { it.x }
                            )
                        )
                    }
                }

                ordenados.forEach { fragmento ->

                    val tolerancia = maxOf(
                        2f,
                        fragmento.alto * 0.25f
                    )

                    if (
                        grupo.isEmpty() ||
                        abs(fragmento.y - posicionY) <= tolerancia
                    ) {

                        if (grupo.isEmpty()) {
                            posicionY = fragmento.y
                        }

                        grupo.add(fragmento)

                    } else {

                        guardarLinea()

                        grupo = mutableListOf(fragmento)
                        posicionY = fragmento.y
                    }
                }

                guardarLinea()
            }

        return resultado
    }

    private fun unirFragmentos(
        fragmentos: List<FragmentoPdf>
    ): String {

        val ordenados = fragmentos.sortedBy { it.x }

        val texto = StringBuilder()
        var anterior: FragmentoPdf? = null

        ordenados.forEach { actual ->

            val previo = anterior

            if (previo != null) {

                val espacio = actual.x -
                        (previo.x + previo.ancho)

                if (
                    espacio > maxOf(1f, actual.alto * 0.18f) &&
                    texto.isNotEmpty() &&
                    !texto.last().isWhitespace() &&
                    !actual.texto.first().isWhitespace()
                ) {
                    texto.append(" ")
                }
            }

            texto.append(actual.texto)
            anterior = actual
        }

        return limpiarEspacios(texto.toString())
    }

    private fun obtenerBloques(
        linea: LineaPdf
    ): List<BloquePdf> {

        val bloques = mutableListOf<BloquePdf>()
        var grupo = mutableListOf<FragmentoPdf>()

        fun guardarBloque() {

            if (grupo.isEmpty()) return

            val texto = unirFragmentos(grupo)

            if (texto.isNotBlank()) {
                bloques.add(
                    BloquePdf(
                        texto = texto,
                        inicio = grupo.minOf { it.x },
                        fin = grupo.maxOf { it.x + it.ancho }
                    )
                )
            }
        }

        linea.fragmentos.forEach { actual ->

            val anterior = grupo.lastOrNull()

            if (anterior != null) {

                val distancia = actual.x -
                        (anterior.x + anterior.ancho)

                val limite = maxOf(
                    9f,
                    actual.alto * 1.5f
                )

                if (distancia > limite) {
                    guardarBloque()
                    grupo = mutableListOf()
                }
            }

            grupo.add(actual)
        }

        guardarBloque()

        return bloques
    }

    private fun buscarEncabezadoPdf(
        lineas: List<LineaPdf>
    ): EncabezadoPdf? {

        lineas.forEachIndexed { indice, linea ->

            val bloques = obtenerBloques(linea)

            if (
                bloques.size >= 3 &&
                esColumnaCriterio(bloques.first().texto) &&
                bloques.drop(1).count {
                    extraerNivel(it.texto) != null
                } >= 2
            ) {
                return EncabezadoPdf(indice, bloques)
            }
        }

        return null
    }

    // ==================== TABLAS PDF ====================

    private fun reconocerTablaPdf(
        lineas: List<LineaPdf>,
        textoOriginal: String,
        nombre: String
    ): String? {

        val encabezado = buscarEncabezadoPdf(lineas)
            ?: return null

        val bloques = encabezado.bloques
        val cantidadColumnas = bloques.size

        val limites = bloques.zipWithNext().map { (a, b) ->
            (a.fin + b.inicio) / 2f
        }

        val tabla = mutableListOf<List<String>>()

        tabla.add(bloques.map { it.texto })

        var filaActual = MutableList(cantidadColumnas) { "" }
        var ultimaLinea: LineaPdf? = null

        fun guardarFila() {

            if (filaActual.first().isNotBlank()) {
                tabla.add(filaActual.toList())
            }

            filaActual = MutableList(cantidadColumnas) { "" }
        }

        fun distribuirLinea(
            linea: LineaPdf
        ): List<String> {

            val columnas = List(cantidadColumnas) {
                mutableListOf<FragmentoPdf>()
            }

            linea.fragmentos.forEach { fragmento ->

                val centro = fragmento.x +
                        fragmento.ancho / 2f

                val indice = limites.count {
                    centro >= it
                }

                columnas[indice].add(fragmento)
            }

            return columnas.map {
                unirFragmentos(it)
            }
        }

        for (linea in lineas.drop(encabezado.indice + 1)) {

            val textoLinea = unirFragmentos(linea.fragmentos)

            if (esFinTabla(textoLinea)) {
                break
            }

            val bloquesLinea = obtenerBloques(linea)

            // Encabezados repetidos en otras páginas.
            if (
                bloquesLinea.size >= 3 &&
                esColumnaCriterio(
                    bloquesLinea.first().texto
                ) &&
                bloquesLinea.drop(1).count {
                    extraerNivel(it.texto) != null
                } >= 2
            ) {
                guardarFila()
                ultimaLinea = null
                continue
            }

            if (
                normalizar(textoLinea).startsWith("PAGINA ") ||
                textoLinea.matches(Regex("""^\d+$"""))
            ) {
                continue
            }

            val celdas = distribuirLinea(linea)

            val primeraColumna = celdas.first()

            val nivelesConTexto = celdas.drop(1).count {
                it.isNotBlank()
            }

            val anterior = ultimaLinea

            val cambioPagina = anterior != null &&
                    anterior.pagina != linea.pagina

            val espacioVertical = if (
                anterior != null && !cambioPagina
            ) {
                linea.y - anterior.y
            } else {
                0f
            }

            val alto = linea.fragmentos
                .maxOfOrNull { it.alto } ?: 8f

            val filaCompleta = filaActual.all {
                it.isNotBlank()
            }

            val nuevaFila =
                primeraColumna.isNotBlank() &&
                        nivelesConTexto >= 2 &&
                        filaActual.first().isNotBlank() &&
                        filaCompleta &&
                        (
                                cambioPagina ||
                                        espacioVertical > maxOf(10f, alto * 1.5f)
                                )

            if (nuevaFila) {
                guardarFila()
            }

            celdas.forEachIndexed { indice, contenido ->

                if (contenido.isNotBlank()) {

                    filaActual[indice] = listOf(
                        filaActual[indice],
                        contenido
                    ).filter {
                        it.isNotBlank()
                    }.joinToString(" ")
                }
            }

            ultimaLinea = linea
        }

        guardarFila()

        if (tabla.size < 2) return null

        val parrafos = textoOriginal.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toList()

        return convertirTabla(tabla, parrafos, nombre)
    }

    private fun esFinTabla(texto: String): Boolean {

        val valor = normalizar(texto)

        return valor.startsWith("TOTAL") ||
                valor.startsWith("PUNTAJE TOTAL") ||
                valor.startsWith("PUNTAJE MAXIMO") ||
                valor.startsWith("PUNTAJE OBTENIDO") ||
                valor.startsWith("OBSERVACIONES") ||
                valor.startsWith("NOTA FINAL") ||
                valor.startsWith("NOTA:")
    }

    // ==================== WORD ====================

    private fun extraerWord(
        archivo: File,
        nombre: String
    ): String {

        val documento = leerWord(archivo)

        val textoOriginal =
            documento.parrafos.joinToString("\n")

        if (esFormatoEstructurado(textoOriginal)) {
            return textoOriginal
        }

        documento.tablas.forEach { tabla ->

            val resultado = convertirTabla(
                tabla,
                documento.parrafos,
                nombre
            )

            if (resultado != null) {
                return resultado
            }
        }

        return (
                documento.parrafos +
                        documento.tablas.flatMap { tabla ->
                            tabla.map { fila ->
                                fila.joinToString(" | ")
                            }
                        }
                ).joinToString("\n")
    }

    private fun leerWord(
        archivo: File
    ): DocumentoWord {

        val parrafos = mutableListOf<String>()
        val tablas = mutableListOf<List<List<String>>>()

        var tabla: MutableList<List<String>>? = null
        var fila: MutableList<String>? = null
        var celda: StringBuilder? = null
        var parrafo: StringBuilder? = null

        var profundidadTabla = 0

        ZipFile(archivo).use { zip ->

            val entrada = zip.getEntry("word/document.xml")
                ?: error("El documento Word no es válido.")

            require(entrada.size <= LIMITE) {
                "El contenido del documento es demasiado grande."
            }

            val contenido = zip.getInputStream(entrada).use { origen ->

                val salida = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0L

                while (true) {

                    val cantidad = origen.read(buffer)

                    if (cantidad == -1) break

                    total += cantidad

                    require(total <= LIMITE) {
                        "El contenido del documento supera los 20 MB."
                    }

                    salida.write(buffer, 0, cantidad)
                }

                salida.toByteArray()
            }

            contenido.inputStream().use { stream ->

                val parser = Xml.newPullParser()

                parser.setFeature(
                    XmlPullParser.FEATURE_PROCESS_NAMESPACES,
                    true
                )

                parser.setFeature(
                    XmlPullParser.FEATURE_PROCESS_DOCDECL,
                    false
                )

                parser.setInput(stream, null)

                var evento = parser.eventType

                while (evento != XmlPullParser.END_DOCUMENT) {

                    when (evento) {

                        XmlPullParser.START_TAG -> {

                            when (parser.name) {

                                "tbl" -> {
                                    profundidadTabla++

                                    if (profundidadTabla == 1) {
                                        tabla = mutableListOf()
                                    }
                                }

                                "tr" -> {
                                    if (profundidadTabla == 1) {
                                        fila = mutableListOf()
                                    }
                                }

                                "tc" -> {
                                    if (profundidadTabla == 1) {
                                        celda = StringBuilder()
                                    }
                                }

                                "p" -> {
                                    if (profundidadTabla <= 1) {
                                        parrafo = StringBuilder()
                                    }
                                }

                                "t" -> {
                                    if (profundidadTabla <= 1) {
                                        parrafo?.append(parser.nextText())
                                    }
                                }

                                "tab", "br" -> {
                                    if (profundidadTabla <= 1) {
                                        parrafo?.append(" ")
                                    }
                                }
                            }
                        }

                        XmlPullParser.END_TAG -> {

                            when (parser.name) {

                                "p" -> {

                                    if (profundidadTabla <= 1) {

                                        val texto = parrafo
                                            ?.toString()
                                            ?.trim()
                                            .orEmpty()

                                        if (texto.isNotBlank()) {

                                            val celdaActual = celda

                                            if (celdaActual != null) {

                                                if (celdaActual.isNotEmpty()) {
                                                    celdaActual.append(" ")
                                                }

                                                celdaActual.append(texto)

                                            } else if (
                                                profundidadTabla == 0
                                            ) {
                                                parrafos.add(texto)
                                            }
                                        }

                                        parrafo = null
                                    }
                                }

                                "tc" -> {

                                    if (profundidadTabla == 1) {

                                        fila?.add(
                                            celda?.toString()
                                                ?.trim()
                                                .orEmpty()
                                        )

                                        celda = null
                                    }
                                }

                                "tr" -> {

                                    if (profundidadTabla == 1) {

                                        fila?.let {
                                            tabla?.add(it.toList())
                                        }

                                        fila = null
                                    }
                                }

                                "tbl" -> {

                                    if (profundidadTabla == 1) {

                                        tabla?.let {
                                            if (it.isNotEmpty()) {
                                                tablas.add(it.toList())
                                            }
                                        }

                                        tabla = null
                                    }

                                    profundidadTabla--
                                }
                            }
                        }
                    }

                    evento = parser.next()
                }
            }
        }

        return DocumentoWord(parrafos, tablas)
    }

    // ==================== CONVERSIÓN DE TABLAS ====================

    private fun convertirTabla(
        tabla: List<List<String>>,
        parrafos: List<String>,
        nombreArchivo: String
    ): String? {

        val indiceEncabezado = tabla.indexOfFirst { fila ->

            fila.size >= 3 &&
                    esColumnaCriterio(fila.first()) &&
                    fila.drop(1).count {
                        extraerNivel(it) != null
                    } >= 2
        }

        if (indiceEncabezado == -1) return null

        val encabezados = tabla[indiceEncabezado]

        val columnasNiveles = encabezados.mapIndexedNotNull {
                indice, texto ->

            if (indice == 0) {
                null
            } else {
                extraerNivel(texto)?.let {
                    indice to it
                }
            }
        }

        if (columnasNiveles.size < 2) return null

        val columnaDescripcion = encabezados.indexOfFirst {

            normalizar(it) in listOf(
                "DESCRIPCION",
                "DESCRIPCION CRITERIO",
                "DESCRIPCION DEL CRITERIO",
                "INDICADOR"
            )
        }

        val nombreRubrica = obtenerNombreRubrica(
            parrafos,
            nombreArchivo
        )

        val descripcion = obtenerDescripcion(parrafos)

        val resultado = StringBuilder()

        resultado.appendLine(
            "RÚBRICA: ${limpiar(nombreRubrica)}"
        )

        if (descripcion.isNotBlank()) {
            resultado.appendLine(
                "DESCRIPCIÓN: ${limpiar(descripcion)}"
            )
        }

        var cantidadCriterios = 0

        tabla.drop(indiceEncabezado + 1).forEach { fila ->

            val criterio = fila.firstOrNull()
                ?.trim()
                .orEmpty()

            if (criterio.isBlank()) return@forEach

            if (
                esFinTabla(criterio) ||
                normalizar(criterio) == "NOTA"
            ) {
                return@forEach
            }

            require(columnasNiveles.all { (indice, _) ->
                indice < fila.size
            }) {
                "La fila '$criterio' tiene columnas incompletas."
            }

            resultado.appendLine()

            resultado.appendLine(
                "CRITERIO: ${limpiar(criterio)}"
            )

            if (columnaDescripcion > 0) {

                val descripcionCriterio =
                    fila.getOrNull(columnaDescripcion).orEmpty()

                if (descripcionCriterio.isNotBlank()) {
                    resultado.appendLine(
                        "DESCRIPCIÓN CRITERIO: " +
                                limpiar(descripcionCriterio)
                    )
                }
            }

            columnasNiveles.forEach { (indice, nivel) ->

                val descripcionNivel = fila[indice].trim()

                require(descripcionNivel.isNotBlank()) {
                    "Falta la descripción del nivel " +
                            "'${nivel.nombre}' en '$criterio'."
                }

                resultado.appendLine(
                    "NIVEL: ${limpiar(nivel.nombre)} | " +
                            "${nivel.puntaje} | " +
                            limpiar(descripcionNivel)
                )
            }

            cantidadCriterios++
        }

        return if (cantidadCriterios > 0) {
            resultado.toString().trim()
        } else {
            null
        }
    }

    // ==================== FUNCIONES AUXILIARES ====================

    private fun esColumnaCriterio(
        texto: String
    ): Boolean {

        val valor = normalizar(texto)

        return valor.contains("CRITERIO") ||
                valor.contains("INDICADOR") ||
                valor == "ASPECTO" ||
                valor == "DIMENSION"
    }

    private fun extraerNivel(
        texto: String
    ): NivelTabla? {

        val patron = Regex(
            """^(.+?)\s*[\(\[]?\s*(\d+)\s*(?:pts?\.?|puntos?)?\s*[\)\]]?\s*$""",
            RegexOption.IGNORE_CASE
        )

        val coincidencia = patron.matchEntire(
            limpiar(texto)
        ) ?: return null

        val nombre = coincidencia.groupValues[1]
            .trim()
            .trimEnd('(', '[', '-', ':')
            .trim()

        val puntaje = coincidencia.groupValues[2]
            .toIntOrNull() ?: return null

        if (
            nombre.isBlank() ||
            puntaje !in 0..1000
        ) {
            return null
        }

        return NivelTabla(nombre, puntaje)
    }

    private fun obtenerNombreRubrica(
        parrafos: List<String>,
        nombreArchivo: String
    ): String {

        val titulo = parrafos.firstOrNull {

            val texto = normalizar(it)

            texto.startsWith("RUBRICA") &&
                    !texto.startsWith("RUBRICAS")
        }

        if (titulo != null) {

            return titulo.substringAfter(":", titulo)
                .trim()
                .ifBlank {
                    nombreArchivo.substringBeforeLast(".")
                }
        }

        return nombreArchivo
            .substringBeforeLast(".")
            .replace("_", " ")
            .replace("-", " ")
    }

    private fun obtenerDescripcion(
        parrafos: List<String>
    ): String {

        val indice = parrafos.indexOfFirst {

            val texto = normalizar(it)

            texto.startsWith("INSTRUCCIONES") ||
                    texto.startsWith("DESCRIPCION DE LA EVALUACION")
        }

        if (indice == -1) return ""

        return parrafos.drop(indice + 1)
            .takeWhile {

                val texto = normalizar(it)

                !texto.startsWith("MATRIZ") &&
                        !texto.startsWith("CRITERIO") &&
                        !texto.startsWith("TABLA") &&
                        !esFinTabla(texto)
            }
            .joinToString(" ")
            .trim()
    }

    private fun esFormatoEstructurado(
        texto: String
    ): Boolean {

        val etiquetas = texto.lineSequence()
            .map {
                normalizar(it.substringBefore(":"))
            }
            .toSet()

        return "RUBRICA" in etiquetas &&
                "CRITERIO" in etiquetas &&
                "NIVEL" in etiquetas
    }

    private fun limpiarEspacios(texto: String): String =
        texto.replace(Regex("\\s+"), " ").trim()

    private fun limpiar(texto: String): String =
        limpiarEspacios(texto.replace("|", "/"))

    private fun normalizar(texto: String): String =
        Normalizer.normalize(
            texto.trim(),
            Normalizer.Form.NFD
        )
            .replace(Regex("\\p{M}+"), "")
            .uppercase(Locale.ROOT)

    // ==================== CONVERSIÓN A DTO ====================

    fun convertir(texto: String): RubricaDTO {

        var nombreRubrica = ""
        var descripcionRubrica = ""

        var nombreCriterio = ""
        var descripcionCriterio = ""

        val criterios = mutableListOf<CriterioDTO>()
        val niveles = mutableListOf<NivelDesempenoDTO>()

        fun guardarCriterio() {

            if (nombreCriterio.isBlank()) return

            require(niveles.size >= 2) {
                "El criterio '$nombreCriterio' necesita al menos dos niveles."
            }

            require(criterios.none {
                normalizar(it.nombre.orEmpty()) ==
                        normalizar(nombreCriterio)
            }) {
                "El criterio '$nombreCriterio' está repetido."
            }

            val maximo = niveles.maxOf {
                it.puntaje ?: 0
            }

            require(maximo > 0) {
                "El criterio '$nombreCriterio' debe tener un puntaje mayor a cero."
            }

            criterios.add(
                CriterioDTO(
                    id = null,
                    nombre = nombreCriterio,
                    descripcion = descripcionCriterio,
                    puntajeMaximo = maximo,
                    orden = criterios.size + 1,
                    niveles = niveles.toList()
                )
            )

            nombreCriterio = ""
            descripcionCriterio = ""
            niveles.clear()
        }

        texto.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEachIndexed { indice, linea ->

                require(linea.contains(":")) {
                    "No se reconoce el formato de la línea ${indice + 1}: $linea"
                }

                val etiqueta = normalizar(
                    linea.substringBefore(":")
                )

                val contenido = linea
                    .substringAfter(":")
                    .trim()

                when (etiqueta) {

                    "RUBRICA" -> {

                        require(nombreRubrica.isBlank()) {
                            "El documento contiene más de una rúbrica."
                        }

                        nombreRubrica = contenido
                    }

                    "DESCRIPCION" -> {
                        descripcionRubrica = contenido
                    }

                    "CRITERIO" -> {

                        guardarCriterio()

                        require(contenido.isNotBlank()) {
                            "El nombre del criterio está vacío."
                        }

                        nombreCriterio = contenido
                    }

                    "DESCRIPCION CRITERIO" -> {

                        require(nombreCriterio.isNotBlank()) {
                            "La descripción debe pertenecer a un criterio."
                        }

                        descripcionCriterio = contenido
                    }

                    "NIVEL" -> {

                        require(nombreCriterio.isNotBlank()) {
                            "El nivel debe pertenecer a un criterio."
                        }

                        val partes = contenido
                            .split("|", limit = 3)
                            .map { it.trim() }

                        require(partes.size == 3) {
                            "Formato de nivel incorrecto: $contenido"
                        }

                        val nombre = partes[0]

                        val puntaje = partes[1].toIntOrNull()
                            ?: error("Puntaje inválido en '$nombre'.")

                        val descripcion = partes[2]

                        require(nombre.isNotBlank()) {
                            "El nombre del nivel está vacío."
                        }

                        require(descripcion.isNotBlank()) {
                            "El nivel '$nombre' necesita una descripción."
                        }

                        require(puntaje in 0..1000) {
                            "El puntaje debe estar entre 0 y 1000."
                        }

                        require(niveles.none {
                            normalizar(it.nombre.orEmpty()) ==
                                    normalizar(nombre)
                        }) {
                            "El nivel '$nombre' está repetido."
                        }

                        niveles.add(
                            NivelDesempenoDTO(
                                id = null,
                                nombre = nombre,
                                descripcion = descripcion,
                                puntaje = puntaje,
                                orden = niveles.size + 1
                            )
                        )
                    }

                    else -> error(
                        "No se reconoce la línea ${indice + 1}: $linea"
                    )
                }
            }

        guardarCriterio()

        require(nombreRubrica.isNotBlank()) {
            "No se encontró el nombre de la rúbrica."
        }

        require(criterios.isNotEmpty()) {
            "No se encontraron criterios de evaluación."
        }

        return RubricaDTO(
            id = null,
            nombre = nombreRubrica,
            descripcion = descripcionRubrica,
            puntajeTotal = criterios.sumOf {
                it.puntajeMaximo ?: 0
            },
            criterios = criterios.toList()
        )
    }
}
