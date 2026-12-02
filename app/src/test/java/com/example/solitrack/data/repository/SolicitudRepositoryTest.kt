package com.example.solitrack.data.repository

import com.example.solitrack.data.local.ComentarioEntity
import com.example.solitrack.data.local.HistorialEntity
import com.example.solitrack.data.local.SeguimientoDao
import com.example.solitrack.data.local.SolicitudDao
import com.example.solitrack.data.local.SolicitudEntity
import com.example.solitrack.data.local.UsuarioEntity
import com.example.solitrack.data.model.EstadoSolicitud
import com.example.solitrack.data.model.Prioridad
import com.example.solitrack.data.model.Rol
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf

// Trazabilidad: cada cambio debe quedar en el historial con estado anterior, nuevo y usuario
class SolicitudRepositoryTest : StringSpec({

    val admin = UsuarioEntity(id = 2, usuario = "admin", clave = "1234", nombre = "Andrés Soto", rol = Rol.ADMINISTRADOR)
    val tecnico = UsuarioEntity(id = 3, usuario = "tecnico", clave = "1234", nombre = "Tomás Díaz", rol = Rol.TECNICO)

    val recibida = SolicitudEntity(
        id = 1, codigo = "SOL-0001", titulo = "Sitio caído", descripcion = "No carga",
        categoria = "Hosting", servicio = "Hosting básico", clienteId = 1,
        estado = EstadoSolicitud.RECIBIDA.etiqueta, fechaCreacion = 0, fechaActualizacion = 0
    )

    fun daos(): Pair<SolicitudDao, SeguimientoDao> {
        val dao = mockk<SolicitudDao>(relaxUnitFun = true)
        coEvery { dao.obtenerPorId(1) } returns recibida
        return dao to mockk(relaxUnitFun = true)
    }

    "crear registra la solicitud y deja el primer registro en el historial" {
        val (dao, seguimiento) = daos()
        coEvery { dao.insertar(any()) } returns 7
        val cliente = UsuarioEntity(id = 1, usuario = "cliente", clave = "1234", nombre = "Camila", rol = Rol.CLIENTE)
        val historial = slot<HistorialEntity>()

        val codigo = SolicitudRepository(dao, seguimiento)
            .crear("Sitio caído", "No carga", "Hosting", "Hosting básico", null, cliente)

        codigo shouldBe "SOL-0007"
        coVerify { seguimiento.insertarHistorial(capture(historial)) }
        historial.captured.estadoNuevo shouldBe "Recibida"
        historial.captured.usuarioNombre shouldBe "Camila"
    }

    "cambiarEstado actualiza la solicitud y guarda estado anterior y nuevo" {
        val (dao, seguimiento) = daos()
        val actualizada = slot<SolicitudEntity>()
        val historial = slot<HistorialEntity>()

        SolicitudRepository(dao, seguimiento)
            .cambiarEstado(1, EstadoSolicitud.EN_REVISION, "Iniciar revisión", admin)

        coVerify { dao.actualizar(capture(actualizada)) }
        coVerify { seguimiento.insertarHistorial(capture(historial)) }
        actualizada.captured.estado shouldBe "En revisión"
        historial.captured.estadoAnterior shouldBe "Recibida"
        historial.captured.estadoNuevo shouldBe "En revisión"
        historial.captured.usuarioRol shouldBe "Administrador"
    }

    "un cambio de estado con motivo guarda también un comentario visible" {
        val (dao, seguimiento) = daos()
        val comentario = slot<ComentarioEntity>()

        SolicitudRepository(dao, seguimiento)
            .cambiarEstado(1, EstadoSolicitud.CANCELADA, "Cancelar solicitud", admin, "Duplicada")

        coVerify { seguimiento.insertarComentario(capture(comentario)) }
        comentario.captured.texto shouldBe "Duplicada"
        comentario.captured.interno shouldBe false
    }

    "asignar técnico deja la solicitud Asignada con su tecnicoId" {
        val (dao, seguimiento) = daos()
        val actualizada = slot<SolicitudEntity>()
        val historial = slot<HistorialEntity>()

        SolicitudRepository(dao, seguimiento).asignarTecnico(1, tecnico, admin)

        coVerify { dao.actualizar(capture(actualizada)) }
        coVerify { seguimiento.insertarHistorial(capture(historial)) }
        actualizada.captured.tecnicoId shouldBe 3L
        actualizada.captured.estado shouldBe "Asignada"
        historial.captured.accion shouldBe "Asignada a Tomás Díaz"
    }

    "definir prioridad no cambia el estado pero queda en el historial" {
        val (dao, seguimiento) = daos()
        val actualizada = slot<SolicitudEntity>()
        val historial = slot<HistorialEntity>()

        SolicitudRepository(dao, seguimiento).definirPrioridad(1, Prioridad.ALTA, admin)

        coVerify { dao.actualizar(capture(actualizada)) }
        coVerify { seguimiento.insertarHistorial(capture(historial)) }
        actualizada.captured.prioridad shouldBe "Alta"
        actualizada.captured.estado shouldBe "Recibida"
        historial.captured.accion shouldBe "Prioridad: Alta"
    }

    "definir la misma prioridad que ya tiene no guarda nada" {
        val (dao, seguimiento) = daos()
        coEvery { dao.obtenerPorId(1) } returns recibida.copy(prioridad = "Alta")

        SolicitudRepository(dao, seguimiento).definirPrioridad(1, Prioridad.ALTA, admin)

        coVerify(exactly = 0) { dao.actualizar(any()) }
        coVerify(exactly = 0) { seguimiento.insertarHistorial(any()) }
    }

    "reasignar a otro técnico queda como Reasignada en el historial" {
        val (dao, seguimiento) = daos()
        coEvery { dao.obtenerPorId(1) } returns recibida.copy(tecnicoId = 4)
        val historial = slot<HistorialEntity>()

        SolicitudRepository(dao, seguimiento).asignarTecnico(1, tecnico, admin)

        coVerify { seguimiento.insertarHistorial(capture(historial)) }
        historial.captured.accion shouldBe "Reasignada a Tomás Díaz"
    }

    "actualizar cambia los datos pero mantiene código y estado" {
        val (dao, seguimiento) = daos()
        val actualizada = slot<SolicitudEntity>()

        SolicitudRepository(dao, seguimiento)
            .actualizar(1, "Sitio lento", "Carga muy lento", "Hosting", "Hosting pro", "content://foto")

        coVerify { dao.actualizar(capture(actualizada)) }
        actualizada.captured.titulo shouldBe "Sitio lento"
        actualizada.captured.servicio shouldBe "Hosting pro"
        actualizada.captured.evidenciaUri shouldBe "content://foto"
        actualizada.captured.codigo shouldBe "SOL-0001"
        actualizada.captured.estado shouldBe "Recibida"
    }

    "si la solicitud no existe, actualizar y cambiar estado no hacen nada" {
        val (dao, seguimiento) = daos()
        coEvery { dao.obtenerPorId(99) } returns null
        val repository = SolicitudRepository(dao, seguimiento)

        repository.actualizar(99, "Título", "Descripción", "Hosting", "", null)
        repository.cambiarEstado(99, EstadoSolicitud.CERRADA, "Cerrar", admin)
        repository.eliminar(99)

        coVerify(exactly = 0) { dao.actualizar(any()) }
        coVerify(exactly = 0) { dao.eliminar(any()) }
        coVerify(exactly = 0) { seguimiento.insertarHistorial(any()) }
    }

    "eliminar borra la solicitud junto con su historial y comentarios" {
        val (dao, seguimiento) = daos()

        SolicitudRepository(dao, seguimiento).eliminar(1)

        coVerify { seguimiento.eliminarHistorial(1) }
        coVerify { seguimiento.eliminarComentarios(1) }
        coVerify { dao.eliminar(recibida) }
    }

    "agregar un comentario interno guarda el autor y quita espacios" {
        val (dao, seguimiento) = daos()
        val comentario = slot<ComentarioEntity>()

        SolicitudRepository(dao, seguimiento).agregarComentario(1, tecnico, "  Revisar DNS  ", interno = true)

        coVerify { seguimiento.insertarComentario(capture(comentario)) }
        comentario.captured.texto shouldBe "Revisar DNS"
        comentario.captured.interno shouldBe true
        comentario.captured.autorRol shouldBe "Técnico"
    }

    "las consultas se delegan a los DAO de Room" {
        val (dao, seguimiento) = daos()
        every { dao.obtenerTodas() } returns flowOf(listOf(recibida))
        every { dao.obtenerPorCliente(1) } returns flowOf(listOf(recibida))
        every { dao.obtenerPorTecnico(3) } returns flowOf(emptyList())
        every { dao.observarPorId(1) } returns flowOf(recibida)
        every { seguimiento.obtenerHistorial(1) } returns flowOf(emptyList())
        every { seguimiento.obtenerComentarios(1) } returns flowOf(emptyList())
        val repository = SolicitudRepository(dao, seguimiento)

        repository.obtenerTodas().first() shouldBe listOf(recibida)
        repository.obtenerPorCliente(1).first() shouldBe listOf(recibida)
        repository.obtenerPorTecnico(3).first() shouldBe emptyList()
        repository.obtenerPorId(1) shouldBe recibida
        repository.observarPorId(1).first() shouldBe recibida
        repository.observarHistorial(1).first() shouldBe emptyList()
        repository.observarComentarios(1).first() shouldBe emptyList()
    }

    "el código de seguimiento siempre tiene 4 dígitos" {
        SolicitudRepository.generarCodigo(1) shouldBe "SOL-0001"
        SolicitudRepository.generarCodigo(25) shouldBe "SOL-0025"
    }
})
