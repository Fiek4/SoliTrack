# SoliTrack API (Spring Boot)

API REST del caso 009D. Cada rol tiene su propia zona y la API rechaza lo que no le corresponde.

- Java 21 · Spring Boot 3.5 · Spring Data JPA · H2 (archivo `backend/data`, no se sube al repo)

## Ejecutar

Desde la carpeta `backend`:

```powershell
.\gradlew bootRun
```

Queda en `http://localhost:8080` (desde el emulador: `http://10.0.2.2:8080`). Se detiene con Ctrl + C.

Pruebas:

```powershell
.\gradlew test
```

## Cuentas ficticias (clave 1234)

| Usuario | Rol |
|---|---|
| cliente | CLIENTE |
| admin | ADMINISTRADOR |
| tecnico, tecnico2 | TECNICO |

## Autenticación

`POST /api/auth/login` con `{"usuario":"cliente","clave":"1234"}` devuelve `{"token":"...","usuario":{...}}`.
Las demás peticiones llevan la cabecera `Authorization: Bearer <token>`.
`POST /api/auth/logout` cierra la sesión. Al reiniciar la API hay que volver a iniciar sesión.
`GET /api/tecnicos` lista los técnicos para cualquier perfil con sesión (la app muestra el nombre del técnico asignado).

## Conexión con la app

La app Android consume esta API con Retrofit (`app/.../data/remote/BackendApi.kt`). Desde el emulador la dirección es `http://10.0.2.2:8080/`. Hay que encender la API antes de abrir la app.

## Cliente · `/api/cliente`

| Método | Ruta | Qué hace |
|---|---|---|
| GET | /solicitudes | Sus solicitudes |
| POST | /solicitudes | Crear: genera el código y queda Recibida |
| GET | /solicitudes/{id} | Estado, historial y comentarios (sin los internos) |
| PUT | /solicitudes/{id} | Editar, solo si está Recibida |
| PUT | /solicitudes/{id}/responder | Enviar la información pedida `{"texto"}` |
| PUT | /solicitudes/{id}/confirmar | Confirmar la resolución |
| PUT | /solicitudes/{id}/reabrir | Pedir reapertura `{"texto"}` |
| POST | /solicitudes/{id}/comentarios | Comentar `{"texto","evidenciaUri"}` |
| DELETE | /solicitudes/{id} | Eliminar |

Crear o editar: `{"titulo","descripcion","categoria","servicio","evidenciaUri"}`

## Administrador / Coordinador · `/api/admin`

| Método | Ruta | Qué hace |
|---|---|---|
| GET | /solicitudes | Todas. Filtros opcionales: `clienteId`, `estado`, `prioridad`, `tecnicoId` |
| GET | /clientes · /tecnicos | Usuarios para filtrar y asignar |
| GET | /solicitudes/{id} | Detalle completo |
| PUT | /solicitudes/{id}/revisar | Recibida → En revisión |
| PUT | /solicitudes/{id}/pedir-informacion | En revisión → Pendiente de información `{"texto"}` |
| PUT | /solicitudes/{id}/categoria | Clasificar `{"categoria"}` |
| PUT | /solicitudes/{id}/prioridad | Definir prioridad `{"prioridad"}` |
| PUT | /solicitudes/{id}/asignar | Asignar técnico `{"tecnicoId"}` |
| PUT | /solicitudes/{id}/cerrar | Resuelta → Cerrada |
| PUT | /solicitudes/{id}/cancelar | Cancelar con motivo `{"texto"}` |
| POST | /solicitudes/{id}/comentarios | Comentar `{"texto","interno","evidenciaUri"}` |
| DELETE | /solicitudes/{id} | Eliminar |

## Técnico · `/api/tecnico`

| Método | Ruta | Qué hace |
|---|---|---|
| GET | /solicitudes | Las que tiene asignadas |
| GET | /solicitudes/{id} | Antecedentes |
| PUT | /solicitudes/{id}/iniciar | Asignada → En proceso |
| PUT | /solicitudes/{id}/pedir-informacion | En proceso → Pendiente de información `{"texto"}` |
| PUT | /solicitudes/{id}/resolver | Proponer resolución: En proceso → Resuelta `{"texto"}` |
| POST | /solicitudes/{id}/comentarios | Avances y evidencias `{"texto","interno","evidenciaUri"}` |

## Códigos de respuesta

| Código | Significado |
|---|---|
| 200 / 201 / 204 | Correcto / creado / sin contenido |
| 400 | Datos no válidos |
| 401 | Falta iniciar sesión |
| 403 | El perfil no tiene permiso |
| 404 | No existe |
| 409 | El estado actual no permite esa acción |

`evidenciaUri` guarda la referencia a la foto; la API no recibe el archivo.
