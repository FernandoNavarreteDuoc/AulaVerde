package com.example.aulaverde

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aulaverde.repository.ProfesorRepository
import com.example.aulaverde.ui.*
import com.example.aulaverde.ui.theme.AulaVerdeTheme
import com.example.aulaverde.viewmodel.*
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.example.aulaverde.api.RetrofitClient

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {

        installSplashScreen()

        super.onCreate(savedInstanceState)

        RetrofitClient.activarServidor()

        val profesorRepository = ProfesorRepository()

        setContent {
            AulaVerdeTheme {

                val authViewModel: AuthViewModel = viewModel()
                val academicoViewModel: AcademicoViewModel = viewModel()
                val documentoViewModel: DocumentoViewModel = viewModel()

                var pantallaActual by remember {
                    mutableStateOf("bienvenida")
                }

                val profesor = authViewModel.profesorAutenticado
                val usuario = authViewModel.usuarioAutenticado
                val token = authViewModel.token

                // CONFIGURAR REPOSITORIO Y SESIONES

                LaunchedEffect(Unit) {
                    authViewModel.configurarRepository(profesorRepository)
                }

                LaunchedEffect(token, usuario?.id, usuario?.rol?.nombre) {
                    if (token != null && usuario != null) {
                        academicoViewModel.configurarSesion(token, usuario)
                        documentoViewModel.configurarSesion(token, usuario)

                        if (pantallaActual == "login") {
                            pantallaActual = "home"
                        }
                    } else {
                        academicoViewModel.cerrarSesion()
                        documentoViewModel.cerrarSesion()
                    }
                }

                // NAVEGACIÓN

                fun navegar(pantalla: String) {
                    if (!authViewModel.guardandoPerfil) {
                        pantallaActual = pantalla
                    }
                }

                fun cerrarSesion() {
                    if (!authViewModel.guardandoPerfil) {
                        academicoViewModel.cerrarSesion()
                        documentoViewModel.cerrarSesion()
                        authViewModel.cerrarSesion()
                        pantallaActual = "bienvenida"
                    }
                }

                val pantallasConBarras = listOf(
                    "home", "academico", "documentos",
                    "perfil", "editarPerfil"
                )

                if (
                    profesor != null &&
                    usuario != null &&
                    token != null &&
                    pantallaActual in pantallasConBarras
                ) {
                    val esDocente = profesor.esDocenteOInstructor()
                    val rolEtiqueta = profesor.obtenerRolEnum().etiqueta

                    Scaffold(
                        topBar = {
                            AulaVerdeTopBar(
                                rolUsuario = rolEtiqueta,
                                onPerfilClick = { navegar("perfil") },
                                onCerrarSesion = { cerrarSesion() }
                            )
                        },
                        bottomBar = {
                            AulaVerdeBottomBar(
                                pantallaActual = pantallaActual,
                                esDocenteOInstructor = esDocente,
                                onInicioClick = { navegar("home") },
                                onAcademicoClick = { navegar("academico") },
                                onDocumentosClick = { navegar("documentos") },
                                onPerfilClick = { navegar("perfil") }
                            )
                        }
                    ) { paddingValues ->

                        Box(
                            Modifier.fillMaxSize().padding(paddingValues)
                        ) {
                            when (pantallaActual) {

                                "home" -> HomeScreen(
                                    nombreProfesor = profesor.nombre,
                                    rolEtiqueta = rolEtiqueta,
                                    esDocente = esDocente,
                                    academicoViewModel = academicoViewModel,
                                    documentoViewModel = documentoViewModel,
                                    onPerfilClick = { navegar("perfil") },
                                    onDocumentosClick = { navegar("documentos") },
                                    onAcademicoClick = { navegar("academico") }
                                )

                                "academico" -> {
                                    if (esDocente) {
                                        RubricasScreen(
                                            rolEtiqueta = rolEtiqueta,
                                            viewModel = academicoViewModel
                                        )
                                    } else {
                                        EstudiantesNotasScreen(
                                            nombreEstudiante = profesor.nombre,
                                            correoEstudiante = profesor.correo,
                                            viewModel = academicoViewModel
                                        )
                                    }
                                }

                                "documentos" -> DocumentManagementScreen(
                                    viewModel = documentoViewModel
                                )

                                "perfil" -> PerfilScreen(
                                    profesor = profesor,
                                    onEditarPerfil = {
                                        authViewModel.limpiarErrorEditarPerfil()
                                        navegar("editarPerfil")
                                    }
                                )

                                "editarPerfil" -> EditarPerfilScreen(
                                    profesor = profesor,
                                    viewModel = authViewModel,
                                    onGuardarClick = { nombre, apellido, onGuardado ->
                                        authViewModel.actualizarDatosPerfil(
                                            nuevoNombre = nombre,
                                            nuevoApellido = apellido,
                                            onExito = {
                                                onGuardado()
                                                pantallaActual = "perfil"
                                            }
                                        )
                                    },
                                    onVolverClick = {
                                        authViewModel.limpiarErrorEditarPerfil()
                                        navegar("perfil")
                                    }
                                )
                            }
                        }
                    }

                } else {

                    when (pantallaActual) {

                        "bienvenida" -> BienvenidaScreen(
                            onLoginClick = { navegar("login") },
                            onRegistroClick = { navegar("registro") }
                        )

                        "login" -> LoginScreen(
                            onVolverClick = { navegar("bienvenida") },
                            onRegistroClick = { navegar("registro") },
                            viewModel = authViewModel
                        )

                        "registro" -> RegistroScreen(
                            onVolverClick = { navegar("bienvenida") },
                            viewModel = authViewModel
                        )

                        else -> LaunchedEffect(Unit) {
                            pantallaActual = "bienvenida"
                        }
                    }
                }
            }
        }
    }
}