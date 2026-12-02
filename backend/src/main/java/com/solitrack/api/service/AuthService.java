package com.solitrack.api.service;

import com.solitrack.api.model.Usuario;
import com.solitrack.api.repository.UsuarioRepository;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private final UsuarioRepository usuarios;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    // token -> id del usuario. Vive en memoria: al reiniciar la API hay que volver a iniciar sesión
    private final Map<String, Long> sesiones = new ConcurrentHashMap<>();

    public AuthService(UsuarioRepository usuarios) { this.usuarios = usuarios; }

    public Usuario validar(String usuario, String clave) {
        return usuarios.findByUsuario(usuario)
            .filter(u -> encoder.matches(clave, u.clave))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario o contraseña incorrectos"));
    }

    public String abrirSesion(Usuario usuario) {
        String token = UUID.randomUUID().toString();
        sesiones.put(token, usuario.id);
        return token;
    }

    public Optional<Usuario> usuarioDe(String token) {
        return Optional.ofNullable(sesiones.get(token)).flatMap(usuarios::findById);
    }

    public void cerrarSesion(String token) { sesiones.remove(token); }

    public String cifrar(String clave) { return encoder.encode(clave); }
}
