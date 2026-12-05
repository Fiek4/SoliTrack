package com.solitrack.api.controller;

import com.solitrack.api.model.Rol;
import com.solitrack.api.model.Usuario;
import com.solitrack.api.repository.UsuarioRepository;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

// Para cualquier perfil con sesión: la app muestra el nombre del técnico asignado
@RestController
public class UsuarioController {

    private final UsuarioRepository usuarios;

    public UsuarioController(UsuarioRepository usuarios) { this.usuarios = usuarios; }

    @GetMapping("/api/tecnicos")
    public List<Usuario> tecnicos() {
        return usuarios.findByRol(Rol.TECNICO);
    }
}
