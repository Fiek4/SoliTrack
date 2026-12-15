package com.example.solitrack

import android.app.Application
import com.example.solitrack.data.local.AppDatabase
import com.example.solitrack.data.remote.BackendInstance
import com.example.solitrack.data.remote.BackendRemoto
import com.example.solitrack.data.remote.IndicadoresInstance
import com.example.solitrack.data.remote.RetrofitInstance
import com.example.solitrack.data.repository.AuthRepository
import com.example.solitrack.data.repository.IndicadoresRepository
import com.example.solitrack.data.repository.ServicioRepository
import com.example.solitrack.data.repository.SesionRepository
import com.example.solitrack.data.repository.SolicitudRepository
import com.example.solitrack.ui.components.NotificacionUtils

class SoliTrackApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // El canal de notificaciones se crea una sola vez al abrir la app
        NotificacionUtils.crearCanal(this)
    }

    // "by lazy" = se crea la primera vez que se usa, no antes
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }

    // Conexión con nuestro backend Spring Boot (null = la app trabaja solo con Room)
    val backend: BackendRemoto? by lazy {
        if (BackendInstance.ACTIVADO) BackendRemoto(BackendInstance.api) else null
    }

    val solicitudRepository: SolicitudRepository by lazy {
        SolicitudRepository(database.solicitudDao(), database.seguimientoDao(), backend)
    }

    // Usuario que inició sesión (compartido por todas las pantallas)
    val sesion: SesionRepository by lazy { SesionRepository() }

    val authRepository: AuthRepository by lazy {
        AuthRepository(database.usuarioDao(), backend)
    }

    // Catálogo de servicios desde la API REST (Retrofit)
    val servicioRepository: ServicioRepository by lazy {
        ServicioRepository(RetrofitInstance.api)
    }

    // Indicadores económicos desde una API pública externa (mindicador.cl)
    val indicadoresRepository: IndicadoresRepository by lazy {
        IndicadoresRepository(IndicadoresInstance.api)
    }
}
