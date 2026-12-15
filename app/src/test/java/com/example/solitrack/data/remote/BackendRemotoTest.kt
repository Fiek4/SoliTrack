package com.example.solitrack.data.remote

import com.example.solitrack.data.model.Rol
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response

// Conexión con el backend: token, zona según el rol y mensajes de error
class BackendRemotoTest : StringSpec({

    fun usuario(id: Long, rol: Rol) = UsuarioDto(id, "u$id", "Usuario $id", rol)

    fun solicitud(id: Long = 7, estado: String = "Recibida") = SolicitudDto(
        id = id, codigo = "SOL-000$id", titulo = "Sitio caído", descripcion = "No carga desde la mañana",
        categoria = "Hosting", servicio = null, evidenciaUri = null, estado = estado,
        clienteId = 1, tecnicoId = null, prioridad = null, fechaCreacion = 10, fechaActualizacion = 20
    )

    fun errorHttp(codigo: Int, cuerpo: String) =
        HttpException(Response.error<Any>(codigo, cuerpo.toResponseBody("application/json".toMediaType())))

    // Backend falso con una sesión iniciada con el rol indicado
    suspend fun conSesion(rol: Rol, api: BackendApi = mockk()): Pair<BackendRemoto, BackendApi> {
        coEvery { api.login(LoginBody("u", "1234")) } returns LoginRespuesta("tok", usuario(1, rol))
        val remoto = BackendRemoto(api)
        remoto.login("u", "1234")
        return remoto to api
    }

    // ---------- LOGIN Y ZONA ----------

    "login correcto devuelve el usuario sin clave" {
        val api = mockk<BackendApi>()
        coEvery { api.login(any()) } returns LoginRespuesta("tok", usuario(2, Rol.ADMINISTRADOR))

        val u = BackendRemoto(api).login("admin", "1234")

        u?.id shouldBe 2L
        u?.rol shouldBe Rol.ADMINISTRADOR
        u?.clave shouldBe ""
    }

    "login con clave incorrecta (401) devuelve null" {
        val api = mockk<BackendApi>()
        coEvery { api.login(any()) } throws errorHttp(401, """{"mensaje":"Usuario o contraseña incorrectos"}""")

        BackendRemoto(api).login("admin", "mala").shouldBeNull()
    }

    "un error del servidor en el login no se oculta" {
        val api = mockk<BackendApi>()
        coEvery { api.login(any()) } throws errorHttp(500, "{}")

        shouldThrow<HttpException> { BackendRemoto(api).login("admin", "1234") }
    }

    "cada rol usa su zona y envía el token" {
        for ((rol, zona) in listOf(Rol.CLIENTE to "cliente", Rol.ADMINISTRADOR to "admin", Rol.TECNICO to "tecnico")) {
            val (remoto, api) = conSesion(rol)
            coEvery { api.listar("Bearer tok", zona) } returns listOf(solicitud())

            remoto.listar().single().codigo shouldBe "SOL-0007"
        }
    }

    "sin iniciar sesión no se llama al servidor" {
        val api = mockk<BackendApi>()
        shouldThrow<IllegalStateException> { BackendRemoto(api).listar() }
        shouldThrow<IllegalStateException> { BackendRemoto(api).tecnicos() }
    }

    "al cerrar sesión se olvida el token" {
        val (remoto, _) = conSesion(Rol.CLIENTE)

        remoto.cerrarSesion()

        shouldThrow<IllegalStateException> { remoto.listar() }
    }

    // ---------- CONVERSIÓN A ENTITIES ----------

    "el detalle llega convertido a las Entities de Room" {
        val (remoto, api) = conSesion(Rol.ADMINISTRADOR)
        coEvery { api.detalle("Bearer tok", "admin", 7) } returns DetalleDto(
            solicitud(),
            listOf(HistorialDto(1, 7, null, "Recibida", "Solicitud registrada", "Camila", "Cliente", 10)),
            listOf(ComentarioDto(3, 7, "Andrés", "Administrador", "Revisando", true, 30))
        )

        val d = remoto.detalle(7)

        d.solicitud.servicio shouldBe ""          // null en el JSON -> vacío en Room
        d.historial.single().accion shouldBe "Solicitud registrada"
        d.comentarios.single().interno shouldBe true
    }

    "crear, editar, priorizar, asignar y comentar devuelven lo que guardó el servidor" {
        val (remoto, api) = conSesion(Rol.CLIENTE)
        val datos = SolicitudBody("Sitio caído", "No carga desde la mañana", "Hosting", "Hosting básico", null)
        coEvery { api.crear("Bearer tok", datos) } returns solicitud()
        coEvery { api.editar("Bearer tok", 7, datos) } returns solicitud()
        coEvery { api.prioridad("Bearer tok", 7, PrioridadBody("Alta")) } returns solicitud()
        coEvery { api.asignar("Bearer tok", 7, AsignarBody(3)) } returns solicitud(estado = "Asignada")
        coEvery { api.comentar("Bearer tok", "cliente", 7, ComentarioBody("Gracias", false)) } returns
            ComentarioDto(1, 7, "Camila", "Cliente", "Gracias", false, 0)
        coEvery { api.tecnicos("Bearer tok") } returns listOf(usuario(3, Rol.TECNICO))

        remoto.crear(datos).id shouldBe 7L
        remoto.editar(7, datos).titulo shouldBe "Sitio caído"
        remoto.prioridad(7, "Alta").id shouldBe 7L
        remoto.asignar(7, 3).estado shouldBe "Asignada"
        remoto.comentar(7, "  Gracias ", false).texto shouldBe "Gracias"
        remoto.tecnicos().single().rol shouldBe Rol.TECNICO
    }

    "un cambio de estado con texto lo envía en el cuerpo; sin texto, no" {
        val (remoto, api) = conSesion(Rol.TECNICO)
        coEvery { api.accion("Bearer tok", "tecnico", 7, "iniciar") } returns solicitud(estado = "En proceso")
        coEvery { api.accionConTexto("Bearer tok", "tecnico", 7, "resolver", TextoBody("Listo")) } returns
            solicitud(estado = "Resuelta")

        remoto.accion(7, "iniciar", null).estado shouldBe "En proceso"
        remoto.accion(7, "resolver", " Listo ").estado shouldBe "Resuelta"
        coVerify(exactly = 0) { api.accionConTexto(any(), any(), any(), "iniciar", any()) }
    }

    "eliminar acepta el 204 y lanza error si el servidor lo rechaza" {
        val (remoto, api) = conSesion(Rol.ADMINISTRADOR)
        coEvery { api.eliminar("Bearer tok", "admin", 7) } returns Response.success(204, Unit)
        coEvery { api.eliminar("Bearer tok", "admin", 8) } returns
            Response.error(404, """{"mensaje":"La solicitud no existe"}""".toResponseBody("application/json".toMediaType()))

        remoto.eliminar(7)
        shouldThrow<HttpException> { remoto.eliminar(8) }
    }

    // ---------- MENSAJES DE ERROR ----------

    "se muestra el mensaje que envía el backend" {
        val e = errorHttp(409, """{"mensaje":"No se puede hacer esto con la solicitud en estado Cerrada"}""")

        BackendRemoto.mensajeDeError(e, "Error") shouldBe "No se puede hacer esto con la solicitud en estado Cerrada"
    }

    "si el backend no envía un mensaje legible se usa el texto por defecto" {
        BackendRemoto.mensajeDeError(errorHttp(500, "<html>"), "Error") shouldBe "Error"
        BackendRemoto.mensajeDeError(errorHttp(500, "{}"), "Error") shouldBe "Error"
    }

    "sin conexión se avisa que el backend puede estar apagado" {
        BackendRemoto.mensajeDeError(IOException("Connection refused"), "Error") shouldBe BackendRemoto.SIN_CONEXION
        BackendRemoto.mensajeDeError(IllegalStateException(), "Error") shouldBe "Error"
    }
})
