package com.solitrack.api.controller;

import com.solitrack.api.dto.Dtos.*;
import com.solitrack.api.model.*;
import com.solitrack.api.repository.UsuarioRepository;
import com.solitrack.api.service.SolicitudService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

// Carril 2 del diagrama: ADMINISTRADOR / COORDINADOR
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final SolicitudService service;
    private final UsuarioRepository usuarios;

    public AdminController(SolicitudService service, UsuarioRepository usuarios) {
        this.service = service;
        this.usuarios = usuarios;
    }

    // ?clienteId=1&estado=Recibida&prioridad=Alta&tecnicoId=3 (todos opcionales)
    @GetMapping("/solicitudes")
    public List<Solicitud> listar(
        @RequestParam(required = false) Long clienteId,
        @RequestParam(required = false) String estado,
        @RequestParam(required = false) String prioridad,
        @RequestParam(required = false) Long tecnicoId
    ) {
        return service.filtrar(
            clienteId,
            estado == null ? null : EstadoSolicitud.desdeEtiqueta(estado),
            prioridad == null ? null : Prioridad.desdeEtiqueta(prioridad),
            tecnicoId
        );
    }

    @GetMapping("/tecnicos")
    public List<Usuario> tecnicos() {
        return usuarios.findByRol(Rol.TECNICO);
    }

    @GetMapping("/clientes")
    public List<Usuario> clientes() {
        return usuarios.findByRol(Rol.CLIENTE);
    }

    @GetMapping("/solicitudes/{id}")
    public DetalleResponse detalle(@PathVariable Long id, @RequestAttribute Usuario usuario) {
        return service.detalle(id, usuario);
    }

    @PutMapping("/solicitudes/{id}/revisar")
    public Solicitud iniciarRevision(@PathVariable Long id, @RequestAttribute Usuario usuario) {
        return service.iniciarRevision(id, usuario);
    }

    @PutMapping("/solicitudes/{id}/pedir-informacion")
    public Solicitud pedirInformacion(@PathVariable Long id, @Valid @RequestBody TextoRequest datos, @RequestAttribute Usuario usuario) {
        return service.pedirInformacion(id, datos.texto(), usuario);
    }

    @PutMapping("/solicitudes/{id}/categoria")
    public Solicitud clasificar(@PathVariable Long id, @Valid @RequestBody ClasificarRequest datos, @RequestAttribute Usuario usuario) {
        return service.clasificar(id, datos.categoria(), usuario);
    }

    @PutMapping("/solicitudes/{id}/prioridad")
    public Solicitud priorizar(@PathVariable Long id, @Valid @RequestBody PrioridadRequest datos, @RequestAttribute Usuario usuario) {
        return service.priorizar(id, datos.prioridad(), usuario);
    }

    @PutMapping("/solicitudes/{id}/asignar")
    public Solicitud asignar(@PathVariable Long id, @Valid @RequestBody AsignarRequest datos, @RequestAttribute Usuario usuario) {
        return service.asignar(id, datos.tecnicoId(), usuario);
    }

    @PutMapping("/solicitudes/{id}/cerrar")
    public Solicitud cerrar(@PathVariable Long id, @RequestAttribute Usuario usuario) {
        return service.cerrar(id, usuario);
    }

    @PutMapping("/solicitudes/{id}/cancelar")
    public Solicitud cancelar(@PathVariable Long id, @Valid @RequestBody TextoRequest datos, @RequestAttribute Usuario usuario) {
        return service.cancelar(id, datos.texto(), usuario);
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
