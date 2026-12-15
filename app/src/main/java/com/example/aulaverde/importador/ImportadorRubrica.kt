package com.example.aulaverde.importador

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.example.aulaverde.data.*
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.text.Normalizer
import java.util.zip.ZipFile

object ImportadorRubrica {

    private const val LIMITE = 20L * 1024 * 1024

    fun esCompatible(nombre: String): Boolean =
        nombre.substringAfterLast('.', "")
            .lowercase() in listOf("pdf", "docx")

    // Importar desde el dispositivo
    fun extraerTexto(
        context: Context,
        uri: Uri,
        nombre: String
    ): String {
        require(esCompatible(nombre)) {
            "Selecciona un PDF o Word (.docx)"
        }

        val extension = nombre.substringAfterLast('.').lowercase()
        val archivo = File.createTempFile(
            "rubrica_", ".$extension", context.cacheDir
        )

        try {
            val entrada = context.contentResolver.openInputStream(uri)
                ?: error("No se pudo leer el documento")

            entrada.use { input ->
                archivo.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0L

                    while (true) {
                        val cantidad = input.read(buffer)
                        if (cantidad == -1) break

                        total += cantidad
                        require(total <= LIMITE) {
                            "El documento supera los 20 MB"
                        }

                        output.write(buffer, 0, cantidad)
                    }
                }
            }

            return extraerTexto(context, archivo, nombre)

        } finally {
            archivo.delete()
        }
    }

    // Importar desde la biblioteca
    fun extraerTexto(
        context: Context,
        archivo: File,
        nombre: String
    ): String {
        require(archivo.exists() && archivo.length() > 0) {
            "El documento no está disponible"
        }

        require(archivo.length() <= LIMITE) {
            "El documento supera los 20 MB"
        }

        val texto = when (
            nombre.substringAfterLast('.').lowercase()
        ) {
            "pdf" -> leerPdf(context, archivo)
            "docx" -> leerWord(archivo)
            else -> error("Formato no compatible")
        }

        require(texto.isNotBlank()) {
            "El documento no contiene texto reconocible"
        }

        return texto
    }

    private fun leerPdf(
        context: Context,
        archivo: File
    ): String {
        PDFBoxResourceLoader.init(context.applicationContext)

        return PDDocument.load(archivo).use { documento ->
            require(!documento.isEncrypted) {
                "El PDF está protegido"
            }

            require(documento.numberOfPages <= 100) {
                "El PDF supera las 100 páginas"
            }

            PDFTextStripper().apply {
                sortByPosition = true
            }.getText(documento)
        }
    }

    private fun leerWord(archivo: File): String =
        ZipFile(archivo).use { zip ->

            val entrada = zip.getEntry("word/document.xml")
                ?: error("El documento Word no es válido")

            require(entrada.size in 1..LIMITE) {
                "El contenido del Word es demasiado grande"
            }

            val datos = zip.getInputStream(entrada).use { input ->
                val salida = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0L

                while (true) {
                    val cantidad = input.read(buffer)
                    if (cantidad == -1) break

                    total += cantidad
                    require(total <= LIMITE) {
                        "El contenido del Word es demasiado grande"
                    }

                    salida.write(buffer, 0, cantidad)
                }

                salida.toByteArray()
            }

            val parser = Xml.newPullParser()

            parser.setFeature(
                XmlPullParser.FEATURE_PROCESS_NAMESPACES,
                true
            )

            parser.setInput(datos.inputStream(), null)

            val resultado = StringBuilder()
            val parrafo = StringBuilder()

            var evento = parser.eventType

            while (evento != XmlPullParser.END_DOCUMENT) {

                when (evento) {

                    XmlPullParser.START_TAG -> {
                        when (parser.name) {
                            "t" -> parrafo.append(parser.nextText())
                            "tab" -> parrafo.append(" ")
                            "br" -> parrafo.append("\n")
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        if (parser.name == "p") {
                            resultado.append(parrafo).append("\n")
                            parrafo.clear()
                        }
                    }
                }

                evento = parser.next()
            }

            resultado.toString()
        }

    private fun normalizar(texto: String): String =
        Normalizer.normalize(texto, Normalizer.Form.NFD)
            .replace("\\p{M}+".toRegex(), "")
            .uppercase(java.util.Locale.ROOT)

    fun convertir(texto: String): RubricaDTO {

        var nombre = ""
        var descripcion = ""
        var nombreCriterio = ""
        var descripcionCriterio = ""

        val criterios = mutableListOf<CriterioDTO>()
        val niveles = mutableListOf<NivelDesempenoDTO>()

        fun guardarCriterio() {
            if (nombreCriterio.isBlank()) return

            require(niveles.size >= 2) {
                "$nombreCriterio necesita al menos dos niveles"
            }

            require(niveles.any { it.puntaje > 0 }) {
                "$nombreCriterio necesita un puntaje positivo"
            }

            criterios.add(
                CriterioDTO(
                    id = null,
                    nombre = nombreCriterio,
                    descripcion = descripcionCriterio,
                    puntajeMaximo = niveles.maxOf { it.puntaje },
                    orden = criterios.size + 1,
                    niveles = niveles.toList()
                )
            )

            niveles.clear()
            nombreCriterio = ""
            descripcionCriterio = ""
        }

        texto.lineSequence().forEach { linea ->

            val limpia = linea.trim()

            if (limpia.isBlank()) return@forEach

            val etiqueta = normalizar(
                limpia.substringBefore(':').trim()
            )

            val contenido = limpia.substringAfter(':', "").trim()

            when (etiqueta) {

                "RUBRICA" -> nombre = contenido

                "DESCRIPCION" -> descripcion = contenido

                "CRITERIO" -> {
                    guardarCriterio()

                    require(contenido.isNotBlank()) {
                        "Existe un criterio sin nombre"
                    }

                    nombreCriterio = contenido
                }

                "DESCRIPCION CRITERIO" -> {
                    require(nombreCriterio.isNotBlank()) {
                        "No existe un criterio asociado"
                    }

                    descripcionCriterio = contenido
                }

                "NIVEL" -> {
                    require(nombreCriterio.isNotBlank()) {
                        "Existe un nivel sin criterio asociado"
                    }

                    val partes = contenido.split("|", limit = 3)

                    require(partes.size == 3) {
                        "Nivel incorrecto: $contenido"
                    }

                    val nombreNivel = partes[0].trim()
                    val puntaje = partes[1].trim().toIntOrNull()
                    val detalle = partes[2].trim()

                    require(puntaje != null && puntaje in 0..1000) {
                        "Puntaje inválido en $nombreNivel"
                    }

                    require(nombreNivel.isNotBlank()) {
                        "Existe un nivel sin nombre"
                    }

                    require(detalle.isNotBlank()) {
                        "$nombreNivel necesita descripción"
                    }

                    require(niveles.none {
                        it.nombre.equals(nombreNivel, true)
                    }) {
                        "Nivel repetido: $nombreNivel"
                    }

                    niveles.add(
                        NivelDesempenoDTO(
                            id = null,
                            nombre = nombreNivel,
                            descripcion = detalle,
                            puntaje = puntaje,
                            orden = niveles.size + 1
                        )
                    )
                }

                else -> error("Línea no reconocida: $limpia")
            }
        }

        guardarCriterio()

        require(nombre.isNotBlank()) {
            "No se encontró el nombre de la rúbrica"
        }

        require(criterios.isNotEmpty()) {
            "No se encontraron criterios compatibles"
        }

        require(
            criterios.map { normalizar(it.nombre) }
                .distinct().size == criterios.size
        ) {
            "Existen criterios repetidos"
        }

        return RubricaDTO(
            id = null,
            nombre = nombre,
            descripcion = descripcion,
            puntajeTotal = criterios.sumOf { it.puntajeMaximo },
            criterios = criterios.toList()
        )
    }
}