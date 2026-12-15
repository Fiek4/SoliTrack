package com.example.solitrack.data.repository

import com.example.solitrack.data.model.Indicador
import com.example.solitrack.data.remote.IndicadoresApi

// Obtiene los indicadores desde la API pública.
// Recibe la interfaz por constructor para reemplazarla por un mock en los tests.
class IndicadoresRepository(private val api: IndicadoresApi) {

    // Devuelve solo los indicadores que vinieron (UF, dólar y UTM, en ese orden)
    suspend fun obtenerIndicadores(): List<Indicador> {
        val respuesta = api.obtenerIndicadores()
        return listOfNotNull(respuesta.uf, respuesta.dolar, respuesta.utm)
    }
}
