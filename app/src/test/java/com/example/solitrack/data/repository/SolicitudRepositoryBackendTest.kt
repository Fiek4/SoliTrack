package com.example.solitrack.data.repository

import com.example.solitrack.data.local.ComentarioEntity
import com.example.solitrack.data.local.HistorialEntity
import com.example.solitrack.data.local.SeguimientoDao
import com.example.solitrack.data.local.SolicitudDao
import com.example.solitrack.data.local.SolicitudEntity
import com.example.solitrack.data.local.UsuarioDao
import com.example.solitrack.data.local.UsuarioEntity
import com.example.solitrack.data.model.EstadoSolicitud
import com.example.solitrack.data.model.EstadoSolicitud.*
import com.example.solitrack.data.model.Prioridad
import com.example.solitrack.data.model.Rol
import com.example.solitrack.data.remote.BackendRemoto
import com.example.solitrack.data.remote.DetalleRemoto
import com.example.solitrack.data.remote.SolicitudBody
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk

// Con backend: cada cambio va primero al servidor y lo que responde se copia en Room
class SolicitudRepositoryBackendTest : StringSpec({

    val cliente = UsuarioEntity(id = 1, usuario = "cliente", clave = "", nombre = "Camila", rol = Rol.CLIENTE)
    val admin = UsuarioEntity(id = 2, usuario = "admin", clave = "", nombre = "Andrés", rol = Rol.ADMINISTRADOR)
    val tecnico = UsuarioEntity(id = 3, usuario = "tecnico", clave = "", nombre = "Tomás", rol = Rol.TECNICO)

    fun solicitud(id: Long = 1, estado: EstadoSolicitud = RECIBIDA, prioridad: String? = null) = SolicitudEntity(
        id = id, codigo = "SOL-000$id", titulo = "Sitio caído", descripcion = "No carga",
        categoria = "Hosting", servicio = "Hosting básico", clienteId = 1,
        estado = estado.etiqueta, prioridad = prioridad, fechaCreacion = 0, fechaActualizacion = 0
    )

    val detalle = DetalleRemoto(
        solicitud(),
        listOf(HistorialEntity(id = 5, solicitudId = 1, estadoAnterior = null, estadoNuevo = "Recibida",
            accion = "Solicitud registrada", usuarioNombre = "Camila", usuarioRol = "Cliente", fecha = 0)),
        listOf(ComentarioEntity(id = 9, solicitudId = 1, autorNombre = "Andrés", autorRol = "Administrador",
            texto = "Revisando", interno = false, fecha = 0))
    )

    class Falsos(val dao: SolicitudDao, val seguimiento: SeguimientoDao, val remoto: BackendRemoto) {
        val repo = SolicitudRepository(dao, seguimiento, remoto)
    }

    // La copia de Room tiene la solicitud 1 en el estado indicado
    fun falsos(estado: EstadoSolicitud = RECIBIDA, prioridad: String? = null): Falsos {
        val dao = mockk<SolicitudDao>(relaxUnitFun = true)
        coEvery { dao.obtenerPorId(1) } returns solicitud(estado = estado, prioridad = prioridad)
        val remoto = mockk<BackendRemoto>()
        coEvery { remoto.detalle(1) } returns detalle
        return Falsos(dao, mockk(relaxUnitFun = true), remoto)
    }

    // ---------- SINCRONIZAR ----------

    "sincronizar copia en Room las solicitudes del servidor y quita las que ya no están" {
        val f = falsos()
        coEvery { f.remoto.listar() } returns listOf(solicitud(1), solicitud(4))

        f.repo.sincronizar()

        coVerify { f.dao.guardarTodas(listOf(solicitud(1), solicitud(4))) }
        coVerify { f.dao.eliminarExcepto(listOf(1L, 4L)) }
    }

    "si el servidor no tiene solicitudes la copia local queda vacía" {
        val f = falsos()
        coEvery { f.remoto.listar() } returns emptyList()

        f.repo.sincronizar()

        coVerify { f.dao.eliminarTodas() }
    }

    "sincronizar el detalle reemplaza historial y comentarios" {
        val f = falsos()

        f.repo.sincronizarDetalle(1)

        coVerifyOrder {
            f.dao.guardar(detalle.solicitud)
            f.seguimiento.eliminarHistorial(1)
            f.seguimiento.guardarHistorial(detalle.historial)
            f.seguimiento.eliminarComentarios(1)
            f.seguimiento.guardarComentarios(detalle.comentarios)
        }
    }

    "sin backend sincronizar no hace nada" {
        val dao = mockk<SolicitudDao>()
        val repo = SolicitudRepository(dao, mockk())

        repo.sincronizar()
        repo.sincronizarDetalle(1)

        coVerify(exactly = 0) { dao.guardar(any()) }
    }

    // ---------- CREAR / EDITAR ----------

    "crear usa el código que genera el servidor y lo guarda en Room" {
        val f = falsos()
        val datos = SolicitudBody("Sitio caído", "No carga", "Hosting", "Hosting básico", null)
        coEvery { f.remoto.crear(datos) } returns solicitud(id = 12)

        val codigo = f.repo.crear("Sitio caído", "No carga", "Hosting", "Hosting básico", null, cliente)

        codigo shouldBe "SOL-00012"
        coVerify { f.dao.guardar(solicitud(id = 12)) }
        coVerify(exactly = 0) { f.dao.insertar(any()) }
    }

    "editar guarda en Room la versión del servidor" {
        val f = falsos()
        val datos = SolicitudBody("Sitio lento", "No carga", "Hosting", "Hosting básico", null)
        coEvery { f.remoto.editar(1, datos) } returns solicitud().copy(titulo = "Sitio lento")

        f.repo.actualizar(1, "Sitio lento", "No carga", "Hosting", "Hosting básico", null)

        coVerify { f.dao.guardar(match { it.titulo == "Sitio lento" }) }
        coVerify(exactly = 0) { f.dao.actualizar(any()) }
    }

    // ---------- SEGUIMIENTO ----------

    "un cambio de estado llama al endpoint del rol y refresca el detalle" {
        val f = falsos(estado = ASIGNADA)
        coEvery { f.remoto.accion(1, "iniciar", null) } returns solicitud(estado = EN_PROCESO)

        f.repo.cambiarEstado(1, EN_PROCESO, "Iniciar trabajo", tecnico)

        coVerifyOrder {
            f.remoto.accion(1, "iniciar", null)
            f.remoto.detalle(1)
        }
        coVerify(exactly = 0) { f.seguimiento.insertarHistorial(any()) }   // el historial lo hace el servidor
    }

    "el motivo de una cancelación viaja al servidor" {
        val f = falsos(estado = EN_REVISION)
        coEvery { f.remoto.accion(1, "cancelar", "Duplicada") } returns solicitud(estado = CANCELADA)

        f.repo.cambiarEstado(1, CANCELADA, "Cancelar solicitud", admin, "Duplicada")

        coVerify { f.remoto.accion(1, "cancelar", "Duplicada") }
    }

    "asignar, priorizar y comentar pasan por el servidor" {
        val f = falsos()
        coEvery { f.remoto.asignar(1, 3) } returns solicitud(estado = ASIGNADA)
        coEvery { f.remoto.prioridad(1, "Alta") } returns solicitud(prioridad = "Alta")
        coEvery { f.remoto.comentar(1, "Revisando", true) } returns detalle.comentarios.single()

        f.repo.asignarTecnico(1, tecnico, admin)
        f.repo.definirPrioridad(1, Prioridad.ALTA, admin)
        f.repo.agregarComentario(1, admin, "Revisando", interno = true)

        coVerify { f.remoto.asignar(1, 3) }
        coVerify { f.remoto.prioridad(1, "Alta") }
        coVerify { f.remoto.comentar(1, "Revisando", true) }
        coVerify(exactly = 3) { f.remoto.detalle(1) }
        coVerify(exactly = 0) { f.dao.actualizar(any()) }
    }

    "repetir la misma prioridad no llama al servidor" {
        val f = falsos(prioridad = "Alta")

        f.repo.definirPrioridad(1, Prioridad.ALTA, admin)

        coVerify(exactly = 0) { f.remoto.prioridad(any(), any()) }
    }

    "eliminar borra primero en el servidor y luego la copia local" {
        val f = falsos()
        coEvery { f.remoto.eliminar(1) } returns Unit

        f.repo.eliminar(1)

        coVerifyOrder {
            f.remoto.eliminar(1)
            f.dao.eliminar(solicitud())
        }
    }

    "si el servidor rechaza la eliminación la copia local no se toca" {
        val f = falsos()
        coEvery { f.remoto.eliminar(1) } throws IllegalStateException("403")

        shouldThrow<IllegalStateException> { f.repo.eliminar(1) }

        coVerify(exactly = 0) { f.dao.eliminar(any()) }
    }

    // ---------- BOTÓN -> ENDPOINT ----------

    "cada botón del flujo se traduce al endpoint correcto" {
        val r = SolicitudRepository.Companion
        r.rutaDeAccion(Rol.CLIENTE, PENDIENTE_INFORMACION, EN_PROCESO) shouldBe "responder"
        r.rutaDeAccion(Rol.CLIENTE, PENDIENTE_INFORMACION, EN_REVISION) shouldBe "responder"
        r.rutaDeAccion(Rol.CLIENTE, RESUELTA, EN_PROCESO) shouldBe "reabrir"
        r.rutaDeAccion(Rol.TECNICO, ASIGNADA, EN_PROCESO) shouldBe "iniciar"
        r.rutaDeAccion(Rol.TECNICO, EN_PROCESO, RESUELTA) shouldBe "resolver"
        r.rutaDeAccion(Rol.TECNICO, EN_PROCESO, PENDIENTE_INFORMACION) shouldBe "pedir-informacion"
        r.rutaDeAccion(Rol.ADMINISTRADOR, RECIBIDA, EN_REVISION) shouldBe "revisar"
        r.rutaDeAccion(Rol.ADMINISTRADOR, EN_REVISION, PENDIENTE_INFORMACION) shouldBe "pedir-informacion"
        r.rutaDeAccion(Rol.ADMINISTRADOR, RESUELTA, CERRADA) shouldBe "cerrar"
        r.rutaDeAccion(Rol.ADMINISTRADOR, EN_PROCESO, CANCELADA) shouldBe "cancelar"
    }

    "un cambio que el rol no puede hacer no se envía" {
        shouldThrow<IllegalArgumentException> {
            SolicitudRepository.rutaDeAccion(Rol.TECNICO, RESUELTA, CERRADA)
        }
        shouldThrow<IllegalArgumentException> {
            SolicitudRepository.rutaDeAccion(Rol.ADMINISTRADOR, ASIGNADA, EN_PROCESO)
        }
    }

    // ---------- LOGIN ----------

    "con backend el login y los técnicos vienen del servidor, no de Room" {
        val usuarioDao = mockk<UsuarioDao>()
        val remoto = mockk<BackendRemoto>()
        coEvery { remoto.login("admin", "1234") } returns admin
        coEvery { remoto.tecnicos() } returns listOf(tecnico)

        val auth = AuthRepository(usuarioDao, remoto)

        auth.login("admin", "1234") shouldBe admin
        auth.obtenerTecnicos() shouldBe listOf(tecnico)
        coVerify(exactly = 0) { usuarioDao.insertarTodos(any()) }
    }
})
