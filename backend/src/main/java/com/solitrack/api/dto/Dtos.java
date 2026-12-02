package com.solitrack.api.dto;

import com.solitrack.api.model.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

// Objetos JSON que entran y salen de la API
public final class Dtos {
    private Dtos() {}

    public record LoginRequest(@NotBlank String usuario, @NotBlank String clave) {}

    public record LoginResponse(String token, Usuario usuario) {}

    public record SolicitudRequest(
        @NotBlank @Size(min = 5, max = 255) String titulo,
        @NotBlank @Size(min = 10, max = 2000) String descripcion,
        @NotNull Categoria categoria,
        @Size(max = 255) String servicio,
        @Size(max = 255) String evidenciaUri
    ) {}

    // Texto obligatorio: motivo, respuesta, resolución
    public record TextoRequest(@NotBlank @Size(max = 2000) String texto) {}

    public record ComentarioRequest(
        @NotBlank @Size(max = 2000) String texto,
        boolean interno,
        @Size(max = 255) String evidenciaUri
    ) {}

    public record ClasificarRequest(@NotNull Categoria categoria) {}

    public record PrioridadRequest(@NotNull Prioridad prioridad) {}

    public record AsignarRequest(@NotNull Long tecnicoId) {}

    public record DetalleResponse(Solicitud solicitud, List<Historial> historial, List<Comentario> comentarios) {}
}
