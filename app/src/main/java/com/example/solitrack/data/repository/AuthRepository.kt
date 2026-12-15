package com.example.solitrack.data.repository

import com.example.solitrack.data.local.UsuarioDao
import com.example.solitrack.data.local.UsuarioEntity
import com.example.solitrack.data.model.Rol
import com.example.solitrack.data.remote.BackendRemoto

// Valida el login y devuelve el usuario con su rol.
// Con backend: lo valida el servidor (cuentas de backend/README.md).
// Sin backend: lo valida contra la tabla "usuarios" de Room.
class AuthRepository(
    private val dao: UsuarioDao,
    private val remoto: BackendRemoto? = null
) {

    /**
     * Retorna el usuario si las credenciales son correctas, o null si no.
     */
    suspend fun login(usuario: String, clave: String): UsuarioEntity? {
        remoto?.let { return it.login(usuario, clave) }

        // Se asegura de que existan las cuentas de prueba (no duplica: OnConflict IGNORE)
        dao.insertarTodos(USUARIOS_PRUEBA)
        return dao.buscarPorCredenciales(usuario, clave)
    }

    suspend fun obtenerTecnicos(): List<UsuarioEntity> =
        remoto?.tecnicos() ?: dao.obtenerPorRol(Rol.TECNICO)

    companion object {
        const val CLAVE_PRUEBA = "1234"

        // Una cuenta ficticia por perfil (+ un segundo técnico para poder asignar)
        val USUARIOS_PRUEBA = listOf(
            UsuarioEntity(usuario = "Manuel", clave = CLAVE_PRUEBA, nombre = "Manuel Perez", rol = Rol.CLIENTE),
            UsuarioEntity(usuario = "Fernando", clave = CLAVE_PRUEBA, nombre = "Fernando Arce", rol = Rol.ADMINISTRADOR),
            UsuarioEntity(usuario = "Raul", clave = CLAVE_PRUEBA, nombre = "Raul Barraza", rol = Rol.TECNICO),
            UsuarioEntity(usuario = "Jose", clave = CLAVE_PRUEBA, nombre = "Jose Reyes Muñoz", rol = Rol.TECNICO)
        )
    }
}
