package com.example.aulaverde

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.example.aulaverde.api.RetrofitClient
import com.example.aulaverde.repository.ProfesorRepository
import com.example.aulaverde.session.SessionManager
import com.example.aulaverde.ui.*
import com.example.aulaverde.ui.theme.AulaVerdeTheme
import com.example.aulaverde.viewmodel.*

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        RetrofitClient.activarServidor()

        val profesorRepository = ProfesorRepository()
        val sessionManager = SessionManager(applicationContext)

        setContent {
            AulaVerdeTheme {

                val authViewModel: AuthViewModel = viewModel()
                val academicoViewModel: AcademicoViewModel = viewModel()
                val documentoViewModel: DocumentoViewModel = viewModel()
                val networkViewModel: NetworkViewModel = viewModel()

                val isConnected by networkViewModel.isConnected.collectAsState()

                var pantallaActual by remember {
                    mutableStateOf("bienvenida")
                }

                val profesor = authViewModel.profesorAutenticado
                val usuario = authViewModel.usuarioAutenticado
                val token = authViewModel.token

                val pantallasConBarras = listOf(
                    "home",
                    "academico",
                    "documentos",
                    "perfil",
                    "editarPerfil"
                )

                // ==================== SESIÓN ====================

                LaunchedEffect(Unit) {
                    authViewModel.configurarRepository(profesorRepository)
                    authViewModel.configurarSesionLocal(sessionManager)
                }

                LaunchedEffect(
                    token,
                    usuario?.id,
                    usuario?.rol?.nombre,
                    authViewModel.recuperandoSesion
                ) {
                    if (authViewModel.recuperandoSesion)
                        return@LaunchedEffect

                    if (token != null && usuario != null) {

                        academicoViewModel.configurarSesion(
                            token,
                            usuario
                        )

                        documentoViewModel.configurarSesion(
                            token,
                            usuario
                        )

                        if (
                            pantallaActual in listOf(
                                "login",
                                "bienvenida"
                            )
                        ) {
                            pantallaActual = "home"
                        }

                    } else {

                        academicoViewModel.cerrarSesion()
                        documentoViewModel.cerrarSesion()

                        if (pantallaActual in pantallasConBarras) {
                            pantallaActual = "bienvenida"
                        }
                    }
                }

                // ==================== NAVEGACIÓN ====================

                fun navegar(pantalla: String) {
                    if (!authViewModel.guardandoPerfil) {
                        pantallaActual = pantalla
                    }
                }

                fun cerrarSesion() {
                    if (!authViewModel.guardandoPerfil) {
                        authViewModel.cerrarSesion()
                    }
                }

                authViewModel.errorSesion?.let { mensaje ->
                    AlertDialog(
                        onDismissRequest = {
                            authViewModel.limpiarErrorSesion()
                        },
                        title = {
                            Text("Sesión")
                        },
                        text = {
                            Text(mensaje)
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    authViewModel.limpiarErrorSesion()
                                }
                            ) {
                                Text("Aceptar")
                            }
                        }
                    )
                }

                // ==================== CARGA ====================

                if (
                    authViewModel.recuperandoSesion ||
                    authViewModel.cerrandoSesion
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }

                } else if (
                    profesor != null &&
                    usuario != null &&
                    token != null &&
                    pantallaActual in pantallasConBarras
                ) {

                    val esDocente = profesor.esDocenteOInstructor()
                    val rolEtiqueta = profesor.obtenerRolEnum().etiqueta

                    // ==================== PANTALLAS AUTENTICADAS ====================

                    Scaffold(
                        topBar = {
                            AulaVerdeTopBar(
                                rolUsuario = rolEtiqueta,

                                onPerfilClick = {
                                    navegar("perfil")
                                },

                                onCerrarSesion = {
                                    cerrarSesion()
                                },

                                isConnected = isConnected,

                                cursosPendientes = if (esDocente)
                                    academicoViewModel.cursosPendientes else 0,

                                cursosEnRevision = if (esDocente)
                                    academicoViewModel.cursosEnRevision else 0,

                                rubricasPendientes = if (esDocente)
                                    academicoViewModel.rubricasPendientes else 0,

                                rubricasEnRevision = if (esDocente)
                                    academicoViewModel.rubricasEnRevision else 0,

                                matriculasPendientes = if (esDocente)
                                    academicoViewModel.matriculasPendientes else 0,

                                matriculasEnRevision = if (esDocente)
                                    academicoViewModel.matriculasEnRevision else 0,

                                evaluacionesPendientes = if (esDocente)
                                    academicoViewModel.evaluacionesPendientes else 0,

                                evaluacionesEnRevision = if (esDocente)
                                    academicoViewModel.evaluacionesEnRevision else 0,

                                calificacionesPendientes = if (esDocente)
                                    academicoViewModel.calificacionesPendientes else 0,

                                calificacionesEnRevision = if (esDocente)
                                    academicoViewModel.calificacionesEnRevision else 0
                            )
                        },

                        bottomBar = {
                            AulaVerdeBottomBar(
                                pantallaActual = pantallaActual,
                                esDocenteOInstructor = esDocente,

                                onInicioClick = {
                                    navegar("home")
                                },

                                onAcademicoClick = {
                                    navegar("academico")
                                },

                                onDocumentosClick = {
                                    navegar("documentos")
                                },

                                onPerfilClick = {
                                    navegar("perfil")
                                }
                            )
                        }

                    ) { paddingValues ->

                        Box(
                            modifier = Modifier.fillMaxSize()
                                .padding(paddingValues)
                        ) {
                            when (pantallaActual) {

                                "home" -> HomeScreen(
                                    nombreProfesor = profesor.nombre,
                                    rolEtiqueta = rolEtiqueta,
                                    esDocente = esDocente,
                                    academicoViewModel = academicoViewModel,
                                    documentoViewModel = documentoViewModel,

                                    onPerfilClick = {
                                        navegar("perfil")
                                    },

                                    onDocumentosClick = {
                                        navegar("documentos")
                                    },

                                    onAcademicoClick = {
                                        navegar("academico")
                                    }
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
                                    viewModel = documentoViewModel,
                                    academicoViewModel = academicoViewModel,
                                    puedeImportarRubricas = esDocente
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

                                    onGuardarClick = {
                                            nombre, apellido, onGuardado ->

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

                    // ==================== PANTALLAS SIN SESIÓN ====================

                    Scaffold(
                        topBar = {
                            if (!isConnected) {
                                Column(
                                    modifier = Modifier.statusBarsPadding()
                                ) {
                                    NetworkStatusBanner(
                                        isConnected = isConnected
                                    )
                                }
                            }
                        }

                    ) { paddingValues ->

                        Box(
                            modifier = Modifier.fillMaxSize()
                                .padding(paddingValues)
                        ) {
                            when (pantallaActual) {

                                "bienvenida" -> BienvenidaScreen(
                                    onLoginClick = {
                                        navegar("login")
                                    },
                                    onRegistroClick = {
                                        navegar("registro")
                                    }
                                )

                                "login" -> LoginScreen(
                                    onVolverClick = {
                                        navegar("bienvenida")
                                    },
                                    onRegistroClick = {
                                        navegar("registro")
                                    },
                                    viewModel = authViewModel
                                )

                                "registro" -> RegistroScreen(
                                    onVolverClick = {
                                        navegar("bienvenida")
                                    },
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
    }
}