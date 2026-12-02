package com.solitrack.api.controller;

import com.solitrack.api.dto.Dtos.*;
import com.solitrack.api.model.*;
import com.solitrack.api.service.SolicitudService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

// Carril 1 del diagrama: CLIENTE
@RestController
@RequestMapping("/api/cliente")
public class ClienteController {

    private final SolicitudService service;

    public ClienteController(SolicitudService service) { this.service = service; }

    @GetMapping("/solicitudes")
    public List<Solicitud> listar(@RequestAttribute Usuario usuario) {
        return service.delCliente(usuario);
    }

    @GetMapping("/solicitudes/{id}")
    public DetalleResponse detalle(@PathVariable Long id, @RequestAttribute Usuario usuario) {
        return service.detalle(id, usuario);
    }

    @PostMapping("/solicitudes")
    @ResponseStatus(HttpStatus.CREATED)
    public Solicitud crear(@Valid @RequestBody SolicitudRequest datos, @RequestAttribute Usuario usuario) {
        return service.crear(datos, usuario);
    }

    @PutMapping("/solicitudes/{id}")
    public Solicitud editar(@PathVariable Long id, @Valid @RequestBody SolicitudRequest datos, @RequestAttribute Usuario usuario) {
        return service.editar(id, datos, usuario);
    }

    @PutMapping("/solicitudes/{id}/responder")
    public Solicitud responder(@PathVariable Long id, @Valid @RequestBody TextoRequest datos, @RequestAttribute Usuario usuario) {
        return service.responder(id, datos.texto(), usuario);
    }

    @PutMapping("/solicitudes/{id}/confirmar")
    public Solicitud confirmar(@PathVariable Long id, @RequestAttribute Usuario usuario) {
        return service.confirmar(id, usuario);
    }

    @PutMapping("/solicitudes/{id}/reabrir")
    public Solicitud reabrir(@PathVariable Long id, @Valid @RequestBody TextoRequest datos, @RequestAttribute Usuario usuario) {
        return service.reabrir(id, datos.texto(), usuario);
    }

    @PostMapping("/solicitudes/{id}/comentarios")
    @ResponseStatus(HttpStatus.CREATED)
    public Comentario comentar(@PathVariable Long id, @Valid @RequestBody ComentarioRequest datos, @RequestAttribute Usuario usuario) {
        return service.comentar(id, datos, usuario);
    }

    @DeleteMapping("/solicitudes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id, @RequestAttribute Usuario usuario) {
        service.eliminar(id, usuario);
    }
}
