package com.solitrack.api.config;

import com.solitrack.api.model.Rol;
import com.solitrack.api.model.Usuario;
import com.solitrack.api.repository.UsuarioRepository;
import com.solitrack.api.service.AuthService;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/** Las mismas cuentas ficticias de la app (AuthRepository.USUARIOS_PRUEBA). */
@Component
public class DatosIniciales implements CommandLineRunner {

    private final UsuarioRepository usuarios;
    private final AuthService auth;

    public DatosIniciales(UsuarioRepository usuarios, AuthService auth) {
        this.usuarios = usuarios;
        this.auth = auth;
    }

    @Override
    public void run(String... args) {
        if (usuarios.count() > 0) return;
        String clave = auth.cifrar("1234");
        usuarios.saveAll(List.of(
            new Usuario("cliente", clave, "Camila Rojas", Rol.CLIENTE),
            new Usuario("admin", clave, "Andrés Soto", Rol.ADMINISTRADOR),
            new Usuario("tecnico", clave, "Tomás Díaz", Rol.TECNICO),
            new Usuario("tecnico2", clave, "Valentina Muñoz", Rol.TECNICO)
        ));
    }
}
