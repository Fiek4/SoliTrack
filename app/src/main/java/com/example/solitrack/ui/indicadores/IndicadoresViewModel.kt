package com.example.solitrack.ui.indicadores

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.solitrack.SoliTrackApp
import com.example.solitrack.data.model.Indicador
import com.example.solitrack.data.repository.IndicadoresRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

data class IndicadoresUiState(
    val indicadores: List<Indicador> = emptyList(),
    val cargando: Boolean = false,
    val error: String? = null
)

// Carga los indicadores del día (UF, dólar, UTM) para mostrarlos en el menú.
// Sirve para que el cliente vea en pesos los servicios que se cotizan en UF.
class IndicadoresViewModel(private val repository: IndicadoresRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(IndicadoresUiState())
    val uiState: StateFlow<IndicadoresUiState> = _uiState.asStateFlow()

    init {
        cargar()
    }

    fun cargar() {
        _uiState.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            try {
                val lista = repository.obtenerIndicadores()
                _uiState.update {
                    it.copy(
                        indicadores = lista,
                        cargando = false,
                        error = if (lista.isEmpty()) "La API no entregó indicadores" else null
                    )
                }
            } catch (e: IOException) {
                // Sin internet o la API no respondió
                _uiState.update { it.copy(cargando = false, error = "Sin conexión con mindicador.cl") }
            } catch (e: Exception) {
                // Respuesta con error (4xx/5xx) o JSON inesperado
                _uiState.update { it.copy(cargando = false, error = "No se pudieron cargar los indicadores") }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as SoliTrackApp
                IndicadoresViewModel(app.indicadoresRepository)
            }
        }
    }
}
