# 🎓 AulaVerde

### Plataforma móvil de gestión académica para la Escuela de Carabineros

![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Android](https://img.shields.io/badge/Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)

## 📖 Descripción

**AulaVerde** es una aplicación móvil desarrollada para facilitar la gestión académica de docentes, instructores y estudiantes de la Escuela de Carabineros.

Permite administrar cursos, matrículas, rúbricas, evaluaciones, calificaciones y documentos académicos mediante una interfaz moderna con identidad institucional. Se comunica con un backend Spring Boot mediante una API REST, centralizando la información para distintos dispositivos Android.

## 🎯 Objetivos

- Digitalizar los procesos de gestión académica.
- Facilitar la administración de rúbricas y evaluaciones.
- Simplificar el registro y consulta de calificaciones.
- Centralizar los documentos académicos.
- Diferenciar las funcionalidades según el rol del usuario.

## 👥 Roles de usuario

| Funcionalidad | Docente | Instructor | Estudiante |
|---|:---:|:---:|:---:|
| Administrar perfil | ✅ | ✅ | ✅ |
| Consultar cursos asignados | ✅ | ✅ | ✅ |
| Administrar cursos y matrículas | ✅ | ✅ | ❌ |
| Crear rúbricas y evaluaciones | ✅ | ✅ | ❌ |
| Registrar calificaciones | ✅ | ✅ | ❌ |
| Consultar calificaciones propias | — | — | ✅ |
| Consultar documentos | ✅ | ✅ | ✅ |
| Subir documentos | ✅ | ✅ | ❌ |
| Eliminar documentos propios | ✅ | ✅ | ❌ |

## 📱 Funcionalidades

### 🔐 Autenticación y seguridad

- Registro e inicio y cierre de sesión.
- Validación de formularios y autenticación JWT.
- Códigos de autorización para registrar docentes e instructores.
- Control de acceso según rol y notificación de bienvenida.

### 🏠 Inicio

- Tutorial interactivo, panel personalizado y estadísticas académicas.
- Accesos rápidos y barras de navegación superior e inferior.
- Splash Screen institucional.

### 📚 Cursos y matrículas

- Creación, actualización y consulta de cursos.
- Matrícula y administración de estudiantes.
- Desactivación lógica de cursos y matrículas.

### 📋 Rúbricas y evaluaciones

- Creación de rúbricas, criterios, niveles de desempeño y puntajes.
- Asociación de rúbricas a evaluaciones y cursos.
- Configuración del porcentaje de exigencia y seguimiento de calificaciones.

### 📊 Calificaciones

- Evaluación mediante rúbricas, registro de puntajes y observaciones.
- Consulta de notas, promedios e indicadores de rendimiento.

| Calificación | Rendimiento |
|---|---|
| 6,0 – 7,0 | 🤩 Excelente |
| 5,0 – 5,9 | 😊 Buen rendimiento |
| 4,0 – 4,9 | 🙂 Aprobado |
| 1,0 – 3,9 | 😔 Por mejorar |

### 📁 Biblioteca académica

- Subida de documentos de hasta 20 MB por docentes e instructores.
- Búsqueda por nombre y descripción; visualización de formato, tamaño y fecha.
- Descarga temporal y apertura de archivos.
- Eliminación de documentos propios por usuarios autorizados.
- Consulta de recursos por estudiantes.

### 👤 Perfil

- Consulta de datos personales y edición de nombre y apellido.
- Fotografía de perfil almacenada localmente en el dispositivo.
- Identificación del rol y cambio autorizado entre docente e instructor.

## 🛠️ Tecnologías utilizadas

| Tecnología | Uso |
|---|---|
| Kotlin / Android Studio | Desarrollo móvil |
| Jetpack Compose / Material 3 | Interfaces gráficas |
| MVVM / ViewModel | Arquitectura y estados |
| Retrofit / OkHttp / Gson | Comunicación HTTP y JSON |
| Kotlin Coroutines | Operaciones asíncronas |
| AndroidX SplashScreen | Pantalla de inicio |
| Java / Spring Boot | Backend REST |
| Spring Security / JWT | Autenticación y autorización |
| Spring Data JPA / PostgreSQL | Persistencia remota |
| Neon / Render | Alojamiento de base de datos y backend |
| Amazon S3 | Almacenamiento de documentos |
| Docker / Swagger | Contenedorización y documentación de API |
| Gradle | Compilación y dependencias |
| JUnit / MockK / Coroutines Test / Espresso | Herramientas de pruebas |
| Git / GitHub | Control de versiones |

## 🏗️ Arquitectura

AulaVerde utiliza **MVVM (Model-View-ViewModel)**, complementado con Repository y Retrofit.

- **Model:** modelos y DTO que representan los datos.
- **View:** interfaces de Jetpack Compose.
- **ViewModel:** estados, validaciones y coordinación de operaciones.
- **Repository:** acceso a datos y preparación de solicitudes.
- **API:** definición y configuración de solicitudes HTTP.

```mermaid
flowchart TD
    A[Jetpack Compose - View] <--> B[ViewModel]
    B <--> C[Repository]
    C <--> D[Retrofit y OkHttp]
    D <--> E[Spring Boot - Render]
    E <--> F[PostgreSQL - Neon]
    E <--> G[Almacenamiento de documentos]
```

Esta arquitectura facilita la separación de responsabilidades, el mantenimiento y las pruebas.

## 📂 Organización del proyecto

```text
com.example.aulaverde/
  MainActivity.kt
  api/ApiService.kt
  api/DocumentoApi.kt
  api/RetrofitClient.kt
  data/AcademicoDTO.kt
  data/AuthDTO.kt
  data/DocumentoDTO.kt
  data/Profesor.kt
  notifications/NotificacionHelper.kt
  repository/AcademicoRepository.kt
  repository/DocumentoRepository.kt
  repository/ProfesorRepository.kt
  security/PasswordUtils.kt
  ui/AulaVerdeBarras.kt
  ui/AuthComponents.kt
  ui/BienvenidaScreen.kt
  ui/DocumentManagementScreen.kt
  ui/EditarPerfilScreen.kt
  ui/EstudiantesNotasScreen.kt
  ui/HomeScreen.kt
  ui/LoginScreen.kt
  ui/PerfilScreen.kt
  ui/RegistroScreen.kt
  ui/RubricasScreen.kt
  ui/theme/Color.kt
  ui/theme/Theme.kt
  ui/theme/Type.kt
  validation/AuthValidator.kt
  viewmodel/AcademicoViewModel.kt
  viewmodel/AuthViewModel.kt
  viewmodel/DocumentoViewModel.kt
```

## 🎨 Identidad visual

| Color | Hexadecimal |
|---|---|
| Verde institucional | `#174C37` |
| Verde oscuro | `#103829` |
| Verde esmeralda | `#438B68` |
| Verde menta | `#DDEFE3` |
| Dorado suave | `#E5BB69` |
| Fondo principal | `#F2F7F3` |

El diseño incorpora iconografía académica, tarjetas informativas, animaciones e indicadores de rendimiento.

## ☁️ Backend

- [API REST en Render](https://aulaverdebackend.onrender.com/)
- [Documentación Swagger](https://aulaverdebackend.onrender.com/swagger-ui/index.html)

Las solicitudes protegidas requieren un token JWT. Los datos académicos se almacenan en PostgreSQL mediante Neon y los documentos utilizan almacenamiento de objetos.

El servicio gratuito de Render puede suspenderse por inactividad. La primera solicitud puede tardar más de lo habitual; la aplicación incorpora activación anticipada e indicadores de conexión lenta.

## 📋 Requisitos

- Android Studio y Android SDK 35.
- Android 8.0 (API 26) o superior.
- Conexión a Internet.
- Git y entorno Java compatible con Gradle.

| Propiedad | Valor |
|---|---|
| Application ID | `com.example.aulaverde` |
| Minimum SDK | 26 |
| Target SDK | 35 |
| Compile SDK | 35 |
| Versión | 1.0 |
| Version Code | 1 |
| JVM Target | 11 |

## 🚀 Instalación y ejecución

1. Clonar el repositorio:

   ```bash
   git clone https://github.com/FernandoNavarreteDuoc/AulaVerde.git
   ```

2. Abrir el proyecto en Android Studio.
3. Sincronizar Gradle.
4. Seleccionar un emulador o conectar un dispositivo con depuración USB.
5. Presionar **Run**.

## 📦 Generación del APK

En Android Studio, seleccionar **Build → Generate App Bundles or APKs → Generate APKs**.

El APK de desarrollo se genera en:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## 🧪 Pruebas

Las pruebas unitarias se encuentran en `app/src/test/` y las instrumentadas en `app/src/androidTest/`.

Desde CMD en Windows, en la raíz del proyecto:

```bat
gradlew.bat testDebugUnitTest
```

Para ejecutar las pruebas instrumentadas con un dispositivo conectado:

```bat
gradlew.bat connectedDebugAndroidTest
```

La cobertura planificada incluye validaciones, autenticación, gestión académica, permisos, documentos y manejo de errores. Actualmente están configuradas las dependencias y las pruebas de ejemplo; las pruebas específicas están pendientes.

## 🔒 Seguridad

- Comunicación HTTPS y autenticación JWT.
- Autorización basada en roles y propiedad de recursos.
- Validación de formularios y uso de FileProvider.
- Las credenciales de infraestructura y los códigos de autorización no deben publicarse en el repositorio.

## 📌 Estado del proyecto

- [x] Autenticación e integración REST.
- [x] Gestión de roles y perfiles.
- [x] Cursos, matrículas, rúbricas y evaluaciones.
- [x] Registro y consulta de calificaciones.
- [x] Biblioteca académica.
- [x] Diseño institucional y Splash Screen.
- [x] Dependencias de pruebas.
- [ ] Pruebas unitarias específicas.
- [ ] Validación integral de funcionalidades.
- [ ] Generación del APK definitivo.

## 👨‍💻 Desarrolladores

- **Fernando Navarrete**
- **Krishna Binimelis**

**Institución:** Duoc UC  
**Carrera:** Ingeniería en Informática  
**Año:** 2026

## 🎓 Contexto académico

Proyecto desarrollado con fines académicos para aplicar conocimientos de desarrollo móvil, arquitectura de software, servicios REST, bases de datos, seguridad y diseño de interfaces.

---

**AulaVerde — Formación, compromiso y excelencia.**
