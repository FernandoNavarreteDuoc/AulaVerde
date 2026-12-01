package com.example.aulaverde.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AulaVerdeColors = lightColorScheme(

    primary = VerdeInstitucional,
    onPrimary = Blanco,

    primaryContainer = VerdeMenta,
    onPrimaryContainer = VerdeOscuro,

    secondary = VerdeEsmeralda,
    onSecondary = Blanco,

    secondaryContainer = VerdeMenta,
    onSecondaryContainer = VerdeInstitucional,

    tertiary = Color(0xFF967025),
    onTertiary = Blanco,

    tertiaryContainer = DoradoClaro,
    onTertiaryContainer = Color(0xFF63470F),

    background = FondoPrincipal,
    onBackground = TextoPrincipal,

    surface = Blanco,
    onSurface = TextoPrincipal,

    surfaceVariant = VerdeMenta,
    onSurfaceVariant = TextoSecundario,

    outline = BordeSuave,

    error = RojoSuave,
    onError = Blanco,

    errorContainer = RojoClaro,
    onErrorContainer = Color(0xFF842D2D)
)

@Composable
fun AulaVerdeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AulaVerdeColors,
        typography = Typography,
        content = content
    )
}