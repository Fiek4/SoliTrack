package com.solitrack.api.controller;

import com.solitrack.api.dto.Dtos.*;
import com.solitrack.api.model.Usuario;
import com.solitrack.api.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) { this.auth = auth; }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest datos) {
        Usuario usuario = auth.validar(datos.usuario(), datos.clave());
        return new LoginResponse(auth.abrirSesion(usuario), usuario);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestHeader("Authorization") String cabecera) {
        auth.cerrarSesion(cabecera.substring(7));   // quita "Bearer "
    }
}
