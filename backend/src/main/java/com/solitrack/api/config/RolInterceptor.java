package com.solitrack.api.config;

import com.solitrack.api.model.Rol;
import com.solitrack.api.model.Usuario;
import com.solitrack.api.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

/** Portero: se ejecuta antes de cada endpoint. Sin token -> 401. Con otro rol -> 403. */
@Component
public class RolInterceptor implements HandlerInterceptor {

    private final AuthService auth;

    public RolInterceptor(AuthService auth) { this.auth = auth; }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String cabecera = request.getHeader("Authorization");
        if (cabecera == null || !cabecera.startsWith("Bearer ")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Debes iniciar sesión");
        }
        Usuario usuario = auth.usuarioDe(cabecera.substring(7))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "La sesión no es válida"));

        // La ruta que Spring ya eligió (ej: /api/admin/solicitudes/{id}), no la que escribió el usuario
        Rol requerido = rolDe(String.valueOf(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE)));
        if (requerido != null && requerido != usuario.rol) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tu perfil no puede hacer esto");
        }
        request.setAttribute("usuario", usuario);   // los controladores lo reciben con @RequestAttribute
        return true;
    }

    private Rol rolDe(String ruta) {
        if (ruta.startsWith("/api/cliente/")) return Rol.CLIENTE;
        if (ruta.startsWith("/api/admin/")) return Rol.ADMINISTRADOR;
        if (ruta.startsWith("/api/tecnico/")) return Rol.TECNICO;
        return null;
    }
}
