package com.example.aulaverde.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aulaverde.ui.theme.*

private data class PaginaTutorial(
    val titulo: String,
    val descripcion: String,
    val icono: ImageVector,
    val color: Color,
    val fondo: Color
)

@Composable
fun BienvenidaScreen(
    onLoginClick: () -> Unit,
    onRegistroClick: () -> Unit
) {
    val context = LocalContext.current

    val preferencias = remember {
        context.getSharedPreferences(
            "aulaverde_tutorial", 0
        )
    }

    var mostrarTutorial by rememberSaveable {
        mutableStateOf(
            !preferencias.getBoolean("tutorial_v2", false)
        )
    }

    var pagina by rememberSaveable {
        mutableIntStateOf(0)
    }

    val paginas = listOf(
        PaginaTutorial(
            "¡Bienvenido a AulaVerde!",
            "Tu espacio de aprendizaje y gestión académica, estés donde estés.",
            Icons.Default.School,
            VerdeInstitucional,
            VerdeMenta
        ),
        PaginaTutorial(
            "Organiza tus cursos",
            "Consulta tus asignaturas o gestiona cursos, matrículas y estudiantes según tu rol.",
            Icons.Default.MenuBook,
            VerdeEsmeralda,
            VerdeMenta
        ),
        PaginaTutorial(
            "Evaluaciones más simples",
            "Crea rúbricas, consulta criterios y conoce cómo se evalúa el desempeño académico.",
            Icons.Default.Assignment,
            Color(0xFF967025),
            DoradoClaro
        ),
        PaginaTutorial(
            "Cada nota es un avance",
            "Revisa tus resultados, reconoce tus logros y descubre cómo seguir mejorando.",
            Icons.Default.BarChart,
            Color(0xFF416A9B),
            AzulClaro
        ),
        PaginaTutorial(
            "Tus documentos contigo",
            "Accede a materiales académicos y documentos institucionales desde tu teléfono.",
            Icons.Default.FolderOpen,
            MoradoSuave,
            MoradoClaro
        )
    )

    fun finalizarTutorial() {
        preferencias.edit()
            .putBoolean("tutorial_v2", true)
            .apply()

        mostrarTutorial = false
    }

    if (mostrarTutorial) {

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(FondoPrincipal)
                .systemBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "AulaVerde",
                    color = VerdeInstitucional,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.weight(1f))

                TextButton(
                    onClick = { finalizarTutorial() }
                ) {
                    Text("Omitir")
                }
            }

            Crossfade(
                targetState = pagina,
                modifier = Modifier.weight(1f),
                label = "Tutorial"
            ) { indice ->

                val actual = paginas[indice]

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {

                    Box(
                        modifier = Modifier
                            .size(220.dp)
                            .background(
                                actual.fondo,
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {

                        Box(
                            modifier = Modifier
                                .size(150.dp)
                                .background(
                                    Blanco,
                                    RoundedCornerShape(32.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = actual.icono,
                                contentDescription = null,
                                tint = actual.color,
                                modifier = Modifier.size(90.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(16.dp)
                                .size(28.dp)
                                .background(
                                    DoradoSuave,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = null,
                                tint = Blanco,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(32.dp))

                    Text(
                        actual.titulo,
                        fontSize = 29.sp,
                        fontWeight = FontWeight.Bold,
                        color = VerdeInstitucional,
                        textAlign = TextAlign.Center,
                        lineHeight = 35.sp
                    )

                    Spacer(Modifier.height(16.dp))

                    Text(
                        actual.descripcion,
                        fontSize = 17.sp,
                        color = TextoSecundario,
                        textAlign = TextAlign.Center,
                        lineHeight = 25.sp
                    )
                }
            }

            // Indicadores animados

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                paginas.indices.forEach { indice ->

                    val ancho by animateDpAsState(
                        targetValue = if (pagina == indice) {
                            28.dp
                        } else {
                            9.dp
                        },
                        label = "Indicador"
                    )

                    Box(
                        modifier = Modifier
                            .width(ancho)
                            .height(9.dp)
                            .background(
                                if (pagina == indice) {
                                    VerdeInstitucional
                                } else {
                                    BordeSuave
                                },
                                CircleShape
                            )
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = {
                    if (pagina < paginas.lastIndex) {
                        pagina++
                    } else {
                        finalizarTutorial()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp)
            ) {

                Text(
                    if (pagina == paginas.lastIndex) {
                        "Comenzar"
                    } else {
                        "Siguiente"
                    },
                    fontSize = 16.sp
                )

                Spacer(Modifier.width(8.dp))

                Icon(
                    Icons.Default.ArrowForward,
                    contentDescription = null
                )
            }

            TextButton(
                onClick = { pagina-- },
                enabled = pagina > 0
            ) {
                Text("Anterior")
            }
        }

    } else {

        // Pantalla de acceso

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            VerdeOscuro,
                            VerdeInstitucional,
                            VerdeEsmeralda
                        )
                    )
                )
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {

            Spacer(Modifier.height(40.dp))

            Box(
                modifier = Modifier
                    .size(140.dp)
                    .background(
                        VerdeMenta,
                        RoundedCornerShape(36.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.School,
                    contentDescription = null,
                    tint = VerdeInstitucional,
                    modifier = Modifier.size(85.dp)
                )
            }

            Spacer(Modifier.height(24.dp))

            Text(
                "AulaVerde",
                fontSize = 42.sp,
                fontWeight = FontWeight.Bold,
                color = Blanco
            )

            Text(
                "Aprende, crece y supera tus metas.",
                fontSize = 16.sp,
                color = VerdeMenta,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(48.dp))

            Button(
                onClick = onLoginClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Blanco,
                    contentColor = VerdeInstitucional
                )
            ) {
                Icon(
                    Icons.Default.Login,
                    contentDescription = null
                )

                Spacer(Modifier.width(10.dp))

                Text("Iniciar sesión", fontSize = 17.sp)
            }

            Spacer(Modifier.height(14.dp))

            OutlinedButton(
                onClick = onRegistroClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp, Blanco
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = Blanco
                )
            ) {
                Icon(
                    Icons.Default.PersonAdd,
                    contentDescription = null
                )

                Spacer(Modifier.width(10.dp))

                Text("Crear cuenta", fontSize = 17.sp)
            }

            Spacer(Modifier.height(20.dp))

            TextButton(
                onClick = {
                    pagina = 0
                    mostrarTutorial = true
                }
            ) {
                Text(
                    "Conoce AulaVerde",
                    color = VerdeMenta
                )
            }

            Spacer(Modifier.height(24.dp))

            Text(
                "Formación • Disciplina • Aprendizaje",
                color = VerdeMenta,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}