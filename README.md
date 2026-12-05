# SoliTrack 📋

Aplicación móvil Android para la **gestión y seguimiento de solicitudes de clientes** de una pequeña empresa de servicios informáticos y digitales.

Proyecto de la asignatura **DSY1105 – Desarrollo de Aplicaciones Móviles** (Duoc UC, sección 009V) · Evaluación Final Transversal.

## 👥 Integrantes

| Nombre | Rol principal |
|---|---|
| Fernando Arce | Datos y lógica: Room, Repository, ViewModel, validaciones, pruebas, notificaciones |
| Raúl Barraza | Interfaz: tema, login, menú, navegación, formulario, cámara, animaciones |

## 🎯 Problema que resuelve

Los clientes envían sus solicitudes por WhatsApp y estas se pierden en conversaciones extensas: no quedan registradas formalmente, no tienen código, estado ni evidencia. SoliTrack permite **registrar cada solicitud con un código único de seguimiento** y mantenerla disponible para su consulta.

Esta entrega implementa el **módulo de Solicitudes**, según los lineamientos de la primera entrega.

## ✅ Funcionalidades implementadas

- [x] Inicio de sesión con cuenta ficticia y validación de campos
- [x] Menú principal y cierre de sesión
- [x] Listado de solicitudes guardadas (código, título, categoría y estado con color)
- [x] Registro de nuevas solicitudes con:
  - Título, descripción, categoría y servicio relacionado
  - Validaciones visuales por campo (borde, ícono y mensaje de error)
  - Servicio relacionado obligatorio solo cuando la categoría lo requiere
  - Código único autogenerado (SOL-0001, SOL-0002, …)
  - Estado inicial **"Recibida"** y fecha/hora de creación
- [x] Edición de solicitudes existentes (conserva código, estado y fecha de creación)
- [x] Persistencia local con **Room** (los datos se mantienen al reiniciar la app)
- [x] Lista reactiva: se actualiza automáticamente al registrar o modificar
- [x] Animaciones: transiciones entre pantallas, errores animados, confirmación al guardar y aparición de tarjetas
- [x] Pruebas unitarias de las reglas de validación (12 pruebas JUnit)

### 📱 Recursos nativos

| Recurso | Uso en la app | Permiso |
|---|---|---|
| **Cámara** | Captura una foto ficticia como evidencia y la vincula a la solicitud. La foto se guarda en la carpeta privada de la app mediante `FileProvider`. | `CAMERA`, solicitado al presionar "Tomar foto" |
| **Notificaciones locales** | Avisa cuando una solicitud se registra o se modifica ("Solicitud SOL-0001 registrada"). Al tocarla se abre la app. | `POST_NOTIFICATIONS` (Android 13+), solicitado al entrar a la lista |

Si el usuario rechaza un permiso, la app sigue funcionando: no abre la cámara o no muestra avisos, pero no se cierra.

## 🛠️ Tecnologías

- Kotlin + Jetpack Compose + Material Design 3
- Arquitectura **MVVM** (View → ViewModel → Repository → DAO → Room)
- `StateFlow` + `UiState` para la gestión de estado
- Room (persistencia local) con KSP
- Navigation Compose
- Coil (visualización de imágenes)
- JUnit (pruebas unitarias)
- Git + GitHub (ramas y pull requests) · Trello

## 📁 Estructura del proyecto

```
com.example.solitrack
├── MainActivity.kt
├── SoliTrackApp.kt
├── data
│   ├── local        → SolicitudEntity, SolicitudDao, AppDatabase (Room)
│   ├── model        → Categoria, EstadoSolicitud
│   └── repository   → SolicitudRepository, AuthRepository
└── ui
    ├── login        → LoginScreen, LoginUiState, LoginViewModel
    ├── menu         → MenuScreen
    ├── solicitud    → ListaSolicitudesScreen, SolicitudFormScreen,
    │                  SolicitudUiState, SolicitudViewModel, SolicitudValidator
    ├── navigation   → AppNavigation
    ├── components   → EstadoChip, CamaraUtils, NotificacionUtils
    └── theme        → Color, Theme, Type
```

## ▶️ Cómo ejecutar

**Requisitos:** Android Studio 2025.1 Narwhal o superior, incluido **2026.1 Quail** (Android Gradle Plugin 8.12).

> **JDK:** Gradle 8.14 no funciona con JDK 25, que es el que trae Android Studio Quail. Por eso el proyecto fija **JDK 21** en `gradle/gradle-daemon-jvm.properties` (y en `backend/gradle/`): Android Studio y `gradlew` lo usan automáticamente y, si el PC no lo tiene, Gradle lo descarga solo. No hace falta cambiar el *Gradle JDK* a mano.

