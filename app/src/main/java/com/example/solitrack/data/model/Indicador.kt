package com.example.solitrack.data.model

import com.google.gson.annotations.SerializedName

// Un indicador económico de Chile tal como lo entrega la API pública mindicador.cl
// Ej: {"codigo":"uf","nombre":"Unidad de fomento (UF)","unidad_medida":"Pesos","fecha":"...","valor":41542}
data class Indicador(
    val codigo: String,
    val nombre: String,
    @SerializedName("unidad_medida") val unidadMedida: String,
    val fecha: String,
    val valor: Double
)

// Respuesta de GET https://mindicador.cl/api (trae más indicadores, solo se leen estos).
// Son nullable porque Gson deja null cualquier campo que no venga en el JSON.
data class IndicadoresRespuesta(
    val uf: Indicador?,
    val dolar: Indicador?,
    val utm: Indicador?
)
