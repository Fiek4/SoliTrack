package com.example.solitrack.ui.detalle

import com.example.solitrack.data.remote.BackendRemoto
import com.example.solitrack.data.local.ComentarioEntity
import com.example.solitrack.data.local.HistorialEntity
import com.example.solitrack.data.local.SolicitudEntity
import com.example.solitrack.data.local.UsuarioEntity
import com.example.solitrack.data.model.AccionEstado
import com.example.solitrack.data.model.EstadoSolicitud
import com.example.solitrack.data.model.Prioridad
import com.example.solitrack.data.model.Rol
import com.example.solitrack.data.repository.AuthRepository
import com.example.solitrack.data.repository.SesionRepository
import com.example.solitrack.data.repository.SolicitudRepository
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

// Pantalla de detalle: qué ve cada rol y qué acciones le llegan al repositorio
@OptIn(ExperimentalCoroutinesApi::class)
class DetalleViewModelTest : StringSpec({

    beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    afterTest { Dispatchers.resetMain() }

    val cliente = UsuarioEntity(id = 1, usuario = "cliente", clave = "1234", nombre = "Camila Rojas", rol = Rol.CLIENTE)
    val admin = UsuarioEntity(id = 2, usuario = "admin", clave = "1234", nombre = "Andrés Soto", rol = Rol.ADMINISTRADOR)
    val tecnico = UsuarioEntity(id = 3, usuario = "tecnico", clave = "1234", nombre = "Tomás Díaz", rol = Rol.TECNICO)
    val tecnico2 = UsuarioEntity(id = 4, usuario = "tecnico2", clave = "1234", nombre = "Valentina Muñoz", rol = Rol.TECNICO)

    val recibida = SolicitudEntity(
        id = 1, codigo = "SOL-0001", titulo = "Sitio caído", descripcion = "No carga desde la mañana",
        categoria = "Hosting", servicio = "Hosting básico", clienteId = 1,
        estado = EstadoSolicitud.RECIBIDA.etiqueta, fechaCreacion = 0, fechaActualizacion = 0
    )
    val historial = HistorialEntity(
        solicitudId = 1, estadoAnterior = null, estadoNuevo = "Recibida", accion = "Solicitud registrada",
        usuarioNombre = "Camila Rojas", usuarioRol = "Cliente", fecha = 0
    )
    val publico = ComentarioEntity(
        id = 1, solicitudId = 1, autorNombre = "Andrés Soto", autorRol = "Administrador",
        texto = "Estamos revisando", interno = false, fecha = 0
    )
    val interno = publico.copy(id = 2, texto = "Revisar el servidor 2", interno = true)

    // Repositorio falso: la solicitud 1 con un registro de historial y dos comentarios
    fun repo(solicitud: SolicitudEntity? = recibida) = mockk<SolicitudRepository>(relaxUnitFun = true).also {
        every { it.observarPorId(1) } returns flowOf(solicitud)
        every { it.observarHistorial(1) } returns flowOf(listOf(historial))
        every { it.observarComentarios(1) } returns flowOf(listOf(publico, interno))
    }

    fun auth(tecnicos: List<UsuarioEntity> = listOf(tecnico, tecnico2)) = mockk<AuthRepository>().also {
        coEvery { it.obtenerTecnicos() } returns tecnicos
    }

    fun crearViewModel(
        repository: SolicitudRepository = repo(),
        authRepository: AuthRepository = auth(),
        usuario: UsuarioEntity? = admin
    ) = DetalleViewModel(
        solicitudId = 1,
        repository = repository,
        authRepository = authRepository,
        sesion = SesionRepository().apply { usuario?.let { iniciar(it) } }
    )

    // ---------- LO QUE VE CADA ROL ----------

    "el cliente no ve los comentarios internos ni puede asignar" {
        val vm = crearViewModel(usuario = cliente)

        val estado = vm.uiState.first { !it.cargando }

        estado.comentarios shouldBe listOf(publico)
        estado.historial shouldBe listOf(historial)
        estado.puedeComentarInterno shouldBe false
        estado.puedeAsignar shouldBe false
        estado.puedeEditar shouldBe true          // es suya y sigue Recibida
    }

    "el administrador ve todos los comentarios y puede asignar y priorizar" {
        val vm = crearViewModel(usuario = admin)

        val estado = vm.uiState.first { !it.cargando }

        estado.comentarios.size shouldBe 2
        estado.puedeAsignar shouldBe true
        estado.puedePriorizar shouldBe true
        estado.puedeEditar shouldBe false
        estado.tecnicos shouldBe listOf(tecnico, tecnico2)
    }

    "nombreTecnico muestra el nombre del técnico asignado" {
        val vm = crearViewModel(repository = repo(recibida.copy(tecnicoId = 3)))

        vm.uiState.first { !it.cargando }.nombreTecnico shouldBe "Tomás Díaz"
    }

    "si falla la carga de técnicos la lista queda vacía y la pantalla no se cae" {
        val authFalla = mockk<AuthRepository>()
        coEvery { authFalla.obtenerTecnicos() } throws RuntimeException("Error de BD")
        val vm = crearViewModel(authRepository = authFalla)

        val estado = vm.uiState.first { !it.cargando }

        estado.tecnicos shouldBe emptyList()
        estado.solicitud shouldBe recibida
    }

    "sin sesión o sin solicitud no se calculan permisos" {
        val sinSesion = crearViewModel(usuario = null).uiState.first { !it.cargando }
        val sinSolicitud = crearViewModel(repository = repo(null)).uiState.first { !it.cargando }

        sinSesion.acciones shouldBe emptyList()
        sinSesion.comentarios shouldBe emptyList()
        sinSolicitud.solicitud.shouldBeNull()
        sinSolicitud.puedeAsignar shouldBe false
    }

    // ---------- ACCIONES ----------

    "ejecutar una acción cambia el estado y muestra un mensaje" {
        val repository = repo()
        val vm = crearViewModel(repository = repository, usuario = admin)

        vm.ejecutarAccion(AccionEstado("Iniciar revisión", EstadoSolicitud.EN_REVISION), null)

        coVerify { repository.cambiarEstado(1, EstadoSolicitud.EN_REVISION, "Iniciar revisión", admin, null) }
        vm.mensaje.value shouldBe "Estado actualizado: En revisión"
    }

    "una acción que exige comentario no avanza si el comentario está vacío" {
        val repository = repo()
        val vm = crearViewModel(repository = repository)
        val cancelar = AccionEstado("Cancelar solicitud", EstadoSolicitud.CANCELADA, requiereComentario = true)

        vm.ejecutarAccion(cancelar, "   ")

        vm.mensaje.value shouldBe "Escribe un comentario para continuar"
        coVerify(exactly = 0) { repository.cambiarEstado(any(), any(), any(), any(), any()) }
    }

    "si el repositorio falla se avisa que no se pudo guardar" {
        val repository = repo()
        coEvery { repository.cambiarEstado(any(), any(), any(), any(), any()) } throws RuntimeException("Error de BD")
        val vm = crearViewModel(repository = repository)

        vm.ejecutarAccion(AccionEstado("Iniciar revisión", EstadoSolicitud.EN_REVISION), null)

        vm.mensaje.value shouldBe "No se pudo guardar el cambio"
    }

    "sin sesión las acciones no llegan al repositorio" {
        val repository = repo()
        val vm = crearViewModel(repository = repository, usuario = null)

        vm.ejecutarAccion(AccionEstado("Iniciar revisión", EstadoSolicitud.EN_REVISION), null)
        vm.asignarTecnico(tecnico)
        vm.definirPrioridad(Prioridad.ALTA)
        vm.comentar("Hola", interno = false)

        coVerify(exactly = 0) { repository.cambiarEstado(any(), any(), any(), any(), any()) }
        coVerify(exactly = 0) { repository.asignarTecnico(any(), any(), any()) }
        coVerify(exactly = 0) { repository.definirPrioridad(any(), any(), any()) }
        coVerify(exactly = 0) { repository.agregarComentario(any(), any(), any(), any()) }
    }

    "asignar un técnico lo guarda a nombre del administrador" {
        val repository = repo()
        val vm = crearViewModel(repository = repository, usuario = admin)

        vm.asignarTecnico(tecnico)

        coVerify { repository.asignarTecnico(1, tecnico, admin) }
        vm.mensaje.value shouldBe "Asignada a Tomás Díaz"
    }

    "asignar el mismo técnico que ya tiene no hace nada" {
        val repository = repo(recibida.copy(tecnicoId = 3))
        val vm = crearViewModel(repository = repository, usuario = admin)
        vm.uiState.first { !it.cargando }

        vm.asignarTecnico(tecnico)

        coVerify(exactly = 0) { repository.asignarTecnico(any(), any(), any()) }
    }

    "definir la prioridad la envía al repositorio" {
        val repository = repo()
        val vm = crearViewModel(repository = repository, usuario = admin)

        vm.definirPrioridad(Prioridad.ALTA)

        coVerify { repository.definirPrioridad(1, Prioridad.ALTA, admin) }
        vm.mensaje.value shouldBe "Prioridad Alta"
    }

    "un cliente nunca puede crear un comentario interno" {
        val repository = repo()
        val vm = crearViewModel(repository = repository, usuario = cliente)

        vm.comentar("¿Hay novedades?", interno = true)

        coVerify { repository.agregarComentario(1, cliente, "¿Hay novedades?", false) }
    }

    "el administrador sí puede dejar comentarios internos" {
        val repository = repo()
        val vm = crearViewModel(repository = repository, usuario = admin)

        vm.comentar("Revisar logs", interno = true)

        coVerify { repository.agregarComentario(1, admin, "Revisar logs", true) }
        vm.mensaje.value shouldBe "Comentario agregado"
    }

    "un comentario vacío no se guarda" {
        val repository = repo()
        val vm = crearViewModel(repository = repository)

        vm.comentar("   ", interno = false)

        coVerify(exactly = 0) { repository.agregarComentario(any(), any(), any(), any()) }
    }

    "mensajeMostrado limpia el mensaje del Snackbar" {
        val vm = crearViewModel()
        vm.definirPrioridad(Prioridad.BAJA)

        vm.mensajeMostrado()

        vm.mensaje.value.shouldBeNull()
    }

    // ---------- BACKEND ----------

    "al abrir el detalle se pide la versión más reciente al servidor" {
        val repository = repo()

        crearViewModel(repository = repository)

        coVerify(exactly = 1) { repository.sincronizarDetalle(1) }
    }

    "si el servidor no responde se avisa y se muestra la copia de Room" {
        val repository = repo()
        coEvery { repository.sincronizarDetalle(1) } throws java.io.IOException("Connection refused")

        val vm = crearViewModel(repository = repository)

        vm.mensaje.value shouldBe BackendRemoto.SIN_CONEXION
        vm.uiState.first { !it.cargando }.solicitud shouldBe recibida
    }
})