1. Clonar el repositorio:
   ```
   git clone https://github.com/Fiek4/SoliTrack.git
   ```
2. Abrir la carpeta en **Android Studio** y esperar la sincronización de Gradle.
3. **Encender el backend** en una terminal y dejarla abierta (necesita JDK 21):
   ```
   cd backend
   .\gradlew bootRun
   ```
   Está listo cuando aparece `Tomcat started on port 8080`.
4. Ejecutar la app en un **emulador** con **Android 7.0 (API 24)** o superior.
5. Iniciar sesión con una cuenta de prueba (clave `1234`): `cliente`, `admin`, `tecnico` o `tecnico2`.
6. Aceptar los permisos de notificaciones y cámara cuando la app los solicite.

Pruebas unitarias de la app: `.\gradlew testDebugUnitTest`. Cobertura: `.\gradlew koverHtmlReportDebug`.

### 🔌 Conexión con el backend

La app usa **tres API REST** con Retrofit:

| API | Para qué | Dónde |
|---|---|---|
| Catálogo de servicios (externa: GitHub + JSONPlaceholder) | Sugerencias del formulario y CRUD del catálogo | `data/remote/ApiService.kt` |
| **Backend propio Spring Boot** (`backend/`) | Login, solicitudes, estados, historial y comentarios por rol | `data/remote/BackendApi.kt` |
| **API pública mindicador.cl** | Indicadores del día (UF, dólar, UTM) en el menú | `data/remote/IndicadoresApi.kt` |

- El emulador llega al PC con `http://10.0.2.2:8080/` (`data/remote/BackendInstance.kt`). En un celular real se usa la IP del PC en la misma red wifi y se agrega en `res/xml/network_security_config.xml`.
- Cada cambio se envía al backend y lo que responde se guarda en **Room** como copia local. Si el backend está apagado, la app avisa y muestra la última copia guardada.
- Para trabajar solo con Room, como en las entregas anteriores: `BackendInstance.ACTIVADO = false`.
- Endpoints, cuentas y códigos de respuesta: [`backend/README.md`](backend/README.md).

### 🌐 API externa pública (mindicador.cl)

El menú muestra la UF, el dólar y la UTM del día desde `https://mindicador.cl/api` (GET, sin login, por HTTPS). Los servicios se suelen cotizar en UF, así el cliente ve su valor en pesos. A diferencia del backend propio, esta API no la controlamos: solo se lee, y si no responde la tarjeta muestra un aviso y un botón para reintentar sin afectar al resto de la app.

## 🔏 Firma del APK (release)

1. En Android Studio: **Build → Generate Signed App Bundle / APK → APK → Create new…** y crear `solitrack-release.jks` en la raíz del proyecto (alias `solitrack`).
2. Copiar `keystore.properties.example` como `keystore.properties` y completar las claves. Ese archivo y el `.jks` están en `.gitignore`: no se suben a GitHub.
3. Generar el APK firmado con `.\gradlew assembleRelease`. Queda en `app/build/outputs/apk/release/app-release.apk`.
4. Verificar la firma: `apksigner verify --print-certs app-release.apk` (en `Android/Sdk/build-tools/<versión>/`).

La configuración está en `app/build.gradle.kts` (`signingConfigs` → `release`). Android solo instala APK firmados, y la firma identifica al autor: las actualizaciones futuras deben firmarse con la misma llave.

> Todos los datos, usuarios e imágenes de la app son **ficticios**.

## 📋 Planificación

Tablero de Trello: https://trello.com/b/huUjbndt/solitrack-dsy1105

## 📸 Capturas

| Inicio de sesión | Validaciones | Registro |
|:---:|:---:|:---:|
| <img src="docs/capturas/01-login.jpg" width="220" alt="Inicio de sesión"> | <img src="docs/capturas/02-validaciones.jpg" width="220" alt="Formulario con validaciones"> | <img src="docs/capturas/03-registro.jpg" width="220" alt="Solicitud registrada con código"> |
| **Lista de solicitudes** | **Evidencia con cámara** | **Notificación local** |
| <img src="docs/capturas/04-lista.jpg" width="220" alt="Lista de solicitudes"> | <img src="docs/capturas/05-camara.jpg" width="220" alt="Foto de evidencia en el formulario"> | <img src="docs/capturas/06-notificacion.jpg" width="220" alt="Notificación de solicitud registrada"> |
