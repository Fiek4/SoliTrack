package com.example.solitrack.data.remote

import com.example.solitrack.data.local.ComentarioEntity
import com.example.solitrack.data.local.HistorialEntity
import com.example.solitrack.data.local.SolicitudEntity
import com.example.solitrack.data.local.UsuarioEntity
import com.example.solitrack.data.model.Rol
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

// Endpoints de nuestro backend Spring Boot (carpeta backend/).
// {zona} es la parte de la URL de cada rol: cliente, admin o tecnico.
// El token del login viaja en la cabecera Authorization en cada petición.
interface BackendApi {

    @POST("api/auth/login")
    suspend fun login(@Body datos: LoginBody): LoginRespuesta

    @GET("api/tecnicos")
    suspend fun tecnicos(@Header("Authorization") token: String): List<UsuarioDto>

    @GET("api/{zona}/solicitudes")
    suspend fun listar(
        @Header("Authorization") token: String,
        @Path("zona") zona: String
    ): List<SolicitudDto>

    @GET("api/{zona}/solicitudes/{id}")
    suspend fun detalle(
        @Header("Authorization") token: String,
        @Path("zona") zona: String,
        @Path("id") id: Long
    ): DetalleDto

    // Solo el cliente crea y edita
    @POST("api/cliente/solicitudes")
    suspend fun crear(@Header("Authorization") token: String, @Body datos: SolicitudBody): SolicitudDto

    @PUT("api/cliente/solicitudes/{id}")
    suspend fun editar(
        @Header("Authorization") token: String,
        @Path("id") id: Long,
        @Body datos: SolicitudBody
    ): SolicitudDto

    // Cambios de estado sin texto: revisar, iniciar, cerrar
    @PUT("api/{zona}/solicitudes/{id}/{accion}")
    suspend fun accion(
        @Header("Authorization") token: String,
        @Path("zona") zona: String,
        @Path("id") id: Long,
        @Path("accion") accion: String
    ): SolicitudDto

    // Cambios de estado con motivo o mensaje: responder, reabrir, resolver, pedir-informacion, cancelar
    @PUT("api/{zona}/solicitudes/{id}/{accion}")
    suspend fun accionConTexto(
        @Header("Authorization") token: String,
        @Path("zona") zona: String,
        @Path("id") id: Long,
        @Path("accion") accion: String,
        @Body datos: TextoBody
    ): SolicitudDto

    @PUT("api/admin/solicitudes/{id}/prioridad")
    suspend fun prioridad(
        @Header("Authorization") token: String,
        @Path("id") id: Long,
        @Body datos: PrioridadBody
    ): SolicitudDto

    @PUT("api/admin/solicitudes/{id}/asignar")
    suspend fun asignar(
        @Header("Authorization") token: String,
        @Path("id") id: Long,
        @Body datos: AsignarBody
    ): SolicitudDto

    @POST("api/{zona}/solicitudes/{id}/comentarios")
    suspend fun comentar(
        @Header("Authorization") token: String,
        @Path("zona") zona: String,
        @Path("id") id: Long,
        @Body datos: ComentarioBody
    ): ComentarioDto

    // Responde 204 sin cuerpo: solo importa el código HTTP
    @DELETE("api/{zona}/solicitudes/{id}")
    suspend fun eliminar(
        @Header("Authorization") token: String,
        @Path("zona") zona: String,
        @Path("id") id: Long
    ): Response<Unit>
}

// ---------- JSON QUE SE ENVÍA ----------

data class LoginBody(val usuario: String, val clave: String)

data class SolicitudBody(
    val titulo: String,
    val descripcion: String,
    val categoria: String,
    val servicio: String,
    val evidenciaUri: String?
)

data class TextoBody(val texto: String)

data class ComentarioBody(val texto: String, val interno: Boolean)

data class PrioridadBody(val prioridad: String)

data class AsignarBody(val tecnicoId: Long)

// ---------- JSON QUE RESPONDE EL BACKEND ----------
// Cada DTO se convierte a la Entity de Room con aEntidad(): así las pantallas
// siguen leyendo de Room y no saben si el dato vino del servidor.

data class LoginRespuesta(val token: String, val usuario: UsuarioDto)

data class UsuarioDto(val id: Long, val usuario: String, val nombre: String, val rol: Rol) {
    // La clave nunca viaja desde el servidor
    fun aEntidad() = UsuarioEntity(id = id, usuario = usuario, clave = "", nombre = nombre, rol = rol)
}

data class SolicitudDto(
    val id: Long,
    val codigo: String?,
    val titulo: String,
    val descripcion: String,
    val categoria: String,
    val servicio: String?,
    val evidenciaUri: String?,
    val estado: String,
    val clienteId: Long,
    val tecnicoId: Long?,
    val prioridad: String?,
    val fechaCreacion: Long,
    val fechaActualizacion: Long
) {
    fun aEntidad() = SolicitudEntity(
        id = id,
        codigo = codigo.orEmpty(),
        titulo = titulo,
        descripcion = descripcion,
        categoria = categoria,
        servicio = servicio.orEmpty(),
        evidenciaUri = evidenciaUri,
        estado = estado,
        clienteId = clienteId,
        tecnicoId = tecnicoId,
        prioridad = prioridad,
        fechaCreacion = fechaCreacion,
        fechaActualizacion = fechaActualizacion
    )
}

data class HistorialDto(
    val id: Long,
    val solicitudId: Long,
    val estadoAnterior: String?,
    val estadoNuevo: String,
    val accion: String,
    val usuarioNombre: String,
    val usuarioRol: String,
    val fecha: Long
) {
    fun aEntidad() = HistorialEntity(
        id = id,
        solicitudId = solicitudId,
        estadoAnterior = estadoAnterior,
        estadoNuevo = estadoNuevo,
        accion = accion,
        usuarioNombre = usuarioNombre,
        usuarioRol = usuarioRol,
        fecha = fecha
    )
}

data class ComentarioDto(
    val id: Long,
    val solicitudId: Long,
    val autorNombre: String,
    val autorRol: String,
    val texto: String,
    val interno: Boolean,
    val fecha: Long
) {
    fun aEntidad() = ComentarioEntity(
        id = id,
        solicitudId = solicitudId,
        autorNombre = autorNombre,
        autorRol = autorRol,
        texto = texto,
        interno = interno,
        fecha = fecha
    )
}

data class DetalleDto(
    val solicitud: SolicitudDto,
    val historial: List<HistorialDto>,
    val comentarios: List<ComentarioDto>
)
