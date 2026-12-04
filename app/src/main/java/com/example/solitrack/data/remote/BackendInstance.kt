package com.example.solitrack.data.remote

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

// Retrofit apuntando a nuestro backend Spring Boot.
// Es distinto de RetrofitInstance, que apunta al catálogo de servicios (API externa).
object BackendInstance {

    // true = la app trabaja con el backend (hay que encenderlo con .\gradlew bootRun).
    // false = la app trabaja solo con Room, como en las entregas anteriores.
    const val ACTIVADO = true

    // 10.0.2.2 es la dirección con la que el EMULADOR llega al PC (localhost sería el propio teléfono).
    // En un celular real se usa la IP del PC en la misma red wifi, ej: http://192.168.1.93:8080/
    // y se agrega esa IP en res/xml/network_security_config.xml
    private const val BASE_URL = "http://10.0.2.2:8080/"

    val api: BackendApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(BackendApi::class.java)
    }
}
