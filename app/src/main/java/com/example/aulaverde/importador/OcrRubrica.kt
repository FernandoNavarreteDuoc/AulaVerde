
package com.example.aulaverde.importador

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.roundToInt

object OcrRubrica {

    private const val MAX_PAGINAS = 30
    private const val MAX_DIMENSION = 2400
    private const val LIMITE = 20L * 1024 * 1024

    data class Fragmento(
        val texto: String,
        val x: Float,
        val y: Float,
        val ancho: Float,
        val alto: Float,
        val pagina: Int
    )

    data class Resultado(
        val texto: String,
        val fragmentos: List<Fragmento>
    )

    suspend fun reconocer(
        archivo: File,
        onProgreso: (Int, Int) -> Unit = { _, _ -> }
    ): Resultado = withContext(Dispatchers.IO) {

        require(archivo.isFile) {
            "No se encontró el PDF."
        }

        require(archivo.length() <= LIMITE) {
            "El PDF supera los 20 MB."
        }

        val reconocedor = TextRecognition.getClient(
            TextRecognizerOptions.DEFAULT_OPTIONS
        )

        val textos = mutableListOf<String>()
        val fragmentos = mutableListOf<Fragmento>()

        try {
            ParcelFileDescriptor.open(
                archivo,
                ParcelFileDescriptor.MODE_READ_ONLY
            ).use { descriptor ->

                PdfRenderer(descriptor).use { renderer ->

                    require(renderer.pageCount <= MAX_PAGINAS) {
                        "El OCR admite hasta $MAX_PAGINAS páginas."
                    }

                    for (indice in 0 until renderer.pageCount) {

                        coroutineContext.ensureActive()

                        withContext(Dispatchers.Main) {
                            onProgreso(
                                indice + 1,
                                renderer.pageCount
                            )
                        }

                        renderer.openPage(indice).use { pagina ->

                            val escala = MAX_DIMENSION.toFloat() /
                                    maxOf(pagina.width, pagina.height)

                            val ancho = (pagina.width * escala)
                                .roundToInt()
                                .coerceAtLeast(1)

                            val alto = (pagina.height * escala)
                                .roundToInt()
                                .coerceAtLeast(1)

                            val bitmap = Bitmap.createBitmap(
                                ancho,
                                alto,
                                Bitmap.Config.ARGB_8888
                            )

                            try {
                                bitmap.eraseColor(Color.WHITE)

                                pagina.render(
                                    bitmap,
                                    null,
                                    null,
                                    PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
                                )

                                val imagen = InputImage.fromBitmap(
                                    bitmap,
                                    0
                                )

                                val resultado =
                                    withContext(NonCancellable) {
                                        reconocedor.process(imagen).await()
                                    }

                                textos.add(resultado.text)

                                resultado.textBlocks.forEach { bloque ->

                                    bloque.lines.forEach { linea ->

                                        linea.elements.forEach { elemento ->

                                            val rectangulo =
                                                elemento.boundingBox

                                            if (
                                                rectangulo != null &&
                                                elemento.text.isNotBlank()
                                            ) {

                                                fragmentos.add(
                                                    Fragmento(
                                                        texto = elemento.text,
                                                        x = rectangulo.left / escala,
                                                        y = rectangulo.bottom / escala,
                                                        ancho = rectangulo.width() / escala,
                                                        alto = rectangulo.height() / escala,
                                                        pagina = indice + 1
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }

                            } finally {
                                bitmap.recycle()
                            }
                        }
                    }
                }
            }

            val texto = textos.joinToString("\n\n").trim()

            require(texto.isNotBlank()) {
                "No se pudo reconocer texto en el PDF escaneado."
            }

            Resultado(texto, fragmentos.toList())

        } finally {
            reconocedor.close()
        }
    }
}
