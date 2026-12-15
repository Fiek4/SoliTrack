package com.example.solitrack.ui.indicadores

import com.example.solitrack.data.model.Indicador
import com.example.solitrack.data.model.IndicadoresRespuesta
import com.example.solitrack.data.remote.IndicadoresApi
import com.example.solitrack.data.repository.IndicadoresRepository
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class IndicadoresViewModelTest : StringSpec({

    // viewModelScope usa Dispatchers.Main, que no existe en la JVM de los tests
    beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    afterTest { Dispatchers.resetMain() }

    val uf = Indicador("uf", "Unidad de fomento (UF)", "Pesos", "2026-12-14T03:00:00.000Z", 41542.0)
    val dolar = Indicador("dolar", "Dólar observado", "Pesos", "2026-12-14T03:00:00.000Z", 1031.2)

    // Se "mockea" la API externa: el test no sale a internet y siempre responde lo mismo
    fun apiQueResponde(respuesta: IndicadoresRespuesta): IndicadoresApi {
        val api = mockk<IndicadoresApi>()
        coEvery { api.obtenerIndicadores() } returns respuesta
        return api
    }

    "el repositorio entrega solo los indicadores que vinieron en la respuesta" {
        val repo = IndicadoresRepository(apiQueResponde(IndicadoresRespuesta(uf, dolar, null)))

        repo.obtenerIndicadores() shouldBe listOf(uf, dolar)
    }

    "al iniciar el ViewModel carga los indicadores sin error" {
        val api = apiQueResponde(IndicadoresRespuesta(uf, dolar, null))
        val vm = IndicadoresViewModel(IndicadoresRepository(api))

        vm.uiState.value.indicadores shouldHaveSize 2
        vm.uiState.value.cargando shouldBe false
        vm.uiState.value.error.shouldBeNull()
        coVerify(exactly = 1) { api.obtenerIndicadores() }
    }

    "sin internet muestra un mensaje de error y la app no se cae" {
        val api = mockk<IndicadoresApi>()
        coEvery { api.obtenerIndicadores() } throws IOException("Sin internet")

        val vm = IndicadoresViewModel(IndicadoresRepository(api))

        vm.uiState.value.error shouldBe "Sin conexión con mindicador.cl"
        vm.uiState.value.indicadores shouldHaveSize 0
        vm.uiState.value.cargando shouldBe false
    }

    "si la API responde vacía se avisa al usuario" {
        val vm = IndicadoresViewModel(
            IndicadoresRepository(apiQueResponde(IndicadoresRespuesta(null, null, null)))
        )

        vm.uiState.value.error.shouldNotBeNull()
    }

    "reintentar después de un error vuelve a llamar a la API y muestra los datos" {
        val api = mockk<IndicadoresApi>()
        coEvery { api.obtenerIndicadores() } throws IOException("Sin internet") andThen
            IndicadoresRespuesta(uf, null, null)

        val vm = IndicadoresViewModel(IndicadoresRepository(api))
        vm.uiState.value.error.shouldNotBeNull()

        vm.cargar()

        vm.uiState.value.error.shouldBeNull()
        vm.uiState.value.indicadores shouldBe listOf(uf)
        coVerify(exactly = 2) { api.obtenerIndicadores() }
    }
})
