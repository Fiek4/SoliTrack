package com.example.solitrack.data.remote

import com.example.solitrack.data.local.ComentarioEntity
import com.example.solitrack.data.local.HistorialEntity
import com.example.solitrack.data.local.SolicitudEntity
import com.example.solitrack.data.local.UsuarioEntity
import com.example.solitrack.data.model.Rol
import com.google.gson.Gson
import com.google.gson.JsonObject
import java.io.IOException
import retrofit2.HttpException

/** Lo que entrega el backend al abrir una solicitud, ya convertido a Entities de Room. */
data class DetalleRemoto(
    val solicitud: SolicitudEntity,
    val historial: List<HistorialEntity>,
    val comentarios: List<ComentarioEntity>
)

/**
 * Conversa con el backend: guarda el token del login y decide la zona según el rol.
 * Los repositorios lo usan sin preocuparse de tokens ni URLs.
 */
class BackendRemoto(private val api: BackendApi) {

    private var token: String? = null
    private var rol: Rol? = null

    private val autorizacion: String
        get() = "Bearer " + (token ?: throw IllegalStateException("No hay sesión con el servidor"))

    // Cada rol tiene su zona en el backend; el servidor rechaza (403) las demás
    private val zona: String
        get() = when (rol) {
            Rol.CLIENTE -> "cliente"
            Rol.ADMINISTRADOR -> "admin"
            Rol.TECNICO -> "tecnico"
            null -> throw IllegalStateException("No hay sesión con el servidor")
        }

    /** null si el usuario o la clave son incorrectos (401). */
    suspend fun login(usuario: String, clave: String): UsuarioEntity? {
        val respuesta = try {
            api.login(LoginBody(usuario, clave))
        } catch (e: HttpException) {
            if (e.code() == 401) return null else throw e
        }
        token = respuesta.token
        rol = respuesta.usuario.rol
        return respuesta.usuario.aEntidad()
    }

    fun cerrarSesion() {
        token = null
        rol = null
    }

    suspend fun tecnicos(): List<UsuarioEntity> = api.tecnicos(autorizacion).map { it.aEntidad() }

    suspend fun listar(): List<SolicitudEntity> = api.listar(autorizacion, zona).map { it.aEntidad() }

    suspend fun detalle(id: Long): DetalleRemoto {
        val d = api.detalle(autorizacion, zona, id)
        return DetalleRemoto(
            d.solicitud.aEntidad(),
            d.historial.map { it.aEntidad() },
            d.comentarios.map { it.aEntidad() }
        )
    }

    suspend fun crear(datos: SolicitudBody): SolicitudEntity = api.crear(autorizacion, datos).aEntidad()

    suspend fun editar(id: Long, datos: SolicitudBody): SolicitudEntity =
        api.editar(autorizacion, id, datos).aEntidad()

    /** Cambio de estado. Si hay texto (motivo, respuesta...) viaja en el cuerpo. */
    suspend fun accion(id: Long, accion: String, texto: String?): SolicitudEntity =
        if (texto.isNullOrBlank()) api.accion(autorizacion, zona, id, accion).aEntidad()
        else api.accionConTexto(autorizacion, zona, id, accion, TextoBody(texto.trim())).aEntidad()

    suspend fun prioridad(id: Long, prioridad: String): SolicitudEntity =
        api.prioridad(autorizacion, id, PrioridadBody(prioridad)).aEntidad()

    suspend fun asignar(id: Long, tecnicoId: Long): SolicitudEntity =
        api.asignar(autorizacion, id, AsignarBody(tecnicoId)).aEntidad()

    suspend fun comentar(id: Long, texto: String, interno: Boolean): ComentarioEntity =
        api.comentar(autorizacion, zona, id, ComentarioBody(texto.trim(), interno)).aEntidad()

    suspend fun eliminar(id: Long) {
        val respuesta = api.eliminar(autorizacion, zona, id)
        if (!respuesta.isSuccessful) throw HttpException(respuesta)
    }

    companion object {
        const val SIN_CONEXION = "Sin conexión con el servidor. ¿Está encendido el backend?"

        /**
         * Texto para mostrar al usuario cuando algo falla:
         * - el backend respondió con error -> su mensaje, ej: "No se puede hacer esto con la solicitud en estado Cerrada"
         * - no hubo respuesta (apagado o sin red) -> SIN_CONEXION
         * - otro error -> porDefecto
         */
        fun mensajeDeError(e: Throwable, porDefecto: String): String = when (e) {
            is HttpException -> leerMensaje(e) ?: porDefecto
            is IOException -> SIN_CONEXION
            else -> porDefecto
        }

        // El backend responde los errores como {"mensaje": "..."}
        private fun leerMensaje(e: HttpException): String? = try {
            e.response()?.errorBody()?.string()
                ?.let { Gson().fromJson(it, JsonObject::class.java) }
                ?.get("mensaje")?.asString
        } catch (ex: Exception) {
            null
        }
    }
}
