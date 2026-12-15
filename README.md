
# 🎓 AulaVerde

### Plataforma móvil de gestión académica para la Escuela de Carabineros

![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Android](https://img.shields.io/badge/Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)
![Room](https://img.shields.io/badge/Room-4285F4?style=for-the-badge&logo=android&logoColor=white)
![ML Kit](https://img.shields.io/badge/ML_Kit-4285F4?style=for-the-badge&logo=google&logoColor=white)
![Offline First](https://img.shields.io/badge/Offline_First-174C37?style=for-the-badge&logo=android&logoColor=white)

## 📖 Descripción

**AulaVerde** es una aplicación móvil desarrollada para facilitar la gestión académica de docentes, instructores y estudiantes de la Escuela de Carabineros.

Permite administrar cursos, matrículas, rúbricas, evaluaciones, calificaciones y documentos académicos mediante una interfaz moderna con identidad institucional.

Se comunica con un backend Spring Boot mediante una API REST, centralizando la información para distintos dispositivos Android.

La aplicación incorpora una arquitectura **Offline First** para las funcionalidades académicas, permitiendo consultar y gestionar información sin conexión a Internet mediante almacenamiento local y sincronización automática.

Además, integra reconocimiento óptico de caracteres (OCR) para importar rúbricas desde documentos PDF escaneados, visores internos de documentos y una biblioteca académica disponible sin conexión.

## 🎯 Objetivos

- Digitalizar los procesos de gestión académica.
- Facilitar la administración de rúbricas y evaluaciones.
- Simplificar el registro y consulta de calificaciones.
- Centralizar los documentos académicos.
- Diferenciar las funcionalidades según el rol del usuario.
- Permitir el trabajo académico sin conexión a Internet.
- Sincronizar automáticamente los cambios locales.
- Automatizar la importación de rúbricas desde documentos.
- Proteger la información y las sesiones de los usuarios.

## 👥 Roles de usuario

| Funcionalidad | Docente | Instructor | Estudiante |
|---|:---:|:---:|:---:|
| Administrar perfil | ✅ | ✅ | ✅ |
| Consultar cursos asignados | ✅ | ✅ | ✅ |
| Administrar cursos y matrículas | ✅ | ✅ | ❌ |
| Crear rúbricas y evaluaciones | ✅ | ✅ | ❌ |
| Importar rúbricas PDF y Word | ✅ | ✅ | ❌ |
| Importar rúbricas mediante OCR | ✅ | ✅ | ❌ |
| Registrar calificaciones | ✅ | ✅ | ❌ |
| Consultar calificaciones propias | — | — | ✅ |
| Consultar documentos | ✅ | ✅ | ✅ |
| Subir documentos | ✅ | ✅ | ❌ |
| Eliminar documentos propios | ✅ | ✅ | ❌ |
| Descargar documentos offline | ✅ | ✅ | ✅ |
| Visualizar documentos descargados | ✅ | ✅ | ✅ |
| Eliminar descargas locales | ✅ | ✅ | ✅ |

## 📱 Funcionalidades

### 🔐 Autenticación y seguridad

- Registro e inicio y cierre de sesión.
- Validación de formularios.
- Autenticación mediante JWT.
- Códigos de autorización para registrar docentes e instructores.
- Control de acceso según el rol del usuario.
- Notificación de bienvenida.
- Persistencia de sesión mediante DataStore.
- Cifrado de la información de sesión mediante AES/GCM.
- Protección de claves criptográficas mediante Android Keystore.
- Restauración de sesión al volver a abrir la aplicación.
- Separación de información local por cuenta de usuario.

### 🏠 Inicio

- Tutorial interactivo.
- Panel personalizado según el rol.
- Estadísticas académicas.
- Accesos rápidos a las principales funcionalidades.
- Barras de navegación superior e inferior.
- Splash Screen institucional.
- Indicadores compactos de conexión y sincronización.
- Visualización de operaciones pendientes.

### 📚 Cursos y matrículas

- Creación, actualización y consulta de cursos.
- Matrícula y administración de estudiantes.
- Desactivación lógica de cursos y matrículas.
- Almacenamiento local de información académica.
- Gestión de cursos y matrículas sin conexión.
- Sincronización de cambios con el servidor.

### 📋 Rúbricas y evaluaciones

- Creación y administración de rúbricas.
- Configuración de criterios de evaluación.
- Definición de niveles de desempeño y puntajes.
- Cálculo automático del puntaje total.
- Asociación de rúbricas a evaluaciones y cursos.
- Configuración del porcentaje de exigencia.
- Seguimiento de calificaciones.
- Gestión de rúbricas y evaluaciones sin conexión.
- Sincronización automática de operaciones pendientes.

### 📥 Importación inteligente de rúbricas

AulaVerde permite importar rúbricas desde documentos académicos, reduciendo la necesidad de ingresar manualmente los criterios y niveles de desempeño.

Formatos compatibles:

- Documentos Word (.docx).
- Documentos PDF con texto seleccionable.
- Documentos PDF con tablas convencionales.
- Documentos PDF escaneados.
- Documentos con formato de rúbrica estructurado.

El proceso de importación permite:

- Extraer texto de documentos.
- Reconocer tablas y reconstruir su estructura.
- Identificar nombres de rúbricas.
- Detectar criterios de evaluación.
- Identificar niveles de desempeño.
- Extraer descripciones y puntajes.
- Calcular el puntaje total.
- Editar y corregir el contenido reconocido.
- Visualizar una vista previa antes de guardar.
- Validar criterios, niveles y puntajes.
- Importar directamente desde la biblioteca académica.
- Guardar rúbricas sin conexión a Internet.

Los documentos PDF requieren una confirmación de revisión antes de guardar la rúbrica.

### 🔍 Reconocimiento óptico de caracteres (OCR)

La aplicación integra **Google ML Kit Text Recognition** para reconocer texto contenido en documentos PDF escaneados.

El procesamiento se realiza localmente en el dispositivo, sin necesidad de enviar el documento a un servicio externo.

Características:

- Detección de PDF sin suficiente texto seleccionable.
- Conversión de páginas PDF en imágenes mediante PdfRenderer.
- Reconocimiento de caracteres mediante ML Kit.
- Identificación de posiciones de palabras.
- Reconstrucción de filas y columnas.
- Reconocimiento de tablas de evaluación.
- Procesamiento sin conexión a Internet.
- Integración con el importador de rúbricas.

El reconocimiento automático puede presentar errores dependiendo de la calidad del escaneo y la complejidad del documento. Por esta razón, se incorpora una etapa de revisión manual.

### 📊 Calificaciones

- Evaluación mediante rúbricas.
- Registro de puntajes y observaciones.
- Cálculo de calificaciones.
- Consulta de notas y promedios.
- Indicadores de rendimiento académico.
- Registro y consulta de calificaciones sin conexión.
- Sincronización de cambios pendientes.

| Calificación | Rendimiento |
|---|---|
| 6,0 – 7,0 | 🤩 Excelente |
| 5,0 – 5,9 | 😊 Buen rendimiento |
| 4,0 – 4,9 | 🙂 Aprobado |
| 1,0 – 3,9 | 😔 Por mejorar |

### 📁 Biblioteca académica

- Subida de documentos de hasta 20 MB por docentes e instructores.
- Compatibilidad con diferentes formatos de archivo.
- Búsqueda por nombre y descripción.
- Visualización de formato, tamaño y fecha de subida.
- Consulta de recursos por estudiantes.
- Descarga temporal de documentos.
- Descarga persistente para uso sin conexión.
- Eliminación de documentos propios por usuarios autorizados.
- Importación de rúbricas desde documentos de la biblioteca.
- Indicadores de disponibilidad sin conexión.
- Filtro de documentos descargados.
- Contador de documentos disponibles y descargados.

### 📄 Visores internos de documentos

AulaVerde incorpora visores internos para consultar documentos sin abandonar la aplicación.

**Visor PDF:**

- Visualización interna de documentos PDF.
- Renderizado de páginas.
- Apertura de documentos descargados sin conexión.

**Visor Word:**

- Visualización interna de documentos DOCX.
- Lectura de párrafos y contenido textual.
- Visualización de tablas e imágenes compatibles.
- Apertura de documentos descargados sin conexión.

Los formatos que no cuentan con un visor interno pueden abrirse mediante aplicaciones externas compatibles.

Los visores están orientados a la consulta de documentos y no a su edición. La representación de documentos Word puede diferir del formato original.

### 📥 Biblioteca sin conexión

Los usuarios pueden guardar documentos en el almacenamiento interno de la aplicación para consultarlos posteriormente sin acceso a Internet.

- Descarga persistente de archivos.
- Almacenamiento privado por cuenta de usuario.
- Persistencia de metadatos mediante JSON.
- Escritura segura del índice local mediante AtomicFile.
- Validación del tamaño de archivos descargados.
- Conservación de documentos al cerrar la aplicación.
- Visualización offline de PDF y Word.
- Importación offline de rúbricas descargadas.
- Eliminación de copias locales sin eliminar el documento del servidor.
- Actualización del listado local al consultar la biblioteca remota.

La subida y eliminación de documentos del servidor requieren conexión a Internet.

### 👤 Perfil

- Consulta de datos personales.
- Edición de nombre y apellido.
- Fotografía de perfil almacenada localmente.
- Identificación del rol del usuario.
- Cambio autorizado entre docente e instructor.

## 📡 Funcionamiento sin conexión

AulaVerde implementa un enfoque **Offline First** para la gestión académica.

La información académica se almacena localmente mediante Room, permitiendo continuar utilizando las principales funcionalidades cuando no existe conexión a Internet.

### Funcionalidades disponibles offline

| Funcionalidad | Sin conexión |
|---|:---:|
| Restaurar una sesión existente | ✅ |
| Consultar información académica almacenada | ✅ |
| Gestionar cursos | ✅ |
| Gestionar matrículas | ✅ |
| Gestionar rúbricas | ✅ |
| Gestionar evaluaciones | ✅ |
| Registrar calificaciones | ✅ |
| Consultar calificaciones almacenadas | ✅ |
| Consultar biblioteca almacenada | ✅ |
| Visualizar documentos descargados | ✅ |
| Importar rúbricas locales | ✅ |
| Reconocer PDF mediante OCR | ✅ |
| Eliminar descargas locales | ✅ |
| Registrar una cuenta nueva | ❌ |
| Autenticarse inicialmente | ❌ |
| Subir documentos al servidor | ❌ |
| Descargar documentos nuevos | ❌ |
| Eliminar documentos del servidor | ❌ |

La información debe haberse obtenido previamente cuando corresponda. Una sesión existente permite acceder a los datos locales, pero no reemplaza la validación del servidor para operaciones remotas.

## 🔄 Sincronización automática

La aplicación utiliza **WorkManager** para sincronizar las operaciones académicas pendientes cuando se recupera la conexión a Internet.

El sistema incorpora:

- Detección del estado de conexión mediante ConnectivityManager.
- Validación de disponibilidad real de Internet.
- Registro de operaciones locales pendientes.
- Identificadores temporales para registros creados offline.
- Asociación de registros locales con identificadores remotos.
- Ejecución de tareas en segundo plano.
- Reintentos con espera exponencial.
- Separación de operaciones por cuenta de usuario.
- Indicadores de sincronización.
- Estados de revisión para creaciones cuyo resultado remoto no pudo confirmarse.

### Flujo de sincronización

```mermaid
flowchart TD
    A[Usuario realiza una operación] --> B[Repository]
    B --> C[Base de datos Room]
    C --> D[Registrar operación pendiente]
    D --> E[Actualizar interfaz]
    D --> F[WorkManager]
    F --> G{Internet disponible}
    G -->|No| H[Esperar conexión]
    H --> G
    G -->|Sí| I[Enviar operación al backend]
    I --> J{Resultado}
    J -->|Confirmado| K[Actualizar registro local]
    J -->|Error recuperable| L[Reintento controlado]
    J -->|Creación no confirmada| M[Estado de revisión]
    L --> F
    K --> N[Información sincronizada]
```

Los estados de revisión ayudan a evitar creaciones duplicadas cuando no es posible confirmar si una solicitud fue procesada por el servidor.

## 🛠️ Tecnologías utilizadas

### Desarrollo móvil

| Tecnología | Uso |
|---|---|
| Kotlin | Lenguaje de programación |
| Android Studio | Entorno de desarrollo |
| Jetpack Compose | Interfaces declarativas |
| Material 3 | Componentes gráficos |
| MVVM | Arquitectura de software |
| ViewModel | Gestión de estados |
| Repository | Acceso y coordinación de datos |
| Room | Persistencia académica local |
| SQLite | Base de datos local |
| DataStore | Persistencia de sesión |
| Android Keystore | Protección de claves criptográficas |
| AES/GCM | Cifrado autenticado de sesión |
| WorkManager | Sincronización en segundo plano |
| ConnectivityManager | Detección de conectividad |
| Retrofit | Consumo de API REST |
| OkHttp | Comunicación HTTP |
| Gson | Serialización JSON |
| Kotlin Coroutines | Operaciones asíncronas |
| Kotlin Flow | Observación reactiva de información |
| ML Kit Text Recognition | Reconocimiento óptico de caracteres |
| PDFBox Android | Extracción de texto y posiciones PDF |
| PdfRenderer | Renderizado de páginas PDF |
| XmlPullParser | Procesamiento de documentos DOCX |
| ZipFile | Lectura de archivos DOCX |
| AtomicFile | Escritura segura de metadatos locales |
| FileProvider | Acceso controlado a archivos |
| AndroidX SplashScreen | Pantalla de inicio |

### Backend e infraestructura

| Tecnología | Uso |
|---|---|
| Java | Lenguaje del backend |
| Spring Boot | Desarrollo de API REST |
| Spring Security | Seguridad y autorización |
| JWT | Autenticación |
| Spring Data JPA | Persistencia remota |
| PostgreSQL | Base de datos relacional |
| Neon | Alojamiento de base de datos |
| Render | Alojamiento del backend |
| Amazon S3 | Almacenamiento de documentos |
| Docker | Contenedorización |
| Swagger / OpenAPI | Documentación de API |

### Desarrollo y pruebas

| Tecnología | Uso |
|---|---|
| Gradle | Compilación y dependencias |
| JUnit | Pruebas unitarias |
| MockK | Simulación de dependencias |
| Coroutines Test | Pruebas de corrutinas |
| Espresso | Pruebas instrumentadas |
| Git | Control de versiones |
| GitHub | Repositorio remoto |
| GitHub Desktop | Gestión de versiones |

## 🏗️ Arquitectura

AulaVerde utiliza **MVVM (Model-View-ViewModel)**, complementado con Repository, almacenamiento local y servicios REST.

### Capas de la aplicación

- **Model:** modelos, entidades y DTO que representan los datos.
- **View:** interfaces desarrolladas mediante Jetpack Compose.
- **ViewModel:** gestión de estados, validaciones y coordinación de operaciones.
- **Repository:** acceso a fuentes de datos locales y remotas.
- **Room:** almacenamiento persistente de información académica.
- **API:** definición y configuración de solicitudes HTTP.
- **Sync:** administración de operaciones pendientes y sincronización.
- **Security:** protección y persistencia de sesiones.
- **Importador:** extracción, reconocimiento y conversión de documentos.
- **Almacenamiento local:** gestión de archivos académicos descargados.

### Diagrama de arquitectura

```mermaid
flowchart TD
    A[Jetpack Compose - View] <--> B[ViewModel]
    B <--> C[Repository]

    C <--> D[Room - SQLite]
    C <--> E[Retrofit y OkHttp]
    C <--> F[Almacenamiento interno y JSON]

    D <--> G[WorkManager - SyncWorker]
    G --> E

    E <--> H[Spring Boot - Render]
    H <--> I[PostgreSQL - Neon]
    H <--> J[Amazon S3]

    B <--> K[SessionManager]
    K <--> L[DataStore]
    K --> M[Android Keystore - AES/GCM]

    A --> N[Visores PDF y Word]
    F --> N

    A --> O[Importador de rúbricas]
    F --> O
    O --> P[PDFBox y XmlPullParser]
    O --> Q[ML Kit OCR]
    O --> B
```

Esta arquitectura facilita la separación de responsabilidades, el mantenimiento, la reutilización de código y la realización de pruebas.

## 💾 Persistencia de información

AulaVerde utiliza diferentes mecanismos de almacenamiento según el tipo de información.

| Información | Almacenamiento |
|---|---|
| Cursos | Room / SQLite |
| Estudiantes | Room / SQLite |
| Matrículas | Room / SQLite |
| Rúbricas | Room / SQLite |
| Criterios | Room / SQLite |
| Niveles de desempeño | Room / SQLite |
| Evaluaciones | Room / SQLite |
| Calificaciones | Room / SQLite |
| Operaciones académicas pendientes | Room / SQLite |
| Sesión del usuario | DataStore cifrado |
| Claves criptográficas | Android Keystore |
| Metadatos de documentos | JSON |
| Documentos descargados | Almacenamiento interno |
| Fotografías de perfil | Almacenamiento local |
| Información remota | PostgreSQL |
| Documentos remotos | Amazon S3 |

La información académica y los documentos locales se organizan por cuenta de usuario para evitar mezclar información entre diferentes sesiones.

## 📂 Organización del proyecto

Estructura simplificada de los principales componentes:

```text
com.example.aulaverde/
├── MainActivity.kt
│
├── api/
│   ├── ApiService.kt
│   ├── DocumentoApi.kt
│   └── RetrofitClient.kt
│
├── data/
│   ├── AcademicoDTO.kt
│   ├── AuthDTO.kt
│   ├── DocumentoDTO.kt
│   └── Profesor.kt
│
├── Persistencia local (Room)
│   ├── AulaVerdeDatabase
│   ├── Entidades
│   ├── DAO
│   └── Migraciones
│
├── importador/
│   ├── ImportadorRubrica.kt
│   └── OcrRubrica.kt
│
├── notifications/
│   └── NotificacionHelper.kt
│
├── repository/
│   ├── ApiAcademicoRepository.kt
│   ├── DocumentoRepository.kt
│   ├── DocumentoLocalRepository.kt
│   ├── MatriculaRepository.kt
│   ├── RubricasRepository.kt
│   └── ProfesorRepository.kt
│
├── Gestión de sesión
│   ├── SessionManager
│   └── SessionCrypto
│
├── Conectividad
│   ├── NetworkMonitor
│   └── NetworkViewModel
│
├── Sincronización
│   ├── SyncManager
│   └── SyncWorker
│
├── security/
│   └── PasswordUtils.kt
│
├── ui/
│   ├── AulaVerdeBarras.kt
│   ├── AuthComponents.kt
│   ├── BienvenidaScreen.kt
│   ├── DocumentManagementScreen.kt
│   ├── EditarPerfilScreen.kt
│   ├── EstudiantesNotasScreen.kt
│   ├── HomeScreen.kt
│   ├── ImportarRubricaScreen.kt
│   ├── LoginScreen.kt
│   ├── PerfilScreen.kt
│   ├── PdfViewerScreen.kt
│   ├── RegistroScreen.kt
│   ├── RubricasScreen.kt
│   ├── WordViewerScreen.kt
│   └── theme/
│       ├── Color.kt
│       ├── Theme.kt
│       └── Type.kt
│
├── validation/
│   └── AuthValidator.kt
│
└── viewmodel/
    ├── AcademicoViewModel.kt
    ├── AuthViewModel.kt
    └── DocumentoViewModel.kt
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

El diseño incorpora:

- Identidad institucional.
- Iconografía académica.
- Tarjetas informativas.
- Animaciones.
- Indicadores de rendimiento.
- Componentes reutilizables.
- Interfaces adaptadas a dispositivos móviles.
- Indicadores compactos de conectividad.
- Mensajes de confirmación y validación.
- Estados de carga y procesamiento.

## ☁️ Backend

- [API REST en Render](https://aulaverdebackend.onrender.com/)
- [Documentación Swagger](https://aulaverdebackend.onrender.com/swagger-ui/index.html)

Las solicitudes protegidas requieren un token JWT.

Los datos académicos se almacenan en PostgreSQL mediante Neon y los documentos utilizan almacenamiento de objetos mediante Amazon S3.

El servicio gratuito de Render puede suspenderse por inactividad. La primera solicitud puede tardar más de lo habitual.

Para mejorar la experiencia de usuario, AulaVerde incorpora:

- Activación anticipada del backend.
- Tiempos de espera HTTP ampliados.
- Indicadores de conexión lenta.
- Almacenamiento local de información.
- Funcionamiento académico sin conexión.
- Sincronización posterior de cambios.

## 📋 Requisitos

- Android Studio.
- Android SDK 35.
- Android 8.0 (API 26) o superior.
- Git.
- Entorno Java compatible con Gradle.
- Conexión a Internet para la autenticación inicial y las operaciones remotas.

No se requiere una conexión permanente a Internet para utilizar las funcionalidades offline.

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

3. Sincronizar las dependencias de Gradle.

4. Seleccionar un emulador o conectar un dispositivo Android con depuración USB habilitada.

5. Presionar **Run**.

6. Registrar una cuenta o iniciar sesión con un usuario existente.

7. Obtener la información académica inicial desde el servidor.

## 📦 Generación del APK

En Android Studio, seleccionar:

**Build → Generate App Bundles or APKs → Generate APKs**

El APK de desarrollo se genera en:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Para instalarlo en un dispositivo Android, transferir el archivo APK al celular y autorizar la instalación desde la aplicación utilizada para abrirlo.

## 🧪 Pruebas

Las pruebas unitarias se encuentran en:

```text
app/src/test/
```

Las pruebas instrumentadas se encuentran en:

```text
app/src/androidTest/
```

### Ejecutar pruebas unitarias

Desde CMD en Windows, en la raíz del proyecto:

```bat
gradlew.bat testDebugUnitTest
```

### Ejecutar pruebas instrumentadas

Con un dispositivo Android o emulador conectado:

```bat
gradlew.bat connectedDebugAndroidTest
```

### Validaciones funcionales realizadas

| Funcionalidad | Estado |
|---|:---:|
| Persistencia de sesión | ✅ |
| Gestión de cursos offline | ✅ |
| Gestión de matrículas offline | ✅ |
| Gestión de rúbricas offline | ✅ |
| Gestión de evaluaciones offline | ✅ |
| Registro de calificaciones offline | ✅ |
| Sincronización al recuperar Internet | ✅ |
| Visor interno PDF | ✅ |
| Visor interno Word | ✅ |
| Importación de rúbricas Word | ✅ |
| Importación de rúbricas PDF | ✅ |
| Reconocimiento de tablas convencionales | ✅ |
| OCR de PDF escaneado estructurado | ✅ |
| OCR de tablas PDF escaneadas | ✅ |
| Implementación de biblioteca offline | ✅ |

Las validaciones funcionales se han realizado manualmente durante el desarrollo.

La cobertura automatizada planificada incluye validaciones, autenticación, gestión académica, permisos, documentos, sincronización y manejo de errores.

Las dependencias de pruebas se encuentran configuradas. La ampliación de pruebas unitarias específicas y la validación integral del APK permanecen pendientes.

## 🔒 Seguridad

AulaVerde incorpora mecanismos de protección de información tanto en el dispositivo como en la comunicación con el servidor.

- Comunicación mediante HTTPS.
- Autenticación JWT.
- Autorización basada en roles.
- Validación de propiedad de recursos.
- Validación de formularios.
- Persistencia cifrada de sesión mediante AES/GCM.
- Protección de claves mediante Android Keystore.
- Separación de información local por cuenta.
- Almacenamiento privado de documentos.
- Acceso controlado a archivos mediante FileProvider.
- Validación del tamaño de documentos.
- Procesamiento local de OCR.
- Control de operaciones académicas pendientes.
- Prevención de reintentos automáticos ambiguos en operaciones de creación.

El cifrado AES/GCM se aplica a la información de sesión. Los documentos descargados se protegen mediante el almacenamiento privado de Android, sin cifrado adicional implementado por la aplicación.

Las credenciales de infraestructura y los códigos de autorización no deben publicarse en el repositorio.

## ⚠️ Consideraciones y limitaciones

- La autenticación inicial requiere conexión a Internet.
- La información offline depende de los datos almacenados previamente.
- Las subidas y eliminaciones de documentos remotos requieren Internet.
- Los documentos académicos deben descargarse antes de utilizarlos sin conexión.
- El backend gratuito puede presentar demoras después de periodos de inactividad.
- El OCR depende de la calidad y resolución del documento escaneado.
- Las tablas complejas pueden requerir correcciones manuales.
- El reconocimiento OCR admite documentos de hasta 30 páginas.
- Los documentos PDF con contenido mixto pueden requerir revisión adicional.
- Los visores internos están orientados a la lectura, no a la edición.
- La recuperación manual de operaciones de sincronización ambiguas permanece como mejora pendiente.

## 📌 Estado del proyecto

### Funcionalidades implementadas

- [x] Autenticación e integración REST.
- [x] Gestión de roles y perfiles.
- [x] Sesión persistente.
- [x] Cifrado de sesión mediante AES/GCM.
- [x] Integración con Android Keystore.
- [x] Cursos y matrículas.
- [x] Rúbricas y evaluaciones.
- [x] Registro y consulta de calificaciones.
- [x] Persistencia local mediante Room.
- [x] Gestión académica sin conexión.
- [x] Sincronización automática mediante WorkManager.
- [x] Detección de conectividad.
- [x] Indicadores de sincronización.
- [x] Biblioteca académica.
- [x] Visor interno PDF.
- [x] Visor interno Word.
- [x] Importación de rúbricas desde Word.
- [x] Importación de rúbricas desde PDF.
- [x] Reconocimiento de tablas convencionales.
- [x] Reconocimiento OCR local.
- [x] Importación de PDF escaneados.
- [x] Edición y revisión de rúbricas importadas.
- [x] Descarga persistente de documentos.
- [x] Biblioteca académica sin conexión.
- [x] Separación de almacenamiento por usuario.
- [x] Diseño institucional y Splash Screen.
- [x] Dependencias de pruebas.

### Mejoras pendientes

- [ ] Ampliación de pruebas unitarias específicas.
- [ ] Recuperación manual de sincronizaciones ambiguas.
- [ ] Validación integral de persistencia y aislamiento de documentos.
- [ ] Validación integral del APK definitivo.
- [ ] Generación del APK final de entrega.

## 👨‍💻 Desarrolladores

- **Fernando Navarrete**
- **Krishna Binimelis**

**Institución:** Duoc UC  
**Carrera:** Ingeniería en Informática  
**Año:** 2026

## 🎓 Contexto académico

Proyecto desarrollado con fines académicos para aplicar conocimientos de:

- Desarrollo de aplicaciones móviles.
- Programación en Kotlin y Java.
- Arquitectura de software.
- Patrón de diseño MVVM.
- Servicios REST.
- Bases de datos relacionales.
- Persistencia local.
- Arquitectura Offline First.
- Sincronización de información.
- Procesamiento en segundo plano.
- Seguridad informática.
- Cifrado de información.
- Procesamiento de documentos.
- Reconocimiento óptico de caracteres.
- Diseño de interfaces.
- Pruebas de software.
- Control de versiones.

AulaVerde busca contribuir a la modernización de los procesos académicos mediante una plataforma móvil accesible, organizada y funcional, incluso en escenarios con conectividad limitada.

---

**AulaVerde — Formación, compromiso y excelencia.** 💚
