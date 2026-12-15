package com.example.solitrack.ui.solicitud

import com.example.solitrack.data.remote.BackendRemoto
import com.example.solitrack.data.local.SolicitudEntity
import com.example.solitrack.data.local.UsuarioEntity
import com.example.solitrack.data.model.Rol
import com.example.solitrack.data.model.Servicio
import com.example.solitrack.data.repository.ServicioRepository
import com.example.solitrack.data.repository.SesionRepository
import com.example.solitrack.data.repository.SolicitudRepository
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class SolicitudViewModelTest : StringSpec({

    beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    afterTest { Dispatchers.resetMain() }

    val hosting = Servicio(1, "Hosting básico", "Hosting", "Alojamiento web")
    val seo = Servicio(5, "Posicionamiento SEO", "Marketing digital", "Visibilidad en buscadores")

    // Un usuario de prueba por perfil
    val cliente = UsuarioEntity(id = 1, usuario = "cliente", clave = "1234", nombre = "Camila Rojas", rol = Rol.CLIENTE)
    val admin = UsuarioEntity(id = 2, usuario = "admin", clave = "1234", nombre = "Andrés Soto", rol = Rol.ADMINISTRADOR)
    val tecnico = UsuarioEntity(id = 3, usuario = "tecnico", clave = "1234", nombre = "Tomás Díaz", rol = Rol.TECNICO)

    fun solicitud(id: Long, clienteId: Long = 1, tecnicoId: Long? = null) = SolicitudEntity(
        id = id, codigo = "SOL-000$id", titulo = "Solicitud $id", descripcion = "Descripción de prueba",
        categoria = "Hosting", servicio = "Hosting básico", clienteId = clienteId, tecnicoId = tecnicoId,
        fechaCreacion = 0, fechaActualizacion = 0
    )

    // Repositorio de solicitudes falso: por defecto todas las consultas devuelven listas vacías
    fun repoSolicitudes() = mockk<SolicitudRepository>().also {
        every { it.obtenerTodas() } returns flowOf(emptyList())
        every { it.obtenerPorCliente(any()) } returns flowOf(emptyList())
        every { it.obtenerPorTecnico(any()) } returns flowOf(emptyList())
    }

    // Mocks de los repositorios + sesión iniciada con el usuario indicado
    fun crearViewModel(
        solicitudRepo: SolicitudRepository = repoSolicitudes(),
        servicioRepo: ServicioRepository = mockk<ServicioRepository>().also {
            coEvery { it.obtenerServicios() } returns listOf(hosting, seo)
        },
        usuario: UsuarioEntity? = cliente
    ) = SolicitudViewModel(
        solicitudRepo,
        servicioRepo,
        SesionRepository().apply { usuario?.let { iniciar(it) } }
    )

    // ---------- LISTA SEGÚN EL ROL ----------

    "el cliente solo ve sus propias solicitudes" {
        val repo = repoSolicitudes()
        every { repo.obtenerPorCliente(1) } returns flowOf(listOf(solicitud(1)))
        val vm = crearViewModel(solicitudRepo = repo, usuario = cliente)

        vm.solicitudes.first { it != null } shouldBe listOf(solicitud(1))
        verify(exactly = 0) { repo.obtenerTodas() }
    }

    "el administrador ve todas las solicitudes" {
        val repo = repoSolicitudes()
        every { repo.obtenerTodas() } returns flowOf(listOf(solicitud(1), solicitud(2, clienteId = 9)))
        val vm = crearViewModel(solicitudRepo = repo, usuario = admin)

        vm.solicitudes.first { it != null }?.size shouldBe 2
    }

    "el técnico solo ve las solicitudes que tiene asignadas" {
        val repo = repoSolicitudes()
        every { repo.obtenerPorTecnico(3) } returns flowOf(listOf(solicitud(4, tecnicoId = 3)))
        val vm = crearViewModel(solicitudRepo = repo, usuario = tecnico)

        vm.solicitudes.first { it != null } shouldBe listOf(solicitud(4, tecnicoId = 3))
        verify(exactly = 0) { repo.obtenerTodas() }
    }

    "sin sesión iniciada la lista queda vacía" {
        val vm = crearViewModel(usuario = null)

        vm.solicitudes.first { it != null } shouldBe emptyList()
    }

    // ---------- FORMULARIO + API ----------

    "al abrir el formulario se carga el catálogo de servicios de la API" {
        val vm = crearViewModel()

        vm.iniciarFormulario(null)

        vm.uiState.value.servicios shouldBe listOf(hosting, seo)
        vm.uiState.value.cargandoServicios shouldBe false
    }

    "sin internet se muestra error de catálogo y el formulario sigue funcionando" {
        val servicioRepo = mockk<ServicioRepository>()
        coEvery { servicioRepo.obtenerServicios() } throws java.io.IOException("Sin internet")
        val vm = crearViewModel(servicioRepo = servicioRepo)

        vm.iniciarFormulario(null)
        vm.onTituloChange("Sitio caído")

        vm.uiState.value.errorServicios.shouldNotBeNull()
        vm.uiState.value.titulo shouldBe "Sitio caído"
    }

    "las sugerencias se filtran por la categoría elegida" {
        val vm = crearViewModel()
        vm.iniciarFormulario(null)

        vm.onCategoriaChange("Hosting")

        vm.uiState.value.serviciosSugeridos shouldBe listOf(hosting)
    }

    "elegir un servicio del catálogo completa la categoría si estaba vacía" {
        val vm = crearViewModel()

        vm.onServicioSeleccionado(seo)

        vm.uiState.value.servicio shouldBe "Posicionamiento SEO"
        vm.uiState.value.categoria shouldBe "Marketing digital"
    }

    // ---------- GUARDAR / ELIMINAR ----------

    "guardar un formulario vacío muestra errores y no guarda en Room" {
        val repo = repoSolicitudes()
        val vm = crearViewModel(solicitudRepo = repo)

        vm.guardar()

        vm.uiState.value.tituloError.shouldNotBeNull()
        vm.uiState.value.guardadoExitosamente shouldBe false
        coVerify(exactly = 0) { repo.crear(any(), any(), any(), any(), any(), any()) }
    }

    "guardar un formulario válido crea la solicitud a nombre del cliente de la sesión" {
        val repo = repoSolicitudes()
        coEvery { repo.crear(any(), any(), any(), any(), any(), any()) } returns "SOL-0007"
        val vm = crearViewModel(solicitudRepo = repo, usuario = cliente)

        vm.onTituloChange("Sitio web caído")
        vm.onDescripcionChange("El sitio de la empresa no carga desde la mañana")
        vm.onCategoriaChange("Hosting")
        vm.onServicioSeleccionado(hosting)
        vm.guardar()

        vm.uiState.value.errorGeneral.shouldBeNull()
        vm.uiState.value.guardadoExitosamente shouldBe true
        vm.uiState.value.codigo shouldBe "SOL-0007"
        // El último parámetro es el cliente: debe ser el usuario que inició sesión
        coVerify { repo.crear(any(), any(), any(), any(), any(), cliente) }
    }

    "editar: el formulario se carga con los datos de la solicitud" {
        val repo = repoSolicitudes()
        coEvery { repo.obtenerPorId(5) } returns solicitud(5)
        val vm = crearViewModel(solicitudRepo = repo)

        vm.iniciarFormulario(5)
        vm.iniciarFormulario(9)          // si la pantalla se recompone, no se recarga

        vm.uiState.value.id shouldBe 5L
        vm.uiState.value.titulo shouldBe "Solicitud 5"
        vm.uiState.value.servicio shouldBe "Hosting básico"
        coVerify(exactly = 0) { repo.obtenerPorId(9) }
    }

    "editar: guardar actualiza la solicitud en vez de crear otra" {
        val repo = repoSolicitudes()
        coEvery { repo.obtenerPorId(5) } returns solicitud(5)
        coEvery { repo.actualizar(any(), any(), any(), any(), any(), any()) } returns Unit
        val vm = crearViewModel(solicitudRepo = repo)
        vm.iniciarFormulario(5)

        vm.onTituloChange("  Solicitud editada  ")
        vm.onEvidenciaCapturada("content://foto")
        vm.guardar()

        coVerify { repo.actualizar(5, "Solicitud editada", any(), "Hosting", "Hosting básico", "content://foto") }
        coVerify(exactly = 0) { repo.crear(any(), any(), any(), any(), any(), any()) }
        vm.uiState.value.guardadoExitosamente shouldBe true
    }

    "si Room falla al guardar se muestra un error general" {
        val repo = repoSolicitudes()
        coEvery { repo.crear(any(), any(), any(), any(), any(), any()) } throws RuntimeException("Error de BD")
        val vm = crearViewModel(solicitudRepo = repo)

        vm.onTituloChange("Sitio web caído")
        vm.onDescripcionChange("El sitio de la empresa no carga")
        vm.onCategoriaChange("Hosting")
        vm.onServicioChange("Hosting básico")
        vm.guardar()

        vm.uiState.value.errorGeneral.shouldNotBeNull()
        vm.uiState.value.guardando shouldBe false
        vm.uiState.value.guardadoExitosamente shouldBe false
    }

    "sin sesión iniciada no se puede crear una solicitud" {
        val repo = repoSolicitudes()
        val vm = crearViewModel(solicitudRepo = repo, usuario = null)

        vm.onTituloChange("Sitio web caído")
        vm.onDescripcionChange("El sitio de la empresa no carga")
        vm.onCategoriaChange("Hosting")
        vm.onServicioChange("Hosting básico")
        vm.guardar()

        vm.uiState.value.errorGeneral.shouldNotBeNull()
        coVerify(exactly = 0) { repo.crear(any(), any(), any(), any(), any(), any()) }
    }

    "elegir un servicio no reemplaza la categoría si ya estaba elegida" {
        val vm = crearViewModel()

        vm.onCategoriaChange("Hosting")
        vm.onServicioSeleccionado(seo)
        vm.onQuitarEvidencia()

        vm.uiState.value.categoria shouldBe "Hosting"
        vm.uiState.value.servicio shouldBe "Posicionamiento SEO"
        vm.uiState.value.evidenciaUri.shouldBeNull()
    }

    // ---------- FILTROS ----------

    "los filtros se combinan y tocar el filtro activo lo quita" {
        val repo = repoSolicitudes()
        every { repo.obtenerTodas() } returns flowOf(
            listOf(
                solicitud(1),
                solicitud(2).copy(titulo = "Correo sin envío", estado = "En proceso", prioridad = "Alta"),
                solicitud(3).copy(estado = "En proceso", prioridad = "Baja")
            )
        )
        val vm = crearViewModel(solicitudRepo = repo, usuario = admin)

        vm.onFiltroEstado("En proceso")
        vm.solicitudesFiltradas.first { it != null }?.map { it.id } shouldBe listOf(2L, 3L)

        vm.onFiltroPrioridad("Alta")
        vm.solicitudesFiltradas.first { it?.size == 1 }?.map { it.id } shouldBe listOf(2L)

        vm.onFiltroPrioridad("Alta")      // segundo toque: quita el filtro
        vm.onFiltroEstado("En proceso")
        vm.onBusquedaChange("correo")
        vm.filtros.value shouldBe FiltrosLista(busqueda = "correo")
        vm.solicitudesFiltradas.first { it?.size == 1 }?.map { it.id } shouldBe listOf(2L)
    }

    "eliminar le pide al repositorio borrar la solicitud" {
        val repo = repoSolicitudes()
        coEvery { repo.eliminar(3) } returns Unit
        val vm = crearViewModel(solicitudRepo = repo)

        vm.eliminar(3)

        coVerify(exactly = 1) { repo.eliminar(3) }
    }

    // ---------- BACKEND ----------

    "sincronizar pide los datos al servidor a través del repositorio" {
        val repo = repoSolicitudes()
        coEvery { repo.sincronizar() } returns Unit
        val vm = crearViewModel(solicitudRepo = repo)

        vm.sincronizar()

        coVerify(exactly = 1) { repo.sincronizar() }
        vm.aviso.value.shouldBeNull()
    }

    "si el backend está apagado la lista avisa y sigue mostrando la copia de Room" {
        val repo = repoSolicitudes()
        coEvery { repo.sincronizar() } throws java.io.IOException("Connection refused")
        val vm = crearViewModel(solicitudRepo = repo)

        vm.sincronizar()

        vm.aviso.value shouldBe BackendRemoto.SIN_CONEXION
        vm.avisoMostrado()
        vm.aviso.value.shouldBeNull()
    }

    "si el servidor no deja eliminar se avisa y la app no se cae" {
        val repo = repoSolicitudes()
        coEvery { repo.eliminar(3) } throws IllegalStateException("403")
        val vm = crearViewModel(solicitudRepo = repo)

        vm.eliminar(3)

        vm.aviso.value shouldBe "No se pudo eliminar la solicitud"
    }
})
