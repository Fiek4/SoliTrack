package com.example.solitrack.data.repository

import android.os.Build
import androidx.annotation.RequiresApi
import com.example.solitrack.data.local.ComentarioEntity
import com.example.solitrack.data.local.HistorialEntity
import com.example.solitrack.data.local.SeguimientoDao
import com.example.solitrack.data.local.SolicitudDao
import com.example.solitrack.data.local.SolicitudEntity
import com.example.solitrack.data.local.UsuarioEntity
import com.example.solitrack.data.model.EstadoSolicitud
import com.example.solitrack.data.model.Prioridad
import com.example.solitrack.data.model.Rol
import com.example.solitrack.data.remote.BackendRemoto
import com.example.solitrack.data.remote.SolicitudBody
import java.util.Locale
import kotlinx.coroutines.flow.Flow

/**
 * Las pantallas SIEMPRE leen de Room (Flows reactivos).
 * - Con backend (remoto != null): cada cambio se envía al servidor y lo que responde
 *   se guarda en Room; así Room queda como copia local de los datos del servidor.
 * - Sin backend (remoto == null): todo se guarda solo en Room, como antes.
 */
class SolicitudRepository(
    private val dao: SolicitudDao,
    private val seguimientoDao: SeguimientoDao,
    private val remoto: BackendRemoto? = null
) {

    fun obtenerTodas(): Flow<List<SolicitudEntity>> = dao.obtenerTodas()

    fun obtenerPorCliente(clienteId: Long): Flow<List<SolicitudEntity>> =
        dao.obtenerPorCliente(clienteId)

    fun obtenerPorTecnico(tecnicoId: Long): Flow<List<SolicitudEntity>> =
        dao.obtenerPorTecnico(tecnicoId)

    suspend fun obtenerPorId(id: Long): SolicitudEntity? = dao.obtenerPorId(id)

    // Versión reactiva para la pantalla de detalle: se actualiza sola al cambiar el estado
    fun observarPorId(id: Long): Flow<SolicitudEntity?> = dao.observarPorId(id)

    fun observarHistorial(id: Long): Flow<List<HistorialEntity>> = seguimientoDao.obtenerHistorial(id)

    fun observarComentarios(id: Long): Flow<List<ComentarioEntity>> = seguimientoDao.obtenerComentarios(id)

    // ---------- SINCRONIZAR CON EL BACKEND ----------

    /** Trae del servidor las solicitudes que le corresponden al rol y las deja en Room. */
    suspend fun sincronizar() {
        val r = remoto ?: return
        val lista = r.listar()
        dao.guardarTodas(lista)
        if (lista.isEmpty()) dao.eliminarTodas() else dao.eliminarExcepto(lista.map { it.id })
    }

    /** Trae una solicitud con su historial y comentarios, y reemplaza la copia de Room. */
    suspend fun sincronizarDetalle(id: Long) {
        val r = remoto ?: return
        val detalle = r.detalle(id)
        dao.guardar(detalle.solicitud)
        seguimientoDao.eliminarHistorial(id)
        seguimientoDao.guardarHistorial(detalle.historial)
        seguimientoDao.eliminarComentarios(id)
        seguimientoDao.guardarComentarios(detalle.comentarios)
    }

    // ---------- CREAR / EDITAR ----------

    /**
     * Registra una solicitud nueva y retorna su código de seguimiento.
     * También deja el primer registro en el historial.
     */
    suspend fun crear(
        titulo: String,
        descripcion: String,
        categoria: String,
        servicio: String,
        evidenciaUri: String?,
        cliente: UsuarioEntity
    ): String {
        // Con backend: el servidor genera el id, el código y el historial
        remoto?.let { r ->
            val creada = r.crear(SolicitudBody(titulo, descripcion, categoria, servicio, evidenciaUri))
            dao.guardar(creada)
            return creada.codigo
        }

        val ahora = System.currentTimeMillis()

        val nueva = SolicitudEntity(
            titulo = titulo,
            descripcion = descripcion,
            categoria = categoria,
            servicio = servicio,
            evidenciaUri = evidenciaUri,
            clienteId = cliente.id,
            estado = EstadoSolicitud.RECIBIDA.etiqueta,
            fechaCreacion = ahora,
            fechaActualizacion = ahora
        )

        // El id lo genera Room (autoincremental), por eso el código es único
        val id = dao.insertar(nueva)
        val codigo = generarCodigo(id)
        dao.asignarCodigo(id, codigo)

        registrar(id, null, EstadoSolicitud.RECIBIDA.etiqueta, "Solicitud registrada", cliente, ahora)
        return codigo
    }

    /**
     * Modifica los datos básicos. El código, el estado y la fecha de
     * creación NO cambian; solo se actualiza la fecha de actualización.
     */
    suspend fun actualizar(
        id: Long,
        titulo: String,
        descripcion: String,
        categoria: String,
        servicio: String,
        evidenciaUri: String?
    ) {
        remoto?.let { r ->
            dao.guardar(r.editar(id, SolicitudBody(titulo, descripcion, categoria, servicio, evidenciaUri)))
            return
        }

        val actual = dao.obtenerPorId(id) ?: return

        dao.actualizar(
            actual.copy(
                titulo = titulo,
                descripcion = descripcion,
                categoria = categoria,
                servicio = servicio,
                evidenciaUri = evidenciaUri,
                fechaActualizacion = System.currentTimeMillis()
            )
        )
    }

    // ---------- SEGUIMIENTO ----------

    /**
     * Cambia el estado y lo deja en el historial (estado anterior -> nuevo, usuario, fecha).
     * Si viene un comentario (motivo, información pedida, etc.) se guarda visible para el cliente.
     */
    suspend fun cambiarEstado(
        id: Long,
        nuevo: EstadoSolicitud,
        accion: String,
        usuario: UsuarioEntity,
        comentario: String? = null
    ) {
        val actual = dao.obtenerPorId(id) ?: return

        remoto?.let { r ->
            val ruta = rutaDeAccion(usuario.rol, EstadoSolicitud.desdeEtiqueta(actual.estado), nuevo)
            r.accion(id, ruta, comentario)
            sincronizarDetalle(id)
            return
        }

        val ahora = System.currentTimeMillis()

        dao.actualizar(actual.copy(estado = nuevo.etiqueta, fechaActualizacion = ahora))
        registrar(id, actual.estado, nuevo.etiqueta, accion, usuario, ahora)

        if (!comentario.isNullOrBlank()) {
            agregarComentario(id, usuario, comentario, interno = false)
        }
    }

    /** El administrador asigna (o reasigna) un técnico: la solicitud pasa a "Asignada". */
    suspend fun asignarTecnico(id: Long, tecnico: UsuarioEntity, admin: UsuarioEntity) {
        remoto?.let { r ->
            r.asignar(id, tecnico.id)
            sincronizarDetalle(id)
            return
        }

        val actual = dao.obtenerPorId(id) ?: return
        val ahora = System.currentTimeMillis()
        val accion = if (actual.tecnicoId == null) "Asignada a ${tecnico.nombre}" else "Reasignada a ${tecnico.nombre}"

        dao.actualizar(
            actual.copy(
                tecnicoId = tecnico.id,
                estado = EstadoSolicitud.ASIGNADA.etiqueta,
                fechaActualizacion = ahora
            )
        )
        registrar(id, actual.estado, EstadoSolicitud.ASIGNADA.etiqueta, accion, admin, ahora)
    }

    /** Define la prioridad. El estado no cambia, pero la acción queda en el historial. */
    suspend fun definirPrioridad(id: Long, prioridad: Prioridad, admin: UsuarioEntity) {
        val actual = dao.obtenerPorId(id) ?: return
        if (actual.prioridad == prioridad.etiqueta) return

        remoto?.let { r ->
            r.prioridad(id, prioridad.etiqueta)
            sincronizarDetalle(id)
            return
        }

        val ahora = System.currentTimeMillis()

        dao.actualizar(actual.copy(prioridad = prioridad.etiqueta, fechaActualizacion = ahora))
        registrar(id, actual.estado, actual.estado, "Prioridad: ${prioridad.etiqueta}", admin, ahora)
    }

    suspend fun agregarComentario(id: Long, usuario: UsuarioEntity, texto: String, interno: Boolean) {
        remoto?.let { r ->
            r.comentar(id, texto, interno)
            sincronizarDetalle(id)
            return
        }

        seguimientoDao.insertarComentario(
            ComentarioEntity(
                solicitudId = id,
                autorNombre = usuario.nombre,
                autorRol = usuario.rol.etiqueta,
                texto = texto.trim(),
                interno = interno,
                fecha = System.currentTimeMillis()
            )
        )
    }

    /**
     * Elimina la solicitud junto con su historial y comentarios.
     * La lista se actualiza sola porque Room vuelve a emitir el Flow.
     */
    suspend fun eliminar(id: Long) {
        // Primero en el servidor: si lo rechaza, la copia local no se toca
        remoto?.eliminar(id)

        val actual = dao.obtenerPorId(id) ?: return
        seguimientoDao.eliminarHistorial(id)
        seguimientoDao.eliminarComentarios(id)
        dao.eliminar(actual)
    }

    private suspend fun registrar(
        id: Long,
        anterior: String?,
        nuevo: String,
        accion: String,
        usuario: UsuarioEntity,
        fecha: Long
    ) {
        seguimientoDao.insertarHistorial(
            HistorialEntity(
                solicitudId = id,
                estadoAnterior = anterior,
                estadoNuevo = nuevo,
                accion = accion,
                usuarioNombre = usuario.nombre,
                usuarioRol = usuario.rol.etiqueta,
                fecha = fecha
            )
        )
    }

    companion object {
        // 1 -> "SOL-0001", 25 -> "SOL-0025"
        @RequiresApi(Build.VERSION_CODES.GINGERBREAD)
        fun generarCodigo(id: Long): String = String.format(Locale.ROOT, "SOL-%04d", id)

        /**
         * Traduce un botón de FlujoEstados al endpoint del backend.
         * Ej: el técnico pasa de Asignada a En proceso -> PUT /api/tecnico/solicitudes/{id}/iniciar
         */
        fun rutaDeAccion(rol: Rol, actual: EstadoSolicitud, destino: EstadoSolicitud): String = when (rol) {
            // El cliente reabre una resuelta o responde la información que le pidieron
            Rol.CLIENTE -> if (actual == EstadoSolicitud.RESUELTA) "reabrir" else "responder"

            Rol.TECNICO -> when (destino) {
                EstadoSolicitud.EN_PROCESO -> "iniciar"
                EstadoSolicitud.RESUELTA -> "resolver"
                EstadoSolicitud.PENDIENTE_INFORMACION -> "pedir-informacion"
                else -> throw IllegalArgumentException("El técnico no puede pasar a ${destino.etiqueta}")
            }

            Rol.ADMINISTRADOR -> when (destino) {
                EstadoSolicitud.EN_REVISION -> "revisar"
                EstadoSolicitud.PENDIENTE_INFORMACION -> "pedir-informacion"
                EstadoSolicitud.CERRADA -> "cerrar"
                EstadoSolicitud.CANCELADA -> "cancelar"
                else -> throw IllegalArgumentException("El administrador no puede pasar a ${destino.etiqueta}")
            }
        }
    }
}
