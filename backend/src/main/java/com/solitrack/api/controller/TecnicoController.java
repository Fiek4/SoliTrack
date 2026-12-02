package com.solitrack.api.controller;

import com.solitrack.api.dto.Dtos.*;
import com.solitrack.api.model.*;
import com.solitrack.api.service.SolicitudService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

// Carril 3 del diagrama: TÉCNICO
@RestController
@RequestMapping("/api/tecnico")
public class TecnicoController {

    private final SolicitudService service;

    public TecnicoController(SolicitudService service) { this.service = service; }

    @GetMapping("/solicitudes")
    public List<Solicitud> listar(@RequestAttribute Usuario usuario) {
        return service.delTecnico(usuario);
    }

    @GetMapping("/solicitudes/{id}")
    public DetalleResponse detalle(@PathVariable Long id, @RequestAttribute Usuario usuario) {
        return service.detalle(id, usuario);
    }

    @PutMapping("/solicitudes/{id}/iniciar")
    public Solicitud iniciarTrabajo(@PathVariable Long id, @RequestAttribute Usuario usuario) {
        return service.iniciarTrabajo(id, usuario);
    }

    @PutMapping("/solicitudes/{id}/pedir-informacion")
    public Solicitud pedirInformacion(@PathVariable Long id, @Valid @RequestBody TextoRequest datos, @RequestAttribute Usuario usuario) {
        return service.pedirInformacion(id, datos.texto(), usuario);
    }

    @PutMapping("/solicitudes/{id}/resolver")
    public Solicitud resolver(@PathVariable Long id, @Valid @RequestBody TextoRequest datos, @RequestAttribute Usuario usuario) {
        return service.resolver(id, datos.texto(), usuario);
    }

    @PostMapping("/solicitudes/{id}/comentarios")
    @ResponseStatus(HttpStatus.CREATED)
    public Comentario comentar(@PathVariable Long id, @Valid @RequestBody ComentarioRequest datos, @RequestAttribute Usuario usuario) {
        return service.comentar(id, datos, usuario);
    }
}
