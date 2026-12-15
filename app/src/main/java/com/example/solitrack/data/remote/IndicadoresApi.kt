package com.example.solitrack.data.remote

import com.example.solitrack.data.model.IndicadoresRespuesta
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET

// API EXTERNA y PÚBLICA: indicadores económicos de Chile (mindicador.cl).
// Diferencia con nuestro backend (BackendApi): esta API no la controlamos nosotros,
// es de solo lectura (GET), no necesita login y responde por HTTPS desde internet.
// Nuestro backend Spring Boot sí lo programamos nosotros: tiene entidades, base de datos
// y endpoints GET/POST/PUT/DELETE pensados para SoliTrack.
interface IndicadoresApi {

    // GET https://mindicador.cl/api -> indicadores del día
    @GET("api")
    suspend fun obtenerIndicadores(): IndicadoresRespuesta
}

// Retrofit propio para esta API (otra URL base distinta a la de nuestro backend)
object IndicadoresInstance {

    private const val BASE_URL = "https://mindicador.cl/"

    val api: IndicadoresApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(IndicadoresApi::class.java)
    }
}
